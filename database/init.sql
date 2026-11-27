-- ============================================================
-- Bookmark Manager 数据库结构（完整初始化）
-- Database : bookmark_manager
-- MySQL    : 8.0+
-- 说明     : 请手动执行；应用不会自动建库建表
-- ============================================================

CREATE DATABASE IF NOT EXISTS `bookmark_manager`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE `bookmark_manager`;

-- ------------------------------------------------------------
-- 用户表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `email`          VARCHAR(128) NOT NULL COMMENT '邮箱（登录账号）',
  `password`       VARCHAR(128) NOT NULL COMMENT 'BCrypt 加密密码',
  `nickname`       VARCHAR(64)  DEFAULT NULL COMMENT '昵称',
  `avatar`         VARCHAR(512) DEFAULT NULL COMMENT '头像 URL',
  `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1=正常 0=禁用',
  `email_verified` TINYINT      NOT NULL DEFAULT 0 COMMENT '邮箱是否已验证：1=已验证 0=未验证',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_email` (`email`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- ------------------------------------------------------------
-- 分类表（parent_id 支持二级分类；is_favorite 标记首页常用）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `bookmark_category` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`        BIGINT       NOT NULL COMMENT '所属用户 ID',
  `parent_id`      BIGINT       NOT NULL DEFAULT 0 COMMENT '父分类 ID，0 表示一级分类',
  `category_name`  VARCHAR(64)  NOT NULL COMMENT '分类名称',
  `category_icon`  VARCHAR(256) DEFAULT NULL COMMENT '分类图标',
  `sort_order`     INT          NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `is_favorite`    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否首页常用：1=是 0=否（仅一级分类有效）',
  `favorite_sort`  INT          NOT NULL DEFAULT 0 COMMENT '常用排序，越小越靠前',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=已删除',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_user_parent` (`user_id`, `parent_id`),
  KEY `idx_user_parent_name` (`user_id`, `parent_id`, `category_name`),
  KEY `idx_user_sort` (`user_id`, `sort_order`),
  KEY `idx_user_favorite` (`user_id`, `is_favorite`, `favorite_sort`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书签分类表';

-- ------------------------------------------------------------
-- 网站收藏表（同一用户下 website_url 唯一）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `bookmark_website` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`        BIGINT        NOT NULL COMMENT '所属用户 ID',
  `category_id`    BIGINT        DEFAULT NULL COMMENT '分类 ID，NULL 表示未分类',
  `website_name`   VARCHAR(128)  NOT NULL COMMENT '网站名称',
  `website_url`    VARCHAR(1024) NOT NULL COMMENT '网站地址',
  `website_domain` VARCHAR(256)  DEFAULT NULL COMMENT '网站域名',
  `favicon_url`    VARCHAR(1024) DEFAULT NULL COMMENT '网站图标绝对地址',
  `description`    VARCHAR(512)  DEFAULT NULL COMMENT '网站描述',
  `is_pinned`      TINYINT       NOT NULL DEFAULT 0 COMMENT '是否置顶：1=置顶 0=否',
  `sort_order`     INT           NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted`        TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=已删除',
  PRIMARY KEY (`id`),
  -- utf8mb4 下索引前缀最长约 766：user_id(8) + 766*4 = 3072
  UNIQUE KEY `uk_user_url` (`user_id`, `website_url`(766)),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_user_category` (`user_id`, `category_id`),
  KEY `idx_user_pinned_sort` (`user_id`, `is_pinned`, `sort_order`),
  KEY `idx_user_domain` (`user_id`, `website_domain`),
  KEY `idx_user_name` (`user_id`, `website_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='网站收藏表';

-- ------------------------------------------------------------
-- 网站图标缓存表（按域名复用）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `bookmark_icon_cache` (
  `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `website_domain` VARCHAR(256)  NOT NULL COMMENT '网站域名',
  `favicon_url`    VARCHAR(1024) DEFAULT NULL COMMENT '图标绝对地址',
  `fetch_status`   TINYINT       NOT NULL DEFAULT 0 COMMENT '获取状态：0=待获取 1=成功 2=失败',
  `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_website_domain` (`website_domain`),
  KEY `idx_fetch_status` (`fetch_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='网站图标缓存表';
