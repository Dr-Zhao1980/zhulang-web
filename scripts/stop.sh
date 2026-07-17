#!/usr/bin/env bash
# 停止应用后端、Vite 与 cpolar；保留共享 Nginx/MariaDB。
exec "$(dirname "$0")/zhulang.sh" stop "$@"
