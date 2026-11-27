# 镜像只托管宿主机已构建的 dist/，编译在 ./script/build.sh 或 start.sh 中完成
# WEB_PORT / SERVER_PORT 运行时由 docker-compose 从 .env 注入，供 nginx 模板 envsubst
# start.sh 使用 --pull=false，优先用本机缓存
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY dist/ /usr/share/nginx/html
