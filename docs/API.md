# 逐浪平台 API 接口文档

**Base URL**: `http://localhost:8080/api`

**认证方式**: JWT Bearer Token（除公开接口外）

```
Authorization: Bearer <token>
```

**统一响应格式**:

```json
{
  "code": 200,
  "message": "success",
  "data": { }
}
```

---

## 1. 认证与权限

### POST /auth/login

登录获取 Token。

**请求体**:
```json
{ "username": "admin", "password": "admin123" }
```

**响应 data**:
```json
{
  "token": "eyJ...",
  "user": { "id": 1, "username": "admin", "realName": "系统管理员", "roles": ["ADMIN"], "permissions": ["..."] },
  "roles": ["ADMIN"],
  "permissions": ["cms:write", "..."]
}
```

### POST /auth/logout

退出登录（客户端清除 Token 即可）。

### GET /auth/me

获取当前用户信息。需认证。

### GET /menus/current

获取当前用户可见菜单。需认证。

---

## 2. 官网 CMS（公开）

### GET /cms/public/home

首页数据（轮播 + 最新文章）。

### GET /cms/public/articles?category=

文章列表。category 可选：`news`, `activity`。

### GET /cms/public/pages/{slug}

静态页面。slug: `about`, `recruit`。

### CMS 管理（需 cms:write）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /cms/admin/articles | 文章列表 |
| POST | /cms/admin/articles | 创建/更新文章 |
| DELETE | /cms/admin/articles/{id} | 删除文章 |
| GET | /cms/admin/banners | 轮播列表 |
| POST | /cms/admin/banners | 创建/更新轮播 |

---

## 3. 活动管理

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /activities | 认证 | 活动列表 |
| GET | /activities/{id} | 认证 | 活动详情 |
| POST | /activities | activity:write | 创建活动 |
| PUT | /activities/{id} | activity:write | 更新活动 |
| DELETE | /activities/{id} | activity:delete | 删除活动 |
| POST | /activities/{id}/register | 认证 | 报名活动 |
| GET | /activities/{id}/members | activity:write | 活动名单 |

---

## 4. 线路资料库

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /routes/public | 公开 | 公开线路 |
| GET | /routes | route:read | 全部线路 |
| GET | /routes/{id} | route:read | 线路详情 |
| POST | /routes | route:write | 创建线路 |
| PUT | /routes/{id} | route:write | 更新线路 |
| DELETE | /routes/{id} | route:write | 删除线路 |

---

## 5. 装备与二维码

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /equipment/categories | 认证 | 装备分类 |
| GET | /equipment/items | 认证 | 装备列表 |
| POST | /equipment/items | equipment:write | 录入装备 |
| POST | /equipment/qrcodes/generate | equipment:qr | 批量生成二维码 |
| POST | /equipment/qrcodes/bind | equipment:qr | 绑定二维码 |
| POST | /equipment/qrcodes/unbind | equipment:qr | 解绑二维码 |
| POST | /equipment/qrcodes/export-batch | equipment:qr | 批量导出 |
| GET | /equipment/qrcodes/export-batch/{id}/download | equipment:qr | 下载导出文件 |
| GET | /equipment/scan/{token} | **公开** | 扫码查看装备 |
| POST | /equipment/borrow | 认证 | 借用装备 |
| POST | /equipment/return | 认证 | 归还装备 |

---

## 6. 财务系统

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /finance/subjects | finance:read | 财务科目 |
| GET | /finance/budgets?activityId= | finance:read | 预算列表 |
| POST | /finance/budgets | finance:write | 创建预算 |
| GET | /finance/bills?activityId= | finance:read | 账单列表 |
| POST | /finance/bills | finance:write | 创建账单 |
| POST | /finance/bills/{id}/submit | finance:write | 提交审核 |
| POST | /finance/bills/{id}/approve | finance:approve | 审核通过 |
| POST | /finance/bills/{id}/reject | finance:approve | 审核驳回 |
| POST | /finance/settlements | finance:write | 创建结算 |
| GET | /finance/settlements?activityId= | finance:read | 结算列表 |

---

## 7. 小程序助手

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /mini-helper/dashboard?activityId= | minihelper:read | 助手首页 |
| POST | /mini-helper/sessions | minihelper:write | 创建助手会话 |
| POST | /mini-helper/tasks | minihelper:write | 创建任务 |
| PUT | /mini-helper/tasks/{id} | minihelper:write | 更新任务 |
| POST | /mini-helper/groups/generate | minihelper:write | 随机分组 |
| GET | /mini-helper/groups/{id} | minihelper:read | 查看分组 |
| POST | /mini-helper/pairings/generate | minihelper:write | 天使主人匹配 |
| GET | /mini-helper/pairings/{id} | minihelper:read | 查看匹配结果 |
| POST | /mini-helper/export | minihelper:write | 导出文件 |
| POST | /mini-helper/legacy/import | minihelper:write | 历史数据迁移 |

---

## 8. 模板与文件

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /templates | template:read | 模板列表 |
| POST | /templates/generate | template:read | 生成文件 |
| GET | /templates/export/{id}/download | template:read | 下载生成文件 |
| POST | /files/upload | 认证 | 上传文件 |
| GET | /files/{id}/download | 认证 | 下载文件 |

---

## 9. 审计日志

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /audit/logs?limit=50 | system:admin | 审计日志 |

---

## 错误码

| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 业务错误 |
| 401 | 未登录 / 认证失败 |
| 403 | 无权限 |
| 500 | 服务器内部错误 |
