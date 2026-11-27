#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROFILE="${1:-dev}"

echo ">>> 后端 Maven 打包 (bookmark-manager-server/)"
if ! command -v mvn >/dev/null 2>&1; then
  echo "未找到 mvn，请安装 JDK 8 与 Maven。"
  exit 1
fi
(
  cd "$ROOT_DIR/bookmark-manager-server"
  mvn -q -DskipTests package
)
JAR=( "$ROOT_DIR"/bookmark-manager-server/target/bookmark-manager-server-*.jar )
# 排除 sources / javadoc
JAR=( $(printf '%s\n' "${JAR[@]}" | grep -vE '\-(sources|javadoc)\.jar$' || true) )
if [[ ${#JAR[@]} -eq 0 || ! -f "${JAR[0]}" ]]; then
  echo "未找到 bookmark-manager-server/target/bookmark-manager-server-*.jar"
  exit 1
fi
echo "    ${JAR[0]}"

echo
echo ">>> 前端 npm 构建 (bookmark-manager-web/)"
if ! command -v npm >/dev/null 2>&1; then
  echo "未找到 npm，请安装 Node.js 18+。"
  exit 1
fi
(
  cd "$ROOT_DIR/bookmark-manager-web"
  if [[ "$PROFILE" == "prod" ]]; then
    echo "    生产构建：VITE_API_BASE_URL 默认同域，由 Nginx 反代 /api"
  fi
  if [[ -f pnpm-lock.yaml ]] && command -v pnpm >/dev/null 2>&1; then
    pnpm install --frozen-lockfile
    pnpm run build
  elif [[ -f package-lock.json ]]; then
    npm ci
    npm run build
  else
    npm install
    npm run build
  fi
)
if [[ ! -d "$ROOT_DIR/bookmark-manager-web/dist" ]] || [[ -z "$(ls -A "$ROOT_DIR/bookmark-manager-web/dist" 2>/dev/null)" ]]; then
  echo "未找到 bookmark-manager-web/dist 或目录为空"
  exit 1
fi
echo "    $ROOT_DIR/bookmark-manager-web/dist"

echo
echo "本地打包完成，可执行 ./script/start.sh [--skip-build] 启动 Docker。"
