# 逐浪一体化网站平台系统设计文档

**项目名称：** 上海大学户外社团逐浪一体化网站平台  
**文档版本：** v3.0 重构版  
**设计目标：** 将官网展示、社团业务管理、装备一物一码、财务归档、模板生成、人物贴生成、小程序助手等能力统一整合在同一个网站平台中。  
**核心变化：** 小程序助手不再作为附属工具，而是网站中的一个独立一级功能模块，与活动管理、装备管理、线路管理、财务系统等同等重要。

---

## 1. 项目定位

逐浪平台不是一个单纯的展示官网，也不是一个只服务后台管理员的管理系统，而是一个面向上海大学户外社团长期运营的一体化网站平台。平台采用前后端分离、模块化后端、MariaDB 数据库存储、统一权限体系、统一文件与二维码服务的架构。

平台需要同时满足四类使用场景：

| 使用场景 | 使用对象 | 目标 |
|---|---|---|
| 对外展示 | 校内同学、合作方、老师、赞助方 | 展示逐浪社团介绍、活动成果、线路风采、招新信息 |
| 社团日常运营 | 普通成员、领队、管理员 | 支持活动、线路、装备、财务、模板、人物贴、流程管理 |
| 逐浪小助手日常使用 | 参与活动的成员、领队、组织者 | 在网站统一使用队伍、任务、分组、配对、人物贴与文件工具 |
| 数据沉淀与规范管理 | 管理员、下一届社团骨干 | 将社团经验、线路资料、装备资产、财务账目长期沉淀 |

---

## 2. 总体设计原则

1. **所有核心功能统一在一个网站中。**  用户访问同一个域名后，根据权限进入不同功能入口，避免“官网一个系统、后台一个系统、小程序助手又是另一个系统”的割裂。
2. **小程序助手作为一级业务模块。**  小程序助手模块独立拥有导航入口、数据库表、后端 service、前端页面、权限策略、导入导出能力。
3. **前后端分离。**  前端负责页面、交互、二维码打印预览、表格筛选、文件下载；后端负责业务逻辑、权限校验、文件生成、二维码生成、数据归档。
4. **模块化设计。**  每个模块边界清晰，可单独开发、测试、替换和扩展。
5. **MariaDB 作为核心业务数据库。**  财务、装备、活动、线路、流程、模板、小程序助手等核心数据全部落入规范化业务表。
6. **RBAC 权限控制。**  最低要求支持普通用户、领队、管理员三类权限，同时数据库设计保留后续扩展财务负责人、装备管理员、宣传负责人等角色的能力。
7. **文件与模板统一管理。**  所有可下载文件由模板中心和文件中心统一生成、归档和下载，不在各模块中重复造轮子。
8. **流程可配置。**  社团不同流程使用流程模板和字段占位符控制，允许后续添加不同活动类型、审批节点和材料清单。

---

## 3. 一体化网站功能总览

网站采用“一个门户、多个一级模块”的结构。所有功能在同一个网站内完成，但根据权限展示不同入口。

```text
逐浪一体化网站平台
├── 官网首页与内容展示
├── 成员中心
├── 活动管理
├── 线路资料库
├── 一物一码装备系统
├── 财务系统
├── 模板与文件生成中心
├── 人物贴自动生成系统
├── 小程序助手
├── 社团流程中心
├── 管理后台
└── 系统设置与审计日志
```

### 3.1 一级模块说明

