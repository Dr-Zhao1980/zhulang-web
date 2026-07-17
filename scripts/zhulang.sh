#!/usr/bin/env bash
# =============================================================================
# 逐浪平台 · WSL 一键控制台
#
# 无参数 + 交互终端：显示菜单
# 带子命令：适合脚本、CI 或熟悉命令行的用户
# =============================================================================

set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEPLOY="$ROOT/scripts/deploy.sh"
ONE_CLICK="$ROOT/scripts/one-click-deploy.sh"
CPOLAR="$ROOT/scripts/cpolar-service.sh"
ENV_FILE="$ROOT/config/zhulang.env"
LOG_DIR="$ROOT/logs"

DRY_RUN=false
INSTALL_DEPS=false
SKIP_TEST=false
FORCE_TEST=false
SKIP_QR_SYNC=false
FOLLOW_LOGS=false
TAIL_LINES=120
PUBLIC_URL=""
SHOW_HELP=false

if [[ -t 1 ]]; then
  RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; CYAN='\033[0;36m'; BOLD='\033[1m'; NC='\033[0m'
else
  RED=''; GREEN=''; YELLOW=''; CYAN=''; BOLD=''; NC=''
fi

info() { printf '%b==>%b %s\n' "$CYAN" "$NC" "$*"; }
ok() { printf '%b[OK]%b %s\n' "$GREEN" "$NC" "$*"; }
warn() { printf '%b[WARN]%b %s\n' "$YELLOW" "$NC" "$*"; }
fail() { printf '%b[ERR]%b %s\n' "$RED" "$NC" "$*" >&2; return 0; }

print_command() {
  printf '%b[DRY-RUN]%b' "$YELLOW" "$NC"
  printf ' %q' "$@"
  printf '\n'
}

invoke() {
  if [[ "$DRY_RUN" == true ]]; then
    print_command "$@"
  else
    "$@"
  fi
}

is_wsl() {
  grep -qiE '(microsoft|wsl)' /proc/sys/kernel/osrelease /proc/version 2>/dev/null
}

has_systemd() {
  [[ "$(ps -p 1 -o comm= 2>/dev/null | tr -d ' ')" == "systemd" ]]
}

require_wsl_systemd() {
  if ! is_wsl; then
    warn "当前环境未识别为 WSL；脚本仍可在 Ubuntu/systemd 上运行"
  fi
  if ! has_systemd; then
    cat >&2 <<'EOF'
[ERR] 当前 WSL 未启用 systemd，无法管理后端、Nginx 和 cpolar。

请在 /etc/wsl.conf 中加入：
  [boot]
  systemd=true

然后在 Windows PowerShell 执行：
  wsl --shutdown

重新进入 WSL 后再运行本脚本。
EOF
    return 1
  fi
}

require_sudo() {
  [[ "$DRY_RUN" == true ]] && return 0
  sudo -n true 2>/dev/null && return 0
  if [[ -t 0 ]]; then
    sudo -v && return 0
    fail "sudo 验证失败，无法管理 systemd、Nginx、MariaDB 和 cpolar"
  else
    fail "当前为非交互终端且 sudo 未缓存；请在 WSL 终端运行，或为自动化配置受限的 NOPASSWD 规则"
  fi
  return 1
}

