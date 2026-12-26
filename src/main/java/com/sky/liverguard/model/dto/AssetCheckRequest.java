package com.sky.liverguard.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssetCheckRequest(
        @NotNull @Size(max = 100) List<String> hashes
) {
}