| 一级模块 | 定位 | 主要用户 | 说明 |
|---|---|---|---|
| 官网首页与内容展示 | 对外展示门户 | 所有人 | 展示逐浪介绍、活动风采、招新、合作、新闻公告 |
| 成员中心 | 个人入口 | 普通用户、领队、管理员 | 查看个人资料、报名记录、借用记录、参与活动、人物贴 |
| 活动管理 | 活动生命周期管理 | 领队、管理员 | 活动立项、报名、名单、准备会、复盘、归档 |
| 线路资料库 | 线路经验沉淀 | 领队、管理员 | 管理线路向导、地区司机、风险、装备建议、历史复盘 |
| 一物一码装备系统 | 核心资产管理 | 领队、管理员 | 生成二维码、绑定装备、批量导出、扫码追溯、借还维修盘点 |
| 财务系统 | 核心账务管理 | 领队、管理员 | 活动预算、收支账单、票据、结算、归档、导出 |
| 模板与文件生成中心 | 标准材料生产 | 领队、管理员 | 通过占位符生成策划书、安全预案、财务表、二维码标签等 |
| 人物贴与浪人图鉴 | 宣传与活动成果 | 活动成员、领队、管理员 | 收集成员资料、照片和寄语，汇总进度并导出 DOCX + 照片 ZIP |
| 小程序助手 | 独立业务功能区 | 普通用户、领队、管理员 | 原生集成旧助手的队伍、任务、分组、配对、人物贴与文件工具 |
| 社团流程中心 | 可配置流程平台 | 领队、管理员 | 通过流程模板控制活动流程、审批流程、材料流程 |
| 管理后台 | 平台管理 | 管理员 | 用户、角色、内容、系统参数、模板、字典、审计 |
| 系统设置与审计日志 | 安全与运维 | 管理员 | 日志、异常、文件记录、权限变更记录 |

---

## 4. 网站信息架构与导航设计

### 4.1 顶部导航

普通游客或未登录用户看到：

```text
首页 | 逐浪介绍 | 活动风采 | 线路故事 | 招新与报名 | 联系我们 | 登录
```

普通用户登录后看到：

```text
首页 | 活动广场 | 我的逐浪 | 小程序助手 | 人物贴 | 资料下载
```

领队登录后看到：

```text
首页 | 活动管理 | 线路资料库 | 装备系统 | 财务系统 | 模板中心 | 人物贴 | 小程序助手 | 流程中心
```

管理员登录后看到：

```text
首页 | 内容管理 | 活动管理 | 线路资料库 | 装备系统 | 财务系统 | 模板中心 | 人物贴 | 小程序助手 | 流程中心 | 系统管理
```

### 4.2 小程序助手的独立入口

小程序助手在网站中以一级导航呈现。当前页面路径为：

```text
/mini-helper             # 统一助手工作台
/mini-helper/dashboard   # 兼容地址，重定向到统一工作台
/people-card             # 人物贴与浪人图鉴
/member                  # 本人资料与领队申请；安全目录用于助手队伍管理
```

---

## 5. 角色与权限设计

### 5.1 三类基础角色

| 角色 | 权限定位 | 可访问内容 |
|---|---|---|
| 普通用户 | 基础查看和个人参与 | 官网公开内容、活动广场、个人报名、个人借用记录、个人人物贴、小程序助手中面向成员的功能 |
| 领队 | 业务查看和活动管理 | 查看所有业务内容，管理自己负责或被授权的活动、线路、装备申请、财务草稿、人物贴、小程序助手任务 |
| 管理员 | 全量管理 | 管理所有用户、角色、活动、线路、装备、财务、模板、流程、小程序助手、官网内容和系统设置 |

### 5.2 权限矩阵

| 功能 | 普通用户 | 领队 | 管理员 |
|---|---:|---:|---:|
| 查看官网公开内容 | 是 | 是 | 是 |
| 查看活动广场 | 是 | 是 | 是 |
| 提交活动报名 | 是 | 是 | 是 |
| 查看活动名单 | 仅本人参与活动 | 自己管理或参与的活动 | 全部活动 |
| 创建活动 | 否 | 是 | 是 |
| 删除活动 | 否 | 自己管理的活动 | 是 |
| 查看线路资料库 | 基础公开线路 | 全部 | 全部 |
| 新建/编辑线路 | 否 | 是 | 是 |
| 查看装备公开信息 | 基础信息 | 全部 | 全部 |
| 生成装备二维码 | 否 | 否 | 是 |
| 绑定/解绑装备二维码 | 否 | 否/部分授权 | 是 |
| 扫码借用/归还装备 | 本人直接操作 | 否，仅复核记录 | 否，仅管理记录 |
| 查看财务汇总 | 否 | 授权活动 | 全部 |
| 创建账单 | 否 | 授权活动草稿 | 是 |
| 审核财务 | 否 | 否/可配置 | 是 |
| 使用模板生成文件 | 个人可见模板 | 业务模板 | 全部模板 |
| 使用人物贴系统 | 参与活动时投稿本人内容 | 自己管理活动的进度与导出；作为参与者时仅本人投稿 | 全部活动进度与导出，非参与时不可投稿 |
| 使用小程序助手 | 查看概览、分组和本人配对 | 管理自己活动的队伍、任务、分组和配对 | 管理全部活动 |
| 管理流程模板 | 否 | 否 | 是 |
| 管理用户角色 | 否 | 否 | 是 |
| 查看审计日志 | 否 | 否 | 是 |