native_command_path() {
  local path
  path="$(command -v "$1" 2>/dev/null || true)"
  [[ -n "$path" && "$path" != /mnt/* && "$path" != *.exe ]] && printf '%s' "$path"
}

env_value() {
  local key="$1"
  [[ -f "$ENV_FILE" ]] || return 0
  sed -n "s/^${key}=//p" "$ENV_FILE" | tail -n 1
}

http_status() {
  local status
  status="$(curl -k -sS -o /dev/null -w '%{http_code}' --max-time "${2:-8}" "$1" 2>/dev/null || true)"
  [[ "$status" =~ ^[0-9]{3}$ ]] || status="000"
  printf '%s' "$status"
}

validate_public_url() {
  [[ -n "$PUBLIC_URL" ]] || return 0
  while [[ "$PUBLIC_URL" == */ ]]; do PUBLIC_URL="${PUBLIC_URL%/}"; done
  if [[ ! "$PUBLIC_URL" =~ ^https://[A-Za-z0-9._:-]+$ ]]; then
    fail "公网地址格式不安全或不支持: $PUBLIC_URL"
    fail "统一控制台的 --public-url 必须是 HTTPS 公网地址"
    return 2
  fi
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
  if [[ -z "$detected" ]] && sudo -n true 2>/dev/null; then
    detected="$(sudo -n journalctl -u cpolar.service --since "$active_since" -n 2000 --no-pager 2>/dev/null \
      | grep -oE 'https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)' | tail -n 1 || true)"
  fi
  printf '%s' "$detected"
}

runtime_ready() {
  [[ -f "$ROOT/backend/runtime/zhulang.jar" ]] \
    && [[ -f "$ROOT/frontend/dist/index.html" ]] \
    && [[ -f /etc/nginx/conf.d/zhulang.conf ]] \
    && [[ "$(systemctl show -p LoadState --value zhulang-backend.service 2>/dev/null || true)" == "loaded" ]]
}

cpolar_configured() {
  command -v cpolar >/dev/null 2>&1 && [[ -f /usr/local/etc/cpolar/cpolar.yml ]]
}

is_generated_cpolar_url() {
  [[ "$1" =~ ^https://[A-Za-z0-9.-]+\.(cpolar\.top|cpolar\.cn)$ ]]
}

is_custom_https_url() {
  [[ "$1" == https://* ]] && ! is_generated_cpolar_url "$1"
}

show_urls() {
  local nginx_port backend_port frontend_port configured detected status detected_status label
  nginx_port="$(env_value ZHULANG_NGINX_PORT)"; nginx_port="${nginx_port:-8090}"
  backend_port="$(env_value BACKEND_PORT)"; backend_port="${backend_port:-8080}"
  frontend_port="$(env_value FRONTEND_PORT)"; frontend_port="${frontend_port:-5173}"
  configured="$(env_value ZHULANG_PUBLIC_URL)"
  detected="$(detect_cpolar_url)"

  echo ""
  printf '%b%s%b\n' "$BOLD" "访问地址" "$NC"
  printf '  生产网站:  http://localhost:%s  [HTTP %s]\n' "$nginx_port" "$(http_status "http://localhost:${nginx_port}/" 3)"
  printf '  后端 API:  http://localhost:%s/api  [HTTP %s]\n' "$backend_port" "$(http_status "http://localhost:${backend_port}/api/auth/registration-policy" 3)"
  if ss -tln 2>/dev/null | grep -q ":${frontend_port} "; then
    printf '  Debug 前端: http://localhost:%s  [HTTP %s]\n' "$frontend_port" "$(http_status "http://localhost:${frontend_port}/" 3)"
  fi

  if [[ -n "$configured" ]] && is_custom_https_url "$configured"; then
    status="$(http_status "$configured/" 8)"
    if [[ "$status" =~ ^[23] ]]; then label="已验证"; else label="不可达"; fi
    printf '  公网域名:  %s  [HTTP %s，自定义域名，%s]\n' "$configured" "$status" "$label"
    if [[ -n "$detected" && "$detected" != "$configured" ]]; then
      detected_status="$(http_status "$detected/" 8)"
      printf '  cpolar 自动域名: %s  [HTTP %s]\n' "$detected" "$detected_status"
    elif ! systemctl is-active --quiet cpolar.service 2>/dev/null; then
      printf '  cpolar 状态: 未运行\n'
    fi
  elif [[ -n "$detected" ]]; then
    status="$(http_status "$detected/" 8)"
    if [[ "$status" =~ ^[23] ]]; then label="已验证"; else label="不可达/可能已过期"; fi
    if [[ -n "$configured" && "$configured" != "$detected" ]]; then
      label+="；与应用配置不一致，请运行 start.sh restart"
    fi
    printf '  公网域名:  %s  [HTTP %s，%s]\n' "$detected" "$status" "$label"
  elif [[ -n "$configured" ]] && systemctl is-active --quiet cpolar.service 2>/dev/null; then
    printf '  公网域名:  %s  [未从当前 cpolar 服务确认]\n' "$configured"
  elif [[ -n "$configured" ]]; then
    printf '  公网域名:  %s  [上次配置；cpolar 未运行]\n' "$configured"
  else
    printf '  公网域名:  未检测到（请先运行 tunnel install 或 deploy）\n'
  fi
  echo ""
}

health_check() {
  local failed=0 url status configured detected
  for url in \
    "http://localhost:8090/" \
    "http://localhost:8090/api/auth/registration-policy" \
    "http://localhost:8090/equipment/member/scanner"; do
    status="$(http_status "$url" 5)"
    if [[ "$status" == "200" ]]; then ok "$url -> HTTP 200"; else warn "$url -> HTTP $status"; failed=$((failed + 1)); fi
  done

  configured="$(env_value ZHULANG_PUBLIC_URL)"
  detected="$(detect_cpolar_url)"
  if [[ -n "$configured" ]] && is_custom_https_url "$configured"; then
    url="$configured"
  else
    url="$detected"
  fi
  if [[ -n "$url" ]]; then
    status="$(http_status "$url/" 10)"
    if [[ "$status" == "200" ]]; then ok "$url -> HTTP 200"; else warn "$url -> HTTP $status"; failed=$((failed + 1)); fi
  else
    warn "未检测到当前 cpolar HTTPS 域名"
    failed=$((failed + 1))
  fi
  [[ "$failed" -eq 0 ]] || return 1
}

one_click_args() {
  local profile="$1"
  local -a args=(bash "$ONE_CLICK" --with-cpolar)

  [[ -n "$PUBLIC_URL" ]] && args+=(--public-url "$PUBLIC_URL")
  [[ "$INSTALL_DEPS" == true ]] && args+=(--install-deps)
  [[ "$SKIP_QR_SYNC" == true ]] && args+=(--skip-qr-sync)

  case "$profile" in
    normal|restart)
      if runtime_ready; then args+=(--skip-build --skip-runtime-install); fi
      [[ "$FORCE_TEST" == true ]] || args+=(--skip-test)
      ;;
    deploy)
      [[ "$SKIP_TEST" == true ]] && args+=(--skip-test)
      ;;
    rebuild)
      args+=(--clean-build)
      [[ "$SKIP_TEST" == true ]] && args+=(--skip-test)
      ;;
  esac

  invoke "${args[@]}"
}

run_production() {
  local profile="$1"
  if [[ "$DRY_RUN" != true ]]; then
    require_wsl_systemd || return $?
    require_sudo || return $?
  fi
  if [[ "$DRY_RUN" != true ]] && ! cpolar_configured; then
    cat >&2 <<'EOF'
[ERR] cpolar 尚未完成安装或认证。
请先安装 cpolar，并执行 cpolar authtoken；然后运行：
  bash scripts/start.sh tunnel install

如果只需本机调试，可运行：
  bash scripts/start.sh local
EOF
    return 1
  fi

  case "$profile" in
    normal) info "普通模式：快速启动生产服务与 cpolar；已有产物时不重新构建" ;;
    restart) info "重启模式：复用现有构建，重启生产服务并刷新公网域名" ;;
    deploy) info "部署模式：构建、部署、启动 cpolar、同步二维码并验收" ;;
    rebuild) info "重建模式：清理旧产物后重新构建、部署与验收" ;;
  esac
  one_click_args "$profile" || return $?
  [[ "$DRY_RUN" == true ]] || show_urls || return $?
}

