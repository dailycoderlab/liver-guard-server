package com.sky.liverguard.storage;

import com.sky.liverguard.config.AppProperties;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Component
public class R2AssetStorage implements AssetStorage {

    private static final String CACHE_CONTROL_IMMUTABLE = "public, max-age=31536000, immutable";

    private final S3Client s3Client;
    private final AppProperties properties;

    public R2AssetStorage(S3Client s3Client, AppProperties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    @Override
    public void putPng(String sha256, byte[] pngBytes) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(properties.getR2().getBucket())
                .key(objectKey(sha256))
                .contentType("image/png")
                .cacheControl(CACHE_CONTROL_IMMUTABLE)
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(pngBytes));
    }

    @Override
    public void deletePng(String sha256) {
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(properties.getR2().getBucket())
                .key(objectKey(sha256))
                .build();
        s3Client.deleteObject(request);
    }

    @Override
    public String publicUrl(String sha256) {
        return properties.getR2().getPublicBaseUrl() + "/" + objectKey(sha256);
    }

    private static String objectKey(String sha256) {
        return "assets/" + sha256 + ".png";
    }
}