### 5.3 RBAC 数据库模型

RBAC 不只写死三种角色，而是用表管理角色和权限，三种角色作为系统内置角色。

```text
sys_user
sys_role
sys_permission
sys_user_role
sys_role_permission
sys_login_log
sys_audit_log
```

---

## 6. 重新设计后的系统架构

### 6.1 整体架构

```text
浏览器 / 移动端 Web
        │
        ▼
前端应用层 Vue 3 + TypeScript
        │
        ├── 官网前台
        ├── 成员中心
        ├── 领队工作台
        ├── 管理后台
        └── 小程序助手独立功能区
        │
        ▼
API 网关 / 后端入口 Spring Boot
        │
        ├── Auth 模块：登录、Token、权限
        ├── User 模块：用户、成员、角色
        ├── CMS 模块：官网内容、活动风采
        ├── Activity 模块：活动管理
        ├── Route 模块：线路资料库
        ├── Equipment 模块：一物一码装备系统
        ├── Finance 模块：财务系统
        ├── Workflow 模块：社团流程中心
        ├── Template 模块：模板与文件生成
        ├── PeopleCard 模块：人物贴生成
        ├── MiniHelper 模块：小程序助手
        ├── File 模块：文件上传、下载、归档
        ├── QRCode 模块：二维码生成、批量导出
        └── Audit 模块：审计日志
        │
        ▼
MariaDB 数据库 + 文件存储 + Redis 可选
```

### 6.2 前后端分离职责

| 层级 | 职责 | 技术建议 |
|---|---|---|
| 前端 | 页面展示、表单、二维码预览、文件下载、权限菜单、管理后台 | Vue 3 + TypeScript + Vite + Element Plus |
| 后端 | 业务逻辑、权限校验、二维码生成、文件生成、流程流转、数据归档 | Spring Boot 3.2 + Java 17 |
| 数据库 | 存储结构化业务数据 | MariaDB 10.6+ |
| 缓存 | 登录状态、字典、临时导出任务状态 | Redis，可选 |
| 文件存储 | 图片、票据、导出文件、二维码压缩包、模板文件 | 本地磁盘起步，后续可换 OSS / COS |
| 部署 | 网站、API、数据库分离部署 | Nginx + Spring Boot Jar + MariaDB |

### 6.3 模块依赖关系

```text
Auth/RBAC 是所有模块的基础
File 是所有导入导出模块的基础
Template 依赖 File 和 Placeholder
QRCode 依赖 Equipment 和 File
Workflow 可被 Activity、Route、Finance 调用
MiniHelper 与 PeopleCard、Route、Task、File 有业务关联
Finance 与 Activity 强绑定
Equipment 与 Activity、QRCode 强绑定
CMS 可引用 Activity、Route、PeopleCard 的公开内容
```

---

## 7. 后端模块设计

建议采用模块化单体架构，先避免微服务复杂度。每个模块有独立 controller、service、repository、entity、dto、vo、mapper。

```text
backend/
├── src/main/java/cn/shu/zhulang/
│   ├── ZhulangApplication.java
│   ├── common/                  # 通用返回、异常、分页、枚举、工具类
│   ├── config/                  # Spring、Swagger、Security、MyBatis 配置
│   ├── modules/
│   │   ├── auth/                # 登录、Token、会话
│   │   ├── rbac/                # 角色、权限、菜单
│   │   ├── user/                # 用户、成员档案
│   │   ├── cms/                 # 官网内容管理
│   │   ├── activity/            # 活动管理
│   │   ├── route/               # 线路资料库
│   │   ├── equipment/           # 装备与二维码
│   │   ├── finance/             # 财务系统
│   │   ├── workflow/            # 流程模板与实例
│   │   ├── template/            # 模板与占位符
│   │   ├── peoplecard/          # 人物贴
│   │   ├── minihelper/          # 小程序助手
│   │   ├── file/                # 文件中心
│   │   ├── qrcode/              # 二维码服务
│   │   └── audit/               # 审计日志
│   └── infrastructure/          # 数据库、存储、导出、第三方服务封装
└── src/main/resources/
    ├── application.yml
    ├── mapper/
    └── db/migration/
```