run_local() {
  if [[ "$DRY_RUN" != true ]]; then
    require_wsl_systemd || return $?
    require_sudo || return $?
  fi
  info "本机生产模式：不启动或修改 cpolar"
  invoke bash "$DEPLOY" start || return $?
  [[ "$DRY_RUN" == true ]] || show_urls || return $?
}

run_debug() {
  if [[ "$DRY_RUN" != true ]]; then
    require_wsl_systemd || return $?
    require_sudo || return $?
  fi
  info "Debug 模式：Spring Boot DEBUG + Vite HMR；JDWP 仅监听 127.0.0.1:5005"
  invoke bash "$DEPLOY" debug || return $?
  if [[ "$DRY_RUN" != true ]]; then
    echo "  Debug 前端: http://localhost:5173"
    echo "  后端 API:   http://localhost:8080/api"
    echo "  JDWP:       127.0.0.1:5005"
    warn "cpolar 仍只转发生产入口 8090，不会暴露 Vite 5173 或 JDWP 5005"
  fi
}

stop_app() {
  if [[ "$DRY_RUN" != true ]]; then
    require_wsl_systemd || return $?
    require_sudo || return $?
  fi
  invoke bash "$DEPLOY" stop || return $?
  warn "Nginx 是共享系统服务，仍会保留静态入口；后端已停止"
}

stop_all() {
  stop_app || return $?
  if [[ "$(systemctl show -p LoadState --value cpolar.service 2>/dev/null || true)" == "loaded" ]]; then
    invoke bash "$CPOLAR" stop || return $?
  fi
  ok "应用后端、Vite 与公网隧道已停止（保留共享 Nginx/MariaDB）"
}

