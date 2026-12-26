package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.AssetMapper;
import com.sky.liverguard.mapper.SharedScriptMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.dto.CreateShareRequest;
import com.sky.liverguard.model.dto.CreateShareResponse;
import com.sky.liverguard.model.dto.MyShareItem;
import com.sky.liverguard.model.dto.ShareDetailResponse;
import com.sky.liverguard.model.entity.AssetEntity;
import com.sky.liverguard.model.entity.SharedScriptEntity;
import com.sky.liverguard.util.IdGenerator;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ShareService {

    private static final Logger log = LoggerFactory.getLogger(ShareService.class);
    private static final String CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_CODE_RETRIES = 8;
    private static final String CACHE_KEY_PREFIX = "lg:share:";

    private final SecureRandom secureRandom = new SecureRandom();
    private final SharedScriptMapper sharedScriptMapper;
    private final AssetMapper assetMapper;
    private final AssetService assetService;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final IdGenerator idGenerator;

    public ShareService(
            SharedScriptMapper sharedScriptMapper,
            AssetMapper assetMapper,
            AssetService assetService,
            RedissonClient redissonClient,
            ObjectMapper objectMapper,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.sharedScriptMapper = sharedScriptMapper;
        this.assetMapper = assetMapper;
        this.assetService = assetService;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    @Transactional
    public CreateShareResponse createShare(String userId, CreateShareRequest req) {
        String irJson = objectMapper.writeValueAsString(req.ir());
        byte[] irBytes = irJson.getBytes(StandardCharsets.UTF_8);
        if (irBytes.length > properties.getShare().getMaxIrBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                    "IR JSON exceeds " + properties.getShare().getMaxIrBytes() + " bytes");
        }

        List<String> normalizedHashes = normalizeHashes(req.assetHashes());
        List<String> assetIds = List.of();
        if (!normalizedHashes.isEmpty()) {
            Map<String, AssetEntity> byHash = assetMapper.findBySha256List(normalizedHashes).stream()
                    .collect(Collectors.toMap(AssetEntity::getSha256, Function.identity()));
            List<String> missing = normalizedHashes.stream()
                    .filter(h -> !byHash.containsKey(h))
                    .toList();
            if (!missing.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ASSET_MISSING",
                        "missing uploaded assets: " + String.join(", ", missing));
            }
            assetIds = normalizedHashes.stream()
                    .map(h -> byHash.get(h).getId())
                    .toList();
            assetMapper.touchLastUsedByIds(assetIds);
        }

        List<String> tags = req.tags() == null ? List.of() : req.tags().stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();

        LocalDateTime expiresAt = null;
        if (req.expireDays() != null && req.expireDays() > 0) {
            expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusDays(req.expireDays());
        }

        SharedScriptEntity entity = new SharedScriptEntity();
        entity.setId(idGenerator.nextId());
        entity.setUserId(userId);
        entity.setTitle(req.title().trim());
        entity.setDescription(req.description() == null ? "" : req.description().trim());
        entity.setTags(objectMapper.writeValueAsString(tags));
        entity.setIrVersion(req.irVersion());
        entity.setIr(irJson);
        entity.setAssetIds(objectMapper.writeValueAsString(assetIds));
        entity.setNodeCount(req.nodeCount() == null ? 0 : req.nodeCount());
        entity.setTargetCount(req.targetCount() == null ? 0 : req.targetCount());
        entity.setOsHint(req.osHint() == null ? "" : req.osHint().trim());
        entity.setResolutionHint(req.resolutionHint() == null ? "" : req.resolutionHint().trim());
        entity.setExpiresAt(expiresAt);

        String code = insertWithUniqueCode(entity);
        String shareUrl = properties.getApiBaseUrl() + "/s/" + code;
        String deepLink = "liverguard://import/" + code;
        Instant expiresInstant = expiresAt == null ? null : expiresAt.toInstant(ZoneOffset.UTC);

        return new CreateShareResponse(code, shareUrl, deepLink, expiresInstant);
    }

    public List<MyShareItem> listMyShares(String userId) {
        Instant now = Instant.now();
        return sharedScriptMapper.findActiveByUserId(userId).stream()
                .map(entity -> {
                    List<String> tags = objectMapper.readValue(entity.getTags(), new TypeReference<>() {});
                    Instant createdAt = entity.getCreatedAt() == null
                            ? now
                            : entity.getCreatedAt().toInstant(ZoneOffset.UTC);
                    Instant expiresAt = entity.getExpiresAt() == null
                            ? null
                            : entity.getExpiresAt().toInstant(ZoneOffset.UTC);
                    boolean expired = expiresAt != null && expiresAt.isBefore(now);
                    return new MyShareItem(
                            entity.getCode(),
                            entity.getTitle(),
                            entity.getDescription(),
                            tags,
                            entity.getIrVersion(),
                            entity.getNodeCount(),
                            entity.getTargetCount(),
                            entity.getDownloadCount() == null ? 0L : entity.getDownloadCount(),
                            properties.getApiBaseUrl() + "/s/" + entity.getCode(),
                            "liverguard://import/" + entity.getCode(),
                            createdAt,
                            expiresAt,
                            expired
                    );
                })
                .toList();
    }

    public ShareDetailResponse getShare(String rawCode, boolean isImport) {
        String code = normalizeCode(rawCode);
        ShareDetailResponse cached = readCache(code);

        if (cached != null) {
            if (cached.expiresAt() != null && cached.expiresAt().isBefore(Instant.now())) {
                evictCache(code);
                throw new ApiException(HttpStatus.GONE, "SHARE_EXPIRED", "share has expired");
            }
            if (isImport) {
                sharedScriptMapper.incrementDownloadCount(code);
                evictCache(code);
                return new ShareDetailResponse(
                        cached.code(), cached.title(), cached.description(), cached.tags(),
                        cached.irVersion(), cached.nodeCount(), cached.targetCount(),
                        cached.osHint(), cached.resolutionHint(), cached.downloadCount() + 1,
                        cached.createdAt(), cached.expiresAt(), cached.ir(), cached.assets()
                );
            }
            return cached;
        }

        SharedScriptEntity entity = sharedScriptMapper.findActiveByCode(code);
        if (entity == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SHARE_NOT_FOUND", "share not found");
        }
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        if (entity.getExpiresAt() != null && entity.getExpiresAt().isBefore(nowUtc)) {
            throw new ApiException(HttpStatus.GONE, "SHARE_EXPIRED", "share has expired");
        }

        long downloadCount = entity.getDownloadCount() == null ? 0L : entity.getDownloadCount();
        if (isImport) {
            sharedScriptMapper.incrementDownloadCount(code);
            downloadCount += 1;
        }

        ShareDetailResponse detail = buildDetail(entity, downloadCount);
        writeCache(code, detail);
        return detail;
    }

    @Transactional
    public void deleteShare(String userId, String rawCode) {
        String code = normalizeCode(rawCode);
        SharedScriptEntity entity = sharedScriptMapper.findActiveByCode(code);
        if (entity == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SHARE_NOT_FOUND", "share not found");
        }

        if (!userId.equals(entity.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "只能撤回自己发布的分享");
        }

        sharedScriptMapper.softDeleteByCode(code);
        evictCache(code);
    }

    public static String normalizeCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "empty share code");
        }
        String s = rawCode.trim().toUpperCase(Locale.ROOT);
        if (s.startsWith("LG-")) {
            s = s.substring(3);
        }
        if (s.length() < 6 || s.length() > 16 || !s.matches("^[A-Z0-9]+$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "invalid share code format");
        }
        return s;
    }

    private String insertWithUniqueCode(SharedScriptEntity entity) {
        for (int attempt = 0; attempt < MAX_CODE_RETRIES; attempt++) {
            String code = generateCode();
            entity.setCode(code);
            try {
                sharedScriptMapper.insert(entity);
                return code;
            } catch (DuplicateKeyException ignored) {
                // Retry on rare short-code collision
            }
        }
        throw new IllegalStateException("failed to generate unique share code");
    }

    private ShareDetailResponse buildDetail(SharedScriptEntity entity, long downloadCount) {
        List<String> tags = objectMapper.readValue(entity.getTags(), new TypeReference<>() {});
        List<String> assetIds = objectMapper.readValue(entity.getAssetIds(), new TypeReference<>() {});
        JsonNode irNode = objectMapper.readTree(entity.getIr());

        List<AssetInfo> assets = List.of();
        if (!assetIds.isEmpty()) {
            Map<String, AssetEntity> byId = assetMapper.findByIds(assetIds).stream()
                    .collect(Collectors.toMap(AssetEntity::getId, Function.identity()));
            assets = assetIds.stream()
                    .map(byId::get)
                    .filter(a -> a != null)
                    .map(assetService::toInfo)
                    .toList();
        }

        Instant createdAt = entity.getCreatedAt() == null ? Instant.now() : entity.getCreatedAt().toInstant(ZoneOffset.UTC);
        Instant expiresAt = entity.getExpiresAt() == null ? null : entity.getExpiresAt().toInstant(ZoneOffset.UTC);

        return new ShareDetailResponse(
                entity.getCode(),
                entity.getTitle(),
                entity.getDescription(),
                tags,
                entity.getIrVersion(),
                entity.getNodeCount(),
                entity.getTargetCount(),
                entity.getOsHint(),
                entity.getResolutionHint(),
                downloadCount,
                createdAt,
                expiresAt,
                irNode,
                assets
        );
    }

    private List<String> normalizeHashes(List<String> rawHashes) {
        if (rawHashes == null || rawHashes.isEmpty()) {
            return List.of();
        }
        if (rawHashes.size() > properties.getShare().getMaxAssetsPerShare()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "too many assets");
        }
        Set<String> set = new LinkedHashSet<>();
        for (String h : rawHashes) {
            set.add(AssetService.validateSha256(h));
        }
        return List.copyOf(set);
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CODE_ALPHABET.charAt(secureRandom.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    private RBucket<String> shareBucket(String code) {
        return redissonClient.getBucket(CACHE_KEY_PREFIX + code, StringCodec.INSTANCE);
    }

    private ShareDetailResponse readCache(String code) {
        try {
            String raw = shareBucket(code).get();
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return objectMapper.readValue(raw, ShareDetailResponse.class);
        } catch (Exception e) {
            log.warn("Redisson read failed for share {}, falling back to MySQL: {}", code, e.getMessage());
            return null;
        }
    }

    private void writeCache(String code, ShareDetailResponse detail) {
        try {
            String raw = objectMapper.writeValueAsString(detail);
            Duration ttl = Duration.ofSeconds(properties.getShare().getCacheTtlSeconds());
            shareBucket(code).set(raw, ttl);
        } catch (Exception e) {
            log.warn("Redisson write failed for share {}: {}", code, e.getMessage());
        }
    }

    private void evictCache(String code) {
        try {
            shareBucket(code).delete();
        } catch (Exception e) {
            log.warn("Redisson delete failed for share {}: {}", code, e.getMessage());
        }
    }
}