### 7.1 每个模块内部结构

以装备模块为例：

```text
modules/equipment/
├── controller/
│   ├── EquipmentController.java
│   ├── EquipmentQrController.java
│   └── EquipmentBorrowController.java
├── service/
│   ├── EquipmentService.java
│   ├── EquipmentQrService.java
│   ├── EquipmentBorrowService.java
│   └── EquipmentInventoryService.java
├── repository/
│   └── EquipmentRepository.java
├── mapper/
│   └── EquipmentMapper.java
├── entity/
│   ├── Equipment.java
│   ├── EquipmentQrCode.java
│   ├── EquipmentBorrowRecord.java
│   └── EquipmentMaintenanceRecord.java
├── dto/
│   ├── EquipmentCreateDTO.java
│   ├── EquipmentQrGenerateDTO.java
│   └── EquipmentBatchExportDTO.java
└── vo/
    ├── EquipmentDetailVO.java
    └── EquipmentQrExportVO.java
```

---

## 8. 前端模块设计

### 8.1 前端目录结构

```text
frontend/
├── src/
│   ├── api/                     # API 请求封装
│   │   ├── auth.ts
│   │   ├── activity.ts
│   │   ├── equipment.ts
│   │   ├── finance.ts
│   │   ├── miniHelper.ts
│   │   └── template.ts
│   ├── assets/
│   ├── components/              # 通用组件
│   │   ├── PermissionButton.vue
│   │   ├── FileUploader.vue
│   │   ├── QrCodePreview.vue
│   │   ├── ExportTaskPanel.vue
│   │   └── PlaceholderForm.vue
│   ├── layouts/
│   │   ├── PublicLayout.vue
│   │   ├── MemberLayout.vue
│   │   ├── LeaderLayout.vue
│   │   └── AdminLayout.vue
│   ├── router/
│   ├── stores/
│   ├── views/
│   │   ├── public/              # 官网展示
│   │   ├── member/              # 成员中心
│   │   ├── leader/              # 领队工作台
│   │   ├── admin/               # 管理后台
│   │   ├── activity/
│   │   ├── route/
│   │   ├── equipment/
│   │   ├── finance/
│   │   ├── template/
│   │   ├── peoplecard/
│   │   ├── minihelper/          # 小程序助手独立功能区
│   │   └── workflow/
│   ├── utils/
│   └── main.ts
└── package.json
```

### 8.2 页面路由规划

```text
/                         官网首页
/about                    逐浪介绍
/activities               活动风采
/routes/stories           线路故事
/recruit                  招新页面
/login                    登录
/member                   成员中心
/activity                 活动管理
/route                    线路资料库
/equipment                一物一码装备系统
/finance                  财务系统
/template                 模板与文件生成中心
/people-card              人物贴系统
/mini-helper              小程序助手
/workflow                 社团流程中心
/admin                    管理后台
```

---

## 9. 逐浪小助手完整集成

### 9.1 定位

逐浪小助手已经作为网站一级功能完成原生集成。旧版后端、微信小程序和 Excel 转 Word 工具仅作为业务行为参考；新实现复用当前平台的 JWT、RBAC、活动、成员和文件边界，不使用 iframe，也不连接旧版数据库或复制旧版部署凭据。

旧版中的 `route` 表示一次活动队伍，不等同于新平台的户外线路资料；旧版中的 `task` 表示天使主人配对，不等同于新平台的轻量任务。集成时分别映射到 `Activity` 与 `MiniHelper Pairing`，避免同名概念混用。

### 9.2 小程序助手一级页面

```text
小程序助手
├── 助手首页 Dashboard
├── 活动队伍与多领队管理
├── 轻量任务管理
├── 均衡随机分组
├── 随机 / 性别天使主人
├── 人物贴与浪人图鉴
├── XLSX 名单导出
└── Excel 转 Word
```

### 9.3 小程序助手功能说明

