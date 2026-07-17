#!/usr/bin/env bash
# =============================================================================
# 逐浪平台 · 一键部署收口脚本
#
# 适用场景：
#   - 日常重新部署：构建前后端 → 刷新 systemd/Nginx → 重启服务 → 验证接口
#   - cpolar 公网调试：自动识别当前 cpolar 域名 → 更新环境变量 → 同步二维码 URL
#   - 首次/迁移部署：加 --install-deps 后会补齐系统依赖
#
# 常用用法：
#   bash scripts/one-click-deploy.sh
#   bash scripts/one-click-deploy.sh --with-cpolar
#   bash scripts/one-click-deploy.sh --public-url https://xxxx.r30.cpolar.top
#   bash scripts/one-click-deploy.sh --install-deps
# =============================================================================

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

ENV_FILE="$ROOT/config/zhulang.env"
ADMIN_DOC="$ROOT/docs/Root管理员账号.md"
INSTALL_DEPS=false
RUN_TEST=true
SYNC_QR=true
WRITE_ADMIN_DOC=true
SKIP_BUILD=false
CLEAN_BUILD=false
SKIP_RUNTIME_INSTALL=false
ENSURE_CPOLAR=false
PUBLIC_URL=""
PUBLIC_URL_CHANGED=false

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
NC='\033[0m'

info() { echo -e "${CYAN}==>${NC} $*"; }
ok() { echo -e "${GREEN}[OK]${NC} $*"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
err() { echo -e "${RED}[ERR]${NC} $*" >&2; }

usage() {
  cat <<'EOF'

逐浪平台 · 一键部署收口脚本

用法:
  bash scripts/one-click-deploy.sh [选项]

选项:
  --public-url URL     指定公网访问地址，例如 https://xxxx.r30.cpolar.top
  --install-deps       检查并安装缺失依赖
  --with-cpolar        启动/安装 cpolar 单实例并等待当前 HTTPS 域名
  --skip-build         复用现有 JAR/dist，不重新构建
  --clean-build        清理 target/dist 后重新构建
  --skip-runtime-install 复用现有 systemd/Nginx 配置
  --skip-test          跳过 API 联调测试
  --skip-qr-sync       跳过二维码 URL 同步
  --skip-admin-doc     不重写 docs/Root管理员账号.md
  -h, --help           查看帮助

默认行为:
  1. 自动读取或生成 config/zhulang.env
  2. 初始化数据库、构建前后端、安装 systemd/Nginx 入口
  3. 本机入口健康后识别（或按 --with-cpolar 启动）当前 HTTPS 隧道
  4. 更新 ZHULANG_PUBLIC_URL / ZHULANG_PUBLIC_HOST 并重载后端
  5. 同步二维码 URL、验证本机和公网接口
  6. 写入 docs/Root管理员账号.md

EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --public-url)
      PUBLIC_URL="${2:-}"
      [[ -n "$PUBLIC_URL" && "$PUBLIC_URL" != -* ]] || { err "--public-url 需要参数"; exit 2; }
      shift 2
      ;;
    --install-deps)
      INSTALL_DEPS=true
      shift
      ;;
    --with-cpolar)
      ENSURE_CPOLAR=true
      shift
      ;;
    --skip-build)
      SKIP_BUILD=true
      shift
      ;;
    --clean-build)
      CLEAN_BUILD=true
      shift
      ;;
    --skip-runtime-install)
      SKIP_RUNTIME_INSTALL=true
      shift
      ;;
    --skip-test)
      RUN_TEST=false
      shift
      ;;
    --skip-qr-sync)
      SYNC_QR=false
      shift
      ;;
    --skip-admin-doc)
      WRITE_ADMIN_DOC=false
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      err "未知选项: $1"
      usage
      exit 1
      ;;
  esac
done

if [[ "$SKIP_BUILD" == true && "$CLEAN_BUILD" == true ]]; then
  err "--skip-build 与 --clean-build 不能同时使用"
  exit 2
fi
if [[ "$SKIP_RUNTIME_INSTALL" == true && "$SKIP_BUILD" != true ]]; then
  err "--skip-runtime-install 仅用于同时复用现有构建产物，请配合 --skip-build"
  exit 2
