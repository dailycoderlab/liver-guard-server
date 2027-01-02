package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.AssetMapper;
import com.sky.liverguard.mapper.ScriptMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.entity.AssetEntity;
import com.sky.liverguard.model.entity.ScriptEntity;
import com.sky.liverguard.util.IdGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ScriptContentService {

    private final ScriptMapper scriptMapper;
    private final AssetMapper assetMapper;
    private final AssetService assetService;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final IdGenerator idGenerator;

    public ScriptContentService(
            ScriptMapper scriptMapper,
            AssetMapper assetMapper,
            AssetService assetService,
            ObjectMapper objectMapper,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.scriptMapper = scriptMapper;
        this.assetMapper = assetMapper;
        this.assetService = assetService;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    public ScriptEntity createSnapshot(
            String userId,
            String title,
            String description,
            List<String> rawTags,
            Integer irVersion,
            JsonNode ir,
            List<String> rawAssetHashes,
            Integer nodeCount,
            Integer targetCount,
            String osHint
    ) {
        String irJson = objectMapper.writeValueAsString(ir);
        byte[] irBytes = irJson.getBytes(StandardCharsets.UTF_8);
        if (irBytes.length > properties.getShare().getMaxIrBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                    "IR JSON exceeds " + properties.getShare().getMaxIrBytes() + " bytes");
        }

        List<String> normalizedHashes = normalizeHashes(rawAssetHashes);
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

        List<String> tags = rawTags == null ? List.of() : rawTags.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();

        ScriptEntity entity = new ScriptEntity();
        entity.setId(idGenerator.nextId());
        entity.setUserId(userId);
        entity.setTitle(title.trim());
        entity.setDescription(description == null ? "" : description.trim());
        entity.setTags(objectMapper.writeValueAsString(tags));
        entity.setIrVersion(irVersion);
        entity.setIr(irJson);
        entity.setAssetIds(objectMapper.writeValueAsString(assetIds));
        entity.setNodeCount(nodeCount == null ? 0 : nodeCount);
        entity.setTargetCount(targetCount == null ? 0 : targetCount);
        entity.setOsHint(osHint == null ? "" : osHint.trim());

        scriptMapper.insert(entity);
        return entity;
    }

    public List<AssetInfo> resolveAssets(String assetIdsJson) {
        List<String> assetIds = parseStringList(assetIdsJson);
        if (assetIds.isEmpty()) {
            return List.of();
        }
        Map<String, AssetEntity> byId = assetMapper.findByIds(assetIds).stream()
                .collect(Collectors.toMap(AssetEntity::getId, Function.identity()));
        return assetIds.stream()
                .map(byId::get)
                .filter(a -> a != null)
                .map(assetService::toInfo)
                .toList();
    }

    public List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return objectMapper.readValue(json, new TypeReference<>() {});
    }

    public JsonNode parseIr(String irJson) {
        return objectMapper.readTree(irJson);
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
}