| 子功能 | 说明 | 与其他模块关系 |
|---|---|---|
| 助手首页 | 选择可访问活动，展示任务、最新分组和最新配对 | 聚合入口 |
| 队伍管理 | 管理活动成员、主领队和共同领队 | 复用 Activity 模块 |
| 任务助手 | 创建任务、分配负责人、更新状态与截止时间 | MiniHelper 独立任务 |
| 分组助手 | 将当前有效成员均衡随机分组并保存结果 | MiniHelper 分组 |
| 天使主人 | 生成随机单环或最大跨性别匹配；成员仅查看本人结果 | MiniHelper 配对 |
| 人物贴 | 填写资料、照片、全体及逐人寄语，查看进度并打包导出 | PeopleCard 模块 |
| 文件工具 | 导出真实 XLSX；将 `.xls/.xlsx` 的记录转换为 DOCX | MiniHelper 导出 |

### 9.4 小程序助手与其他模块的边界

小程序助手不是简单重复其他模块，而是作为“活动现场和活动准备的轻量工具台”。

| 业务对象 | 主数据模块 | 小程序助手中的使用方式 |
|---|---|---|
| 用户 | Auth / Member 模块 | 安全公开资料、领队资格、分组和投稿主体 |
| 活动 | Activity 模块 | 唯一活动主数据、成员和多领队关系 |
| 线路 | Route 模块 | 保持户外线路资料语义，不承载旧版活动队伍 |
| 人物贴 | PeopleCard 模块 | 本人投稿、管理者进度和 ZIP 导出 |
| 文件 | File / MiniHelper 模块 | 受控下载、XLSX/DOCX 生成 |
| 任务 | MiniHelper 模块 | 助手内轻量任务，与配对批次分离 |
| 分组与配对 | MiniHelper 模块 | 独立保存批次结果并实施成员隐私隔离 |

### 9.5 小程序助手数据库表

```text
mini_helper_session          # 一次活动助手工作台
mini_helper_task             # 助手任务
mini_helper_group            # 分组批次
mini_helper_group_member     # 分组成员
mini_helper_pairing_batch    # 天使主人/随机匹配批次
mini_helper_pairing_result   # 匹配结果
mini_helper_export_record    # 助手导出记录
```

成员资料、多领队和人物贴分别落在 `sys_user`、`activity_leader`、`people_card_submission` 与 `people_card_message`。活动删除时会同步清理助手、人物贴和受管照片，避免孤儿数据。

---

## 10. 一物一码装备系统

### 10.1 功能目标

一物一码是本平台的核心模块。每一件装备必须有唯一装备编号和唯一二维码。二维码可以被批量生成、绑定、打印、导出、贴在装备上。扫码后根据权限显示不同内容。

### 10.2 核心流程

```text
管理员创建装备分类
        │
        ▼
录入装备基础信息
        │
        ▼
生成装备编号
        │
        ▼
生成二维码记录
        │
        ▼
绑定二维码与装备
        │
        ▼
批量导出二维码 PDF/ZIP/XLSX
        │
        ▼
打印并贴到装备
        │
        ▼
扫码查看、借用、归还、维修、盘点、追溯
```

### 10.3 二维码内容设计

二维码不直接暴露敏感信息，建议二维码内容为 URL：

```text
https://zhulang.example.com/equipment/scan/{qr_token}
```

扫码后由后端根据 `qr_token` 查询绑定装备，再根据用户权限返回不同信息。

### 10.4 扫码展示权限

| 用户身份 | 扫码可见内容 |
|---|---|
| 未登录用户 | 装备编号、名称、基础说明、联系管理员提示 |
| 普通用户 | 装备基础信息、借用状态、申请入口 |
| 领队 | 装备详细信息、借还记录、活动关联、状态变更入口 |
| 管理员 | 全部信息、绑定/解绑、维修、报废、盘点、二维码重置 |

### 10.5 批量导出二维码

必须支持以下导出方式：

| 导出类型 | 用途 |
|---|---|
| PDF 标签页 | 直接打印贴纸，每个标签含二维码、装备编号、名称 |
| ZIP 图片包 | 每个二维码一张 PNG/SVG，适合后期排版 |
| XLSX 对照表 | 装备编号、名称、二维码链接、绑定状态、打印状态 |
| 单个二维码下载 | 单件装备补打 |

### 10.6 装备模块 MariaDB 表

