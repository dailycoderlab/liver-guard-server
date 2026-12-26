package com.sky.liverguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String apiBaseUrl = "http://127.0.0.1:8080";
    private R2 r2 = new R2();
    private Share share = new Share();
    private Snowflake snowflake = new Snowflake();
    private Casdoor casdoor = new Casdoor();
    private Auth auth = new Auth();

    public String getApiBaseUrl() {
        return trimTrailingSlash(apiBaseUrl);
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }

    public R2 getR2() {
        return r2;
    }

    public void setR2(R2 r2) {
        this.r2 = r2;
    }

    public Share getShare() {
        return share;
    }

    public void setShare(Share share) {
        this.share = share;
    }

    public Snowflake getSnowflake() {
        return snowflake;
    }

    public void setSnowflake(Snowflake snowflake) {
        this.snowflake = snowflake;
    }

    public Casdoor getCasdoor() {
        return casdoor;
    }

    public void setCasdoor(Casdoor casdoor) {
        this.casdoor = casdoor;
    }

    public Auth getAuth() {
        return auth;
    }

    public void setAuth(Auth auth) {
        this.auth = auth;
    }

    private static String trimTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public static class R2 {
        private String endpoint;
        private String bucket = "liverguard-assets";
        private String accessKeyId;
        private String secretAccessKey;
        private String publicBaseUrl = "";

        public String getEndpoint() {
            return endpoint;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getBucket() {
            return bucket;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public String getAccessKeyId() {
            return accessKeyId;
        }

        public void setAccessKeyId(String accessKeyId) {
            this.accessKeyId = accessKeyId;
        }

        public String getSecretAccessKey() {
            return secretAccessKey;
        }

        public void setSecretAccessKey(String secretAccessKey) {
            this.secretAccessKey = secretAccessKey;
        }

        public String getPublicBaseUrl() {
            return trimTrailingSlash(publicBaseUrl);
        }

        public void setPublicBaseUrl(String publicBaseUrl) {
            this.publicBaseUrl = publicBaseUrl;
        }
    }

    public static class Share {
        private int maxAssetBytes = 2 * 1024 * 1024;
        private int maxIrBytes = 512 * 1024;
        private int maxAssetsPerShare = 100;
        private long cacheTtlSeconds = 600;

        public int getMaxAssetBytes() {
            return maxAssetBytes;
        }

        public void setMaxAssetBytes(int maxAssetBytes) {
            this.maxAssetBytes = maxAssetBytes;
        }

        public int getMaxIrBytes() {
            return maxIrBytes;
        }

        public void setMaxIrBytes(int maxIrBytes) {
            this.maxIrBytes = maxIrBytes;
        }

        public int getMaxAssetsPerShare() {
            return maxAssetsPerShare;
        }

        public void setMaxAssetsPerShare(int maxAssetsPerShare) {
            this.maxAssetsPerShare = maxAssetsPerShare;
        }

        public long getCacheTtlSeconds() {
            return cacheTtlSeconds;
        }

        public void setCacheTtlSeconds(long cacheTtlSeconds) {
            this.cacheTtlSeconds = cacheTtlSeconds;
        }
    }

    public static class Snowflake {
        private long workerId = 1;
        private long datacenterId = 1;

        public long getWorkerId() {
            return workerId;
        }

        public void setWorkerId(long workerId) {
            this.workerId = workerId;
        }

        public long getDatacenterId() {
            return datacenterId;
        }

        public void setDatacenterId(long datacenterId) {
            this.datacenterId = datacenterId;
        }
    }

    public static class Casdoor {
        private String endpoint = "";
        private String clientId = "";
        private String clientSecret = "";

        public String getEndpoint() {
            return trimTrailingSlash(endpoint);
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getClientId() {
            return clientId == null ? "" : clientId.trim();
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret == null ? "" : clientSecret.trim();
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }
    }

    public static class Auth {
        /** Sliding token TTL in seconds (default 3 days). */
        private long tokenTtlSeconds = 3 * 24 * 3600L;
        /** One-time browser login session TTL in seconds (default 5 minutes). */
        private long loginSessionTtlSeconds = 300L;

        public long getTokenTtlSeconds() {
            return tokenTtlSeconds;
        }

        public void setTokenTtlSeconds(long tokenTtlSeconds) {
            this.tokenTtlSeconds = tokenTtlSeconds;
        }

        public long getLoginSessionTtlSeconds() {
            return loginSessionTtlSeconds;
        }

        public void setLoginSessionTtlSeconds(long loginSessionTtlSeconds) {
            this.loginSessionTtlSeconds = loginSessionTtlSeconds;
        }
    }
}
