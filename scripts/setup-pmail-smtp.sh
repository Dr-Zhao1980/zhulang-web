#!/usr/bin/env bash
# 逐浪 · 将 PMail 本地 SMTP 接入逐浪后端
# 前提: PMail 已完成初始化并创建了邮箱账号
# 用法: bash scripts/setup-pmail-smtp.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MAIL_ENV="$ROOT/config/mail.env"

echo "============================================"
echo "  逐浪 · PMail SMTP 接入"
echo "============================================"
echo ""

read -rp "PMail 邮箱地址 (如 zhulang@mail.yourdomain.com): " MAIL_ACCOUNT
read -rsp "PMail 邮箱密码: " MAIL_PASSWORD
echo ""
read -rp "发件前缀 [zhulang]: " FROM_PREFIX
FROM_PREFIX="${FROM_PREFIX:-zhulang}"

if [[ ! "$MAIL_ACCOUNT" =~ @ ]]; then
  echo "[ERR] 请填写完整邮箱地址"
  exit 1
fi
if [[ -z "$MAIL_PASSWORD" ]]; then
  echo "[ERR] 密码不能为空"
  exit 1
fi

DOMAIN="${MAIL_ACCOUNT#*@}"

cat > "$MAIL_ENV" <<EOF
# 由 setup-pmail-smtp.sh 生成 — PMail 自建邮服
MAIL_ENABLED=true
MAIL_DEV_MODE=false
MAIL_HOST=127.0.0.1
MAIL_PORT=587
MAIL_USERNAME=${MAIL_ACCOUNT}
MAIL_PASSWORD=${MAIL_PASSWORD}
MAIL_FROM=${FROM_PREFIX}@${DOMAIN}
MAIL_FROM_NAME=逐浪户外
MAIL_DOMAIN=${DOMAIN}
EOF

chmod 600 "$MAIL_ENV"
echo ""
echo "[OK] 已写入 $MAIL_ENV"
echo "[OK] 请执行: bash scripts/deploy.sh restart"
echo ""
echo "测试: 登录管理后台 → 邮件配置 → 发送测试邮件"