```text
equipment_category
equipment_item
equipment_qr_code
equipment_qr_export_batch
equipment_qr_export_item
equipment_bind_log
equipment_status_log
equipment_borrow_record
equipment_maintenance_record
equipment_inventory_batch
equipment_inventory_item
```

---

## 11. 财务系统 MariaDB 规范设计

### 11.1 财务系统定位

财务系统用于活动级别账务归档，不能只依靠 Excel。Excel 可以作为导入导出格式，但 MariaDB 是唯一可信主账本。财务系统必须支持活动预算、收款、支出、票据、成员结算、审核、归档和导出。

### 11.2 财务流程

```text
活动立项
  │
  ├── 创建活动预算
  ├── 录入预算明细
  ├── 活动报名收款
  ├── 活动支出登记
  ├── 上传票据
  ├── 财务审核
  ├── 活动结算
  ├── 成员多退少补
  └── 归档导出
```

### 11.3 财务表设计

```text
finance_account              # 收付款账户
finance_subject              # 财务科目
finance_budget               # 活动预算主表
finance_budget_item          # 活动预算明细
finance_bill                 # 账单主表
finance_bill_item            # 账单明细
finance_receipt              # 票据附件
finance_payment_record       # 收付款记录
finance_voucher              # 会计凭证/归档凭证
finance_settlement           # 活动结算主表
finance_settlement_member    # 成员结算明细
finance_audit_log            # 财务审核日志
```

### 11.4 财务数据规范

1. 金额字段统一使用 `DECIMAL(12,2)`，禁止使用浮点数。
2. 所有财务单据必须有状态：`draft`、`submitted`、`approved`、`rejected`、`archived`。
3. 每一笔支出应关联活动、科目、经办人、票据文件。
4. 每一次审核必须记录审核人、时间、结论、备注。
5. 财务归档后默认不可修改，如需修改必须走“反归档”或“调整记录”。

---

## 12. 社团流程中心与占位符机制

### 12.1 设计目标

社团流程存在多种类型：活动流程、装备借用流程、线路收集流程、财务报销流程、招新流程、宣传流程。系统不能把流程写死，而应该通过模板、步骤和占位符来控制。

### 12.2 流程模板示例

```text
活动标准流程模板
├── 活动立项
├── 线路资料填写
├── 风险评估
├── 装备准备
├── 准备会
├── 报名确认
├── 活动执行
├── 财务结算
├── 人物贴生成
└── 复盘归档
```

### 12.3 占位符示例

| 占位符 | 含义 |
|---|---|
| {{activity_name}} | 活动名称 |
| {{activity_date}} | 活动日期 |
| {{leader_name}} | 领队姓名 |
| {{route_name}} | 线路名称 |
| {{risk_summary}} | 风险摘要 |
| {{equipment_list}} | 装备清单 |
| {{meeting_time}} | 准备会时间 |
| {{budget_total}} | 预算总额 |
| {{member_list}} | 成员名单 |
| {{qr_code_table}} | 二维码表格 |

### 12.4 流程数据库表

```text
workflow_template
workflow_step_template
workflow_field_placeholder
workflow_instance
workflow_step_instance
workflow_field_value
workflow_action_log
```

---

## 13. 模板与文件生成中心

### 13.1 定位

模板中心是所有可下载文件的统一生产工厂。活动策划书、安全预案、准备会材料、装备二维码标签、装备清单、财务表、人物贴、复盘报告、小程序助手导出文件，都应通过模板中心统一生成。

### 13.2 模板类型

| 模板类型 | 输出格式 | 说明 |
|---|---|---|
| 活动策划书 | DOCX/PDF | 活动立项材料 |
| 安全预案 | DOCX/PDF | 风险控制材料 |
| 准备会材料 | DOCX/PDF/PPTX | 领队准备会使用 |
| 装备清单 | XLSX/PDF | 活动装备准备 |
| 二维码标签 | PDF/ZIP | 装备二维码打印 |
| 财务预算表 | XLSX/PDF | 活动预算 |
| 财务结算表 | XLSX/PDF | 活动归档 |
| 人物贴 | PNG/PDF | 宣传与活动成果 |
| 小程序助手导出 | XLSX/PDF/ZIP | 名单、分组、任务、人物贴 |
| 复盘报告 | DOCX/PDF | 活动复盘归档 |

---

## 14. 活动、线路、人物贴与官网展示

### 14.1 活动管理

