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
{ "username": "admin", "password": "<ADMIN_INITIAL_PASSWORD>" }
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

### GET /auth/registration-policy

公开返回当前是否强制邮箱验证码，以及队员/领队/管理员注册入口是否开放。

### POST /auth/register

当前默认账号密码注册请求：

```json
{
  "email": "member@example.com",
  "realName": "张三",
  "nickname": "浪花",
  "gender": "女",
  "signature": "一起去看更大的世界",
  "password": "至少8位密码",
  "roleType": "MEMBER"
}
```

`LEADER` 和 `ADMIN` 还必须提供 `invitationCode`。启用邮箱验证后还需提供 `code`。

### POST /auth/send-code

发送注册或密码重置验证码，`purpose` 为 `REGISTER` 或 `RESET_PASSWORD`。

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
| PUT | /activities/{id} | activity:write + 活动管理者 | 更新活动 |
| DELETE | /activities/{id} | activity:write + 活动管理者 | 删除活动及关联助手/人物贴数据 |
| POST | /activities/{id}/register | 认证 | 报名活动 |
| GET | /activities/{id}/members | 活动管理者或参与者 | 安全成员名单 |
| GET | /activities/{id}/leaders | 活动管理者或参与者 | 多领队名单 |
| POST | /activities/{id}/members | activity:write + 活动管理者 | 添加/恢复队员 |
| DELETE | /activities/{id}/members/{userId} | activity:write + 活动管理者 | 移除队员并清理失效分组/配对/负责人 |
| POST | /activities/{id}/leaders | activity:write + 活动管理者 | 添加已具备 LEADER/ADMIN 角色的共同领队 |
| DELETE | /activities/{id}/leaders/{userId} | activity:write + 活动管理者 | 移除共同领队 |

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
| POST | /routes/{id}/track | route:write | 上传 GPX/KML/KMZ/GeoJSON 轨迹 |

---

## 5. 装备与二维码

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /equipment/categories/tree | 领队/管理员 + equipment:asset:read | 装备分类树 |
| GET | /equipment/assets?page=1&pageSize=20 | 领队/管理员 + equipment:asset:read | 装备分页列表；领队只读 |
| POST | /equipment/assets | 仅管理员 + equipment:asset:write | 录入装备；状态由服务端初始化 |
| PUT | /equipment/assets/{id} | 仅管理员 + equipment:asset:write | 编辑基本信息，不允许改借还状态 |
| POST | /equipment/qrcodes/batch-generate | 仅管理员 + equipment:qr | 按品类和数量生成待绑定二维码 |
| GET | /equipment/qrcodes?page=1&pageSize=20 | equipment:qr | 按品类/批次/状态分页查询二维码 |
| GET | /equipment/qrcodes/batches | equipment:qr | 查询批次和绑定进度 |
| POST | /equipment/qrcodes/bind-asset | equipment:qr | 原子新建资产并绑定，或绑定已有资产 |
| POST | /equipment/qrcodes/unbind | equipment:qr | 解绑二维码 |
| POST | /equipment/qrcodes/export-batch | equipment:qr | 批量导出 |
| GET | /equipment/qrcodes/export-batch/{id}/download | equipment:qr | 下载导出文件 |
| GET | /equipment/scan/{token} | **公开** | 扫码查看装备 |
| GET | /equipment/scan/serial?code= | **公开** | 用装备序列号定位 |
| POST | /equipment/scan/{token}/borrow | 仅普通队员 + equipment:rental:use | 借出当前二维码绑定的唯一装备 |
| POST | /equipment/scan/serial/borrow | 仅普通队员 + equipment:rental:use | 借出当前序列号对应的唯一装备 |
| POST | /equipment/scan/{token}/return | 仅普通队员 + 一次性定位凭证 | 归还本人当前借用的装备 |
| POST | /equipment/scan/serial/return | 仅普通队员 + 一次性定位凭证 | 序列号兜底归还本人装备 |
| GET | /equipment/rental/orders | 领队/管理员 + equipment:rental:approve | 查看借还业务记录，可按流转/审核状态过滤 |
| POST | /equipment/rental/orders/{id}/review | 领队/管理员 + equipment:rental:approve | 审核通过或标记异常；不改变装备流转状态 |
| GET | /equipment/rental/orders/my | 已关闭 | 普通队员工作台不提供历史记录，只保留借出与归还 |

