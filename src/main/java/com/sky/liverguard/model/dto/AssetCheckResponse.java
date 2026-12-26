package com.sky.liverguard.model.dto;

import java.util.List;

public record AssetCheckResponse(List<String> missing) {
}
