#!/usr/bin/env bash
# 推荐入口：无参数时打开交互菜单，带参数时执行对应子命令。
exec "$(dirname "$0")/zhulang.sh" "$@"
