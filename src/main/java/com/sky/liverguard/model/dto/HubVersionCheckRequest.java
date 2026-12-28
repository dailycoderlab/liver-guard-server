package com.sky.liverguard.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HubVersionCheckRequest(
        @NotNull @Size(max = 100) List<@NotBlank @Size(max = 32) String> ids
) {
}