tunnel_action() {
  local action="${1:-status}"
  [[ "$DRY_RUN" == true ]] || require_wsl_systemd || return $?
  case "$action" in
    install|start|restart|stop)
      [[ "$DRY_RUN" == true ]] || require_sudo || return $?
      invoke bash "$CPOLAR" "$action" || return $?
      if [[ "$DRY_RUN" != true && "$action" != "stop" ]]; then
        local i=0 url=""
        while [[ "$i" -lt 45 ]]; do
          url="$(detect_cpolar_url)"
          if [[ -n "$url" && "$(http_status "$url/" 8)" == "200" ]]; then
            ok "cpolar 公网地址: $url"
            show_urls
            return 0
          fi
          sleep 2
          i=$((i + 2))
        done
        fail "cpolar 服务已启动，但未取得可访问的 HTTPS 地址；请查看 tunnel logs"
        return 1
      fi
      ;;
    status)
      if systemctl is-active --quiet cpolar.service; then
        ok "cpolar.service active"
        systemctl show cpolar.service -p MainPID -p NRestarts -p CPUQuotaPerSecUSec -p MemoryMax -p MemoryCurrent
      else
        warn "cpolar.service 未运行"
      fi
      show_urls
      ;;
    logs)
      show_logs cpolar
      ;;
    *) fail "tunnel 仅支持 install|start|restart|stop|status|logs"; return 2 ;;
  esac
}

journal_snapshot() {
  local unit="$1"
  sudo journalctl -u "$unit" -n "$TAIL_LINES" --no-pager
}

journal_follow() {
  local unit="$1"
  sudo journalctl -u "$unit" -n "$TAIL_LINES" -f
}

show_logs() {
  local target="${1:-all}"
  require_wsl_systemd || return $?
  require_sudo || return $?
  case "$target" in
    backend|b)
      if [[ "$FOLLOW_LOGS" == true ]]; then journal_follow zhulang-backend.service; else journal_snapshot zhulang-backend.service; fi
      ;;
    cpolar|tunnel|c)
      if [[ "$FOLLOW_LOGS" == true ]]; then journal_follow cpolar.service; else journal_snapshot cpolar.service; fi
      ;;
    nginx|n)
      if [[ "$FOLLOW_LOGS" == true ]]; then journal_follow nginx.service; else journal_snapshot nginx.service; fi
      ;;
    frontend|vite|f)
      if [[ ! -f "$LOG_DIR/frontend.log" ]]; then warn "尚无 Vite 日志；只有 Debug 模式会生成该文件"; return 0; fi
      if [[ "$FOLLOW_LOGS" == true ]]; then tail -n "$TAIL_LINES" -F "$LOG_DIR/frontend.log"; else tail -n "$TAIL_LINES" "$LOG_DIR/frontend.log"; fi
      ;;
    all)
      if [[ "$FOLLOW_LOGS" == true ]]; then
        sudo journalctl -n "$TAIL_LINES" -f -u zhulang-backend.service -u cpolar.service -u nginx.service
      else
        echo "===== backend ====="; journal_snapshot zhulang-backend.service
        echo "===== cpolar ====="; journal_snapshot cpolar.service
        echo "===== nginx ====="; journal_snapshot nginx.service
        if [[ -f "$LOG_DIR/frontend.log" ]]; then echo "===== vite ====="; tail -n "$TAIL_LINES" "$LOG_DIR/frontend.log"; fi
      fi
      ;;
    *) fail "logs 仅支持 backend|frontend|nginx|cpolar|all"; return 2 ;;
  esac
}

show_status() {
  require_wsl_systemd || return $?
  invoke bash "$DEPLOY" status || return $?
  if systemctl is-active --quiet cpolar.service; then
    ok "公网隧道: cpolar.service active"
    systemctl show cpolar.service -p MainPID -p NRestarts -p MemoryCurrent -p MemoryMax -p CPUQuotaPerSecUSec
  else
    warn "公网隧道: cpolar.service 未运行"
  fi
  show_urls
}

