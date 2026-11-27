# Bookmark Manager

个人网址收藏管理系统。支持账号注册登录、多级分类、网站收藏、Favicon 自动获取、拖拽排序，以及 Chrome 书签 HTML 导入。

界面为简体中文，布局为左侧分类导航 + 右侧工作台。

[English](#english) · [详细开发与 API 文档](./docs/GUIDE.md) · [License](./LICENSE)

## 功能特性

- 邮箱注册 / 登录，JWT 鉴权（默认 24 小时）
- 分类 CRUD、二级分类、首页常用、拖拽排序
- 网站收藏 CRUD、搜索、置顶、同用户 URL 去重
- Favicon 自动探测并按域名缓存
- Chrome 书签 HTML 导入（预览 → 确认）
- 全业务按 `user_id` 数据隔离

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端 | JDK 8 · Spring Boot 2.7 · MyBatis · MySQL 8 · Spring Security + JWT · Maven |
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router · Axios · SCSS |
| 部署 | Docker Compose（可选）· Nginx |

## 目录结构

```text
bookmark-manager/
├── database/init.sql          # MySQL 结构（唯一 SQL，需手动执行）
├── docs/GUIDE.md              # 开发约定、数据库说明、API 一览
├── script/                    # build / start / stop
├── bookmark-manager-server/   # 后端
├── bookmark-manager-web/      # 前端
├── docker-compose.yml
├── .env.example
└── README.md
```

## 环境要求

- JDK 8+
- Maven 3.6+
- Node.js 18+
- MySQL 8.0+
- Docker / Docker Compose（仅 Docker 部署时需要）

## 快速开始（本地开发）

### 1. 初始化数据库

> 应用**不会**自动建库建表，请手动执行：

```bash
mysql -u YOUR_USER -p < database/init.sql
```

默认库名：`bookmark_manager`。

### 2. 配置后端

开发环境默认读取 `bookmark-manager-server/src/main/resources/application-dev.yml`  
（默认 MySQL 账号密码为 `root` / `root`，仅适合本机）。

推荐用环境变量覆盖，避免把真实密码写进仓库：

```bash
export MYSQL_USERNAME=your_user
export MYSQL_PASSWORD=your_password
# 可选
export JWT_SECRET='your-32-bytes-or-longer-secret-key!!'
```

### 3. 启动后端

```bash
cd bookmark-manager-server
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

默认端口：`8080`。运行测试（H2，不依赖本机 MySQL）：

```bash
mvn test
```

### 4. 启动前端

```bash
cd bookmark-manager-web
npm install
npm run dev
```

开发地址：`http://localhost:5173`（Vite 已将 `/api` 代理到 `http://localhost:8080`）。

## Docker 一键部署

适用于本机已有 MySQL、希望用容器跑前后端的场景。

```bash
# 1. 准备环境变量
cp .env.example .env
# 按需修改 SERVER_PORT / WEB_PORT / CORS_ORIGINS

# 2. 确保 MySQL 已执行 database/init.sql，
#    并在 application-*.yml 或环境变量中配置好连接

# 3. 构建并启动（默认 Spring profile=dev）
./script/start.sh

# 生产 profile
./script/start.sh prod

# 停止
./script/stop.sh
```

默认访问：前端 `http://127.0.0.1:19500`，后端 `http://127.0.0.1:19501`。  
容器使用 `network_mode: host`，可直接访问宿主机上的 MySQL。

仅打包不启动：

```bash
./script/build.sh        # 或 ./script/build.sh prod
```

## 生产部署建议

1. 手动执行 `database/init.sql`
2. 使用 `prod` profile，并通过环境变量注入敏感配置：

```bash
export MYSQL_URL='jdbc:mysql://DB_HOST:3306/bookmark_manager?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false'
export MYSQL_USERNAME=DB_USER
export MYSQL_PASSWORD=DB_PASSWORD
export JWT_SECRET='REPLACE_WITH_LONG_RANDOM_SECRET_32+'
export CORS_ORIGINS='https://your-frontend-domain'

cd bookmark-manager-server
mvn -DskipTests package
java -jar target/bookmark-manager-server-1.0.0.jar --spring.profiles.active=prod
```

3. 前端构建后由 Nginx / CDN 托管，并将 `/api` 反代到后端：

```bash
cd bookmark-manager-web
npm install
npm run build
```

```nginx
location /api/ {
  proxy_pass http://127.0.0.1:8080/api/;
}
```

跨域部署时可在 `bookmark-manager-web/.env.production` 设置 `VITE_API_BASE_URL`。

### 安全建议

- 生产必须设置强随机 `JWT_SECRET`，并配置真实数据库账号（prod 默认账号密码为空）
- 数据库账号最小权限；仅开放必要端口
- HTTPS 终止放在网关 / Nginx
- 勿将 `.env`、含真实密码的配置提交到 Git

更多配置项、表结构与完整 API 列表见 [docs/GUIDE.md](./docs/GUIDE.md)。

## 许可证

本项目采用 [Apache License 2.0](./LICENSE)。

---

<a id="english"></a>

## English

**Bookmark Manager** is a personal bookmark / site navigation app with email auth (JWT), nested categories, favicon fetching, drag-and-drop sorting, and Chrome HTML bookmark import.

**Stack:** Spring Boot 2.7 + MyBatis + MySQL 8 · Vue 3 + Vite + Element Plus

**Quick start:** run `database/init.sql` manually → start server with `dev` profile → `npm run dev` in `bookmark-manager-web`. See above for Docker (`./script/start.sh`) and production notes. Detailed API and schema: [docs/GUIDE.md](./docs/GUIDE.md).
