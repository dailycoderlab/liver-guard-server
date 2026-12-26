package com.sky.liverguard.model.dto;

import tools.jackson.databind.JsonNode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateShareRequest(
        @NotBlank @Size(max = 120) String title,
        @Size(max = 1000) String description,
        @Size(max = 10) List<@NotBlank @Size(max = 24) String> tags,
        @Size(max = 32) String osHint,
        @Size(max = 64) String resolutionHint,
        @Min(0) @Max(365) Integer expireDays,
        @NotNull @Min(1) Integer irVersion,
        @Min(0) Integer nodeCount,
        @Min(0) Integer targetCount,
        @NotNull JsonNode ir,
        @NotNull @Size(max = 100) List<String> assetHashes
) {
}
