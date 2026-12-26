package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.AssetMapper;
import com.sky.liverguard.model.dto.AssetInfo;
import com.sky.liverguard.model.entity.AssetEntity;
import com.sky.liverguard.storage.AssetStorage;
import com.sky.liverguard.util.IdGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AssetService {

    private static final Pattern SHA256_PATTERN = Pattern.compile("^[0-9a-f]{64}$");
    private static final byte[] PNG_MAGIC = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final AssetMapper assetMapper;
    private final AssetStorage assetStorage;
    private final AppProperties properties;
    private final IdGenerator idGenerator;

    public AssetService(
            AssetMapper assetMapper,
            AssetStorage assetStorage,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.assetMapper = assetMapper;
        this.assetStorage = assetStorage;
        this.properties = properties;
        this.idGenerator = idGenerator;
    }

    public List<String> findMissingHashes(List<String> rawHashes) {
        if (rawHashes == null || rawHashes.isEmpty()) {
            return List.of();
        }
        int maxAssets = properties.getShare().getMaxAssetsPerShare();
        if (rawHashes.size() > maxAssets) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT",
                    "at most " + maxAssets + " hashes allowed");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String h : rawHashes) {
            normalized.add(validateSha256(h));
        }
        Set<String> existing = Set.copyOf(assetMapper.findExistingHashes(List.copyOf(normalized)));
        return normalized.stream()
                .filter(h -> !existing.contains(h))
                .toList();
    }

    public UploadResult uploadPng(String rawSha256, byte[] body) {
        String sha256 = validateSha256(rawSha256);
        if (body == null || body.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PNG", "empty image body");
        }
        int maxBytes = properties.getShare().getMaxAssetBytes();
        if (body.length > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                    "asset exceeds " + maxBytes + " bytes");
        }
        if (!hasPngMagic(body)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PNG", "invalid PNG header");
        }
        String actualSha = sha256Hex(body);
        if (!actualSha.equals(sha256)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HASH_MISMATCH",
                    "actual SHA-256 does not match path parameter");
        }

        AssetEntity existing = assetMapper.findBySha256(sha256);
        if (existing != null) {
            assetMapper.touchLastUsed(List.of(sha256));
            return new UploadResult(toInfo(existing), false);
        }

        BufferedImage image = decodePng(body);
        assetStorage.putPng(sha256, body);

        AssetEntity entity = new AssetEntity();
        entity.setId(idGenerator.nextId());
        entity.setSha256(sha256);
        entity.setSizeBytes(body.length);
        entity.setWidth(image.getWidth());
        entity.setHeight(image.getHeight());
        assetMapper.insertIgnore(entity);

        return new UploadResult(toInfo(entity), true);
    }

    public AssetInfo toInfo(AssetEntity entity) {
        return new AssetInfo(
                entity.getSha256(),
                entity.getSizeBytes(),
                entity.getWidth(),
                entity.getHeight(),
                assetStorage.publicUrl(entity.getSha256())
        );
    }

    public static String validateSha256(String hash) {
        if (hash == null || !SHA256_PATTERN.matcher(hash).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT",
                    "invalid sha256 format (expected 64 lowercase hex chars)");
        }
        return hash;
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static boolean hasPngMagic(byte[] data) {
        if (data.length < PNG_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < PNG_MAGIC.length; i++) {
            if (data[i] != PNG_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private static BufferedImage decodePng(byte[] data) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PNG", "unable to decode PNG dimensions");
            }
            return image;
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PNG", "corrupted PNG image");
        }
    }

    public record UploadResult(AssetInfo info, boolean created) {
    }
}
