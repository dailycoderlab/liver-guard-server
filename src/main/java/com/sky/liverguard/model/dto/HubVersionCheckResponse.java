package com.sky.liverguard.model.dto;

import java.util.List;

public record HubVersionCheckResponse(
        List<HubVersionInfo> items
) {
}