doctor() {
  local errors=0 warnings=0 path value
  echo ""
  printf '%b逐浪 WSL 环境诊断%b\n' "$BOLD" "$NC"

  if is_wsl; then ok "WSL 环境已识别"; else warn "未识别为 WSL（普通 Ubuntu 也可运行）"; warnings=$((warnings + 1)); fi
  if has_systemd; then ok "PID 1 为 systemd"; else warn "systemd 未启用"; errors=$((errors + 1)); fi

  for cmd in java mvn node curl mysql nginx cpolar; do
    path="$(command -v "$cmd" 2>/dev/null || true)"
    if [[ -n "$path" ]]; then ok "$cmd -> $path"; else warn "缺少 $cmd"; errors=$((errors + 1)); fi
  done
  path="$(native_command_path npm || true)"
  if [[ -n "$path" ]]; then
    ok "Linux npm -> $path"
  else
    warn "缺少原生 Linux npm；/mnt/... 下的 Windows npm 不能用于 WSL 项目"
    warnings=$((warnings + 1))
  fi

  if [[ -f "$ENV_FILE" ]]; then
    value="$(stat -c '%a' "$ENV_FILE" 2>/dev/null || true)"
    [[ "$value" == "600" ]] && ok "config/zhulang.env 权限为 600" || { warn "config/zhulang.env 权限应为 600（当前 $value）"; errors=$((errors + 1)); }
  else
    warn "config/zhulang.env 尚未生成，首次部署时会安全创建"
    warnings=$((warnings + 1))
  fi

  value="$(env_value BACKEND_PORT)"; [[ -z "$value" || "$value" == "8080" ]] || { warn "当前模板只完整支持 BACKEND_PORT=8080"; errors=$((errors + 1)); }
  value="$(env_value FRONTEND_PORT)"; [[ -z "$value" || "$value" == "5173" ]] || { warn "当前模板只完整支持 FRONTEND_PORT=5173"; errors=$((errors + 1)); }
  value="$(env_value ZHULANG_NGINX_PORT)"; [[ -z "$value" || "$value" == "8090" ]] || { warn "当前模板/cpolar 只完整支持入口端口 8090"; errors=$((errors + 1)); }
  value="$(env_value DB_NAME)"; [[ -z "$value" || "$value" == "zhulang" ]] || { warn "当前部署脚本仅完整验收 DB_NAME=zhulang"; warnings=$((warnings + 1)); }

  for unit in mariadb.service zhulang-backend.service nginx.service cpolar.service; do
    if systemctl is-active --quiet "$unit" 2>/dev/null; then ok "$unit active"; else warn "$unit 未运行"; warnings=$((warnings + 1)); fi
  done

  value="$(pgrep -x cpolar 2>/dev/null | wc -l | tr -d ' ' || true)"
  value="${value:-0}"
  if [[ "$value" -le 1 ]]; then
    ok "cpolar 主进程数量正常（$value）"
  else
    warn "检测到 $value 个 cpolar 主进程，请运行 tunnel start 清理重复实例"
    errors=$((errors + 1))
  fi

  if [[ -f /usr/local/etc/cpolar/cpolar.yml ]]; then
    if grep -Eq '(local_addr|addr):[[:space:]]*"?8090"?' /usr/local/etc/cpolar/cpolar.yml 2>/dev/null; then
      ok "cpolar 目标端口为统一入口 8090"
    else
      warn "无法确认 cpolar 是否转发到 8090，请检查本机配置"
      warnings=$((warnings + 1))
    fi
  fi

  show_urls
  printf '诊断结果: %s 个错误，%s 个警告\n' "$errors" "$warnings"
  [[ "$errors" -eq 0 ]]
}

db_action() {
  local action="${1:-status}" file="${2:-}"
  case "$action" in
    status|verify)
      [[ -z "$file" ]] || { fail "db status 不接受额外参数"; return 2; }
      invoke bash "$DEPLOY" verify-db ;;
    backup|export)
      [[ -z "$file" ]] || { fail "db backup 不接受额外参数"; return 2; }
      invoke bash "$DEPLOY" db-export ;;
    restore|import)
      [[ -n "$file" ]] || { fail "用法: db restore <data/archives/xxx.sql.gz>"; return 2; }
      invoke bash "$DEPLOY" db-import "$file"
      ;;
    reset)
      [[ -z "$file" ]] || { fail "db reset 不接受额外参数"; return 2; }
      invoke bash "$DEPLOY" reset-db
      ;;
    *) fail "db 仅支持 status|backup|restore <file>|reset"; return 2 ;;
  esac
}

run_test() {
  warn "完整 API 验收会登录管理员，并新增一条登录审计记录"
  invoke bash "$DEPLOY" test
}

