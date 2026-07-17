#!/usr/bin/env bash
# =============================================================================
# 逐浪一体化平台 · 一键部署脚本
# 用法: bash scripts/deploy.sh [命令] [选项]
# 服务在 IDE/终端关闭后仍可继续运行（后台 daemon + PID 文件管理）
# =============================================================================

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

# 加载环境配置
ENV_FILE="$ROOT/config/zhulang.env"
MAIL_ENV_FILE="$ROOT/config/mail.env"
random_secret() {
  if command -v openssl >/dev/null 2>&1; then openssl rand -hex "${1:-24}"
  else tr -dc 'A-Za-z0-9' </dev/urandom | head -c "$(( ${1:-24} * 2 ))"
  fi
}
if [[ ! -f "$ENV_FILE" ]]; then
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
  echo "[OK] 已生成私密配置: $ENV_FILE (权限 600)"
fi
[[ -f "$ENV_FILE" ]] && set -a && source "$ENV_FILE" && set +a
[[ -f "$MAIL_ENV_FILE" ]] && set -a && source "$MAIL_ENV_FILE" && set +a

# ---------- 配置 ----------
BACKEND_PORT="${BACKEND_PORT:-8080}"
FRONTEND_PORT="${FRONTEND_PORT:-5173}"
NGINX_PORT="${ZHULANG_NGINX_PORT:-8090}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-zhulang}"
DB_USER="${DB_USER:-zhulang}"
DB_PASS="${DB_PASS:?config/zhulang.env 中必须配置 DB_PASS}"

LOG_DIR="$ROOT/logs"
DATA_DIR="$ROOT/data"
PID_BACKEND="$LOG_DIR/backend.pid"
PID_FRONTEND="$LOG_DIR/frontend.pid"
LOG_BACKEND="$LOG_DIR/backend.log"
LOG_FRONTEND="$LOG_DIR/frontend.log"
BUILD_JAR="$ROOT/backend/target/zhulang-1.0.0-SNAPSHOT.jar"
RUNTIME_DIR="$ROOT/backend/runtime"
JAR="$RUNTIME_DIR/zhulang.jar"

