package com.sky.liverguard.controller;

import com.sky.liverguard.model.dto.AssetCheckRequest;
import com.sky.liverguard.model.dto.AssetCheckResponse;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.service.AssetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @PostMapping("/check")
    public AssetCheckResponse checkAssets(@Valid @RequestBody AssetCheckRequest request) {
        return new AssetCheckResponse(assetService.findMissingHashes(request.hashes()));
    }

    @PutMapping(value = "/{sha256}", consumes = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<AssetInfo> uploadAsset(
            @PathVariable String sha256,
            @RequestBody byte[] pngBytes
    ) {
        AssetService.UploadResult result = assetService.uploadPng(sha256, pngBytes);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.info());
    }
}