fi
if [[ -n "$PUBLIC_URL" ]]; then
  while [[ "$PUBLIC_URL" == */ ]]; do PUBLIC_URL="${PUBLIC_URL%/}"; done
  if [[ ! "$PUBLIC_URL" =~ ^https?://[A-Za-z0-9._:-]+$ ]]; then
    err "公网地址格式不安全或不支持: $PUBLIC_URL"
    err "请使用类似 https://xxxx.r30.cpolar.top 或 https://example.com 的地址"
    exit 2
  fi
  if [[ "$ENSURE_CPOLAR" == true && ! "$PUBLIC_URL" =~ ^https:// ]]; then
    err "--with-cpolar 配合 --public-url 时必须使用 HTTPS 公网地址"
    exit 2
  fi
fi

random_secret() {
  if command -v openssl >/dev/null 2>&1; then
    openssl rand -hex "${1:-24}"
  else
    tr -dc 'A-Za-z0-9' </dev/urandom | head -c "$(( ${1:-24} * 2 ))"
  fi
}

ensure_env_file() {
  mkdir -p "$ROOT/config"
  if [[ -f "$ENV_FILE" ]]; then
    chmod 600 "$ENV_FILE" 2>/dev/null || true
    return 0
  fi

  umask 077
  cat > "$ENV_FILE" <<EOF
# 逐浪平台本机私密配置（自动生成；禁止提交 Git）
ZHULANG_PUBLIC_URL=http://localhost:8090
ZHULANG_PUBLIC_HOST=localhost
ZHULANG_NGINX_PORT=8090
BACKEND_PORT=8080
FRONTEND_PORT=5173
DB_HOST=localhost
DB_PORT=3306
DB_NAME=zhulang
DB_USER=zhulang
DB_PASS=$(random_secret 18)
JWT_SECRET=$(random_secret 32)
BOOTSTRAP_ADMIN_PASSWORD=$(random_secret 18)
BOOTSTRAP_ADMIN_EMAIL=admin@example.com
REGISTRATION_REQUIRE_EMAIL_CODE=false
LEADER_INVITE_CODE=LD-$(random_secret 10)
ADMIN_INVITE_CODE=AD-$(random_secret 10)
EOF
  chmod 600 "$ENV_FILE"
  ok "已生成环境文件: $ENV_FILE"
}

load_env() {
  set -a
  # shellcheck disable=SC1090
  source "$ENV_FILE"
  set +a
  BACKEND_PORT="${BACKEND_PORT:-8080}"
  FRONTEND_PORT="${FRONTEND_PORT:-5173}"
  ZHULANG_NGINX_PORT="${ZHULANG_NGINX_PORT:-8090}"
  DB_HOST="${DB_HOST:-localhost}"
  DB_PORT="${DB_PORT:-3306}"
  DB_NAME="${DB_NAME:-zhulang}"
  DB_USER="${DB_USER:-zhulang}"
  : "${BOOTSTRAP_ADMIN_PASSWORD:?config/zhulang.env 中必须配置 BOOTSTRAP_ADMIN_PASSWORD}"
}

set_env_value() {
  local key="$1"
  local value="$2"
  if grep -qE "^${key}=" "$ENV_FILE"; then
    sed -i "s#^${key}=.*#${key}=${value}#" "$ENV_FILE"
  else
    printf '%s=%s\n' "$key" "$value" >> "$ENV_FILE"
  fi
}

trim_trailing_slash() {
  local value="$1"
  while [[ "$value" == */ ]]; do
    value="${value%/}"
  done
  printf '%s' "$value"
}

public_host_from_url() {
  local url="$1"
  local host="${url#*://}"
  host="${host%%/*}"
  host="${host%%:*}"
  printf '%s' "$host"
}

is_generated_cpolar_url() {
  [[ "$1" =~ ^https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)$ ]]
}

is_custom_https_url() {
  [[ "$1" == https://* ]] && ! is_generated_cpolar_url "$1"
}

detect_cpolar_url() {
  local html="" detected="" active_since=""
  systemctl is-active --quiet cpolar.service 2>/dev/null || { printf ''; return 0; }
  html="$(curl -fsS --max-time 2 http://127.0.0.1:4040/http/in 2>/dev/null || true)"
  if [[ -n "$html" ]]; then
    detected="$(printf '%s\n' "$html" | grep -oE 'https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)' | tail -n 1 || true)"
  fi
  active_since="$(systemctl show -p ActiveEnterTimestamp --value cpolar.service 2>/dev/null || true)"
  if [[ -z "$detected" ]]; then
    detected="$(journalctl -u cpolar.service --since "$active_since" -n 2000 --no-pager 2>/dev/null \
      | grep -oE 'https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)' | tail -n 1 || true)"
  fi
  if [[ -z "$detected" ]]; then
    detected="$(sudo -n journalctl -u cpolar.service --since "$active_since" -n 2000 --no-pager 2>/dev/null \
      | grep -oE 'https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)' | tail -n 1 || true)"
  fi
  printf '%s' "$detected"
}

ensure_cpolar_tunnel() {
  [[ "$ENSURE_CPOLAR" == true ]] || return 0
  command -v cpolar >/dev/null 2>&1 || {
    err "未安装 cpolar；请先安装客户端并执行 cpolar authtoken"
    exit 1
  }

  info "启动 WSL cpolar 单实例隧道..."
  local load_state
  load_state="$(systemctl show -p LoadState --value cpolar.service 2>/dev/null || true)"
  if [[ "$load_state" == "loaded" ]]; then
    bash "$ROOT/scripts/cpolar-service.sh" start
  else
    bash "$ROOT/scripts/cpolar-service.sh" install
  fi

  local i=0 detected="" candidate=""
  while [[ "$i" -lt 45 ]]; do
    if [[ -n "$PUBLIC_URL" ]]; then
      candidate="$PUBLIC_URL"
    elif [[ -n "${ZHULANG_PUBLIC_URL:-}" ]] && is_custom_https_url "$ZHULANG_PUBLIC_URL"; then
      candidate="$ZHULANG_PUBLIC_URL"
    else
      detected="$(detect_cpolar_url)"
      candidate="$detected"
    fi
    if [[ -n "$candidate" ]] && curl -fsS --max-time 8 "$candidate/" >/dev/null 2>&1; then
      [[ -n "$PUBLIC_URL" ]] || PUBLIC_URL="$candidate"
      ok "cpolar 隧道已就绪: $candidate"
      return 0
    fi
    sleep 2
    i=$((i + 2))
  done
  err "cpolar 已启动，但 45 秒内未取得可访问的 HTTPS 域名"
  err "请运行: bash scripts/cpolar-service.sh logs"
  exit 1
}

resolve_public_url() {
  ensure_env_file
  load_env

  local detected="" previous_url="${ZHULANG_PUBLIC_URL:-}"
  detected="$(detect_cpolar_url)"

  if [[ -z "$PUBLIC_URL" && -n "$previous_url" ]] && is_custom_https_url "$previous_url"; then
    PUBLIC_URL="$previous_url"
    ok "保留已配置的自定义公网地址: $PUBLIC_URL"
  elif [[ -z "$PUBLIC_URL" && -n "$detected" ]]; then
    PUBLIC_URL="$detected"
    ok "检测到当前 cpolar 公网地址: $PUBLIC_URL"
  fi

  if [[ -z "$PUBLIC_URL" && "$ENSURE_CPOLAR" == true ]]; then
    err "未检测到本次可访问的 cpolar HTTPS 域名，拒绝复用可能过期的旧域名"
    exit 1
  elif [[ -z "$PUBLIC_URL" ]]; then
    PUBLIC_URL="${ZHULANG_PUBLIC_URL:-http://localhost:${ZHULANG_NGINX_PORT}}"
  fi

  PUBLIC_URL="$(trim_trailing_slash "$PUBLIC_URL")"
  if [[ ! "$PUBLIC_URL" =~ ^https?://[A-Za-z0-9._:-]+$ ]]; then
    err "公网地址格式不安全或不支持: $PUBLIC_URL"
    err "请使用类似 https://xxxx.r30.cpolar.top、https://xxxx.cpolar.cn 或 http://127.0.0.1:8090 的地址"
    exit 1
  fi

  local public_host
  public_host="$(public_host_from_url "$PUBLIC_URL")"
  set_env_value "ZHULANG_PUBLIC_URL" "$PUBLIC_URL"
  set_env_value "ZHULANG_PUBLIC_HOST" "$public_host"
  chmod 600 "$ENV_FILE"
  load_env
  [[ "$previous_url" != "$PUBLIC_URL" ]] && PUBLIC_URL_CHANGED=true
  ok "已写入公网配置: ZHULANG_PUBLIC_URL=$PUBLIC_URL"
}

verify_runtime_entrypoint() {
  [[ -f "$ROOT/backend/runtime/zhulang.jar" ]] || { err "缺少后端运行包，请移除 --skip-build"; exit 1; }
  [[ -f "$ROOT/frontend/dist/index.html" ]] || { err "缺少前端产物，请移除 --skip-build"; exit 1; }
  [[ "$(systemctl show -p LoadState --value zhulang-backend.service 2>/dev/null || true)" == "loaded" ]] \
    || { err "后端 systemd 服务未安装，请移除 --skip-runtime-install"; exit 1; }
  [[ -f /etc/nginx/conf.d/zhulang.conf ]] \
    || { err "Nginx 项目配置未安装，请移除 --skip-runtime-install"; exit 1; }
}

install_runtime_entrypoint() {
  info "刷新 systemd 后端服务与 Nginx 统一入口..."

  local service_tmp
  service_tmp="$(mktemp)"
  sed -e "s#__USER__#$(id -un)#g" -e "s#__ROOT__#${ROOT}#g" \
    "$ROOT/config/zhulang-backend.service" > "$service_tmp"
  sudo cp "$service_tmp" /etc/systemd/system/zhulang-backend.service
  rm -f "$service_tmp"
  sudo systemctl daemon-reload
  sudo systemctl enable zhulang-backend.service >/dev/null 2>&1

  if ! command -v nginx >/dev/null 2>&1; then
    info "未检测到 Nginx，开始安装..."
    sudo apt-get update -qq
    sudo DEBIAN_FRONTEND=noninteractive apt-get install -y -qq nginx
  fi

  sudo cp "$ROOT/config/nginx-zhulang.conf" /etc/nginx/conf.d/zhulang.conf
  sudo install -d -m 0755 /var/www/zhulang
  sudo find /var/www/zhulang -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +
  sudo cp -a "$ROOT/frontend/dist/." /var/www/zhulang/
  sudo chown -R www-data:www-data /var/www/zhulang
  sudo nginx -t
  sudo systemctl enable --now nginx >/dev/null 2>&1
  sudo systemctl reload nginx
  ok "统一入口已就绪: http://localhost:${ZHULANG_NGINX_PORT}"
}

restart_services() {
  info "重启后端与前端入口..."
  sudo systemctl restart zhulang-backend.service
  sudo systemctl enable --now nginx >/dev/null 2>&1
  sudo systemctl reload nginx
  ok "服务重启完成"
}

wait_for_url() {
  local url="$1"
  local label="$2"
  local max="${3:-60}"
  local i=0
  info "等待 ${label} 就绪: $url"
  while [[ "$i" -lt "$max" ]]; do
    if curl -fsS --max-time 5 "$url" >/dev/null 2>&1; then
      ok "${label} 已就绪"
      return 0
    fi
    sleep 2
    i=$((i + 2))
  done
  err "${label} 启动超时"
  exit 1
}

sync_qr_urls() {
  if [[ "$SYNC_QR" != true ]]; then
    warn "已跳过二维码 URL 同步"
    return 0
  fi

  if [[ -z "${DB_PASS:-}" ]]; then
    warn "DB_PASS 为空，跳过二维码 URL 同步"
    return 0
  fi

  info "同步二维码扫码 URL 到当前公网地址..."
  local table_exists token_column_exists before after sample
  table_exists="$(MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -Nse \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'equipment_qr_code';" 2>/dev/null || echo 0)"
  if [[ "$table_exists" != "1" ]]; then
    warn "equipment_qr_code 表尚不存在，跳过二维码 URL 同步"
    return 0
  fi

  token_column_exists="$(MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -Nse \
    "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'equipment_qr_code' AND column_name = 'qr_token';" 2>/dev/null || echo 0)"
  if [[ "$token_column_exists" != "1" ]]; then
    warn "equipment_qr_code.qr_token 字段不存在，跳过二维码 URL 同步"
    return 0
  fi

  before="$(MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -Nse \
    "SELECT COALESCE(SUM(qr_url NOT LIKE CONCAT('${PUBLIC_URL}', '%')), 0) FROM equipment_qr_code;" 2>/dev/null || echo "?")"
  MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -e \
    "UPDATE equipment_qr_code SET qr_url = CONCAT('${PUBLIC_URL}', '/equipment/scan/', qr_token) WHERE qr_token IS NOT NULL AND qr_token <> '';" >/dev/null
  after="$(MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -Nse \
    "SELECT COALESCE(SUM(qr_url NOT LIKE CONCAT('${PUBLIC_URL}', '%')), 0) FROM equipment_qr_code;" 2>/dev/null || echo "?")"
  sample="$(MYSQL_PWD="$DB_PASS" mysql -h"$DB_HOST" -P"$DB_PORT" -u"$DB_USER" "$DB_NAME" -Nse \
    "SELECT qr_url FROM equipment_qr_code ORDER BY id LIMIT 1;" 2>/dev/null || true)"

  ok "二维码 URL 同步完成：同步前待修正 ${before} 条，同步后剩余 ${after} 条"
  [[ -n "$sample" ]] && echo "  示例: $sample"
}

write_admin_doc() {
  if [[ "$WRITE_ADMIN_DOC" != true ]]; then
    warn "已跳过管理员账号文档写入"
    return 0
  fi

  mkdir -p "$ROOT/docs"
  local updated_at
  updated_at="$(date '+%Y-%m-%d %H:%M:%S %Z')"
  cat > "$ADMIN_DOC" <<EOF
# Root 管理员账号

> 内部部署文档。该文件按用户要求保存平台 root 管理员初始登录信息；公网正式运行前请及时修改密码，并控制仓库/服务器访问权限。
> 本文件由 \`scripts/one-click-deploy.sh\` 按当前 \`config/zhulang.env\` 自动维护。

| 项目 | 值 |
|---|---|
| 登录入口 | \`${PUBLIC_URL}/login?role=ADMIN\` |
| 管理员账号 | \`admin\` |
| 管理员密码 | \`${BOOTSTRAP_ADMIN_PASSWORD}\` |
| 管理员邮箱 | \`${BOOTSTRAP_ADMIN_EMAIL:-admin@example.com}\` |
| 身份入口 | 管理员 |
| 权限范围 | 系统管理、内容管理、装备二维码、活动、线路、财务、邮件配置等全部权限 |
| 更新时间 | ${updated_at} |

## 密码来源

后端启动时会读取：

\`\`\`env
BOOTSTRAP_ADMIN_PASSWORD=${BOOTSTRAP_ADMIN_PASSWORD}
BOOTSTRAP_ADMIN_EMAIL=${BOOTSTRAP_ADMIN_EMAIL:-admin@example.com}
\`\`\`

运行配置文件位置：

\`\`\`bash
config/zhulang.env
\`\`\`

如果修改了 \`BOOTSTRAP_ADMIN_PASSWORD\`，执行下面命令后，后端会在启动时把数据库中的 \`admin\` 密码同步为新值：

\`\`\`bash
bash scripts/start.sh normal
# 或
bash scripts/start.sh restart
\`\`\`

## 注意

- 登录时必须选择“管理员”身份入口，否则会提示身份不匹配。
- 不要把数据库密码、JWT 密钥、邮件授权码写进本文档。
- cpolar 免费域名变化后，请重新运行 \`bash scripts/start.sh restart\`，脚本会同步二维码 URL。
EOF
  chmod 600 "$ADMIN_DOC"
  ok "管理员账号文档已写入: $ADMIN_DOC"
}

verify_local() {
  info "验证本机统一入口..."
  wait_for_url "http://localhost:${ZHULANG_NGINX_PORT}/" "前端页面" 40
  wait_for_url "http://localhost:${ZHULANG_NGINX_PORT}/api/auth/registration-policy" "后端 API" 60
  curl -fsS --max-time 10 "http://localhost:${ZHULANG_NGINX_PORT}/api/auth/registration-policy" >/dev/null
  ok "本机 Nginx → 后端 API 验证通过"
}

verify_public() {
  info "验证公网入口与 CORS..."
  local headers status
  headers="$(mktemp)"
  status="$(curl -k -sS -o /dev/null -D "$headers" -w '%{http_code}' \
    -X OPTIONS "${PUBLIC_URL}/api/auth/register" \
    -H "Origin: ${PUBLIC_URL}" \
    -H 'Access-Control-Request-Method: POST' \
    -H 'Access-Control-Request-Headers: content-type,authorization' \
    --max-time 15 2>/dev/null || true)"

  if [[ "$status" == "200" ]] && grep -qi "access-control-allow-origin: ${PUBLIC_URL}" "$headers"; then
    ok "公网 CORS 验证通过: ${PUBLIC_URL}"
  else
    if [[ "$ENSURE_CPOLAR" == true ]]; then
      rm -f "$headers"
      err "公网 CORS 验证失败（HTTP ${status:-?}），不能宣告穿透部署成功"
      err "请检查 cpolar 当前域名与后端允许来源: ${PUBLIC_URL}"
      exit 1
    fi
    warn "公网 CORS 验证未通过或公网隧道暂不可达（HTTP ${status:-?}）"
    warn "如果使用 cpolar，请确认终端中的 Forwarding 地址就是: ${PUBLIC_URL}"
  fi
  rm -f "$headers"
}

main() {
  mkdir -p "$ROOT/logs"
  if command -v flock >/dev/null 2>&1; then
    exec 9>"$ROOT/logs/deploy.lock"
    flock -n 9 || { err "另一个部署/启动任务正在运行，请稍后再试"; exit 1; }
  fi

  ensure_env_file
  load_env
  if ! sudo -n true 2>/dev/null; then
    if [[ -t 0 ]]; then
      sudo -v || { err "sudo 验证失败"; exit 1; }
    else
      err "当前为非交互终端且 sudo 未缓存；请从 WSL 终端运行部署，或配置受限的 NOPASSWD 规则"
      exit 1
    fi
  fi

  if [[ "$INSTALL_DEPS" == true ]]; then
    bash "$ROOT/scripts/deploy.sh" install-deps
  fi

  bash "$ROOT/scripts/deploy.sh" init-db
  if [[ "$SKIP_BUILD" == true ]]; then
    ok "复用现有构建产物"
  elif [[ "$CLEAN_BUILD" == true ]]; then
    bash "$ROOT/scripts/deploy.sh" rebuild
  else
    bash "$ROOT/scripts/deploy.sh" build
  fi

  if [[ "$SKIP_RUNTIME_INSTALL" == true ]]; then
    verify_runtime_entrypoint
    ok "复用现有 systemd/Nginx 运行入口"
  else
    install_runtime_entrypoint
  fi
  # 先清理可能由 Debug 模式留下的手工 Java/Vite 进程，避免 systemd 重启时端口冲突。
  bash "$ROOT/scripts/deploy.sh" stop
  restart_services
  verify_local
  ensure_cpolar_tunnel
  resolve_public_url
  if [[ "$PUBLIC_URL_CHANGED" == true ]]; then
    info "公网域名发生变化，重启后端以刷新 CORS 与二维码基础地址..."
    sudo systemctl restart zhulang-backend.service
    wait_for_url "http://localhost:${ZHULANG_NGINX_PORT}/api/auth/registration-policy" "后端 API" 60
  fi
  sync_qr_urls
  write_admin_doc

  if [[ "$RUN_TEST" == true ]]; then
    info "运行 API 联调测试..."
    bash "$ROOT/scripts/test-api.sh"
  else
    warn "已跳过 API 联调测试"
  fi

  verify_public
  bash "$ROOT/scripts/deploy.sh" status

  echo ""
  echo "=========================================="
  echo "  一键部署完成"
  echo "=========================================="
  echo "  本机入口:  http://localhost:${ZHULANG_NGINX_PORT}"
  echo "  公网入口:  ${PUBLIC_URL}"
  echo "  管理员文档: docs/Root管理员账号.md"
  echo "  管理命令:  bash scripts/start.sh status|restart|logs"
  echo "=========================================="
}

main "$@"
