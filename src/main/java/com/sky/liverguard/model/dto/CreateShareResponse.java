package com.sky.liverguard.model.dto;

import java.time.Instant;

public record CreateShareResponse(
        String code,
        String shareUrl,
        String deepLink,
        Instant expiresAt
) {
}
