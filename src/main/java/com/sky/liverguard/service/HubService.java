package com.sky.liverguard.service;

import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.HubScriptMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.dto.HubScriptDetailResponse;
import com.sky.liverguard.model.dto.HubScriptListResponse;
import com.sky.liverguard.model.dto.HubScriptSummary;
import com.sky.liverguard.model.dto.HubVersionCheckResponse;
import com.sky.liverguard.model.dto.HubVersionInfo;
import com.sky.liverguard.model.dto.PublishHubScriptRequest;
import com.sky.liverguard.model.entity.HubScriptEntity;
import com.sky.liverguard.model.entity.ScriptEntity;
import com.sky.liverguard.util.IdGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class HubService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_HOT_TAGS = 20;

    private final HubScriptMapper hubScriptMapper;
    private final ScriptContentService scriptContentService;
    private final IdGenerator idGenerator;

    public HubService(
            HubScriptMapper hubScriptMapper,
            ScriptContentService scriptContentService,
            IdGenerator idGenerator
    ) {
        this.hubScriptMapper = hubScriptMapper;
        this.scriptContentService = scriptContentService;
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
                ""
        );

        HubScriptEntity entity = new HubScriptEntity();
        entity.setId(idGenerator.nextId());
        entity.setScriptId(snapshot.getId());
        entity.setUserId(userId);
        entity.setChangelog(req.changelog() == null ? "" : req.changelog().trim());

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
                ""
        );

        HubScriptEntity update = new HubScriptEntity();
        update.setId(cleanId);
        update.setScriptId(snapshot.getId());
        update.setUserId(userId);
        update.setChangelog(req.changelog() == null ? "" : req.changelog().trim());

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

    private List<String> collectHotTags() {
        Map<String, Integer> counts = new HashMap<>();
        for (String raw : hubScriptMapper.findRecentTagsJson()) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            try {
                List<String> tags = scriptContentService.parseStringList(raw);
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
        List<String> tags = scriptContentService.parseStringList(entity.getTags());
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
                entity.getDownloadCount(),
                toInstant(entity.getCreatedAt()),
                toInstant(entity.getUpdatedAt())
        );
    }

    private HubScriptDetailResponse toDetail(HubScriptEntity entity, long downloadCount) {
        List<String> tags = scriptContentService.parseStringList(entity.getTags());
        JsonNode irNode = scriptContentService.parseIr(entity.getIr());
        List<AssetInfo> assets = scriptContentService.resolveAssets(entity.getAssetIds());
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
                downloadCount,
                toInstant(entity.getCreatedAt()),
                toInstant(entity.getUpdatedAt()),
                irNode,
                assets
        );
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
}
