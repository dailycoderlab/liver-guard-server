package com.sky.liverguard.model.dto;

import java.util.List;

public record HubScriptListResponse(
        List<HubScriptSummary> items,
        long total,
        int page,
        int pageSize,
        List<String> tags
) {
}
