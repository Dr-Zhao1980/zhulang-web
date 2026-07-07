#!/usr/bin/env bash
# 逐浪一体化平台联调测试脚本
set -e

python3 << 'PYEOF'
import json, urllib.request, sys

def req(method, url, data=None, token=None):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = f'Bearer {token}'
    body = json.dumps(data).encode() if data else None
    r = urllib.request.Request(url, data=body, headers=headers, method=method)
    with urllib.request.urlopen(r, timeout=10) as resp:
        return json.loads(resp.read())

BASE = 'http://localhost:8080/api'
passed = 0
failed = 0

def check(name, ok):
    global passed, failed
    print(f'  [{"PASS" if ok else "FAIL"}] {name}')
    if ok:
        passed += 1
    else:
        failed += 1

print('=== 逐浪平台 API 联调测试 ===')

check('CMS 首页', req('GET', f'{BASE}/cms/public/home')['code'] == 200)

login = req('POST', f'{BASE}/auth/login', {'username': 'admin', 'password': 'admin123'})
token = login['data']['token']
check('管理员登录', login['code'] == 200)
check('获取用户信息', req('GET', f'{BASE}/auth/me', token=token)['code'] == 200)
check('获取菜单', len(req('GET', f'{BASE}/menus/current', token=token)['data']) > 0)
check('活动列表', req('GET', f'{BASE}/activities', token=token)['code'] == 200)

items = req('GET', f'{BASE}/equipment/items', token=token)
check('装备二维码生成', req('POST', f'{BASE}/equipment/qrcodes/generate', {'equipmentIds': [items['data'][0]['id']]}, token=token)['code'] == 200)
check('财务预算', req('POST', f'{BASE}/finance/budgets', {'budget': {'activityId': 1, 'title': '测试'}, 'items': [{'itemName': '交通', 'amount': 100}]}, token=token)['code'] == 200)

session = req('POST', f'{BASE}/mini-helper/sessions', {'activityId': 1, 'name': '测试'}, token=token)
check('小程序助手', session['code'] == 200)
check('模板生成', req('POST', f'{BASE}/templates/generate', {'templateCode': 'activity_plan', 'placeholders': {'activity_name': '测试'}}, token=token)['code'] == 200)

print(f'\n结果: {passed} 通过, {failed} 失败')
sys.exit(0 if failed == 0 else 1)
PYEOF