usage() {
  cat <<'EOF'

逐浪平台 · WSL 一键控制台

用法：
  bash scripts/start.sh                 # 交互终端中显示菜单
  bash scripts/start.sh <命令> [参数] [全局选项]
  bash scripts/zhulang.sh <命令> [参数] [全局选项]

主要模式：
  normal | start      快速启动生产服务 + cpolar，已有产物时不重建
  deploy              构建并部署、启动隧道、同步 URL、运行验收
  rebuild             清理 target/dist 后重新构建并部署
  restart             复用当前产物，重启并刷新 cpolar URL
  local               仅启动本机生产服务，不改 cpolar
  debug | dev         后端 Debug + Vite HMR（JDWP 仅 127.0.0.1:5005）
  stop                停止后端、Vite 与 cpolar；保留共享 Nginx/MariaDB

运维命令：
  status              服务、资源与所有访问 URL
  urls                只显示本机/公网 URL 及 HTTP 状态
  health              只读健康检查
  doctor              WSL、systemd、依赖、端口和配置诊断
  logs [目标]         日志快照；目标为 backend/frontend/nginx/cpolar/all
  tunnel <动作>       install/start/restart/stop/status/logs
  build               增量构建，不重启
  clean-build         清理后重新构建，不部署
  test                运行 21 项 API 验收（会新增登录审计）
  db <动作>           status/backup/restore <file>/reset
  menu                显式打开交互菜单
  help                查看帮助

全局选项（可放在任意位置）：
  --public-url URL     显式指定公网 URL
  --install-deps       部署时安装缺失依赖
  --skip-test          deploy/rebuild 跳过 API 验收
  --run-test           normal/restart 后也运行 API 验收
  --skip-qr-sync       不同步已有二维码 URL
  --dry-run            只展示将执行的命令
  --follow             logs 持续跟踪，Ctrl+C 退出
  --lines N            日志行数，默认 120
  -h, --help           查看帮助

示例：
  bash scripts/start.sh normal
  bash scripts/start.sh deploy --install-deps
  bash scripts/start.sh rebuild --skip-test
  bash scripts/start.sh logs backend --follow --lines 200
  bash scripts/start.sh tunnel restart
  bash scripts/start.sh db backup
  bash scripts/start.sh doctor

说明：Debug 模式不会把 Vite 5173 或 JDWP 5005 暴露到 cpolar；公网隧道始终只指向 Nginx 8090。

EOF
}

pause_menu() {
  read -r -p "按 Enter 返回主菜单..." _ || true
}

logs_menu() {
  echo "1) 后端  2) cpolar  3) Nginx  4) Vite  5) 全部  0) 返回"
  read -r -p "请选择: " choice || return 0
  case "$choice" in
    1) show_logs backend ;; 2) show_logs cpolar ;; 3) show_logs nginx ;;
    4) show_logs frontend ;; 5) show_logs all ;; 0) return 0 ;; *) warn "无效选项" ;;
  esac
}

tunnel_menu() {
  echo "1) 安装/接管  2) 启动  3) 重启  4) 停止  5) 状态  6) 日志  0) 返回"
  read -r -p "请选择: " choice || return 0
  case "$choice" in
    1) tunnel_action install ;; 2) tunnel_action start ;; 3) tunnel_action restart ;;
    4) tunnel_action stop ;; 5) tunnel_action status ;; 6) tunnel_action logs ;;
    0) return 0 ;; *) warn "无效选项" ;;
  esac
}

menu_action() {
  local rc=0
  "$@" || rc=$?
  if [[ "$rc" -ne 0 ]]; then
    warn "操作失败（退出码 $rc），请根据上方错误处理后重试"
  fi
  return 0
}

