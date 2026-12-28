package com.sky.liverguard.model.dto;

import java.time.Instant;

public record HubVersionInfo(
        String id,
        int version,
        String title,
        String changelog,
        int irVersion,
        Instant updatedAt
) {
}
