package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.SharedScriptMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.dto.CreateShareRequest;
import com.sky.liverguard.model.dto.CreateShareResponse;
import com.sky.liverguard.model.dto.MyShareItem;
import com.sky.liverguard.model.dto.ShareDetailResponse;
import com.sky.liverguard.model.entity.ScriptEntity;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

@Service
public class ShareService {

    private static final Logger log = LoggerFactory.getLogger(ShareService.class);
    private static final String CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_CODE_RETRIES = 8;
    private static final String CACHE_KEY_PREFIX = "lg:share:";

    private final SecureRandom secureRandom = new SecureRandom();
    private final SharedScriptMapper sharedScriptMapper;
    private final ScriptContentService scriptContentService;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final IdGenerator idGenerator;

    public ShareService(
            SharedScriptMapper sharedScriptMapper,
            ScriptContentService scriptContentService,
            RedissonClient redissonClient,
            ObjectMapper objectMapper,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.sharedScriptMapper = sharedScriptMapper;
        this.scriptContentService = scriptContentService;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    @Transactional
    public CreateShareResponse createShare(String userId, CreateShareRequest req) {
        ScriptEntity snapshot = scriptContentService.createSnapshot(
                userId,
                req.title(),
                req.description(),
                req.tags(),
                req.irVersion(),
                req.ir(),
                req.assetHashes(),
                req.nodeCount(),
                req.targetCount(),
                req.osHint()
        );

        int expireDays = Math.min(Math.max(req.expireDays(), 1), 30);
        LocalDateTime expiresAt = LocalDateTime.now(ZoneOffset.UTC).plusDays(expireDays);

        SharedScriptEntity entity = new SharedScriptEntity();
        entity.setId(idGenerator.nextId());
        entity.setScriptId(snapshot.getId());
        entity.setUserId(userId);
        entity.setExpiresAt(expiresAt);

        String code = insertWithUniqueCode(entity);
        String shareUrl = properties.getApiBaseUrl() + "/s/" + code;
        String deepLink = "liverguard://import/" + code;
        Instant expiresInstant = expiresAt.toInstant(ZoneOffset.UTC);

        return new CreateShareResponse(code, shareUrl, deepLink, expiresInstant);
    }

    public List<MyShareItem> listMyShares(String userId) {
        Instant now = Instant.now();
        return sharedScriptMapper.findActiveByUserId(userId).stream()
                .map(entity -> {
                    List<String> tags = scriptContentService.parseStringList(entity.getTags());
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
                        cached.osHint(), cached.downloadCount() + 1,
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
        List<String> tags = scriptContentService.parseStringList(entity.getTags());
        JsonNode irNode = scriptContentService.parseIr(entity.getIr());
        List<AssetInfo> assets = scriptContentService.resolveAssets(entity.getAssetIds());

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
                downloadCount,
                createdAt,
                expiresAt,
                irNode,
                assets
        );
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
