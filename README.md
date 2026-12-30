# LiverGuard Server

LiverGuard 在线服务后端（Java 21 + Spring Boot 4 + MyBatis XML + MySQL 8 + Redisson + Cloudflare R2）。

当前实现 **Phase 1：脚本一键分享（短链 / 分享码）**，接口契约与客户端仓库中的 `docs/phase1-share-protocol.md` 保持一致。

## 架构简述

- **框架**：Spring Boot 4.2（Jackson 3，便于后续直接接入 Spring AI 2.x）。
- **在线 Web（`web/`）**：React 19 + Vite 6 + Tailwind 4 + `@xyflow/react`，提供首页、`/s/{code}` 分享落地页（含只读流程图画布预览与模板缩略图）及 `/me` 我的分享管理（Casdoor Web Cookie 登录）；Docker 三阶段构建将 `web/dist` 打包至 `/app/static`，与后端 API 同域同容器托管，社交爬虫访问 `/s/{code}` 自动返回 OG 卡片 HTML。
- **数据库**：MySQL 8.0+（`sql/schema.sql`），MyBatis `mapper/*.xml` 维护 SQL。
- **缓存与分布式锁**：Redisson（`redisson-spring-boot-starter` 4.9，复用 `spring.data.redis.*` 配置），缓存分享详情（异常自动降级回源 MySQL）并为定时清理任务加分布式锁。
- **素材存储**：Cloudflare R2（S3 兼容 API），PNG 经服务端校验魔数、大小与 SHA-256 后写入 `assets/{sha256}.png` 并设置强缓存头；客户端下载直接走 R2 绑定的公开 CDN 域名。
- **部署**：Docker 仅暴露 `127.0.0.1:8080`，由服务器上的 1Panel OpenResty/Nginx 反向代理提供 HTTPS。

## 本地开发配置

`application.yml` 不保存任何真实密码，并通过 `optional:classpath:application-local.yml` 自动加载本地私有配置：

```sh
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
```

在 `application-local.yml` 中填入本机 MySQL、Redis 与 R2 凭证即可直接启动；该文件已被 `.gitignore` 与 `.dockerignore` 忽略，不会提交到仓库也不会打入 Docker 镜像。

### 在线 Web 本地联调

先启动后端（`127.0.0.1:8080`），再启动前端开发服务器（自动代理 `/api` 至 `8080`）：

```sh
cd web
pnpm install
pnpm dev
```

浏览器访问 `http://127.0.0.1:5173` 即可热更新调试；生产构建通过 `pnpm build` 输出至 `web/dist`（后端本地运行时也会自动加载 `file:./web/dist/`）。

## 快速部署（1Panel / Docker）

1. 在 MySQL 中创建库（例如 `liverguard`）并导入表结构：
   ```sh
   mysql -u root -p liverguard < sql/schema.sql
   ```
2. 复制环境变量模板并填写 MySQL、Redis 与 Cloudflare R2 凭证：
   ```sh
   cp .env.example .env
   ```
3. 启动容器：
   ```sh
   docker compose up -d --build
   ```
4. 在 1Panel 网站管理中新增反向代理站点：
   - 域名：你在 `.env` 中配置的 `APP_API_BASE_URL` 域名（开启 HTTPS）
   - 代理地址：`http://127.0.0.1:8080`
5. 验证健康检查：
   ```sh
   curl https://your-api-domain/api/v1/health
   ```
