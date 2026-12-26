# 更新日志

本文件记录 LiverGuard 后端服务（`liver-guard-server`）每个正式版本的变更内容。推送 `v*` 标签触发 GitHub Actions 构建并推送 Docker 镜像时，CI 会自动提取对应版本号章节作为 GitHub Release 正文。

## [v0.1.0] - 2026-12-26

### ✨ 新功能
- **脚本在线分享接口**：支持模板 PNG 批量 SHA-256 查重与服务端防脏校验上传（Cloudflare R2 + CDN 公开直连下载）、生成 8 位去混淆分享码与短链落地页 `/s/{code}`。
- **Casdoor OAuth2/OIDC 登录鉴权**：采用桌面端 BFF 轮询登录模式，Redisson 存储会话令牌（默认 3 天滑动有效期）；分享/撤回/我的分享需登录，预览与导入他人脚本保持公开。
- **基础架构与运维**：Spring Boot 4.2 + Java 21 + MyBatis XML + MySQL 8 + Redisson 分布式锁定时清理过期分享与孤儿素材，提供多架构（`linux/amd64`、`linux/arm64`）Docker 镜像。
