package com.sky.liverguard.model.dto;

public record UserProfile(
        String id,
        String username,
        String displayName,
        String avatarUrl,
        String email
) {
}
