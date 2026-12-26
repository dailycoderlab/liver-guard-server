package com.sky.liverguard.model.dto;

public record LoginSessionResponse(
        String sessionId,
        String loginUrl,
        long expiresInSeconds
) {
}