活动管理是连接线路、装备、财务、人物贴、小程序助手、官网展示的核心业务对象。

```text
activity
activity_member
activity_role_assignment
activity_meeting
activity_risk_assessment
activity_review
```

### 14.2 线路资料库

线路资料库要沉淀领队经验，支持线路向导、地区司机、风险、装备建议、准备会材料。

```text
route
route_guide
route_driver
route_risk
route_equipment_suggestion
route_meeting_material
route_version
```

### 14.3 人物贴系统

人物贴系统负责收集活动成员资料、照片和寄语，并为活动管理者生成归档包。

```text
people_card_template
people_card_batch
people_card_submission
people_card_message
```

### 14.4 官网展示

官网展示不是单独维护一套重复数据，而是从活动、线路、人物贴、CMS 中选择公开内容展示。

```text
cms_article
cms_banner
cms_gallery
cms_page
cms_publish_record
```

---

## 15. MariaDB 数据库总体分组

```text
系统权限类：sys_user, sys_role, sys_permission, sys_user_role, sys_role_permission, leader_application
官网内容类：cms_article, cms_banner, cms_page
活动管理类：activity, activity_member, activity_leader
线路资料类：route
装备二维码类：equipment_category, equipment_item, equipment_qr_code, equipment_qr_export_batch
财务管理类：finance_account, finance_subject, finance_budget, finance_bill, finance_settlement
模板文件类：template_definition, file_record, export_task
流程配置类：workflow_template, workflow_step_template, workflow_instance, workflow_step_instance
人物贴类：people_card_template, people_card_batch, people_card_submission, people_card_message
小程序助手类：mini_helper_session, mini_helper_task, mini_helper_group, mini_helper_group_member, mini_helper_pairing_batch, mini_helper_pairing_result, mini_helper_export_record
审计日志类：sys_audit_log, sys_login_log, equipment_operation_log
```

---

## 16. 关键 API 设计

### 16.1 认证与权限

```text
POST   /api/auth/login
POST   /api/auth/logout
GET    /api/auth/me
GET    /api/menus/current
```

### 16.2 装备与二维码

```text
POST   /api/equipment/assets
GET    /api/equipment/assets?page=1&pageSize=20
GET    /api/equipment/assets/{id}
PUT    /api/equipment/assets/{id}
POST   /api/equipment/qrcodes/batch-generate
POST   /api/equipment/qrcodes/generate
POST   /api/equipment/qrcodes/bind
POST   /api/equipment/qrcodes/unbind
POST   /api/equipment/qrcodes/export-batch
GET    /api/equipment/qrcodes/export-batch/{id}/download
GET    /api/equipment/scan/{token}
GET    /api/equipment/scan/serial?code=
POST   /api/equipment/scan/{token}/borrow
POST   /api/equipment/scan/serial/borrow
POST   /api/equipment/scan/{token}/return
POST   /api/equipment/scan/serial/return
POST   /api/equipment/maintenance
POST   /api/equipment/inventory
```

> 装备租赁 v1 只开放二维码/序列号定位后的单件直接借还。旧通用借还接口、申请审批和交接式出库流程不属于本次上线范围。

### 16.3 财务系统

```text
POST   /api/finance/budgets
GET    /api/finance/budgets?activityId=
POST   /api/finance/bills
GET    /api/finance/bills?activityId=
POST   /api/finance/receipts/upload
POST   /api/finance/bills/{id}/submit
POST   /api/finance/bills/{id}/approve
POST   /api/finance/bills/{id}/reject
POST   /api/finance/settlements
GET    /api/finance/settlements/{id}/export
```

### 16.4 小程序助手

```text
GET    /api/mini-helper/activities
GET    /api/mini-helper/dashboard?activityId=
POST   /api/mini-helper/sessions
GET    /api/mini-helper/tasks?activityId=
POST   /api/mini-helper/tasks
PUT    /api/mini-helper/tasks/{id}
DELETE /api/mini-helper/tasks/{id}
POST   /api/mini-helper/groups/generate
GET    /api/mini-helper/groups/{id}
POST   /api/mini-helper/pairings/generate
GET    /api/mini-helper/pairings/my?activityId=
GET    /api/mini-helper/pairings/{id}
DELETE /api/mini-helper/pairings/{id}
POST   /api/mini-helper/export
GET    /api/mini-helper/exports/{id}/download
POST   /api/mini-helper/documents/convert
```

