#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

usage() {
  echo "用法: ./script/start.sh [dev|prod] [--skip-build]"
  echo "  不传 profile 时默认 dev"
  echo "  默认先在本地打包（mvn + npm），再将产物打进 Docker 镜像并启动"
  echo "  --skip-build  跳过本地打包，直接使用已有 server/target/*.jar 与 web/dist"
  echo
  echo "仅打包: ./script/build.sh [dev|prod]"
  echo "数据库请先手动执行 database/init.sql，连接写在 application-*.yml"
}

PROFILE="dev"
SKIP_BUILD=false

for arg in "$@"; do
  case "$arg" in
    dev|prod)
      PROFILE="$arg"
      ;;
    --skip-build)
      SKIP_BUILD=true
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      usage
      exit 1
      ;;
  esac
done

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "已从 .env.example 创建 .env，请先按需修改端口等配置后再启动。"
  echo "  vim .env"
  echo "数据库请直接修改 application-dev.yml / 生产环境变量。"
  exit 1
fi

set -a
# shellcheck disable=SC1091
source .env
set +a

export SPRING_PROFILES_ACTIVE="$PROFILE"

if [[ -z "${SERVER_PORT:-}" || -z "${WEB_PORT:-}" ]]; then
  echo ".env 中必须配置 SERVER_PORT 与 WEB_PORT，例如："
  echo "  SERVER_PORT=19501"
  echo "  WEB_PORT=19500"
  exit 1
fi

export SERVER_PORT
export WEB_PORT

# 数据库 / JWT / CORS 默认读 application-${PROFILE}.yml；
# 如需覆盖，可在 .env 中设置 MYSQL_* / JWT_SECRET / CORS_ORIGINS（见 .env.example）

if [[ "$SKIP_BUILD" == false ]]; then
  "$ROOT_DIR/script/build.sh" "$PROFILE"
else
  JAR=( "$ROOT_DIR"/bookmark-manager-server/target/bookmark-manager-server-*.jar )
  JAR=( $(printf '%s\n' "${JAR[@]}" | grep -vE '\-(sources|javadoc)\.jar$' || true) )
  if [[ ${#JAR[@]} -eq 0 || ! -f "${JAR[0]}" ]]; then
    echo "缺少后端 JAR，请先 ./script/build.sh 或去掉 --skip-build"
    exit 1
  fi
  if [[ ! -d "$ROOT_DIR/bookmark-manager-web/dist" ]] || [[ -z "$(ls -A "$ROOT_DIR/bookmark-manager-web/dist" 2>/dev/null)" ]]; then
    echo "缺少 bookmark-manager-web/dist，请先 ./script/build.sh 或去掉 --skip-build"
    exit 1
  fi
  echo "跳过本地打包，使用已有产物。"
fi

if ! command -v docker >/dev/null 2>&1; then
  echo "未找到 docker，请先安装 Docker Desktop 或 Docker Engine。"
  exit 1
fi

if docker compose version >/dev/null 2>&1; then
  COMPOSE=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE=(docker-compose)
else
  echo "未找到 docker compose，请安装 Docker Compose。"
  exit 1
fi

mkdir -p "$ROOT_DIR/logs/backend"

echo
echo "启动环境: ${SPRING_PROFILES_ACTIVE}"
echo "网络模式: host（共享宿主机网段，非 bridge）"
echo "后端端口: ${SERVER_PORT}"
echo "前端端口: ${WEB_PORT}"
echo "数据库配置见: bookmark-manager-server/src/main/resources/application-${SPRING_PROFILES_ACTIVE}.yml（或 .env）"
echo
echo "正在构建 Docker 镜像（仅复制本地产物，--pull=false 避免 Docker Hub 超时）..."
"${COMPOSE[@]}" --env-file .env build --pull=false

echo
echo "正在启动容器..."
# 同名容器若由旧项目占用，compose 无法 force-recreate，需先按名字删掉
docker rm -f bookmark-manager-backend bookmark-manager-web >/dev/null 2>&1 || true
"${COMPOSE[@]}" --env-file .env up -d --force-recreate

echo
echo "启动完成。"
echo "  本机前端: http://127.0.0.1:${WEB_PORT}"
echo "  API:      http://127.0.0.1:${SERVER_PORT}"
echo "  日志目录: ${ROOT_DIR}/logs/backend/"
echo "  容器日志: ${COMPOSE[*]} logs -f backend"
echo "  停止: ./script/stop.sh"
