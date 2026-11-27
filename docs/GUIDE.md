# Bookmark Manager 开发与 API 指南

本文档补充根目录 [README.md](../README.md) 中的使用说明，涵盖数据库设计、配置分层、REST API 与编码约定。

---

## 1. 数据库设计

库名：`bookmark_manager`  
初始化脚本：[`database/init.sql`](../database/init.sql)（需手动执行，应用不会自动建库建表）

### 设计原则

- 主键统一 `BIGINT`，不使用物理外键
- 业务数据通过 `user_id` 隔离
- 保留 `deleted` 字段；当前业务以物理删除为主
- 时间字段统一 `DATETIME`，字符集 `utf8mb4`

### 表说明

| 表名 | 说明 |
| --- | --- |
| `sys_user` | 用户账号；密码 BCrypt；`email` 唯一 |
| `bookmark_category` | 分类；`parent_id` 支持二级；`is_favorite` / `favorite_sort` 标记首页常用 |
| `bookmark_website` | 网站收藏；`category_id` 可空（未分类）；`(user_id, website_url)` 唯一 |
| `bookmark_icon_cache` | 按域名缓存 Favicon 探测结果 |

---

## 2. 配置分层

| 文件 | 用途 |
| --- | --- |
| `application.yml` | 公共配置 |
| `application-dev.yml` | 本地开发（默认 MySQL `root`/`root`，可被环境变量覆盖） |
| `application-prod.yml` | 生产（账号密码、JWT 等须通过环境变量注入） |
| `application-test.yml` | 单元/集成测试（H2，内存库） |

本地覆盖文件（勿提交）：`application-dev.local.yml`（已在 `.gitignore`）。

### 常用环境变量

| 变量 | 说明 |
| --- | --- |
| `MYSQL_URL` / `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 数据源 |
| `JWT_SECRET` / `JWT_EXPIRATION_MS` | JWT 密钥与有效期（毫秒，默认 24h） |
| `CORS_ORIGINS` | 允许的前端 Origin，逗号分隔 |
| `SERVER_PORT` | 后端端口 |
| `MAIL_ENABLED` / `MAIL_HOST` / `MAIL_USERNAME` / `MAIL_PASSWORD` / `MAIL_FROM` | 可选 SMTP |

生产环境务必设置强随机 `JWT_SECRET`，并配置非空的数据库账号密码。

---

## 3. API 概览

统一响应：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

认证：`Authorization: Bearer <token>`

常用错误码：`400` 参数错误，`401` 未登录/过期，`403` 无权限，`404` 不存在，`409` 冲突，`500` 服务器错误。

### 认证

| 方法 | 路径 | 说明 | 鉴权 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 注册 | 否 |
| POST | `/api/auth/login` | 登录，返回 JWT | 否 |
| POST | `/api/auth/logout` | 退出（前端清 Token） | 是 |
| GET | `/api/auth/me` | 当前用户 | 是 |

注册请求示例：

```json
{
  "email": "you@example.com",
  "password": "<your-password>",
  "confirmPassword": "<your-password>"
}
```

密码要求：8–64 位，同时包含字母与数字。

登录响应 `data` 示例：

```json
{
  "token": "...",
  "tokenType": "Bearer",
  "expiresIn": 86400,
  "user": { "id": 1, "email": "...", "nickname": "..." }
}
```

### 用户

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/user/profile` | 获取资料 |
| PUT | `/api/user/profile` | 更新昵称/头像 |
| PUT | `/api/user/password` | 修改密码 |

### 分类

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/categories` | 分类列表 |
| POST | `/api/categories` | 新增 |
| PUT | `/api/categories/{id}` | 修改 |
| DELETE | `/api/categories/{id}` | 删除（其下网站移至未分类） |
| PUT | `/api/categories/sort` | 排序 `{ "ids": [3,1,2] }` |

### 网站

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/websites` | 分页列表，支持 `categoryId` / `uncategorized` / `keyword` |
| GET | `/api/websites/search` | 搜索 |
| GET | `/api/websites/stats` | 数量与最近更新时间 |
| GET | `/api/websites/{id}` | 详情 |
| POST | `/api/websites` | 新增 |
| PUT | `/api/websites/{id}` | 修改 |
| DELETE | `/api/websites/{id}` | 删除 |
| PUT | `/api/websites/{id}/pin` | 置顶/取消 `{ "pinned": true }` |
| PUT | `/api/websites/sort` | 排序 `{ "ids": [...] }` |

### 图标与导入

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/favicon/preview?url=` | 预览 Favicon |
| POST | `/api/import/chrome/preview` | `multipart/form-data`，字段 `file`；返回统计与 `importToken` |
| POST | `/api/import/chrome/confirm` | `{ "importToken": "..." }`，按服务端会话执行导入 |

确认导入必须使用预览返回的 `importToken`（绑定当前用户，约 30 分钟有效），不信任前端回传的书签列表。

---

## 4. 编码约定

- Controller 只做参数接收与结果返回；业务在 Service
- 用户 ID 一律从 JWT 登录态获取，禁止信任前端传入的 `userId`
- SQL 写在 MyBatis XML，业务查询必须带 `user_id`
- 不打印密码和 JWT
- 测试使用 H2（`mvn test`），不依赖本机 MySQL
