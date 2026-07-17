# 逐浪平台架构说明

## 1. 架构概览

逐浪平台采用**前后端分离 + 模块化单体后端**架构。所有核心功能统一在一个网站内，通过 RBAC 权限控制不同角色看到的功能入口。

```
浏览器
   │
   ▼
Vue 3 前端 (5173)
   │  HTTP /api/*
   ▼
Spring Boot 后端 (8080)
   │
   ├── Auth / RBAC
   ├── CMS / Activity / Route
   ├── Equipment / Finance
   ├── MiniHelper / Template / File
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
| route | modules.route | 线路资料库 |
| equipment | modules.equipment | 一物一码装备 |
| finance | modules.finance | 活动财务 |
| minihelper | modules.minihelper | 小程序助手 |
| template | modules.template | 模板与文件生成 |
| file | modules.file | 文件上传下载 |
| audit | modules.audit | 审计日志 |

### 模块依赖关系

```
Auth/RBAC ──► 所有模块
File ──► Template, Equipment 导出, Finance 票据
Equipment ──► QRCode (ZXing)
MiniHelper ──► Activity, User (分组/匹配)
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

### 表分组

| 分组 | 代表表 |
|------|--------|
| 系统权限 | sys_user, sys_role, sys_permission |
| 官网内容 | cms_article, cms_banner, cms_page |
| 活动管理 | activity, activity_member |
| 装备二维码 | equipment_item, equipment_qr_code |
| 财务管理 | finance_budget, finance_bill, finance_settlement |
| 小程序助手 | mini_helper_session, mini_helper_task, mini_helper_group |
| 模板文件 | template_definition, file_record, export_task |

## 6. 安全设计

- **认证**：JWT Bearer Token，24 小时过期
- **授权**：RBAC 三级角色 + 细粒度 permission code
- **公开接口**：CMS 公开内容、装备扫码页
- **审计**：sys_audit_log 记录管理操作

## 7. 部署拓扑

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│   Nginx     │────►│  Frontend   │     │   Backend   │
│  (可选)     │     │  :5173      │────►│   :8080     │
└─────────────┘     └─────────────┘     └──────┬──────┘
                                               │
                                        ┌──────▼──────┐
                                        │  MariaDB    │
                                        │  :3306      │
                                        └─────────────┘
```

当前 MVP 直接暴露 5173（前端）和 8080（后端），前端通过 Vite proxy 转发 `/api` 请求。

## 8. 第二阶段规划

- 流程中心完整步骤流转
- 人物贴可视化模板编辑
- 装备维修 / 盘点 / 借还统计
- 旧项目数据迁移（mini_helper_legacy_mapping）
- Redis 缓存、OSS 文件存储

详见 [LowLevelDesignDocument.md](LowLevelDesignDocument.md) 第 18 节。
