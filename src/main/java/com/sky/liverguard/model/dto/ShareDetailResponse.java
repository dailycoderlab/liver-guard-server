package com.sky.liverguard.model.dto;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;

public record ShareDetailResponse(
        String code,
        String title,
        String description,
        List<String> tags,
        int irVersion,
        int nodeCount,
        int targetCount,
        String osHint,
        String resolutionHint,
        long downloadCount,
        Instant createdAt,
        Instant expiresAt,
        JsonNode ir,
        List<AssetInfo> assets
) {
}
