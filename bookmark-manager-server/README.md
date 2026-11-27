# bookmark-manager-server

Bookmark Manager 后端（Spring Boot 2.7 + MyBatis + JWT）。

完整使用、部署与 API 说明请见仓库根目录：

- [README.md](../README.md)
- [docs/GUIDE.md](../docs/GUIDE.md)

## 本地快速启动

1. 手动执行 `../database/init.sql`
2. 配置 MySQL（`application-dev.yml` 或环境变量 `MYSQL_USERNAME` / `MYSQL_PASSWORD`）
3. 启动：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

默认端口 `8080`。测试：`mvn test`（H2，无需本机 MySQL）。

**请勿将真实密码提交到 Git。** 本地覆盖可用 `application-dev.local.yml`（已忽略）。
