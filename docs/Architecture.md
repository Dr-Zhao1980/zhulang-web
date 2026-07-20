# 逐浪平台架构说明

## 1. 架构概览

逐浪平台采用**前后端分离 + 模块化单体后端**架构。所有核心功能统一在一个网站内，通过 RBAC 权限控制不同角色看到的功能入口。

```
浏览器
   │
   ▼
Nginx 同源入口 (8090)
   ├── /        → Vue 3 静态产物
   └── /api/*   → Spring Boot 后端 (8080)
                         │
                         ▼
                 模块化业务服务
                 ├── Auth / RBAC
                 ├── CMS / Activity / Route
                 ├── Equipment / Finance
                 ├── MiniHelper / PeopleCard / Member
                 ├── Template / File
                 └── Audit
                         │
                         ▼
              MariaDB (zhulang) + 本地文件存储 (data/)
```

## 2. 设计原则

1. **一体化**：官网、业务管理、小程序助手在同一网站，不割裂
2. **模块化**：每个业务模块独立 controller / service / mapper / entity
3. **权限先行**：Auth + RBAC 是所有模块的基础
4. **数据规范**：财务金额用 DECIMAL，单据有状态流转
5. **可扩展**：流程中心、模板占位符机制预留第二阶段扩展

## 3. 后端模块

| 模块 | 包路径 | 职责 |
|------|--------|------|
| auth | modules.auth | 登录、JWT、菜单 |
| rbac | modules.auth (entity) | 角色、权限 |
| cms | modules.cms | 官网内容 |
| activity | modules.activity | 活动生命周期 |
| member | modules.member | 公开资料、领队申请与安全重置 |
| route | modules.route | 线路资料库 |
| equipment | modules.equipment | 一物一码装备 |
| finance | modules.finance | 活动财务 |
| minihelper | modules.minihelper | 活动任务、分组、天使主人、文件工具 |
| peoplecard | modules.peoplecard | 人物贴填写、进度与安全打包导出 |
| template | modules.template | 模板与文件生成 |
| file | modules.file | 文件上传下载 |
| audit | modules.audit | 审计日志 |

### 模块依赖关系

```
Auth/RBAC ──► 所有模块
File ──► Template, Equipment 导出, Finance 票据, PeopleCard 照片
Equipment ──► QRCode (ZXing)
MiniHelper ──► Activity, User (分组/匹配)
PeopleCard ──► Activity, Member, File
Finance ──► Activity (活动级账务)
Template ──► 占位符替换 → File 导出
```

## 4. 前端架构

```
frontend/src/
├── api/           # Axios 请求封装
├── stores/        # Pinia 状态（auth）
├── router/        # Vue Router 路由
├── layouts/       # PublicLayout / AppLayout
└── views/         # 页面组件
    ├── public/    # 官网（无需登录）
    ├── activity/  # 活动管理
    ├── equipment/ # 装备系统
    ├── finance/   # 财务系统
    ├── minihelper/# 小程序助手
    ├── peoplecard/# 人物贴与浪人图鉴
    ├── member/    # 个人资料与领队申请
    └── ...
```

### 布局策略

- **PublicLayout**：未登录用户访问官网、登录页
- **AppLayout**：登录后根据 RBAC 菜单展示工作台

### 权限控制

- 前端：`authStore.hasPermission()` 控制按钮显示
- 后端：`@RequirePermission` 注解 + AOP 切面校验

## 5. 数据库设计

Flyway 管理 schema 迁移：

| 迁移文件 | 内容 |
|----------|------|
| V1__init_schema.sql | 初始表结构 |
| V2__seed_data.sql | 角色、权限和基础数据 |
| V3__equipment_rental_system.sql | 装备租赁域扩展 |
| V4__qr_batch_traceability.sql | 二维码批次与追溯 |
| V5__auth_email_verification.sql | 邮箱验证码 |
| V6__mail_system.sql | 邮件系统 |
| V7__registration_and_route_tracks.sql | 三身份注册与线路轨迹 |
| V8__disable_demo_users.sql | 禁用公开演示账号 |
| V9__enforce_one_active_qr_per_asset.sql | 一件装备一个活动二维码 |
| V10__require_fresh_scan_for_equipment_return.sql | 归还强制重新定位 |
| V11__disable_seed_admin_without_bootstrap.sql | 禁用固定种子管理员 |
| V12__separate_equipment_role_permissions.sql | 装备三角色权限隔离 |
| V13__mini_helper_full_integration.sql | 多领队、助手约束、历史会话归并与导出元数据 |
| V14__member_profiles_and_people_cards.sql | 成员资料、领队申请与人物贴投稿 |

### 表分组

| 分组 | 代表表 |
|------|--------|
| 系统权限与成员 | sys_user, sys_role, sys_permission, leader_application |
| 官网内容 | cms_article, cms_banner, cms_page |
| 活动管理 | activity, activity_member, activity_leader |
| 装备二维码 | equipment_item, equipment_qr_code |
| 财务管理 | finance_budget, finance_bill, finance_settlement |
| 小程序助手 | mini_helper_session, mini_helper_task, mini_helper_group, mini_helper_pairing_batch |
| 人物贴 | people_card_submission, people_card_message, file_record |
| 模板文件 | template_definition, file_record, export_task |

## 6. 安全设计

- **认证**：JWT Bearer Token，24 小时过期
- **授权**：RBAC 三级角色 + 细粒度 permission code + 活动资源所有权/参与关系双重校验
- **文件边界**：人物贴照片只能经本人活动接口读取；通用文件下载校验所有者、模块和真实存储路径
- **公开接口**：CMS 公开内容、装备扫码页
- **审计**：已保留 sys_audit_log 查询基础设施；装备域另有 equipment_operation_log。尚未接入的管理写操作不得宣称已写入审计

## 7. 部署拓扑

```
┌──────────────────────────┐      ┌────────────────┐
│ Nginx :8090              │─────►│ Backend :8080  │
│ SPA 静态文件 + /api 代理 │      └───────┬────────┘
└──────────────────────────┘              │
                                  ┌───────▼────────┐
                                  │ MariaDB :3306  │
                                  └────────────────┘
```

生产环境只对外提供 Nginx `8090` 同源入口；后端 `8080` 供本机反向代理。Vite `5173` 和开发代理只在 `debug` 模式使用。

## 8. 第二阶段规划

- 流程中心完整步骤流转
- 人物贴可视化模板编辑
- 装备维修 / 盘点 / 借还统计
- Redis 缓存、OSS 文件存储

详见 [LowLevelDesignDocument.md](LowLevelDesignDocument.md) 第 18 节。
