#!/usr/bin/env bash
# 逐浪平台 · 数据库一键导出（归档）
# 用法: bash scripts/db-export.sh [输出目录]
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
OUT_DIR="${1:-$ROOT/data/archives}"
STAMP=$(date +%Y%m%d_%H%M%S)
OUT_FILE="$OUT_DIR/${DB_NAME}_${STAMP}.sql.gz"

mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

echo "==> 导出数据库 ${DB_NAME} ..."
MYSQL_PWD="$DB_PASS" mysqldump -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" \
  --single-transaction \
  --routines \
  --triggers \
  --events \
  --hex-blob \
  --default-character-set=utf8mb4 \
  "$DB_NAME" | gzip -9 > "$OUT_FILE"
chmod 600 "$OUT_FILE"

SIZE=$(du -h "$OUT_FILE" | cut -f1)
echo "[OK] 导出完成: $OUT_FILE ($SIZE)"

# 保留最近 10 个归档，删除更旧的以节省空间
echo "==> 清理旧归档（保留最近 10 个）..."
ls -1t "$OUT_DIR"/${DB_NAME}_*.sql.gz 2>/dev/null | tail -n +11 | xargs -r rm -f
REMAIN=$(ls -1 "$OUT_DIR"/${DB_NAME}_*.sql.gz 2>/dev/null | wc -l)
echo "[OK] 当前归档数: $REMAIN"

echo ""
echo "下载到本地示例:"
echo "  scp user@server:$OUT_FILE ./"
