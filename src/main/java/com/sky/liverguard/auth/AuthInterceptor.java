package com.sky.liverguard.auth;

import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.service.AuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        String method = request.getMethod();

        // Public endpoints: preview/import share by code (except /api/v1/shares/mine)
        if (HttpMethod.GET.matches(method)
                && path.startsWith("/api/v1/shares/")
                && !"/api/v1/shares/mine".equals(path)) {
            return true;
        }

        // Public endpoints: browse hub scripts, fetch detail, and batch version check
        if (HttpMethod.GET.matches(method)
                && (path.equals("/api/hub/scripts") || path.startsWith("/api/hub/scripts/"))) {
            return true;
        }
        if (HttpMethod.POST.matches(method) && path.equals("/api/hub/versions/check")) {
            return true;
        }

        String token = extractToken(request);
        if (token == null || token.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录账号");
        }
        String userId = authService.authenticateAndTouch(token);
        if (userId == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "登录已过期，请重新登录");
        }
        request.setAttribute(AuthContext.ATTR_USER_ID, userId);
        request.setAttribute(AuthContext.ATTR_TOKEN, token);
        return true;
    }

    private static String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String bearer = header.substring(BEARER_PREFIX.length()).trim();
            if (!bearer.isBlank()) {
                return bearer;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AuthContext.SESSION_COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null) {
                    return cookie.getValue().trim();
                }
            }
        }
        return null;
    }
}
