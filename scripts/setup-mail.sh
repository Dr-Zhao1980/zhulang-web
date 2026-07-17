#!/usr/bin/env bash
# 逐浪 · QQ 邮箱 SMTP 一键配置
# 用法: bash scripts/setup-mail.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MAIL_ENV="$ROOT/config/mail.env"

echo "============================================"
echo "  逐浪邮件配置 · QQ 邮箱 SMTP"
echo "============================================"
echo ""
echo "请先在 QQ 邮箱开启 SMTP 并生成授权码："
echo "  QQ 邮箱 → 设置 → 账号 → POP3/SMTP 服务 → 开启 → 生成授权码"
echo ""

read -rp "QQ 邮箱地址 (如 xxx@qq.com): " QQ_EMAIL
read -rsp "SMTP 授权码 (16位，输入时不显示): " AUTH_CODE
echo ""
read -rp "发件前缀 [zhulang]: " FROM_PREFIX
FROM_PREFIX="${FROM_PREFIX:-zhulang}"

if [[ ! "$QQ_EMAIL" =~ @qq\.com$ ]]; then
  echo "[ERR] 请使用 @qq.com 邮箱"
  exit 1
fi
if [[ -z "$AUTH_CODE" ]]; then
  echo "[ERR] 授权码不能为空"
  exit 1
fi

cat > "$MAIL_ENV" <<EOF
# 由 setup-mail.sh 生成，迁移服务器时请一并复制
MAIL_ENABLED=true
MAIL_DEV_MODE=false
MAIL_HOST=smtp.qq.com
MAIL_PORT=465
MAIL_USERNAME=${QQ_EMAIL}
MAIL_PASSWORD=${AUTH_CODE}
MAIL_FROM=${FROM_PREFIX}@${QQ_EMAIL#*@}
MAIL_FROM_NAME=逐浪户外
MAIL_DOMAIN=${QQ_EMAIL#*@}
EOF

chmod 600 "$MAIL_ENV"
echo ""
echo "[OK] 已写入 $MAIL_ENV"
echo "[OK] 请执行: bash scripts/deploy.sh restart"
echo ""
echo "或在管理后台「系统管理 → 邮件配置」中完成相同配置。"
