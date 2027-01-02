-- MySQL 8.0+ DDL for LiverGuard Server (Script Sharing, Script Hub & Casdoor Auth)

CREATE TABLE IF NOT EXISTS users (
    id            CHAR(19)     NOT NULL COMMENT '主键 ID（雪花算法，固定 19 位纯数字字符串，避免前端 JS 精度丢失）',
    casdoor_sub   VARCHAR(128) NOT NULL COMMENT 'Casdoor 全局唯一用户标识（OIDC sub）',
    username      VARCHAR(64)  NOT NULL COMMENT '用户名',
    display_name  VARCHAR(120) NOT NULL DEFAULT '' COMMENT '显示昵称',
    avatar_url    VARCHAR(512) NOT NULL DEFAULT '' COMMENT '头像 URL',
    email         VARCHAR(128) NOT NULL DEFAULT '' COMMENT '邮箱地址',
    last_login_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近登录时间（UTC）',
    created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '首次登录创建时间（UTC）',
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '资料更新时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_casdoor_sub (casdoor_sub)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表（通过 Casdoor OAuth2/OIDC 同步）';

CREATE TABLE IF NOT EXISTS assets (
    id           CHAR(19)        NOT NULL COMMENT '主键 ID（雪花算法，固定 19 位纯数字字符串，避免前端 JS 精度丢失）',
    sha256       CHAR(64)        NOT NULL COMMENT 'PNG 文件内容 SHA-256 十六进制哈希（用于内容寻址与文件排重）',
    size_bytes   INT UNSIGNED    NOT NULL COMMENT '文件大小（字节）',
    width        INT UNSIGNED    NOT NULL COMMENT '图片宽度（像素）',
    height       INT UNSIGNED    NOT NULL COMMENT '图片高度（像素）',
    created_at   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '首次上传时间（UTC）',
    last_used_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近一次被引用时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_assets_sha256 (sha256),
    KEY idx_assets_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='模板图片素材表（按 SHA-256 去重，实体文件存 Cloudflare R2）';

CREATE TABLE IF NOT EXISTS scripts (
    id              CHAR(19)        NOT NULL COMMENT '主键 ID（雪花算法，固定 19 位纯数字字符串，避免前端 JS 精度丢失）',
    user_id         CHAR(19)        NOT NULL COMMENT '上传者用户 ID（关联 users.id）',
    title           VARCHAR(120)    NOT NULL COMMENT '脚本名称',
    description     VARCHAR(1000)   NOT NULL DEFAULT '' COMMENT '脚本简介与使用说明',
    tags            JSON            NOT NULL COMMENT '标签数组（JSON 字符串数组）',
    ir_version      INT             NOT NULL COMMENT '脚本 IR 协议版本号',
    ir              LONGTEXT        NOT NULL COMMENT '完整脚本 IrDoc JSON 内容',
    asset_ids       JSON            NOT NULL COMMENT '引用的模板素材 ID 列表（关联 assets.id，JSON 字符串数组）',
    node_count      INT             NOT NULL DEFAULT 0 COMMENT '节点数量（用于预览展示）',
    target_count    INT             NOT NULL DEFAULT 0 COMMENT '目标数量（用于预览展示）',
    os_hint         VARCHAR(32)     NOT NULL DEFAULT '' COMMENT '录制操作系统提示（macos / windows / any，可为空）',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_scripts_user (user_id, created_at),
    KEY idx_scripts_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公共脚本内容表（不可变快照，供在线分享与脚本广场共同引用）';

CREATE TABLE IF NOT EXISTS script_shares (
    id              CHAR(19)        NOT NULL COMMENT '主键 ID（雪花算法，固定 19 位纯数字字符串，避免前端 JS 精度丢失）',
    script_id       CHAR(19)        NOT NULL COMMENT '关联的脚本内容 ID（关联 scripts.id）',
    user_id         CHAR(19)        NOT NULL COMMENT '分享者用户 ID（关联 users.id）',
    code            VARCHAR(16)     NOT NULL COMMENT '对外分享短码（8 位去混淆大写字母数字）',
    download_count  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '被导入次数',
    expires_at      DATETIME(3)     NOT NULL COMMENT '过期时间（UTC，最长 30 天）',
    deleted_at      DATETIME(3)     NULL COMMENT '软删除时间（UTC，NULL 表示未删除）',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_script_shares_code (code),
    KEY idx_script_shares_script (script_id),
    KEY idx_script_shares_user (user_id, deleted_at, created_at),
    KEY idx_script_shares_expires (expires_at, deleted_at),
    KEY idx_script_shares_deleted (deleted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='在线分享脚本记录表';

CREATE TABLE IF NOT EXISTS script_hubs (
    id              CHAR(19)        NOT NULL COMMENT '主键 ID（雪花算法，固定 19 位纯数字字符串，避免前端 JS 精度丢失）',
    script_id       CHAR(19)        NOT NULL COMMENT '当前版本关联的脚本内容 ID（关联 scripts.id）',
    user_id         CHAR(19)        NOT NULL COMMENT '作者用户 ID（关联 users.id）',
    version         INT UNSIGNED    NOT NULL DEFAULT 1 COMMENT '当前版本号（从 1 开始，每次发布更新递增）',
    changelog       VARCHAR(1000)   NOT NULL DEFAULT '' COMMENT '最近一次版本更新说明',
    download_count  BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '被导入/更新次数',
    deleted_at      DATETIME(3)     NULL COMMENT '软删除时间（UTC，NULL 表示已上架）',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '首次发布时间（UTC）',
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最近更新时间（UTC）',
    PRIMARY KEY (id),
    KEY idx_script_hubs_script (script_id),
    KEY idx_script_hubs_user (user_id, deleted_at, updated_at),
    KEY idx_script_hubs_updated (deleted_at, updated_at),
    KEY idx_script_hubs_downloads (deleted_at, download_count)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='脚本广场记录表';
