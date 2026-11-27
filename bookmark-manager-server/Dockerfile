# 镜像只运行宿主机已打包好的 JAR，编译在 ./script/build.sh 或 start.sh 中完成
# SERVER_PORT 运行时由 docker-compose 从 .env 注入，供 Spring server.port
# start.sh 使用 --pull=false，优先用本机缓存
FROM eclipse-temurin:8-jre
WORKDIR /app
COPY target/bookmark-manager-server-*.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
