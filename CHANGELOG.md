# 更新日志

本文件记录 LiverGuard 后端服务（`liver-guard-server`）每个正式版本的变更内容。推送 `v*` 标签触发 GitHub Actions 构建并推送 Docker 镜像时，CI 会自动提取对应版本号章节作为 GitHub Release 正文。

## [v0.1.3] - 2027-01-02

### 🛠 优化与修复
- **公共脚本内容表重构（`scripts` + `script_shares` + `script_hubs`）**：将在线分享与脚本广场共用的脚本本体抽离为不可变快照表 `scripts`，渠道表改为轻量引用 `script_id`；同步收口 `ScriptContentService` 公共校验与素材组装逻辑，并补全「过期/软删渠道 → 孤儿脚本快照 → 孤儿素材」三级定时回收链路（同时修复仅发布到广场的素材可能被误判为孤儿清理的问题）。
- **分享有效期策略收紧**：取消永久有效选项，服务端强制校验分享有效期为 `1–30` 天，`script_shares.expires_at` 改为非空。
- **移除冗余录制分辨率字段**：彻底清理 `scripts.resolution_hint`、相关接口字段及在线 Web 详情页的分辨率展示。

## [v0.1.2] - 2026-12-30

### ✨ 新功能
- **独立在线 Web 服务（`web/`）**：基于 React 19 + Vite 6 + Tailwind 4 + `shadcn/ui`（Radix UI）+ `sonner` + `@xyflow/react` 构建，上线首页（`/`）、社区脚本广场（`/hub` 与 `/hub/:id`）、新版脚本分享落地页（`/s/:code`）及个人管理中心（`/me`，含「我的分享」与「我的广场发布」双 Tab，支持撤回/下架二次确认），提供只读交互式流程图画布预览、模板素材大图查看与 `liverguard://` 一键唤起桌面端导入。
- **Casdoor Web Cookie 登录**：新增 `GET /api/v1/auth/web/login` 与同域 `HttpOnly; SameSite=Lax` 会话 Cookie 鉴权（兼容桌面端 Bearer Token），复用现有 OAuth 回调地址。
- **极简视觉设计与三态主题**：采用浅色优先的高对比黑白灰设计体系，支持「跟随系统 / 浅色 / 深色」无闪烁切换，并沉淀 [web/DESIGN_SYSTEM.md](web/DESIGN_SYSTEM.md) 规范文档。

### 🛠 优化与修复
- **三阶段 Docker 镜像与同域静态托管**：升级 `Dockerfile` 为 `web-builder` → `java-builder` → JRE 运行时三阶段构建，前端构建产物打包至 `/app/static` 由 Spring Boot 同域托管；`/assets/**` 启用 1 年强缓存、`/index.html` 禁用缓存，社交爬虫访问 `/s/:code` 自动返回 OG 卡片 HTML。

## [v0.1.1] - 2026-12-28

### ✨ 新功能
- **脚本广场（Script Hub v1）接口与存储**：新增 `hub_scripts` 数据表（复用 `users` 与 `assets`）及 `/api/hub` 接口，支持公开的分页检索、标签筛选、详情查询（含 IR 与签名缩略图 URL）与批量版本检查，以及登录后发布新脚本、发布新版本（版本号自动递增）、查看我的发布与下架。

## [v0.1.0] - 2026-12-26

### ✨ 新功能
- **脚本在线分享接口**：支持模板 PNG 批量 SHA-256 查重与服务端防脏校验上传（Cloudflare R2 + CDN 公开直连下载）、生成 8 位去混淆分享码与短链落地页 `/s/{code}`。
- **Casdoor OAuth2/OIDC 登录鉴权**：采用桌面端 BFF 轮询登录模式，Redisson 存储会话令牌（默认 3 天滑动有效期）；分享/撤回/我的分享需登录，预览与导入他人脚本保持公开。
- **基础架构与运维**：Spring Boot 4.2 + Java 21 + MyBatis XML + MySQL 8 + Redisson 分布式锁定时清理过期分享与孤儿素材，提供多架构（`linux/amd64`、`linux/arm64`）Docker 镜像。
