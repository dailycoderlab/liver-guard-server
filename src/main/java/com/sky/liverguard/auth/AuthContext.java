package com.sky.liverguard.auth;

import com.sky.liverguard.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;

public final class AuthContext {

    public static final String ATTR_USER_ID = "lg.auth.userId";
    public static final String ATTR_TOKEN = "lg.auth.token";
    public static final String SESSION_COOKIE_NAME = "lg_session";

    private AuthContext() {
    }

    public static String requireUserId(HttpServletRequest request) {
        Object val = request.getAttribute(ATTR_USER_ID);
        if (val instanceof String userId && !userId.isBlank()) {
            return userId;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录账号");
    }

    public static String requireToken(HttpServletRequest request) {
        Object val = request.getAttribute(ATTR_TOKEN);
        if (val instanceof String token && !token.isBlank()) {
            return token;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录账号");
    }
}
