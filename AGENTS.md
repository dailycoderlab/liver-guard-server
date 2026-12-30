# AGENTS.md

给 AI 编码助手与协作者看的 `liver-guard-server` 仓库约定。

## 项目一句话

LiverGuard 在线服务后端：Java 21 + Spring Boot 4 + Maven + MyBatis（`mapper/*.xml`）+ MySQL 8 + Redisson + Cloudflare R2，当前实现 Phase 1 脚本在线分享与 Casdoor 登录鉴权。

## 关键约定

- 包名固定为 `com.sky.liverguard`；MyBatis SQL 统一写在 `src/main/resources/mapper/*.xml`。
- 主键统一使用 Hutool Snowflake 生成的 19 位纯数字字符串（`CHAR(19)` / `String`），不使用自增主键，避免前端 JS 精度丢失。
- MySQL 表字符集统一 `utf8mb4`、排序规则统一 `utf8mb4_0900_ai_ci`，所有表和字段必须写中文 `COMMENT`；JSON 类型字段名不加 `_json` 后缀。
- **分支红线**：永远不允许直接在 `main`/`master` 分支修改代码；任何开发都必须先新建功能分支，经用户确认无误后再合入主分支。
- 不要自行 `git commit` / `git push`，除非用户明确要求。

## 在线 Web 前端约定（`web/`）

- 在线 Web（React 19 + Vite 6 + Tailwind 4）的配色变量、三态主题、排版与组件规范统一见 [web/DESIGN_SYSTEM.md](web/DESIGN_SYSTEM.md)，新增或修改页面前必须遵循，禁止写死脱离主题变量的深/浅色硬编码样式。
- 复杂交互组件（弹窗、确认框、下拉菜单、Tooltip、Toast、表单选择等）**优先使用成熟的开源 UI 组件库**（首选基于 Radix UI + Tailwind 的 `shadcn/ui` 体系与 `sonner`，与桌面端 `@radix-ui/*` 保持一致），不要每个交互组件都手写。

## 密钥与敏感信息隔离（公开仓库红线）

本仓库为 **public 公开仓库**：

- 真实密钥（MySQL/Redis 密码、R2 Account ID 与 AK/SK、Casdoor 域名与 Client Secret）**只能**写在 `src/main/resources/application-local.yml`（本地开发）或服务器 `.env`（生产部署），二者均已被 `.gitignore` 与 `.dockerignore` 忽略。
- `application.yml` 中所有敏感字段只允许写 `${ENV_VAR:}` 空占位；`.env.example` 与 `application-local.yml.example` 只允许写脱敏占位符（`change_me`、`your_*`、`*.example.com`）。
- 源码、配置与文档中不得写入个人真实生产域名、内网 IP 或第三方账号 ID。

## 提交前自检

- 确认 `git status` 与 diff 中不含 `.env`、`application-local.yml`、真实密码、密钥或个人线上域名。
- 发版前更新 `CHANGELOG.md`（添加 `## [vX.Y.Z] - YYYY-MM-DD` 章节，按 `✨ 新功能` / `🛠 优化与修复` 写中文说明），CI 推 tag 时会自动提取该章节作为 GitHub Release 正文。
- Maven 编译通过（`mvn -B test-compile` 或 Docker 构建通过）。