interactive_menu() {
  [[ -t 0 && -t 1 ]] || { fail "menu 需要交互终端"; return 2; }
  while true; do
    echo ""
    printf '%b================================================%b\n' "$CYAN" "$NC"
    printf '%b  逐浪平台 · WSL 一键控制台%b\n' "$BOLD" "$NC"
    printf '%b================================================%b\n' "$CYAN" "$NC"
    echo " 1) 普通启动（生产 + cpolar，不重建）"
    echo " 2) 完整构建并部署"
    echo " 3) 清理后重新构建并部署"
    echo " 4) Debug 模式（Vite + 本地 JDWP）"
    echo " 5) 重启生产服务并刷新公网 URL"
    echo " 6) 查看状态与访问 URL"
    echo " 7) 查看日志"
    echo " 8) cpolar 隧道管理"
    echo " 9) 仅构建前后端"
    echo "10) 运行 API 验收"
    echo "11) 数据库备份"
    echo "12) 环境诊断"
    echo "13) 停止应用与公网隧道"
    echo " 0) 退出"
    read -r -p "请输入编号: " choice || { echo ""; return 0; }
    echo ""
    case "$choice" in
      1) menu_action run_production normal ;; 2) menu_action run_production deploy ;;
      3) menu_action run_production rebuild ;; 4) menu_action run_debug ;;
      5) menu_action run_production restart ;; 6) menu_action show_status ;;
      7) menu_action logs_menu ;; 8) menu_action tunnel_menu ;;
      9) menu_action invoke bash "$DEPLOY" build ;; 10) menu_action run_test ;;
      11) menu_action db_action backup ;; 12) menu_action doctor ;;
      13) menu_action stop_all ;; 0) return 0 ;; *) warn "无效选项，请重新选择" ;;
    esac
    [[ "$choice" == "7" || "$choice" == "8" ]] || pause_menu
  done
}

dispatch() {
  local command="$1"; shift || true
  case "$command" in
    logs|log|tunnel|cpolar)
      [[ $# -le 1 ]] || { fail "$command 接收到过多参数"; return 2; }
      ;;
    db)
      [[ $# -le 2 ]] || { fail "db 接收到过多参数"; return 2; }
      ;;
    normal|start|up|deploy|init|rebuild|restart|local|debug|dev|stop|down|stop-app|status|ps|urls|url|health|check|doctor|diagnose|build|clean-build|rebuild-only|test|verify|menu|help)
      [[ $# -eq 0 ]] || { fail "$command 不接受额外参数"; return 2; }
      ;;
  esac
  case "$command" in
    normal|start|up) run_production normal ;;
    deploy|init) run_production deploy ;;
    rebuild) run_production rebuild ;;
    restart) run_production restart ;;
    local) run_local ;;
    debug|dev) run_debug ;;
    stop|down) stop_all ;;
    stop-app) stop_app ;;
    status|ps) show_status ;;
    urls|url) show_urls ;;
    health|check) health_check ;;
    doctor|diagnose) doctor ;;
    logs|log) show_logs "${1:-all}" ;;
    tunnel|cpolar) tunnel_action "${1:-status}" ;;
    build) invoke bash "$DEPLOY" build ;;
    clean-build|rebuild-only) invoke bash "$DEPLOY" rebuild ;;
    test|verify) run_test ;;
    db) db_action "${1:-status}" "${2:-}" ;;
    menu) interactive_menu ;;
    help) usage ;;
    *) fail "未知命令: $command"; usage; return 2 ;;
  esac
}

main() {
  local -a positional=()
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --public-url)
        [[ $# -ge 2 && "$2" != -* ]] || { fail "--public-url 需要 URL"; return 2; }
        PUBLIC_URL="$2"; shift 2 ;;
      --install-deps) INSTALL_DEPS=true; shift ;;
      --skip-test) SKIP_TEST=true; shift ;;
      --run-test) FORCE_TEST=true; shift ;;
      --skip-qr-sync) SKIP_QR_SYNC=true; shift ;;
      --dry-run) DRY_RUN=true; shift ;;
      --follow|-f) FOLLOW_LOGS=true; shift ;;
      --lines)
        [[ $# -ge 2 && "$2" =~ ^[1-9][0-9]{0,4}$ ]] || { fail "--lines 需要 1–99999 的整数"; return 2; }
        TAIL_LINES="$2"; shift 2 ;;
      -h|--help) SHOW_HELP=true; shift ;;
      --) shift; while [[ $# -gt 0 ]]; do positional+=("$1"); shift; done ;;
      -*) fail "未知选项: $1"; return 2 ;;
      *) positional+=("$1"); shift ;;
    esac
  done

  validate_public_url || return $?
  cd "$ROOT"
  if [[ "$SHOW_HELP" == true ]]; then
    usage
    return 0
  fi
  if [[ ${#positional[@]} -eq 0 ]]; then
    if [[ -t 0 && -t 1 ]]; then interactive_menu; else usage; fi
    return 0
  fi
  dispatch "${positional[0]}" "${positional[@]:1}"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then
  main "$@"
fi
