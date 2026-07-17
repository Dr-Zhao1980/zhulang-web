#!/usr/bin/env bash
# 逐浪 · 自建邮件服务器（PMail）一键部署
# 用法: bash scripts/setup-mail-server.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE="$ROOT/config/docker-compose.mail.yml"
PUBLIC_IP=$(curl -sf --max-time 3 ifconfig.me 2>/dev/null || hostname -I | awk '{print $1}')

echo "============================================"
echo "  逐浪自建邮服 · PMail"
echo "============================================"
echo ""
echo "服务器 IP: ${PUBLIC_IP}"
echo ""

# 确保 Docker 可用
if ! command -v docker &>/dev/null; then
  echo "[INFO] 安装 Docker..."
  sudo DEBIAN_FRONTEND=noninteractive apt-get install -y docker.io docker-compose-v2
  sudo systemctl enable --now docker
fi

mkdir -p "$ROOT/data/pmail/config"

echo "[INFO] 拉取 PMail 镜像..."
sudo docker pull ghcr.io/jinnrry/pmail:latest

echo "[INFO] 启动 PMail 容器..."
cd "$ROOT"
sudo docker compose -f "$COMPOSE" up -d

echo ""
echo "============================================"
echo "  PMail 已启动"
echo "============================================"
echo ""
echo "  Web 管理/初始化:  http://${PUBLIC_IP}:8081"
echo "  SMTP 提交端口:    ${PUBLIC_IP}:587  (逐浪发信用)"
echo "  SMTP 收信端口:    ${PUBLIC_IP}:25"
echo ""
echo "【下一步 — 完成 PMail 初始化】"
echo "  1. 浏览器打开 http://${PUBLIC_IP}:8081"
echo "  2. 设置管理员账号"
echo "  3. 填写你的邮件域名（如 mail.yourdomain.com）"
echo "  4. 按向导添加 DNS 记录（A / MX / SPF / DKIM）"
echo "  5. 创建邮箱账号 zhulang@mail.yourdomain.com"
echo ""
echo "【DNS 示例（域名 yourdomain.com）】"
echo "  A     mail.yourdomain.com  →  ${PUBLIC_IP}"
echo "  MX    yourdomain.com       →  mail.yourdomain.com  (优先级 10)"
echo "  TXT   yourdomain.com       →  v=spf1 mx a ip4:${PUBLIC_IP} ~all"
echo "  （DKIM 记录在 PMail 向导中生成）"
echo ""
echo "【配置逐浪发信】"
echo "  方式 A: 管理后台 → 系统管理 → 邮件配置 → 自建邮服"
echo "  方式 B: bash scripts/setup-pmail-smtp.sh"
echo ""
echo "【腾讯云注意】"
echo "  若 25 端口被封锁，需在控制台申请解封才能对外收信。"
echo "============================================"
