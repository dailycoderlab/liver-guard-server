package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.AssetMapper;
import com.sky.liverguard.mapper.HubScriptMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.dto.HubScriptDetailResponse;
import com.sky.liverguard.model.dto.HubScriptListResponse;
import com.sky.liverguard.model.dto.HubScriptSummary;
import com.sky.liverguard.model.dto.HubVersionCheckResponse;
import com.sky.liverguard.model.dto.HubVersionInfo;
import com.sky.liverguard.model.dto.PublishHubScriptRequest;
import com.sky.liverguard.model.entity.AssetEntity;
import com.sky.liverguard.model.entity.HubScriptEntity;
import com.sky.liverguard.util.IdGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class HubService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_HOT_TAGS = 20;

    private final HubScriptMapper hubScriptMapper;
    private final AssetMapper assetMapper;
    private final AssetService assetService;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final IdGenerator idGenerator;

    public HubService(
            HubScriptMapper hubScriptMapper,
            AssetMapper assetMapper,
            AssetService assetService,
            ObjectMapper objectMapper,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.hubScriptMapper = hubScriptMapper;
        this.assetMapper = assetMapper;
        this.assetService = assetService;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    public HubScriptListResponse listScripts(String q, String tag, String sort, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int offset = (safePage - 1) * safeSize;
        String keyword = q == null ? "" : q.trim();
        String cleanTag = tag == null ? "" : tag.trim();
        String safeSort = "popular".equalsIgnoreCase(sort) ? "popular" : "updated";

        List<HubScriptSummary> items = hubScriptMapper
                .findActivePage(keyword, cleanTag, safeSort, offset, safeSize)
                .stream()
                .map(this::toSummary)
                .toList();
        long total = hubScriptMapper.countActive(keyword, cleanTag);
        List<String> hotTags = collectHotTags();

        return new HubScriptListResponse(items, total, safePage, safeSize, hotTags);
    }

    public List<HubScriptSummary> listMyScripts(String userId) {
        return hubScriptMapper.findActiveByUserId(userId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional
    public HubScriptDetailResponse getDetail(String id, boolean incrementDownload) {
        String cleanId = validateId(id);
        HubScriptEntity entity = hubScriptMapper.findActiveById(cleanId);
        if (entity == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "广场脚本不存在或已下架");
        }
        long downloads = entity.getDownloadCount();
        if (incrementDownload) {
            hubScriptMapper.incrementDownloadCount(cleanId);
            downloads += 1;
        }
        return toDetail(entity, downloads);
    }

    public HubVersionCheckResponse checkVersions(List<String> rawIds) {
        if (rawIds == null || rawIds.isEmpty()) {
            return new HubVersionCheckResponse(List.of());
        }
        List<String> ids = rawIds.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .limit(100)
                .toList();
        if (ids.isEmpty()) {
            return new HubVersionCheckResponse(List.of());
        }
        List<HubVersionInfo> items = hubScriptMapper.findActiveByIds(ids).stream()
                .map(e -> new HubVersionInfo(
                        e.getId(),
                        e.getVersion(),
                        e.getTitle(),
                        e.getChangelog() == null ? "" : e.getChangelog(),
                        e.getIrVersion(),
                        toInstant(e.getUpdatedAt())
                ))
                .toList();
        return new HubVersionCheckResponse(items);
    }

    @Transactional
    public HubScriptSummary publish(String userId, PublishHubScriptRequest req) {
        ValidatedPayload payload = validatePayload(req);
        HubScriptEntity entity = new HubScriptEntity();
        entity.setId(idGenerator.nextId());
        entity.setUserId(userId);
        entity.setTitle(req.title().trim());
        entity.setDescription(req.description() == null ? "" : req.description().trim());
        entity.setTags(objectMapper.writeValueAsString(payload.tags()));
        entity.setChangelog(req.changelog() == null ? "" : req.changelog().trim());
        entity.setIrVersion(req.irVersion());
        entity.setIr(payload.irJson());
        entity.setAssetIds(objectMapper.writeValueAsString(payload.assetIds()));
        entity.setNodeCount(req.nodeCount() == null ? 0 : req.nodeCount());
        entity.setTargetCount(req.targetCount() == null ? 0 : req.targetCount());
        entity.setResolutionHint(req.resolutionHint() == null ? "" : req.resolutionHint().trim());

        hubScriptMapper.insert(entity);
        HubScriptEntity saved = hubScriptMapper.findActiveById(entity.getId());
        return toSummary(saved != null ? saved : entity);
    }

    @Transactional
    public HubScriptSummary publishNewVersion(String userId, String id, PublishHubScriptRequest req) {
        String cleanId = validateId(id);
        HubScriptEntity existing = hubScriptMapper.findActiveById(cleanId);
        if (existing == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "广场脚本不存在或已下架");
        }
        if (!userId.equals(existing.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅作者本人可以发布新版本");
        }
        ValidatedPayload payload = validatePayload(req);

        HubScriptEntity update = new HubScriptEntity();
        update.setId(cleanId);
        update.setUserId(userId);
        update.setTitle(req.title().trim());
        update.setDescription(req.description() == null ? "" : req.description().trim());
        update.setTags(objectMapper.writeValueAsString(payload.tags()));
        update.setChangelog(req.changelog() == null ? "" : req.changelog().trim());
        update.setIrVersion(req.irVersion());
        update.setIr(payload.irJson());
        update.setAssetIds(objectMapper.writeValueAsString(payload.assetIds()));
        update.setNodeCount(req.nodeCount() == null ? 0 : req.nodeCount());
        update.setTargetCount(req.targetCount() == null ? 0 : req.targetCount());
        update.setResolutionHint(req.resolutionHint() == null ? "" : req.resolutionHint().trim());

        int updated = hubScriptMapper.updateVersion(update);
        if (updated == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "广场脚本不存在或已下架");
        }
        HubScriptEntity refreshed = hubScriptMapper.findActiveById(cleanId);
        return toSummary(refreshed != null ? refreshed : existing);
    }

    @Transactional
    public void deleteScript(String userId, String id) {
        String cleanId = validateId(id);
        HubScriptEntity existing = hubScriptMapper.findActiveById(cleanId);
        if (existing == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "广场脚本不存在或已下架");
        }
        if (!userId.equals(existing.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "仅作者本人可以下架该脚本");
        }
        hubScriptMapper.softDeleteById(cleanId);
    }

    private ValidatedPayload validatePayload(PublishHubScriptRequest req) {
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
        return new ValidatedPayload(irJson, assetIds, tags);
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

    private List<String> collectHotTags() {
        Map<String, Integer> counts = new HashMap<>();
        for (String raw : hubScriptMapper.findRecentTagsJson()) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                List<String> tags = objectMapper.readValue(raw, new TypeReference<>() {});
                for (String t : tags) {
                    if (t != null && !t.isBlank()) {
                        counts.merge(t.trim(), 1, Integer::sum);
                    }
                }
            } catch (Exception ignored) {
                // Ignore malformed tag arrays
            }
        }
        return counts.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(MAX_HOT_TAGS)
                .map(Map.Entry::getKey)
                .toList();
    }

    private HubScriptSummary toSummary(HubScriptEntity entity) {
        List<String> tags = parseStringList(entity.getTags());
        return new HubScriptSummary(
                entity.getId(),
                entity.getUserId(),
                entity.getAuthorName() == null ? "" : entity.getAuthorName(),
                entity.getAuthorAvatar() == null ? "" : entity.getAuthorAvatar(),
                entity.getTitle(),
                entity.getDescription() == null ? "" : entity.getDescription(),
                tags,
                entity.getVersion(),
                entity.getChangelog() == null ? "" : entity.getChangelog(),
                entity.getIrVersion(),
                entity.getNodeCount(),
                entity.getTargetCount(),
                entity.getResolutionHint() == null ? "" : entity.getResolutionHint(),
                entity.getDownloadCount(),
                toInstant(entity.getCreatedAt()),
                toInstant(entity.getUpdatedAt())
        );
    }

    private HubScriptDetailResponse toDetail(HubScriptEntity entity, long downloadCount) {
        List<String> tags = parseStringList(entity.getTags());
        List<String> assetIds = parseStringList(entity.getAssetIds());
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
        return new HubScriptDetailResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getAuthorName() == null ? "" : entity.getAuthorName(),
                entity.getAuthorAvatar() == null ? "" : entity.getAuthorAvatar(),
                entity.getTitle(),
                entity.getDescription() == null ? "" : entity.getDescription(),
                tags,
                entity.getVersion(),
                entity.getChangelog() == null ? "" : entity.getChangelog(),
                entity.getIrVersion(),
                entity.getNodeCount(),
                entity.getTargetCount(),
                entity.getResolutionHint() == null ? "" : entity.getResolutionHint(),
                downloadCount,
                toInstant(entity.getCreatedAt()),
                toInstant(entity.getUpdatedAt()),
                irNode,
                assets
        );
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return objectMapper.readValue(json, new TypeReference<>() {});
    }

    private static Instant toInstant(java.time.LocalDateTime dt) {
        return dt == null ? Instant.now() : dt.toInstant(ZoneOffset.UTC);
    }

    private static String validateId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "empty hub script id");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 32 || !trimmed.matches("^[0-9A-Za-z_-]+$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "invalid hub script id");
        }
        return trimmed;
    }

    private record ValidatedPayload(String irJson, List<String> assetIds, List<String> tags) {
    }
}
