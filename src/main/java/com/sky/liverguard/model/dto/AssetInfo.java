package com.sky.liverguard.model.dto;

public record AssetInfo(
        String sha256,
        int sizeBytes,
        int width,
        int height,
        String url
) {
}