# 颜色
RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; CYAN='\033[0;36m'; NC='\033[0m'
info()  { echo -e "${CYAN}==>${NC} $*"; }
ok()    { echo -e "${GREEN}[OK]${NC} $*"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $*"; }
err()   { echo -e "${RED}[ERR]${NC} $*" >&2; }

# ---------- 工具函数 ----------

ensure_dirs() {
  mkdir -p "$LOG_DIR" "$DATA_DIR/uploads" "$DATA_DIR/exports" "$DATA_DIR/archives" \
    "$ROOT/config" "$ROOT/data/pmail/config" "$RUNTIME_DIR"
}

ensure_writable_log() {
  local file="$1"
  if [[ -e "$file" && ! -w "$file" ]]; then
    warn "日志文件不属于当前 WSL 用户，正在修复权限: $file"
    sudo chown "$(id -u):$(id -g)" "$file"
  fi
  touch "$file"
  chmod 0644 "$file"
}

detect_public_ip() {
  local ip
  ip=$(curl -sf --max-time 3 ifconfig.me 2>/dev/null || curl -sf --max-time 3 icanhazip.com 2>/dev/null || true)
  if [[ -z "$ip" ]]; then
    ip=$(hostname -I 2>/dev/null | awk '{print $1}')
  fi
  echo "$ip"
}

save_env_config() {
  local pub_ip="${1:-$(detect_public_ip)}"
  ZHULANG_PUBLIC_HOST="${pub_ip}"
  ZHULANG_PUBLIC_URL="http://${pub_ip}:${NGINX_PORT}"
  sed -i "s#^ZHULANG_PUBLIC_URL=.*#ZHULANG_PUBLIC_URL=${ZHULANG_PUBLIC_URL}#" "$ENV_FILE"
  sed -i "s#^ZHULANG_PUBLIC_HOST=.*#ZHULANG_PUBLIC_HOST=${ZHULANG_PUBLIC_HOST}#" "$ENV_FILE"
  set -a; source "$ENV_FILE"; set +a
  ok "环境配置已保存: $ENV_FILE"
}

is_pid_running() {
  local pid_file="$1"
  [[ -f "$pid_file" ]] || return 1
  local pid
  pid=$(cat "$pid_file" 2>/dev/null) || return 1
  [[ -n "$pid" && "$pid" -gt 0 ]] || return 1
  kill -0 "$pid" 2>/dev/null
}

port_in_use() {
  local port="$1"
  if command -v ss >/dev/null 2>&1; then
    ss -tlnp 2>/dev/null | grep -q ":${port} "
  elif command -v lsof >/dev/null 2>&1; then
    lsof -i ":${port}" -sTCP:LISTEN >/dev/null 2>&1
  else
    return 1
  fi
}

get_port_pids() {
  local port="$1"
  if command -v lsof >/dev/null 2>&1; then
    lsof -ti ":${port}" -sTCP:LISTEN 2>/dev/null || true
  elif command -v fuser >/dev/null 2>&1; then
    fuser "${port}/tcp" 2>/dev/null | tr ' ' '\n' | grep -E '^[0-9]+$' || true
  fi
}

kill_port() {
  local port="$1"
  local pids
  pids=$(get_port_pids "$port")
  if [[ -z "$pids" ]]; then
    info "端口 ${port} 未被占用"
    return 0
  fi
  warn "杀死占用端口 ${port} 的进程: $pids"
  echo "$pids" | xargs -r kill -9 2>/dev/null || true
  sleep 1
}

http_ok() {
  local url="$1"
  curl -sf --max-time 5 "$url" >/dev/null 2>&1
}

wait_for_url() {
  local url="$1" label="$2" max="${3:-60}"
  info "等待 ${label} 就绪 (${url})..."
  local i=0
  while [[ $i -lt $max ]]; do
    if http_ok "$url"; then ok "${label} 已就绪"; return 0; fi
    sleep 2; i=$((i + 2))
  done
  err "${label} 启动超时"; return 1
}

# ---------- 依赖检查 ----------

check_cmd() {
  command -v "$1" >/dev/null 2>&1
}

check_native_cmd() {
  local path
  path="$(command -v "$1" 2>/dev/null || true)"
  [[ -n "$path" && "$path" != /mnt/* && "$path" != *.exe ]]
}

cmd_install_deps() {
  info "检查系统依赖..."
  local missing=()
  for cmd in java mvn node curl; do
    check_cmd "$cmd" || missing+=("$cmd")
  done
  # WSL 可能把 Windows npm 暴露到 PATH。它不能可靠处理 Linux/UNC 项目路径，
  # 因此必须明确要求原生 Linux npm。
  check_native_cmd npm || missing+=("npm")

  if ! check_cmd mysql && ! check_cmd mariadb; then
    missing+=("mariadb-server")
  fi
  if ! command -v fc-list >/dev/null 2>&1 || ! fc-list :lang=zh family 2>/dev/null | grep -qiE 'Noto|Source Han|WenQuanYi|YaHei|SimHei'; then
    missing+=("fonts-noto-cjk")
  fi

  if [[ ${#missing[@]} -eq 0 ]]; then
    ok "所有依赖已安装"
    java -version 2>&1 | head -1
    node -v; npm -v
    return 0
  fi

  warn "缺少依赖: ${missing[*]}"
  if [[ "$EUID" -ne 0 ]] && ! sudo -n true 2>/dev/null; then
    err "需要 sudo 权限安装依赖，请运行: sudo bash scripts/deploy.sh install-deps"
    exit 1
  fi

  info "安装依赖..."
    sudo -E apt-get update -qq
  local apt_pkgs=()
  for m in "${missing[@]}"; do
    case "$m" in
      java) apt_pkgs+=(openjdk-17-jdk) ;;
      mvn) apt_pkgs+=(maven) ;;
      node|npm) apt_pkgs+=(nodejs npm) ;;
      mariadb-server) apt_pkgs+=(mariadb-server mariadb-client) ;;
      fonts-noto-cjk) apt_pkgs+=(fontconfig fonts-noto-cjk) ;;
    esac
  done
  [[ ${#apt_pkgs[@]} -gt 0 ]] && sudo -E DEBIAN_FRONTEND=noninteractive apt-get install -y -qq "${apt_pkgs[@]}"
  ok "依赖安装完成"
}

# ---------- 数据库 ----------

cmd_init_db() {
  info "初始化 MariaDB/MySQL 数据库..."

  # 启动数据库服务
  if systemctl is-active mariadb >/dev/null 2>&1 || systemctl is-active mysql >/dev/null 2>&1; then
    ok "数据库服务已在运行"
  else
    info "启动数据库服务..."
    sudo systemctl start mariadb 2>/dev/null || sudo systemctl start mysql 2>/dev/null || {
      err "无法启动 MariaDB/MySQL，请先安装: sudo bash scripts/deploy.sh install-deps"
      exit 1
    }
    sudo systemctl enable mariadb 2>/dev/null || sudo systemctl enable mysql 2>/dev/null || true
    ok "数据库服务已启动"
  fi

  # 创建库和用户
  info "创建数据库 ${DB_NAME} 和用户 ${DB_USER}..."
  sudo mysql -e "
    CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    CREATE USER IF NOT EXISTS '${DB_USER}'@'localhost' IDENTIFIED BY '${DB_PASS}';
    GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'localhost';
    FLUSH PRIVILEGES;
  " 2>/dev/null || mysql -u root -e "
    CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    CREATE USER IF NOT EXISTS '${DB_USER}'@'localhost' IDENTIFIED BY '${DB_PASS}';
    GRANT ALL PRIVILEGES ON \`${DB_NAME}\`.* TO '${DB_USER}'@'localhost';
    FLUSH PRIVILEGES;
  "

  ok "数据库 ${DB_NAME} 和用户 ${DB_USER} 已就绪"
  info "表结构由 Flyway 在后端首次启动时自动迁移建表"
}

cmd_verify_db() {
  info "验证数据库表..."
  local count
  count=$(mysql -u "$DB_USER" -p"$DB_PASS" -N -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';" 2>/dev/null || echo "0")

  if [[ "$count" -ge 20 ]]; then
    ok "数据库已有 ${count} 张表"
    mysql -u "$DB_USER" -p"$DB_PASS" -e "SELECT COUNT(*) AS users FROM ${DB_NAME}.sys_user;" 2>/dev/null
    return 0
  fi

  warn "数据库表尚未创建（当前 ${count} 张），后端启动后 Flyway 将自动建表"
  return 1
}

cmd_reset_db() {
  warn "将删除并重建数据库 ${DB_NAME}（所有数据丢失）"
  read -rp "确认? [y/N] " confirm
  [[ "$confirm" == "y" || "$confirm" == "Y" ]] || { info "已取消"; return 0; }
  sudo mysql -e "DROP DATABASE IF EXISTS \`${DB_NAME}\`; CREATE DATABASE \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
  ok "数据库已重置，请 restart 后端以重新迁移"
}

# ---------- 构建 ----------

cmd_build() {
  info "构建后端..."
  cd "$ROOT/backend"
  local project_m2="$ROOT/../.m2/repository"
  if [[ -f "$project_m2/org/springframework/boot/spring-boot-starter-parent/3.2.5/spring-boot-starter-parent-3.2.5.pom" ]]; then
    mvn -q -o -Dmaven.repo.local="$project_m2" package -Dmaven.test.skip=true
  else
    mvn -q package -Dmaven.test.skip=true
  fi
  [[ -f "$BUILD_JAR" ]] || { err "后端 JAR 构建失败"; exit 1; }

  # 运行中的 JVM 不应读取会被 Maven 原地覆盖的 target JAR。
  # 先复制到同目录临时文件，再原子换入，旧进程会继续持有旧 inode。
  mkdir -p "$RUNTIME_DIR"
  install -m 0644 "$BUILD_JAR" "$JAR.next"
  mv -f "$JAR.next" "$JAR"
  ok "后端运行包: $JAR"

  info "构建前端..."
  cd "$ROOT/frontend"
  local npm_bin
  npm_bin="$(command -v npm 2>/dev/null || true)"
  if [[ ! -d node_modules ]]; then
    [[ -n "$npm_bin" && "$npm_bin" != /mnt/* ]] || { err "缺少 Linux npm，无法安装前端依赖"; exit 1; }
    npm ci --silent
  fi
  node node_modules/vue-tsc/bin/vue-tsc.js -b
  node node_modules/vite/bin/vite.js build
  ok "前端产物: $ROOT/frontend/dist/"
}

cmd_rebuild() {
  info "清理旧构建产物并重新构建..."
  rm -rf "$ROOT/backend/target" "$ROOT/frontend/dist"
  rm -f "$ROOT/frontend"/*.tsbuildinfo
  cmd_build
  ok "前后端已完成干净重建"
}

# ---------- 服务启停 ----------

systemd_backend_installed() {
  [[ "$(systemctl show -p LoadState --value zhulang-backend.service 2>/dev/null || true)" == "loaded" ]]
}

stop_backend() {
  if systemd_backend_installed; then
    sudo systemctl stop zhulang-backend.service 2>/dev/null || true
  fi
  if is_pid_running "$PID_BACKEND"; then
    local pid; pid=$(cat "$PID_BACKEND")
    info "停止后端 (PID $pid)..."
    kill "$pid" 2>/dev/null || true
    sleep 2
    kill -9 "$pid" 2>/dev/null || true
  fi
  pkill -f "zhulang-1.0.0-SNAPSHOT.jar" 2>/dev/null || true
  rm -f "$PID_BACKEND"
}

stop_frontend() {
  if is_pid_running "$PID_FRONTEND"; then
    local pid; pid=$(cat "$PID_FRONTEND")
    info "停止前端 (PID $pid)..."
    kill "$pid" 2>/dev/null || true
    sleep 1
    kill -9 "$pid" 2>/dev/null || true
  fi
  pkill -f "vite.*${FRONTEND_PORT}" 2>/dev/null || true
  pkill -f "vite preview.*${FRONTEND_PORT}" 2>/dev/null || true
  rm -f "$PID_FRONTEND"
}

start_backend() {
  local mode="${1:-prod}"
  stop_backend

  if port_in_use "$BACKEND_PORT"; then
    warn "端口 ${BACKEND_PORT} 被占用，尝试释放..."
    kill_port "$BACKEND_PORT"
  fi

  [[ -f "$JAR" ]] || { info "JAR 不存在，开始构建..."; cmd_build; }

  cd "$ROOT/backend"
  # 低流量站点限制 JVM 可见 CPU 与预留堆，避免 WSL 按宿主机全部核心创建大量 GC/JIT 线程。
  local java_opts="-Xms128m -Xmx384m -XX:ActiveProcessorCount=2 -XX:MaxMetaspaceSize=192m -XX:+ExitOnOutOfMemoryError -Djava.awt.headless=true"
  local spring_opts=""

  if [[ "$mode" == "debug" ]]; then
    # JDWP 可执行任意调试代码，只允许 WSL 本机访问，绝不能绑定 0.0.0.0。
    java_opts="$java_opts -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005"
    spring_opts="-Dlogging.level.cn.shu.zhulang=DEBUG -Dmybatis-plus.configuration.log-impl=org.apache.ibatis.logging.stdout.StdOutImpl"
    info "Debug 模式: JDWP 端口 5005"
  fi

  if [[ "$mode" == "prod" ]] && systemd_backend_installed; then
    info "通过 systemd 启动后端 (端口 ${BACKEND_PORT})..."
    sudo systemctl restart zhulang-backend.service
    local pid
    pid="$(systemctl show -p MainPID --value zhulang-backend.service)"
    echo "$pid" > "$PID_BACKEND"
    ok "后端 systemd PID: $pid, 日志: $LOG_BACKEND"
    wait_for_url "http://localhost:${BACKEND_PORT}/api/cms/public/home" "后端 API" 90
    return 0
  fi

  info "后台启动后端 (端口 ${BACKEND_PORT})..."
  ensure_writable_log "$LOG_BACKEND"
  export ZHULANG_PUBLIC_URL="${ZHULANG_PUBLIC_URL:-http://localhost:${FRONTEND_PORT}}"
  [[ -f "$MAIL_ENV_FILE" ]] && set -a && source "$MAIL_ENV_FILE" && set +a
  nohup env DEBUG=false ZHULANG_PUBLIC_URL="$ZHULANG_PUBLIC_URL" \
    ZHULANG_PUBLIC_HOST="${ZHULANG_PUBLIC_HOST:-}" \
    java $java_opts $spring_opts -jar "$JAR" \
    >> "$LOG_BACKEND" 2>&1 &
  local pid=$!
  echo "$pid" > "$PID_BACKEND"
  disown "$pid" 2>/dev/null || true
  ok "后端 PID: $pid, 日志: $LOG_BACKEND"

  wait_for_url "http://localhost:${BACKEND_PORT}/api/cms/public/home" "后端 API" 90
}

start_frontend() {
  local mode="${1:-dev}"
  stop_frontend

  if port_in_use "$FRONTEND_PORT"; then
    warn "端口 ${FRONTEND_PORT} 被占用，尝试释放..."
    kill_port "$FRONTEND_PORT"
  fi

  cd "$ROOT/frontend"
  if [[ ! -d node_modules ]]; then
    local npm_bin; npm_bin="$(command -v npm 2>/dev/null || true)"
    [[ -n "$npm_bin" && "$npm_bin" != /mnt/* ]] || { err "缺少 Linux npm，无法安装前端依赖"; exit 1; }
    info "安装前端依赖..."; npm ci --silent
  fi

  if [[ "$mode" == "prod" && -f /etc/nginx/conf.d/zhulang.conf ]] && command -v nginx >/dev/null 2>&1; then
    [[ -d dist ]] || { info "dist 不存在，开始构建..."; cmd_build; }
    info "同步前端生产资源并启动 Nginx..."
    sudo install -d -m 0755 /var/www/zhulang
    sudo find /var/www/zhulang -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +
    sudo cp -a "$ROOT/frontend/dist/." /var/www/zhulang/
    sudo chown -R www-data:www-data /var/www/zhulang
    sudo nginx -t
    sudo systemctl enable --now nginx >/dev/null 2>&1
    sudo systemctl reload nginx
    ok "前端已由 Nginx 托管: http://localhost:${NGINX_PORT}"
    wait_for_url "http://localhost:${NGINX_PORT}/" "前端" 30
    return 0
  fi

  info "后台启动前端 (端口 ${FRONTEND_PORT}, 模式: ${mode})..."
  ensure_writable_log "$LOG_FRONTEND"
  if [[ "$mode" == "prod" ]]; then
    [[ -d dist ]] || { info "dist 不存在，开始构建..."; npm run build; }
    nohup node node_modules/vite/bin/vite.js preview --host 0.0.0.0 --port "$FRONTEND_PORT" \
      >> "$LOG_FRONTEND" 2>&1 &
  else
    nohup node node_modules/vite/bin/vite.js --host 0.0.0.0 --port "$FRONTEND_PORT" >> "$LOG_FRONTEND" 2>&1 &
  fi
  local pid=$!
  echo "$pid" > "$PID_FRONTEND"
  disown "$pid" 2>/dev/null || true
  ok "前端 PID: $pid, 日志: $LOG_FRONTEND"

  wait_for_url "http://localhost:${FRONTEND_PORT}/" "前端" 30
}

cmd_start() {
  local mode="${1:-prod}"
  ensure_dirs
  cmd_init_db

  if [[ "$mode" == "debug" ]]; then
    start_backend debug
    start_frontend dev
  elif [[ "$mode" == "prod" ]]; then
    start_backend prod
    start_frontend prod
  else
    start_backend prod
    start_frontend dev
  fi

  cmd_verify_db || true
  cmd_status
  print_access_info "$mode"
}

cmd_stop() {
  info "停止逐浪后端与 Vite 进程..."
  stop_frontend
  stop_backend
  ok "后端与 Vite 已停止（共享 Nginx/MariaDB 不受影响）"
}

start_mail() {
  if ! command -v docker &>/dev/null; then
    warn "Docker 未安装，跳过 PMail 启动。运行: bash scripts/setup-mail-server.sh"
    return 0
  fi
  mkdir -p "$ROOT/data/pmail/config"
  if sudo docker compose -f "$ROOT/config/docker-compose.mail.yml" up -d 2>/dev/null; then
    ok "PMail 邮服已启动 (Web: http://$(detect_public_ip):8081)"
  else
    warn "PMail 启动失败，请运行: bash scripts/setup-mail-server.sh"
  fi
}

stop_mail() {
  command -v docker &>/dev/null || return 0
  sudo docker compose -f "$ROOT/config/docker-compose.mail.yml" down 2>/dev/null || true
}

cmd_mail_start() {
  bash "$ROOT/scripts/setup-mail-server.sh"
}

cmd_mail_stop() {
  info "停止 PMail 邮服..."
  stop_mail
  ok "PMail 已停止"
}

cmd_restart() {
  local mode="${1:-}"
  info "重启逐浪平台..."
  cmd_stop
  sleep 2
  if [[ -n "$mode" ]]; then
    cmd_start "$mode"
  else
    cmd_start prod
  fi
}

cmd_kill_ports() {
  info "释放端口 ${BACKEND_PORT}, ${FRONTEND_PORT}..."
  stop_backend
  stop_frontend
  kill_port "$BACKEND_PORT"
  kill_port "$FRONTEND_PORT"
  ok "端口已释放"
}

cmd_status() {
  echo ""
  echo "=========================================="
  echo "  逐浪平台服务状态"
  echo "=========================================="

  # 数据库
  if systemctl is-active mariadb >/dev/null 2>&1 || systemctl is-active mysql >/dev/null 2>&1; then
    echo -e "  数据库:     ${GREEN}运行中${NC} (${DB_HOST}:${DB_PORT}/${DB_NAME})"
  else
    echo -e "  数据库:     ${RED}未运行${NC}"
  fi

  # 后端
  local bp=""
  if systemd_backend_installed && systemctl is-active zhulang-backend.service >/dev/null 2>&1; then
    bp="$(systemctl show -p MainPID --value zhulang-backend.service 2>/dev/null || true)"
    [[ -n "$bp" && "$bp" != "0" ]] && echo "$bp" > "$PID_BACKEND"
  elif is_pid_running "$PID_BACKEND"; then
    bp=$(cat "$PID_BACKEND")
  fi
  if [[ -n "$bp" && "$bp" != "0" ]] && kill -0 "$bp" 2>/dev/null; then
    if http_ok "http://localhost:${BACKEND_PORT}/api/cms/public/home"; then
      echo -e "  后端 API:   ${GREEN}运行中${NC} (PID $bp, :${BACKEND_PORT})"
    else
      echo -e "  后端 API:   ${YELLOW}启动中${NC} (PID $bp, :${BACKEND_PORT})"
    fi
  else
    echo -e "  后端 API:   ${RED}未运行${NC} (:${BACKEND_PORT})"
  fi

  # 生产入口
  if [[ -f /etc/nginx/conf.d/zhulang.conf ]] && systemctl is-active nginx >/dev/null 2>&1; then
    if http_ok "http://localhost:${NGINX_PORT}/"; then
      echo -e "  生产入口:   ${GREEN}运行中${NC} (Nginx :${NGINX_PORT})"
    else
      echo -e "  生产入口:   ${YELLOW}Nginx 已启动但页面不可用${NC} (:${NGINX_PORT})"
    fi
  else
    echo -e "  生产入口:   ${RED}未运行${NC} (:${NGINX_PORT})"
  fi

  # Debug/Vite 入口和生产 Nginx 可以同时存在，必须分别展示。
  if is_pid_running "$PID_FRONTEND"; then
    local fp; fp=$(cat "$PID_FRONTEND")
    if http_ok "http://localhost:${FRONTEND_PORT}/"; then
      echo -e "  Debug 前端: ${GREEN}运行中${NC} (PID $fp, :${FRONTEND_PORT})"
    else
      echo -e "  Debug 前端: ${YELLOW}启动中${NC} (PID $fp, :${FRONTEND_PORT})"
    fi
  fi

  # 表数量
  local tbl_count
  tbl_count=$(mysql -u "$DB_USER" -p"$DB_PASS" -N -e \
    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}';" 2>/dev/null || echo "?")
  echo "  数据表:     ${tbl_count} 张"
  echo "=========================================="
  echo ""
}

print_access_info() {
  local mode="${1:-prod}"
  local pub="${ZHULANG_PUBLIC_URL:-http://localhost:${FRONTEND_PORT}}"
  if [[ "$mode" == "debug" ]]; then
    echo "  Debug 前端: http://localhost:${FRONTEND_PORT}"
    echo "  JDWP 调试:  localhost:5005"
  elif [[ -f /etc/nginx/conf.d/zhulang.conf ]]; then
    echo "  本机前端:  http://localhost:${NGINX_PORT}"
  else
    echo "  本机前端:  http://localhost:${FRONTEND_PORT}"
  fi
  echo "  本机后端:  http://localhost:${BACKEND_PORT}/api"
  if [[ -n "${ZHULANG_PUBLIC_HOST:-}" ]]; then
    echo "  外网访问:  ${pub}"
  fi
  echo "  管理员: admin（初始密码保存在权限为 600 的 config/zhulang.env）"
  echo ""
  echo "  日志:  tail -f logs/backend.log"
  echo "         tail -f logs/frontend.log"
  echo ""
  echo "  管理:  bash scripts/start.sh status|stop|restart|debug"
  echo "=========================================="
}

cmd_setup_external() {
  info "配置外网访问..."
  local pub_ip
  pub_ip="${1:-$(detect_public_ip)}"
  [[ -n "$pub_ip" ]] || { err "无法检测公网 IP"; exit 1; }
  ok "使用访问主机: $pub_ip"
  save_env_config "$pub_ip"

  # 安装 systemd 后端服务（模板中的用户和项目路径在本机渲染）
  info "安装 systemd 后端服务..."
  local service_tmp
  service_tmp="$(mktemp)"
  sed -e "s#__USER__#$(id -un)#g" -e "s#__ROOT__#${ROOT}#g" \
    "$ROOT/config/zhulang-backend.service" > "$service_tmp"
  sudo cp "$service_tmp" /etc/systemd/system/zhulang-backend.service
  rm -f "$service_tmp"
  sudo systemctl daemon-reload
  sudo systemctl enable zhulang-backend.service >/dev/null 2>&1
  ok "systemd 服务已安装，后端将自动重启和开机启动"

  # 安装 nginx 配置
  if command -v nginx >/dev/null 2>&1; then
    info "配置 Nginx 反向代理 (端口 ${NGINX_PORT})..."
    sudo cp "$ROOT/config/nginx-zhulang.conf" /etc/nginx/conf.d/zhulang.conf
    sudo nginx -t && sudo systemctl reload nginx
    ok "Nginx 已配置: 0.0.0.0:${NGINX_PORT} → 静态前端 + 后端:${BACKEND_PORT}"
  else
    warn "未安装 nginx，将直接开放端口 ${FRONTEND_PORT}"
    sudo apt-get install -y -qq nginx 2>/dev/null || true
    if command -v nginx >/dev/null 2>&1; then
      sudo cp "$ROOT/config/nginx-zhulang.conf" /etc/nginx/conf.d/zhulang.conf
      sudo nginx -t && sudo systemctl reload nginx
    fi
  fi

  sudo install -d -m 0755 /var/www/zhulang
  sudo find /var/www/zhulang -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +
  sudo cp -a "$ROOT/frontend/dist/." /var/www/zhulang/
  sudo chown -R www-data:www-data /var/www/zhulang

  # 开放防火墙
  info "开放防火墙端口 ${NGINX_PORT}..."
  if command -v ufw >/dev/null 2>&1; then
    sudo ufw allow "${NGINX_PORT}/tcp" 2>/dev/null || true
    ok "防火墙已开放 ${NGINX_PORT}（后端和开发端口不对公网暴露）"
  else
    warn "未检测到 ufw，请手动在云服务商安全组开放端口 ${NGINX_PORT}"
  fi

  echo ""
  echo "=========================================="
  echo "  统一访问地址: http://${pub_ip}:${NGINX_PORT}"
  echo "=========================================="
  echo ""
  warn "云服务器还需在控制台「安全组」中开放 TCP ${NGINX_PORT} 端口"
}

cmd_logs() {
  local target="${1:-all}"
  case "$target" in
    backend|b)
      if systemd_backend_installed; then
        sudo journalctl -u zhulang-backend.service -f
      else
        tail -f "$LOG_BACKEND"
      fi
      ;;
    frontend|f) tail -f "$LOG_FRONTEND" ;;
    *)
      if systemd_backend_installed; then
        sudo journalctl -u zhulang-backend.service -n 100 --no-pager
        [[ -f "$LOG_FRONTEND" ]] && tail -f "$LOG_FRONTEND" || sudo journalctl -u zhulang-backend.service -f
      else
        tail -f "$LOG_BACKEND" "$LOG_FRONTEND"
      fi
      ;;
  esac
}

cmd_test() {
  bash "$ROOT/scripts/test-api.sh"
}

cmd_init() {
  info "完整初始化（依赖 → 数据库 → 构建 → 外网配置 → 启动 → 测试）..."
  cmd_install_deps
  cmd_init_db
  cmd_build
  cmd_setup_external
  cmd_restart prod
  sleep 3
  cmd_test
  ok "初始化完成！外网访问: ${ZHULANG_PUBLIC_URL}"
}

usage() {
  cat <<EOF

逐浪一体化平台 · 一键部署脚本

用法: bash scripts/deploy.sh <命令> [选项]

命令:
  init          完整初始化（安装依赖 + 建库 + 构建 + 启动 + 测试）
  start         后台启动全部服务（IDE 关闭后仍运行）          [默认]
  stop          停止后端与 Vite（保留共享 Nginx/MariaDB）
  restart       重启全部服务
  debug         Debug 模式启动（JDWP 仅 127.0.0.1:5005 + 详细日志）
  status        查看服务运行状态
  kill-ports    杀死占用 8080/5173 端口的进程
  init-db       安装/启动 MariaDB 并创建数据库
  setup-external [公网IP或域名]  配置 Nginx 外网入口 + 防火墙
  verify-db     验证数据库表是否已创建
  reset-db      重置数据库（危险操作，需确认）
  db-export     一键导出数据库归档（gzip，保留最近10份）
  db-import     从归档文件恢复数据库
  build         构建前后端
  rebuild       清理 target/dist 后重新构建
  install-deps  安装系统依赖 (Java/Maven/Node/MariaDB)
  logs [b|f]    查看日志 (backend/frontend/all)
  test          运行 API 联调测试
  mail-start    部署/启动 PMail 自建邮服
  mail-stop     停止 PMail 邮服

示例:
  bash scripts/deploy.sh init          # 首次部署
  bash scripts/deploy.sh start         # 后台启动
  bash scripts/deploy.sh debug         # Debug 模式
  bash scripts/deploy.sh restart       # 重启
  bash scripts/deploy.sh kill-ports    # 释放端口
  bash scripts/deploy.sh status        # 查看状态
  bash scripts/deploy.sh rebuild       # 干净重建
  bash scripts/deploy.sh db-export     # 导出数据库归档
  bash scripts/deploy.sh db-import data/archives/zhulang_xxx.sql.gz

环境变量:
  BACKEND_PORT=8080  FRONTEND_PORT=5173
  私密参数位于 config/zhulang.env（首次运行自动生成，禁止提交 Git）

EOF
}

# ---------- 主入口 ----------

main() {
  local cmd="${1:-start}"
  shift || true

  case "$cmd" in
    init)         cmd_init ;;
    start|up)     cmd_start prod ;;
    stop|down)    cmd_stop ;;
    restart)      cmd_restart "${1:-prod}" ;;
    debug|dev)    cmd_start debug ;;
    status|ps)    ensure_dirs; cmd_status ;;
    kill-ports|kill) cmd_kill_ports ;;
  init-db|db)   cmd_init_db ;;
  setup-external|external) cmd_setup_external "${1:-}" ;;
  verify-db)    cmd_verify_db ;;
    reset-db)     cmd_reset_db ;;
    db-export)    bash "$ROOT/scripts/db-export.sh" "${1:-}" ;;
    db-import)    bash "$ROOT/scripts/db-import.sh" "${1:?请指定归档文件}" ;;
    build)        cmd_build ;;
    rebuild|clean-build) cmd_rebuild ;;
    install-deps) cmd_install_deps ;;
    logs)         cmd_logs "${1:-all}" ;;
    test)         cmd_test ;;
    mail-start)   cmd_mail_start ;;
    mail-stop)    cmd_mail_stop ;;
    help|-h|--help) usage ;;
    *) err "未知命令: $cmd"; usage; exit 1 ;;
  esac
}

main "$@"
