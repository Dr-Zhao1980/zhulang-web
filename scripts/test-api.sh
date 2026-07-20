#!/usr/bin/env bash
# 逐浪平台部署后只读联调测试；不会创建、借出、归还或删除业务数据。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ -f "$ROOT/config/zhulang.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT/config/zhulang.env"
  set +a
fi

export TEST_API_BASE="${TEST_API_BASE:-http://127.0.0.1:${ZHULANG_NGINX_PORT:-8090}/api}"

python3 <<'PYEOF'
import json
import os
import sys
import urllib.error
import urllib.request

opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
base = os.environ["TEST_API_BASE"].rstrip("/")


def request(method, path, data=None, token=None):
    headers = {"Accept": "application/json"}
    body = None
    if data is not None:
        headers["Content-Type"] = "application/json; charset=utf-8"
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(base + path, data=body, headers=headers, method=method)
    try:
        with opener.open(req, timeout=10) as response:
            raw = response.read().decode("utf-8", errors="replace")
            return response.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        raw = error.read().decode("utf-8", errors="replace")
        try:
            payload = json.loads(raw) if raw else None
        except json.JSONDecodeError:
            payload = None
        return error.code, payload


passed = 0
failed = 0


def check(name, condition, detail=""):
    global passed, failed
    ok = bool(condition)
    suffix = f"（{detail}）" if detail and not ok else ""
    print(f'  [{"PASS" if ok else "FAIL"}] {name}{suffix}')
    if ok:
        passed += 1
    else:
        failed += 1


print("=== 逐浪平台部署后只读验收 ===")

status, cms = request("GET", "/cms/public/home")
check("CMS 首页公开访问", status == 200 and cms and cms.get("code") == 200, f"HTTP {status}")

status, policy = request("GET", "/auth/registration-policy")
check("注册策略公开访问", status == 200 and policy and policy.get("code") == 200, f"HTTP {status}")

# 安全回归：写操作在业务参数校验之前就必须被 Spring Security 拒绝。
status, _ = request("POST", "/equipment/scan/not-a-real-token/borrow", {"purpose": "租赁"})
check("匿名扫码借出被拒绝", status in (401, 403), f"HTTP {status}")

admin_password = os.environ.get("BOOTSTRAP_ADMIN_PASSWORD")
if not admin_password:
    raise RuntimeError("缺少 BOOTSTRAP_ADMIN_PASSWORD")
status, login = request("POST", "/auth/login", {"username": "admin", "password": admin_password})
token = ((login or {}).get("data") or {}).get("token")
check("管理员登录", status == 200 and bool(token), f"HTTP {status}")
if not token:
    print(f"\n结果: {passed} 通过, {failed} 失败")
    sys.exit(1)

status, me = request("GET", "/auth/me", token=token)
check("读取当前用户", status == 200 and me and me.get("code") == 200, f"HTTP {status}")

status, menus = request("GET", "/menus/current", token=token)
menu_paths = [item.get("path") for item in ((menus or {}).get("data") or [])]
check("管理员装备菜单进入独立工作台", status == 200 and "/equipment/admin" in menu_paths, f"HTTP {status}")

status, activities = request("GET", "/activities", token=token)
check("活动列表", status == 200 and activities and activities.get("code") == 200, f"HTTP {status}")

status, helper_activities = request("GET", "/mini-helper/activities", token=token)
helper_activity_list = (helper_activities or {}).get("data")
check("逐浪小助手活动入口", status == 200 and isinstance(helper_activity_list, list), f"HTTP {status}")

status, directory = request("GET", "/members/directory", token=token)
check("安全成员目录", status == 200 and isinstance((directory or {}).get("data"), list), f"HTTP {status}")

status, people_card_activities = request("GET", "/people-cards/activities", token=token)
check("人物贴活动入口", status == 200 and isinstance((people_card_activities or {}).get("data"), list), f"HTTP {status}")

status, qr_page = request("GET", "/equipment/qrcodes?page=1&pageSize=20", token=token)
qr_data = (qr_page or {}).get("data") or {}
check("二维码分页列表", status == 200 and isinstance(qr_data.get("records"), list), f"HTTP {status}")
check("二维码默认页容量受限", len(qr_data.get("records") or []) <= 20)

status, asset_page = request("GET", "/equipment/assets?page=1&pageSize=20", token=token)
asset_data = (asset_page or {}).get("data") or {}
check("装备台账分页列表", status == 200 and isinstance(asset_data.get("records"), list), f"HTTP {status}")
check("装备默认页容量受限", len(asset_data.get("records") or []) <= 20)

status, dashboard = request("GET", "/equipment/statistics/dashboard", token=token)
check("装备统计", status == 200 and "total" in ((dashboard or {}).get("data") or {}), f"HTTP {status}")

status, _ = request("GET", "/equipment/rental/orders/my", token=token)
check("管理员不能进入普通队员本人借还接口", status == 403, f"HTTP {status}")

status, all_orders = request("GET", "/equipment/rental/orders", token=token)
check("管理员借还记录", status == 200 and isinstance((all_orders or {}).get("data"), list), f"HTTP {status}")

status, _ = request("POST", "/equipment/scan/not-a-real-token/borrow", {"purpose": "租赁"}, token=token)
check("管理员不能代替队员扫码借出", status == 403, f"HTTP {status}")

status, _ = request("POST", "/equipment/scan/not-a-real-token/return", {"verificationToken": "invalid"}, token=token)
check("管理员不能代替队员扫码归还", status == 403, f"HTTP {status}")

# V1 只允许扫码/序列号直接借还；历史借用与申请入口不得再可写。
status, _ = request("POST", "/equipment/borrow", {"equipmentId": 1}, token=token)
check("旧借出接口已移除", status in (404, 405), f"HTTP {status}")

status, _ = request("POST", "/equipment/rental/orders", {"purpose": "租赁"}, token=token)
check("申请借用接口已关闭", status in (404, 405), f"HTTP {status}")

status, budgets = request("GET", "/finance/budgets", token=token)
check("财务预算", status == 200 and budgets and budgets.get("code") == 200, f"HTTP {status}")

if helper_activity_list:
    helper_activity_id = helper_activity_list[0].get("id")
    status, helper = request("GET", f"/mini-helper/dashboard?activityId={helper_activity_id}", token=token)
    check("逐浪小助手活动看板", status == 200 and helper and helper.get("code") == 200, f"HTTP {status}")
else:
    check("逐浪小助手空活动列表安全返回", True)

status, templates = request("GET", "/templates", token=token)
check("文档模板", status == 200 and templates and templates.get("code") == 200, f"HTTP {status}")

print(f"\n结果: {passed} 通过, {failed} 失败")
sys.exit(0 if failed == 0 else 1)
PYEOF