人物贴接口独立位于 `/api/people-cards/activities/{activityId}`，包含投稿保存、照片、进度和 ZIP 导出。

---

## 17. 旧版逐浪小助手集成结果

### 17.1 集成原则

1. 旧项目只作为需求与交互参考，不作为运行时依赖。
2. 所有页面已用 Vue 3 + TypeScript 重写，所有接口已进入 Spring Boot 3 模块。
3. 账号、角色、活动和文件统一复用新平台主数据，不保留第二套登录或数据库。
4. 原有静态密码、证书、绝对路径和服务器地址不进入新实现。
5. 旧源码目录已在功能对照和验收通过后删除；映射与验收依据保留在集成文档中。如需导入现场历史数据，应针对实际备份另写一次性、可审计的离线脚本。

### 17.2 旧功能映射

| 旧项目能力 | 新平台模块 | 新平台位置 |
|---|---|---|
| 登录、用户资料 | Auth / Member | 三身份认证、成员中心、安全成员目录 |
| `route` 活动队伍 | Activity | 活动、多领队、成员名单 |
| `task` 天使主人 | MiniHelper Pairing | 随机/性别匹配及本人私密结果 |
| 随机分组 | MiniHelper Group | 均衡分组及批次结果 |
| 人物贴资料与寄语 | PeopleCard | 自动保存、照片、进度、DOCX + ZIP |
| Excel 转 Word | MiniHelper Document | 浏览器上传并下载 DOCX |
| 名单导出 | MiniHelper Export | XLSX 生成与归属校验下载 |

---

## 18. 开发里程碑

### 18.1 MVP 版本

目标：先完成一体化网站骨架和最核心业务闭环。

| 模块 | MVP 范围 |
|---|---|
| 官网 | 首页、逐浪介绍、活动风采、招新页 |
| 权限 | 登录、普通用户、领队、管理员 |
| 活动 | 创建活动、报名、名单、归档 |
| 装备 | 装备录入、二维码生成、绑定、批量导出、扫码查看 |
| 财务 | 活动预算、账单、票据、结算、导出 |
| 小程序助手 | 助手首页、人物贴助手、分组/匹配、文件导出 |
| 模板 | 活动策划书、装备清单、二维码标签、财务结算表 |
| 文件 | 上传、下载、归档 |

### 18.2 第二阶段

| 模块 | 增强内容 |
|---|---|
| 流程中心 | 流程模板、字段占位符、步骤流转 |
| 线路资料库 | 线路版本、风险库、司机库、准备会材料 |
| 人物贴 | 可视化模板编辑、批量生成图片 |
| 装备 | 维修、报废、盘点、借还统计 |
| 财务 | 审核流、会计凭证、成员多退少补 |
| 小程序助手 | 任务看板增强、活动现场离线能力、按需历史数据导入工具 |

### 18.3 第三阶段

| 模块 | 长期扩展 |
|---|---|
| 官网 | SEO、合作方展示、图库、活动故事专题 |
| 数据分析 | 活动参与、装备使用、财务支出、成员成长 |
| 智能助手 | 自动生成活动文案、风险提示、准备会材料 |
| 移动端 | PWA 或小程序端同步 |
| 通知 | 邮件、企业微信、微信服务通知 |

---

## 19. 总结

本次重构后的逐浪平台应被理解为一个统一的一体化网站，而不是多个分散工具的拼接。平台核心是：

1. 所有功能统一在一个网站内完成。
2. 小程序助手作为独立一级模块，与装备、财务、活动、线路同等重要。
3. 一物一码装备系统、财务系统和逐浪小助手使用规范 MariaDB 表落库。
4. 通过 RBAC 实现普通用户、领队、管理员三类权限。
5. 通过流程中心和模板中心支持社团未来扩展。
6. 通过模块化前后端分离架构保证后续可维护、可交接、可继续开发。

最终效果应该是：新成员看到的是一个清晰、有吸引力的逐浪官网；普通成员能报名活动、查看个人内容、使用小程序助手；领队能管理活动、线路、装备、财务和人物贴；管理员能管理整个社团运营数据和网站内容。这个系统可以成为逐浪社团长期传承和规范化管理的数字基础设施。
