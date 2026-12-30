package com.sky.liverguard.controller;

import com.sky.liverguard.auth.AuthContext;
import com.sky.liverguard.config.AppProperties;
import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.model.dto.LoginPollResponse;
import com.sky.liverguard.model.dto.LoginSessionResponse;
import com.sky.liverguard.model.dto.UserProfile;
import com.sky.liverguard.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AppProperties properties;

    public AuthController(AuthService authService, AppProperties properties) {
        this.authService = authService;
        this.properties = properties;
    }

    @PostMapping("/login-session")
    public LoginSessionResponse createLoginSession() {
        return authService.createLoginSession();
    }

    @GetMapping("/authorize")
    public ResponseEntity<Void> authorize(@RequestParam String sessionId) {
        String redirectUrl = authService.buildCasdoorAuthorizeUrl(sessionId);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, redirectUrl)
                .build();
    }

    @GetMapping("/web/login")
    public ResponseEntity<Void> webLogin(@RequestParam(required = false, defaultValue = "/me") String redirect) {
        String redirectUrl = authService.createWebLoginAuthorizeUrl(redirect);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, redirectUrl)
                .build();
    }

    @GetMapping(value = "/callback", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<?> callback(
            HttpServletRequest request,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @RequestParam(name = "error_description", required = false) String errorDescription
    ) {
        if (error != null && !error.isBlank()) {
            String msg = (errorDescription != null && !errorDescription.isBlank()) ? errorDescription : error;
            return htmlResponse(HttpStatus.BAD_REQUEST, "授权未完成", msg, null);
        }
        try {
            AuthService.CallbackResult result = authService.handleCasdoorCallback(code, state);
            if (result.isWeb()) {
                ResponseCookie cookie = buildSessionCookie(request, result.token(), Duration.ofSeconds(authService.getTokenTtlSeconds()));
                return ResponseEntity.status(HttpStatus.FOUND)
                        .header(HttpHeaders.SET_COOKIE, cookie.toString())
                        .header(HttpHeaders.LOCATION, result.redirectPath())
                        .build();
            }
            return htmlResponse(
                    HttpStatus.OK,
                    "登录成功",
                    "账号授权已完成，桌面端将在 1～2 秒内自动同步登录状态。",
                    result.profile()
            );
        } catch (ApiException ex) {
            return htmlResponse(ex.getStatus(), "登录失败", ex.getMessage(), null);
        }
    }

    @GetMapping("/login-session/{sessionId}")
    public LoginPollResponse pollLoginSession(@PathVariable String sessionId) {
        return authService.pollLoginSession(sessionId);
    }

    @GetMapping("/me")
    public UserProfile me(HttpServletRequest request) {
        String userId = AuthContext.requireUserId(request);
        return authService.getProfileById(userId);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String token = AuthContext.requireToken(request);
        authService.logout(token);
        ResponseCookie clearCookie = buildSessionCookie(request, "", Duration.ZERO);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
                .build();
    }

    private ResponseCookie buildSessionCookie(HttpServletRequest request, String value, Duration maxAge) {
        boolean secure = request.isSecure()
                || properties.getApiBaseUrl().toLowerCase().startsWith("https://");
        return ResponseCookie.from(AuthContext.SESSION_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }

    private static ResponseEntity<String> htmlResponse(
            HttpStatus status,
            String title,
            String message,
            UserProfile profile
    ) {
        boolean ok = status.is2xxSuccessful();
        String safeTitle = HtmlUtils.htmlEscape(title);
        String safeMessage = HtmlUtils.htmlEscape(message);

        String iconSvg = ok
                ? """
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <path d="M20 6 9 17l-5-5" />
                  </svg>
                  """
                : """
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <circle cx="12" cy="12" r="9" />
                    <path d="M12 8v4" />
                    <path d="M12 16h.01" />
                  </svg>
                  """;

        String userCardHtml = "";
        if (ok && profile != null) {
            String displayName = profile.displayName().isBlank() ? profile.username() : profile.displayName();
            String safeName = HtmlUtils.htmlEscape(displayName);
            String safeUsername = HtmlUtils.htmlEscape(profile.username());
            String initial = displayName.isEmpty() ? "?" : HtmlUtils.htmlEscape(displayName.substring(0, 1).toUpperCase());
            String avatarHtml = !profile.avatarUrl().isBlank()
                    ? "<img class=\"avatar\" src=\"" + HtmlUtils.htmlEscape(profile.avatarUrl()) + "\" alt=\"" + safeName + "\" />"
                    : "<div class=\"avatar avatar-fallback\">" + initial + "</div>";
            userCardHtml = """
                    <div class="user-pill">
                      {{AVATAR}}
                      <div class="user-info">
                        <div class="user-name">{{NAME}}</div>
                        <div class="user-handle">@{{USERNAME}}</div>
                      </div>
                      <span class="badge">已验证</span>
                    </div>
                    """
                    .replace("{{AVATAR}}", avatarHtml)
                    .replace("{{NAME}}", safeName)
                    .replace("{{USERNAME}}", safeUsername);
        }

        String template = """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>{{TITLE}} · LiverGuard</title>
                  <style>
                    :root {
                      --bg: #0b0f17;
                      --panel: rgba(21, 26, 36, 0.88);
                      --line: rgba(148, 163, 184, 0.16);
                      --ink: #f1f5f9;
                      --mute: #94a3b8;
                      --accent: {{ACCENT}};
                      --accent-soft: {{ACCENT_SOFT}};
                      --glow: {{GLOW}};
                    }
                    * { box-sizing: border-box; }
                    body {
                      margin: 0;
                      min-height: 100vh;
                      font-family: -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif;
                      background:
                        radial-gradient(640px 360px at 50% 18%, var(--glow), transparent 70%),
                        radial-gradient(480px 320px at 80% 85%, rgba(76, 141, 255, 0.08), transparent 70%),
                        var(--bg);
                      color: var(--ink);
                      display: flex;
                      flex-direction: column;
                      align-items: center;
                      justify-content: center;
                      padding: 24px;
                    }
                    .card {
                      width: 100%;
                      max-width: 440px;
                      background: var(--panel);
                      border: 1px solid var(--line);
                      border-radius: 20px;
                      padding: 36px 32px 30px;
                      box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45), inset 0 1px 0 rgba(255, 255, 255, 0.05);
                      backdrop-filter: blur(16px);
                      text-align: center;
                      animation: fadeUp 0.35s cubic-bezier(0.16, 1, 0.3, 1) both;
                    }
                    .brand {
                      display: inline-flex;
                      align-items: center;
                      gap: 8px;
                      padding: 5px 12px;
                      border-radius: 999px;
                      background: rgba(255, 255, 255, 0.04);
                      border: 1px solid var(--line);
                      font-size: 12px;
                      font-weight: 500;
                      color: var(--mute);
                      letter-spacing: 0.02em;
                      margin-bottom: 24px;
                    }
                    .brand-dot {
                      width: 7px;
                      height: 7px;
                      border-radius: 999px;
                      background: #4c8dff;
                      box-shadow: 0 0 10px #4c8dff;
                    }
                    .icon-wrap {
                      width: 60px;
                      height: 60px;
                      margin: 0 auto 18px;
                      border-radius: 18px;
                      background: var(--accent-soft);
                      border: 1px solid rgba(255, 255, 255, 0.08);
                      color: var(--accent);
                      display: flex;
                      align-items: center;
                      justify-content: center;
                      box-shadow: 0 0 32px var(--accent-soft);
                    }
                    .icon-wrap svg {
                      width: 28px;
                      height: 28px;
                    }
                    h1 {
                      margin: 0 0 8px;
                      font-size: 22px;
                      font-weight: 600;
                      letter-spacing: -0.01em;
                      color: #f8fafc;
                    }
                    .desc {
                      margin: 0;
                      font-size: 14px;
                      line-height: 1.65;
                      color: var(--mute);
                    }
                    .user-pill {
                      margin-top: 22px;
                      display: flex;
                      align-items: center;
                      gap: 12px;
                      padding: 12px 14px;
                      border-radius: 14px;
                      background: rgba(11, 15, 23, 0.65);
                      border: 1px solid var(--line);
                      text-align: left;
                    }
                    .avatar {
                      width: 40px;
                      height: 40px;
                      border-radius: 999px;
                      object-fit: cover;
                      flex-shrink: 0;
                      border: 1px solid var(--line);
                    }
                    .avatar-fallback {
                      display: flex;
                      align-items: center;
                      justify-content: center;
                      background: linear-gradient(135deg, #4c8dff, #22c55e);
                      color: #ffffff;
                      font-size: 16px;
                      font-weight: 600;
                    }
                    .user-info {
                      min-width: 0;
                      flex: 1;
                    }
                    .user-name {
                      font-size: 14px;
                      font-weight: 600;
                      color: var(--ink);
                      white-space: nowrap;
                      overflow: hidden;
                      text-overflow: ellipsis;
                    }
                    .user-handle {
                      margin-top: 2px;
                      font-size: 12px;
                      color: var(--mute);
                      white-space: nowrap;
                      overflow: hidden;
                      text-overflow: ellipsis;
                    }
                    .badge {
                      flex-shrink: 0;
                      font-size: 11px;
                      font-weight: 500;
                      color: #4ade80;
                      background: rgba(34, 197, 94, 0.14);
                      border: 1px solid rgba(34, 197, 94, 0.28);
                      padding: 3px 9px;
                      border-radius: 999px;
                    }
                    .actions {
                      margin-top: 24px;
                      display: flex;
                      flex-direction: column;
                      gap: 10px;
                    }
                    .btn {
                      width: 100%;
                      height: 42px;
                      border: none;
                      border-radius: 10px;
                      font-size: 14px;
                      font-weight: 600;
                      cursor: pointer;
                      color: #f8fafc;
                      background: linear-gradient(135deg, #3b82f6, #2563eb);
                      box-shadow: 0 8px 20px rgba(37, 99, 235, 0.28);
                      transition: transform 0.15s ease, filter 0.15s ease;
                    }
                    .btn:hover { filter: brightness(1.08); }
                    .btn:active { transform: scale(0.985); }
                    .hint {
                      margin-top: 2px;
                      font-size: 12px;
                      color: #64748b;
                    }
                    .footer {
                      margin-top: 18px;
                      font-size: 12px;
                      color: #475569;
                    }
                    @keyframes fadeUp {
                      from { opacity: 0; transform: translateY(10px) scale(0.98); }
                      to   { opacity: 1; transform: translateY(0) scale(1); }
                    }
                  </style>
                </head>
                <body>
                  <main class="card">
                    <div class="brand">
                      <span class="brand-dot"></span>
                      <span>LiverGuard · 护肝</span>
                    </div>
                    <div class="icon-wrap">{{ICON}}</div>
                    <h1>{{TITLE}}</h1>
                    <p class="desc">{{MESSAGE}}</p>
                    {{USER_CARD}}
                    <div class="actions">
                      <button class="btn" type="button" onclick="tryClose()">关闭此页面</button>
                      <div class="hint" id="close-hint">{{HINT}}</div>
                    </div>
                  </main>
                  <div class="footer">LiverGuard Desktop Authentication</div>
                  <script>
                    function tryClose() {
                      window.close();
                      setTimeout(function () {
                        var el = document.getElementById('close-hint');
                        if (el) el.textContent = '浏览器限制了自动关闭，请直接关闭此标签页并返回 LiverGuard 客户端。';
                      }, 180);
                    }
                  </script>
                </body>
                </html>
                """;

        String html = template
                .replace("{{TITLE}}", safeTitle)
                .replace("{{MESSAGE}}", safeMessage)
                .replace("{{ICON}}", iconSvg)
                .replace("{{USER_CARD}}", userCardHtml)
                .replace("{{ACCENT}}", ok ? "#4ade80" : "#f87171")
                .replace("{{ACCENT_SOFT}}", ok ? "rgba(34, 197, 94, 0.14)" : "rgba(239, 68, 68, 0.14)")
                .replace("{{GLOW}}", ok ? "rgba(34, 197, 94, 0.14)" : "rgba(239, 68, 68, 0.14)")
                .replace("{{HINT}}", ok ? "你可以直接关闭此标签页，返回 LiverGuard 继续使用。" : "请返回 LiverGuard 客户端重新点击登录。");

        return ResponseEntity.status(status)
                .contentType(MediaType.parseMediaType("text/html; charset=UTF-8"))
                .body(html);
    }
}
