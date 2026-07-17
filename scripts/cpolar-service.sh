#!/usr/bin/env bash
# 将 cpolar 收口为单一、受限的 systemd 前台进程，避免终端实例忙等耗尽 CPU。

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TEMPLATE="$ROOT/config/cpolar-zhulang.service"
UNIT=/etc/systemd/system/cpolar.service
CONFIG=/usr/local/etc/cpolar/cpolar.yml
PROXY_ENV=/usr/local/etc/cpolar/proxy.env
COMMAND="${1:-status}"

info() { printf '==> %s\n' "$*"; }
fail() { printf '[ERR] %s\n' "$*" >&2; exit 1; }

require_installation() {
  command -v cpolar >/dev/null 2>&1 || fail "未安装 cpolar，请先按 docs/Deployment.md 安装官方客户端"
  [[ -f "$CONFIG" ]] || fail "缺少 $CONFIG，请先执行 cpolar authtoken 并配置 website 隧道"
}

stop_unmanaged_instances() {
  sudo systemctl stop cpolar.service 2>/dev/null || true
  local pids
  pids="$(pgrep -x cpolar 2>/dev/null || true)"
  [[ -z "$pids" ]] && return 0
  info "停止终端中手工启动的 cpolar: ${pids//$'\n'/ }"
  while read -r pid; do
    [[ -n "$pid" ]] && sudo kill "$pid" 2>/dev/null || true
  done <<< "$pids"
  local retries=20
  while [[ "$retries" -gt 0 ]] && pgrep -x cpolar >/dev/null 2>&1; do
    sleep 0.25
    retries=$((retries - 1))
  done
  pids="$(pgrep -x cpolar 2>/dev/null || true)"
  if [[ -n "$pids" ]]; then
    while read -r pid; do
      [[ -n "$pid" ]] && sudo kill -9 "$pid" 2>/dev/null || true
    done <<< "$pids"
  fi
}

# 保留 systemd 主进程，只清理用户在其他终端手工启动的重复实例。
stop_extra_instances() {
  local main_pid pids extras="" pid
  main_pid="$(systemctl show -p MainPID --value cpolar.service 2>/dev/null || true)"
  pids="$(pgrep -x cpolar 2>/dev/null || true)"
  while read -r pid; do
    [[ -n "$pid" && "$pid" != "$main_pid" ]] || continue
    extras+=" $pid"
    sudo kill "$pid" 2>/dev/null || true
  done <<< "$pids"
  [[ -n "$extras" ]] || return 0

  info "停止 systemd 之外的 cpolar 实例:${extras}"
  local retries=20 alive
  while [[ "$retries" -gt 0 ]]; do
    alive=false
    for pid in $extras; do
      if sudo kill -0 "$pid" 2>/dev/null; then alive=true; break; fi
    done
    [[ "$alive" == false ]] && return 0
    sleep 0.25
    retries=$((retries - 1))
  done
  for pid in $extras; do
    sudo kill -0 "$pid" 2>/dev/null && sudo kill -9 "$pid" 2>/dev/null || true
  done
}

write_proxy_environment() {
  local runtime_group="$1" proxy_tmp key value wrote=false
  proxy_tmp="$(mktemp)"
  chmod 0600 "$proxy_tmp"
  for key in HTTP_PROXY HTTPS_PROXY ALL_PROXY NO_PROXY http_proxy https_proxy all_proxy no_proxy; do
    value="${!key:-}"
    [[ -n "$value" ]] || continue
    if [[ "$value" == *$'\n'* || "$value" == *$'\r'* || "$value" == *' '* ]]; then
      rm -f "$proxy_tmp"
      fail "代理变量 $key 含不支持的空白字符"
    fi
    printf '%s=%s\n' "$key" "$value" >> "$proxy_tmp"
    wrote=true
  done

  if [[ "$wrote" == true ]]; then
    sudo install -o root -g "$runtime_group" -m 0640 "$proxy_tmp" "$PROXY_ENV"
    info "已把当前 WSL 代理环境写入受限服务配置"
  else
    sudo rm -f "$PROXY_ENV"
  fi
  rm -f "$proxy_tmp"
}

install_service() {
  require_installation
  [[ -f "$TEMPLATE" ]] || fail "缺少服务模板: $TEMPLATE"

  local runtime_user runtime_group rendered
  runtime_user="$(id -un)"
  runtime_group="$(id -gn)"
  rendered="$(mktemp)"
  sed -e "s#__USER__#${runtime_user}#g" -e "s#__GROUP__#${runtime_group}#g" "$TEMPLATE" > "$rendered"

  stop_unmanaged_instances
  write_proxy_environment "$runtime_group"
  sudo chown root:"$runtime_group" "$CONFIG"
  sudo chmod 0640 "$CONFIG"
  sudo install -m 0644 "$rendered" "$UNIT"
  rm -f "$rendered"
  sudo systemctl daemon-reload
  sudo systemctl enable --now cpolar.service
  sleep 2
  sudo systemctl is-active --quiet cpolar.service || {
    sudo systemctl status cpolar.service --no-pager -l || true
    fail "cpolar systemd 服务启动失败"
  }
  info "cpolar 已由 systemd 单实例托管，并限制为最多 50% 单核 CPU"
}

case "$COMMAND" in
  install)
    install_service
    ;;
  start)
    require_installation
    sudo systemctl start cpolar.service
    stop_extra_instances
    ;;
  restart)
    require_installation
    stop_unmanaged_instances
    sudo systemctl start cpolar.service
    ;;
  stop)
    stop_unmanaged_instances
    ;;
  status)
    command -v cpolar >/dev/null 2>&1 && cpolar version || true
    sudo systemctl status cpolar.service --no-pager -l || true
    ;;
  logs)
    sudo journalctl -u cpolar.service -f
    ;;
  *)
    fail "用法: bash scripts/cpolar-service.sh install|start|stop|restart|status|logs"
    ;;
esac
