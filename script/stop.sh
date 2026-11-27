#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

if docker compose version >/dev/null 2>&1; then
  COMPOSE=(docker compose)
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE=(docker-compose)
else
  echo "未找到 docker compose。"
  exit 1
fi

if [[ -f .env ]]; then
  "${COMPOSE[@]}" --env-file .env down --remove-orphans
else
  "${COMPOSE[@]}" down --remove-orphans
fi

# 容器名固定。旧目录留下的同名容器不属于当前 compose 项目时，down 删不掉。
docker rm -f bookmark-manager-backend bookmark-manager-web >/dev/null 2>&1 || true

echo "backend / web 容器已停止。"
