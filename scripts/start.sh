#!/usr/bin/env bash
# 兼容入口 → 转发到 deploy.sh
exec "$(dirname "$0")/deploy.sh" start "$@"
