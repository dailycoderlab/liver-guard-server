package com.sky.liverguard.model.entity;

import java.time.LocalDateTime;

public class SharedScriptEntity {

    private String id;
    private String userId;
    private String code;
    private String title;
    private String description;
    private String tags;
    private Integer irVersion;
    private String ir;
    private String assetIds;
    private Integer nodeCount;
    private Integer targetCount;
    private String osHint;
    private String resolutionHint;
    private Long downloadCount;
    private LocalDateTime expiresAt;
    private LocalDateTime deletedAt;
    private LocalDateTime createdAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getIrVersion() {
        return irVersion;
    }

    public void setIrVersion(Integer irVersion) {
        this.irVersion = irVersion;
    }

    public String getIr() {
        return ir;
    }

    public void setIr(String ir) {
        this.ir = ir;
    }

    public String getAssetIds() {
        return assetIds;
    }

    public void setAssetIds(String assetIds) {
        this.assetIds = assetIds;
    }

    public Integer getNodeCount() {
        return nodeCount;
    }

    public void setNodeCount(Integer nodeCount) {
        this.nodeCount = nodeCount;
    }

    public Integer getTargetCount() {
        return targetCount;
    }

    public void setTargetCount(Integer targetCount) {
        this.targetCount = targetCount;
    }

    public String getOsHint() {
        return osHint;
    }

    public void setOsHint(String osHint) {
        this.osHint = osHint;
    }

    public String getResolutionHint() {
        return resolutionHint;
    }

    public void setResolutionHint(String resolutionHint) {
        this.resolutionHint = resolutionHint;
    }

    public Long getDownloadCount() {
        return downloadCount;
    }

    public void setDownloadCount(Long downloadCount) {
        this.downloadCount = downloadCount;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
