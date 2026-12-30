package com.sky.liverguard.service;

import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.mapper.UserMapper;
import com.sky.liverguard.model.dto.LoginPollResponse;
import com.sky.liverguard.model.dto.LoginSessionResponse;
import com.sky.liverguard.model.dto.UserProfile;
import com.sky.liverguard.model.entity.UserEntity;
import com.sky.liverguard.util.IdGenerator;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String LOGIN_SESSION_PREFIX = "lg:auth:login:";
    private static final String TOKEN_PREFIX = "lg:auth:token:";
    public static final String MODE_DESKTOP = "DESKTOP";
    public static final String MODE_WEB = "WEB";

    private final SecureRandom secureRandom = new SecureRandom();
    private final UserMapper userMapper;
    private final RedissonClient redissonClient;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final IdGenerator idGenerator;
    private final RestClient restClient;

    public AuthService(
            UserMapper userMapper,
            RedissonClient redissonClient,
            ObjectMapper objectMapper,
            AppProperties properties,
            IdGenerator idGenerator
    ) {
        this.userMapper = userMapper;
        this.redissonClient = redissonClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.idGenerator = idGenerator;
        this.restClient = RestClient.create();
    }

    public LoginSessionResponse createLoginSession() {
        ensureCasdoorConfigured();
        String sessionId = randomHex(24);
        long ttlSeconds = properties.getAuth().getLoginSessionTtlSeconds();
        String payload = objectMapper.writeValueAsString(new StoredLoginSession("PENDING", null, null, MODE_DESKTOP, null));
        loginBucket(sessionId).set(payload, Duration.ofSeconds(ttlSeconds));

        String loginUrl = properties.getApiBaseUrl() + "/api/v1/auth/authorize?sessionId=" + sessionId;
        return new LoginSessionResponse(sessionId, loginUrl, ttlSeconds);
    }

    public String createWebLoginAuthorizeUrl(String redirectPath) {
        ensureCasdoorConfigured();
        String safeRedirect = sanitizeRedirectPath(redirectPath);
        String sessionId = randomHex(24);
        long ttlSeconds = properties.getAuth().getLoginSessionTtlSeconds();
        String payload = objectMapper.writeValueAsString(new StoredLoginSession("PENDING", null, null, MODE_WEB, safeRedirect));
        loginBucket(sessionId).set(payload, Duration.ofSeconds(ttlSeconds));
        return buildCasdoorAuthorizeUrl(sessionId);
    }

    public String buildCasdoorAuthorizeUrl(String sessionId) {
        ensureCasdoorConfigured();
        StoredLoginSession stored = readLoginSession(sessionId);
        if (stored == null || !"PENDING".equals(stored.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LOGIN_SESSION_EXPIRED", "登录会话不存在或已过期，请回到客户端重新点击登录");
        }
        AppProperties.Casdoor cfg = properties.getCasdoor();
        String callbackUrl = properties.getApiBaseUrl() + "/api/v1/auth/callback";
        return UriComponentsBuilder.fromUriString(cfg.getEndpoint() + "/login/oauth/authorize")
                .queryParam("client_id", cfg.getClientId())
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", callbackUrl)
                .queryParam("scope", "openid profile email")
                .queryParam("state", sessionId)
                .build()
                .encode(StandardCharsets.UTF_8)
                .toUriString();
    }

    @Transactional
    public CallbackResult handleCasdoorCallback(String code, String sessionId) {
        ensureCasdoorConfigured();
        if (code == null || code.isBlank() || sessionId == null || sessionId.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "缺少 OAuth 回调参数");
        }
        StoredLoginSession stored = readLoginSession(sessionId);
        if (stored == null || !"PENDING".equals(stored.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LOGIN_SESSION_EXPIRED", "登录会话已过期，请回到客户端重新发起登录");
        }

        String casdoorAccessToken = exchangeCodeForToken(code);
        CasdoorUserInfo info = fetchCasdoorUserInfo(casdoorAccessToken);
        UserEntity user = upsertUser(info);
        UserProfile profile = toProfile(user);

        String appToken = issueSessionToken(user.getId());
        String mode = MODE_WEB.equals(stored.mode()) ? MODE_WEB : MODE_DESKTOP;
        if (MODE_WEB.equals(mode)) {
            loginBucket(sessionId).delete();
            return new CallbackResult(profile, appToken, MODE_WEB, sanitizeRedirectPath(stored.redirectPath()));
        }
        String donePayload = objectMapper.writeValueAsString(
                new StoredLoginSession("SUCCESS", appToken, profile, MODE_DESKTOP, null)
        );
        loginBucket(sessionId).set(donePayload, Duration.ofMinutes(2));
        return new CallbackResult(profile, appToken, MODE_DESKTOP, null);
    }

    public LoginPollResponse pollLoginSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return LoginPollResponse.expired();
        }
        RBucket<String> bucket = loginBucket(sessionId);
        String raw = bucket.get();
        if (raw == null || raw.isBlank()) {
            return LoginPollResponse.expired();
        }
        StoredLoginSession stored = objectMapper.readValue(raw, StoredLoginSession.class);
        if ("SUCCESS".equals(stored.status()) && stored.token() != null && stored.user() != null) {
            // One-time consumption: delete session immediately after desktop receives the token.
            bucket.delete();
            return LoginPollResponse.success(stored.token(), stored.user());
        }
        return LoginPollResponse.pending();
    }

    /**
     * Validate a bearer token and slide its TTL forward (3 days by default).
     * Returns the user ID when valid, or null when missing/expired.
     */
    public String authenticateAndTouch(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }
        RBucket<String> bucket = tokenBucket(rawToken);
        String userId = bucket.get();
        if (userId == null || userId.isBlank()) {
            return null;
        }
        bucket.expire(Duration.ofSeconds(properties.getAuth().getTokenTtlSeconds()));
        return userId;
    }

    public UserProfile getProfileById(String userId) {
        UserEntity user = userMapper.findById(userId);
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "用户不存在，请重新登录");
        }
        return toProfile(user);
    }

    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            tokenBucket(rawToken).delete();
        }
    }

    public long getTokenTtlSeconds() {
        return properties.getAuth().getTokenTtlSeconds();
    }

    private String issueSessionToken(String userId) {
        String token = randomHex(32);
        Duration ttl = Duration.ofSeconds(properties.getAuth().getTokenTtlSeconds());
        tokenBucket(token).set(userId, ttl);
        return token;
    }

    private String exchangeCodeForToken(String code) {
        AppProperties.Casdoor cfg = properties.getCasdoor();
        String callbackUrl = properties.getApiBaseUrl() + "/api/v1/auth/callback";

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", cfg.getClientId());
        form.add("client_secret", cfg.getClientSecret());
        form.add("code", code);
        form.add("redirect_uri", callbackUrl);

        String responseBody = restClient.post()
                .uri(cfg.getEndpoint() + "/api/login/oauth/access_token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .body(form)
                .retrieve()
                .body(String.class);

        if (responseBody == null || responseBody.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "CASDOOR_ERROR", "Casdoor 未返回有效令牌");
        }
        JsonNode root = objectMapper.readTree(responseBody);
        String accessToken = root.path("access_token").asString("");
        if (accessToken.isBlank()) {
            String errDesc = root.path("error_description").asString(root.path("error").asString("换取令牌失败"));
            log.warn("Casdoor token exchange failed: {}", responseBody);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "CASDOOR_ERROR", "Casdoor 授权失败：" + errDesc);
        }
        return accessToken;
    }

    private CasdoorUserInfo fetchCasdoorUserInfo(String casdoorAccessToken) {
        AppProperties.Casdoor cfg = properties.getCasdoor();
        String responseBody = restClient.get()
                .uri(cfg.getEndpoint() + "/api/userinfo")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + casdoorAccessToken)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);

        if (responseBody == null || responseBody.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "CASDOOR_ERROR", "无法获取 Casdoor 用户信息");
        }
        JsonNode root = objectMapper.readTree(responseBody);
        String sub = firstNonBlank(root.path("sub").asString(""), root.path("id").asString(""));
        if (sub.isBlank()) {
            log.warn("Casdoor userinfo missing sub: {}", responseBody);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "CASDOOR_ERROR", "Casdoor 用户信息缺少唯一标识");
        }
        String username = firstNonBlank(
                root.path("preferred_username").asString(""),
                root.path("name").asString(""),
                sub
        );
        String displayName = firstNonBlank(
                root.path("displayName").asString(""),
                root.path("name").asString(""),
                username
        );
        String avatarUrl = firstNonBlank(
                root.path("picture").asString(""),
                root.path("avatar").asString("")
        );
        String email = root.path("email").asString("");
        return new CasdoorUserInfo(sub, truncate(username, 64), truncate(displayName, 120),
                truncate(avatarUrl, 512), truncate(email, 128));
    }

    private UserEntity upsertUser(CasdoorUserInfo info) {
        UserEntity existing = userMapper.findByCasdoorSub(info.sub());
        if (existing != null) {
            existing.setUsername(info.username());
            existing.setDisplayName(info.displayName());
            existing.setAvatarUrl(info.avatarUrl());
            existing.setEmail(info.email());
            userMapper.updateProfileOnLogin(existing);
            return existing;
        }
        UserEntity created = new UserEntity();
        created.setId(idGenerator.nextId());
        created.setCasdoorSub(info.sub());
        created.setUsername(info.username());
        created.setDisplayName(info.displayName());
        created.setAvatarUrl(info.avatarUrl());
        created.setEmail(info.email());
        userMapper.insert(created);
        return created;
    }

    private UserProfile toProfile(UserEntity entity) {
        return new UserProfile(
                entity.getId(),
                entity.getUsername(),
                entity.getDisplayName(),
                entity.getAvatarUrl(),
                entity.getEmail()
        );
    }

    private void ensureCasdoorConfigured() {
        AppProperties.Casdoor cfg = properties.getCasdoor();
        if (cfg.getEndpoint().isBlank() || cfg.getClientId().isBlank() || cfg.getClientSecret().isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_NOT_CONFIGURED",
                    "服务端尚未配置 Casdoor 登录参数（CASDOOR_ENDPOINT / CLIENT_ID / CLIENT_SECRET）");
        }
    }

    private RBucket<String> loginBucket(String sessionId) {
        return redissonClient.getBucket(LOGIN_SESSION_PREFIX + sessionId, StringCodec.INSTANCE);
    }

    private RBucket<String> tokenBucket(String rawToken) {
        String hash = AssetService.sha256Hex(rawToken.trim().getBytes(StandardCharsets.UTF_8));
        return redissonClient.getBucket(TOKEN_PREFIX + hash, StringCodec.INSTANCE);
    }

    private StoredLoginSession readLoginSession(String sessionId) {
        String raw = loginBucket(sessionId).get();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return objectMapper.readValue(raw, StoredLoginSession.class);
    }

    private String randomHex(int byteLen) {
        byte[] bytes = new byte[byteLen];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String firstNonBlank(String... candidates) {
        for (String c : candidates) {
            if (c != null && !c.isBlank()) {
                return c.trim();
            }
        }
        return "";
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }

    public static String sanitizeRedirectPath(String redirectPath) {
        if (redirectPath == null || redirectPath.isBlank()) {
            return "/me";
        }
        String trimmed = redirectPath.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")
                || trimmed.contains("\r") || trimmed.contains("\n") || trimmed.contains("\\")) {
            return "/me";
        }
        return trimmed;
    }

    public record CallbackResult(UserProfile profile, String token, String mode, String redirectPath) {
        public boolean isWeb() {
            return MODE_WEB.equals(mode);
        }
    }

    private record StoredLoginSession(String status, String token, UserProfile user, String mode, String redirectPath) {
    }

    private record CasdoorUserInfo(String sub, String username, String displayName, String avatarUrl, String email) {
    }
}
