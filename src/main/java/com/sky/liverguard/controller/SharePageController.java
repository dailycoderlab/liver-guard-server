package com.sky.liverguard.controller;

import com.sky.liverguard.exception.ApiException;
import com.sky.liverguard.model.dto.ShareDetailResponse;
import com.sky.liverguard.service.ShareService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Controller
public class SharePageController {

    private static final List<String> CRAWLER_UA_KEYWORDS = List.of(
            "micromessenger", "wechat", "qq/", "lark", "feishu", "dingtalk",
            "discordbot", "slackbot", "twitterbot", "facebookexternalhit",
            "telegrambot", "whatsapp", "googlebot", "baiduspider", "bingbot"
    );

    private final ShareService shareService;

    public SharePageController(ShareService shareService) {
        this.shareService = shareService;
    }

    @GetMapping({"/", "/me", "/me/{*path}", "/hub", "/hub/{*path}", "/remote/{*path}"})
    public String spaEntry(HttpServletResponse response) {
        setNoCache(response);
        return "forward:/index.html";
    }

    @GetMapping(value = "/s/{code}")
    public Object shareLandingPage(@PathVariable String code, HttpServletRequest request, HttpServletResponse response) {
        if (!isSocialCrawler(request.getHeader(HttpHeaders.USER_AGENT))) {
            setNoCache(response);
            return "forward:/index.html";
        }
        return renderCrawlerResponse(code);
    }

    private ResponseEntity<String> renderCrawlerResponse(String code) {
        try {
            ShareDetailResponse share = shareService.getShare(code, false);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/html; charset=UTF-8"))
                    .body(renderShareHtml(share));
        } catch (ApiException ex) {
            return ResponseEntity.status(ex.getStatus())
                    .contentType(MediaType.parseMediaType("text/html; charset=UTF-8"))
                    .body(renderErrorHtml(ex.getStatus(), ex.getMessage()));
        }
    }

    private static void setNoCache(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");
    }

    private static boolean isSocialCrawler(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return false;
        }
        String lower = userAgent.toLowerCase(Locale.ROOT);
        for (String kw : CRAWLER_UA_KEYWORDS) {
            if (lower.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static String renderShareHtml(ShareDetailResponse share) {
        String title = HtmlUtils.htmlEscape(share.title());
        String desc = share.description() == null || share.description().isBlank()
                ? "暂无简介"
                : HtmlUtils.htmlEscape(share.description());
        String displayCode = "LG-" + share.code();
        String deepLink = "liverguard://import/" + share.code();
        String envHint = buildEnvHint(share.osHint(), share.resolutionHint());
        String tagsHtml = share.tags().stream()
                .map(t -> "<span class=\"tag\">" + HtmlUtils.htmlEscape(t) + "</span>")
                .collect(Collectors.joining());

        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s - LiverGuard 脚本分享</title>
                  <meta property="og:type" content="website" />
                  <meta property="og:title" content="%s - LiverGuard 脚本分享" />
                  <meta property="og:description" content="%s" />
                  <style>
                    body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
                           background: #0f172a; color: #e2e8f0; display: flex; min-height: 100vh;
                           align-items: center; justify-content: center; padding: 20px; box-sizing: border-box; }
                    .card { width: 100%%; max-width: 480px; background: #1e293b; border: 1px solid #334155;
                            border-radius: 14px; padding: 24px; box-shadow: 0 20px 40px rgba(0,0,0,0.35); }
                    .brand { font-size: 13px; color: #94a3b8; margin-bottom: 6px; }
                    h1 { margin: 0 0 10px; font-size: 22px; color: #f8fafc; }
                    .desc { margin: 0 0 16px; color: #cbd5e1; font-size: 14px; line-height: 1.6; white-space: pre-wrap; }
                    .meta { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 16px;
                            font-size: 13px; color: #94a3b8; background: #0f172a; padding: 12px; border-radius: 8px; }
                    .tags { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 16px; }
                    .tag { font-size: 12px; background: #334155; color: #e2e8f0; padding: 3px 8px; border-radius: 999px; }
                    .code-box { display: flex; align-items: center; justify-content: space-between; background: #0f172a;
                                border: 1px dashed #475569; border-radius: 8px; padding: 10px 14px; margin-bottom: 16px;
                                font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 15px; }
                    .actions { display: flex; gap: 10px; }
                    .btn { flex: 1; text-align: center; text-decoration: none; border: none; border-radius: 8px;
                           padding: 11px 14px; font-size: 14px; font-weight: 600; cursor: pointer; }
                    .btn-primary { background: #22c55e; color: #052e16; }
                    .btn-secondary { background: #334155; color: #f8fafc; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <div class="brand">LiverGuard（护肝）· 脚本分享</div>
                    <h1>%s</h1>
                    <p class="desc">%s</p>
                    <div class="tags">%s</div>
                    <div class="meta">
                      <div>节点数：%d</div>
                      <div>模板目标：%d</div>
                      <div>IR 版本：v%d</div>
                      <div>录制环境：%s</div>
                    </div>
                    <div class="code-box">
                      <span id="share-code">%s</span>
                      <span style="font-size:12px;color:#94a3b8;">导入次数 %d</span>
                    </div>
                    <div class="actions">
                      <a class="btn btn-primary" href="%s">在 LiverGuard 中打开</a>
                      <button class="btn btn-secondary" onclick="copyCode()">复制分享码</button>
                    </div>
                  </div>
                  <script>
                    function copyCode() {
                      const code = document.getElementById('share-code').textContent;
                      navigator.clipboard.writeText(code).then(() => alert('已复制分享码：' + code));
                    }
                  </script>
                </body>
                </html>
                """.formatted(
                title, title, desc, title, desc, tagsHtml,
                share.nodeCount(), share.targetCount(), share.irVersion(), HtmlUtils.htmlEscape(envHint),
                displayCode, share.downloadCount(), deepLink
        );
    }

    private static String renderErrorHtml(HttpStatus status, String message) {
        String title = status == HttpStatus.GONE ? "分享已过期" : "分享不存在";
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s - LiverGuard</title>
                  <style>
                    body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
                           background: #0f172a; color: #e2e8f0; display: flex; min-height: 100vh;
                           align-items: center; justify-content: center; padding: 20px; }
                    .card { max-width: 420px; background: #1e293b; border: 1px solid #334155;
                            border-radius: 14px; padding: 24px; text-align: center; }
                    h1 { margin: 0 0 8px; font-size: 20px; }
                    p { margin: 0; color: #94a3b8; font-size: 14px; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <h1>%s</h1>
                    <p>%s</p>
                  </div>
                </body>
                </html>
                """.formatted(title, title, HtmlUtils.htmlEscape(message));
    }

    private static String buildEnvHint(String osHint, String resolutionHint) {
        boolean hasOs = osHint != null && !osHint.isBlank();
        boolean hasRes = resolutionHint != null && !resolutionHint.isBlank();
        if (hasOs && hasRes) {
            return osHint + " · " + resolutionHint;
        }
        if (hasOs) {
            return osHint;
        }
        if (hasRes) {
            return resolutionHint;
        }
        return "未注明";
    }
}
