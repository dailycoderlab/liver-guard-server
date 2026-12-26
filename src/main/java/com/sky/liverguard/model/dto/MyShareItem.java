package com.sky.liverguard.model.dto;

import java.time.Instant;
import java.util.List;

public record MyShareItem(
        String code,
        String title,
        String description,
        List<String> tags,
        int irVersion,
        int nodeCount,
        int targetCount,
        long downloadCount,
        String shareUrl,
        String deepLink,
        Instant createdAt,
        Instant expiresAt,
        boolean expired
) {
}
