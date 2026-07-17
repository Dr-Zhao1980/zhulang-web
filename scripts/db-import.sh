#!/usr/bin/env bash
# 逐浪平台 · 数据库一键导入（从归档恢复）
# 用法: bash scripts/db-import.sh <归档文件.sql.gz>
set -euo pipefail
umask 077

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT/config/zhulang.env"
[[ -f "$ENV_FILE" ]] && set -a && source "$ENV_FILE" && set +a

DB_NAME="${DB_NAME:-zhulang}"
DB_USER="${DB_USER:-zhulang}"
DB_PASS="${DB_PASS:?config/zhulang.env 中必须配置 DB_PASS}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"

if [[ $# -lt 1 ]]; then
  echo "用法: bash scripts/db-import.sh <归档文件.sql.gz>"
  echo ""
  echo "可用归档:"
  ls -lh "$ROOT/data/archives"/${DB_NAME}_*.sql.gz 2>/dev/null || echo "  (无)"
  exit 1
fi

IMPORT_FILE="$1"
[[ -f "$IMPORT_FILE" ]] || { echo "[ERR] 文件不存在: $IMPORT_FILE"; exit 1; }

echo "警告: 将覆盖数据库 ${DB_NAME} 的全部数据!"
read -rp "确认导入 $IMPORT_FILE ? [y/N] " confirm
[[ "$confirm" == "y" || "$confirm" == "Y" ]] || { echo "已取消"; exit 0; }

echo "==> 停止后端服务（避免连接冲突）..."
bash "$ROOT/scripts/deploy.sh" stop 2>/dev/null || true

echo "==> 重建数据库 ${DB_NAME} ..."
mysql -h "$DB_HOST" -P "$DB_PORT" -u root -e "
  DROP DATABASE IF EXISTS \`${DB_NAME}\`;
  CREATE DATABASE \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'localhost';
  FLUSH PRIVILEGES;
" 2>/dev/null || sudo mysql -e "
  DROP DATABASE IF EXISTS \`${DB_NAME}\`;
  CREATE DATABASE \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'localhost';
  FLUSH PRIVILEGES;
"

echo "==> 导入数据..."
if [[ "$IMPORT_FILE" == *.gz ]]; then
  gunzip -c "$IMPORT_FILE" | MYSQL_PWD="$DB_PASS" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$DB_NAME"
else
  MYSQL_PWD="$DB_PASS" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$DB_NAME" < "$IMPORT_FILE"
fi

TABLES=$(MYSQL_PWD="$DB_PASS" mysql -u "$DB_USER" -N -e \
  "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';" 2>/dev/null)
echo "[OK] 导入完成，共 ${TABLES} 张表"

echo "==> 重启服务..."
bash "$ROOT/scripts/deploy.sh" start

echo "[OK] 数据库已从 $IMPORT_FILE 恢复"
