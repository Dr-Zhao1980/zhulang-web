#!/usr/bin/env bash
# 轮换曾可能进入版本历史的本机密钥；不在终端输出任何新旧秘密。

set -euo pipefail
umask 077

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="$ROOT/config/zhulang.env"
[[ -f "$ENV_FILE" ]] || { printf '[ERR] 缺少 %s\n' "$ENV_FILE" >&2; exit 1; }

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

DB_USER="${DB_USER:-zhulang}"
[[ "$DB_USER" =~ ^[A-Za-z0-9_]+$ ]] || { printf '[ERR] DB_USER 格式不安全\n' >&2; exit 1; }

random_hex() {
  openssl rand -hex "$1"
}

set_env_value() {
  local key="$1" value="$2"
  if grep -qE "^${key}=" "$ENV_FILE"; then
    sed -i "s#^${key}=.*#${key}=${value}#" "$ENV_FILE"
  else
    printf '%s=%s\n' "$key" "$value" >> "$ENV_FILE"
  fi
}

new_db_pass="$(random_hex 18)"
new_jwt_secret="$(random_hex 32)"
new_admin_password="$(random_hex 18)"
new_leader_code="LD-$(random_hex 10)"
new_admin_code="AD-$(random_hex 10)"

printf '==> 轮换数据库账号与应用密钥...\n'
sudo mysql -e "ALTER USER '${DB_USER}'@'localhost' IDENTIFIED BY '${new_db_pass}'; FLUSH PRIVILEGES;"

set_env_value DB_PASS "$new_db_pass"
set_env_value JWT_SECRET "$new_jwt_secret"
set_env_value BOOTSTRAP_ADMIN_PASSWORD "$new_admin_password"
set_env_value LEADER_INVITE_CODE "$new_leader_code"
set_env_value ADMIN_INVITE_CODE "$new_admin_code"
chmod 600 "$ENV_FILE"

unset new_db_pass new_jwt_secret new_admin_password new_leader_code new_admin_code
printf '[OK] 密钥已轮换。重新部署后，管理员信息只写入本机 docs/Root管理员账号.md。\n'