> v1 已移除旧 `/equipment/borrow`、`/equipment/return` 及交接式出库接口；不存在申请借用入口。领队审核是借还后的业务复核，不能代替队员借出、归还，也不能直接修改装备状态。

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
| GET | /mini-helper/activities | minihelper:read | 当前账号可访问的活动及 manager/participant 标记 |
| GET | /mini-helper/dashboard?activityId= | minihelper:read + 活动关系 | 任务、最新分组和最新配对概览 |
| POST | /mini-helper/sessions | minihelper:write + 活动管理者 | 创建或启用唯一助手会话 |
| GET | /mini-helper/tasks?activityId= | minihelper:read + 活动关系 | 任务列表 |
| GET | /mini-helper/tasks/{id} | minihelper:read + 活动关系 | 任务详情 |
| POST | /mini-helper/tasks | minihelper:write + 活动管理者 | 创建任务 |
| PUT | /mini-helper/tasks/{id} | minihelper:write + 活动管理者 | 更新任务 |
| DELETE | /mini-helper/tasks/{id} | minihelper:write + 活动管理者 | 删除任务 |
| POST | /mini-helper/groups/generate | minihelper:write + 活动管理者 | 均衡随机分组 |
| GET | /mini-helper/groups/{id} | minihelper:read + 活动关系 | 查看分组 |
| POST | /mini-helper/pairings/generate | minihelper:write + 活动管理者 | `RANDOM` 单环或 `GENDER` 最大跨性别匹配 |
| GET | /mini-helper/pairings/my?activityId= | minihelper:read + 活动参与者 | 仅查看本人的主人 |
| GET | /mini-helper/pairings/{id} | minihelper:read + 活动关系 | 管理者看全量，成员只看本人 |
| DELETE | /mini-helper/pairings/{id} | minihelper:write + 活动管理者 | 删除后允许重新发布 |
| POST | /mini-helper/export | minihelper:write + 活动管理者 | 生成真实 XLSX 工作簿 |
| GET | /mini-helper/exports/{id}/download | minihelper:read + 记录归属 | 活动导出仅活动管理者下载；独立转换文件仅创建者下载 |
| POST | /mini-helper/documents/convert | minihelper:read | 无需活动，将 `.xls/.xlsx` 按首列字段转 DOCX；生成文件仅本人可下载 |

---

## 8. 成员资料与领队申请

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /members/directory | 认证 | 按姓名、花名、账号和性别查询安全公开资料 |
| GET | /members/me/profile | 本人 | 查看完整个人资料 |
| PUT | /members/me/profile | 本人 | 修改姓名、花名、性别和签名 |
| GET | /members/me/leader-application | 本人 | 查看自己的领队申请 |
| POST | /members/me/leader-application | MEMBER | 提交或重新提交领队申请 |
| GET | /members/leader-applications | ADMIN | 按状态查看申请 |
| GET | /members/leader-applications/pending | ADMIN | 查看待审核申请 |
| POST | /members/leader-applications/{id}/approve | ADMIN | 批准并授予 LEADER 角色 |
| POST | /members/leader-applications/{id}/reject | ADMIN | 拒绝申请 |
| POST | /members/{id}/reset-password | ADMIN | 只写入 BCrypt 临时密码，不读取旧密码 |

---

## 9. 人物贴与浪人图鉴

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /people-cards/activities | 认证 | 可投稿或可管理的活动 |
| GET | /people-cards/activities/{activityId} | 活动参与者或管理者 | 成员列表与本人投稿；非参与管理者只读 |
| PUT | /people-cards/activities/{activityId} | 活动参与者 | 保存显示名、全体寄语和逐人寄语 |
| POST | /people-cards/activities/{activityId}/photo | 活动参与者 | 上传经内容、格式、尺寸校验的本人照片 |
| GET | /people-cards/activities/{activityId}/photo | 活动参与者本人 | 读取本人当前照片 |
| GET | /people-cards/activities/{activityId}/progress | 活动管理者 | 查看完整/待提交名单 |
| GET | /people-cards/activities/{activityId}/export | 活动管理者 | 导出 DOCX 与有效照片 ZIP |

人物贴页面每 30 秒自动保存完整投稿。照片不能从通用文件接口读取；换图和删除活动都会回收旧照片及文件记录。

---

## 10. 模板与文件

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | /templates | template:read | 模板列表 |
| POST | /templates/generate | template:read | 生成文件 |
| GET | /templates/export/{id}/download | template:read | 下载生成文件 |
| POST | /files/upload | 认证 | 上传普通用户文件；不能伪造业务保留模块 |
| GET | /files/{id}/download | 文件所有者/ADMIN；`module=route` 时可用 route:read | 校验模块、所有者和真实存储路径后下载 |

---

## 11. 审计日志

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
