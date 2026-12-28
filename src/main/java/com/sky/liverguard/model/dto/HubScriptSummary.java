package com.sky.liverguard.model.dto;

import java.time.Instant;
import java.util.List;

public record HubScriptSummary(
        String id,
        String authorId,
        String authorName,
        String authorAvatar,
        String title,
        String description,
        List<String> tags,
        int version,
        String changelog,
        int irVersion,
        int nodeCount,
        int targetCount,
        String resolutionHint,
        long downloadCount,
        Instant createdAt,
        Instant updatedAt
) {
}
