# 逐浪平台开发规范与流程

## 1. 开发流程

```
需求分析 → 设计文档 → 模块开发 → 单元/联调测试 → 代码审查 → 部署
```

### 1.1 分支策略

| 分支 | 用途 |
|------|------|
| main | 稳定可部署版本 |
| develop | 日常开发集成分支 |
| feature/* | 功能开发分支 |
| fix/* | Bug 修复分支 |

### 1.2 提交规范

```
<type>(<scope>): <subject>

type: feat | fix | docs | refactor | test | chore
scope: auth | activity | equipment | finance | minihelper | ...
```

示例：
```
feat(equipment): 添加二维码 ZIP 批量导出
fix(finance): 修复账单审核状态流转
docs: 更新 API 文档
```

## 2. 后端开发规范

### 2.1 模块结构

每个业务模块遵循统一结构：

```
modules/<name>/
├── controller/    # REST 接口
├── service/       # 业务逻辑
├── mapper/        # MyBatis-Plus Mapper
├── entity/        # 数据库实体
├── dto/           # 请求参数
└── vo/            # 响应视图
```

### 2.2 命名约定

| 类型 | 规范 | 示例 |
|------|------|------|
| Controller | XxxController | ActivityController |
| Service | XxxService | ActivityService |
| Entity | 与表名对应 | Activity, ActivityMember |
| API 路径 | /api/模块名/资源 | /api/activities |
| 权限 code | 模块:操作 | activity:write |

### 2.3 新增模块步骤

1. 在 `db/migration/` 添加 Flyway SQL
2. 创建 entity + mapper
3. 实现 service 业务逻辑
4. 创建 controller 并添加 `@RequirePermission`
5. 更新 `docs/API.md`
6. 前端添加 api 封装和页面

### 2.4 异常处理

- 业务异常：抛出 `BusinessException`
- 全局捕获：`GlobalExceptionHandler` 统一返回 `Result`
- 禁止在 controller 中 try-catch 吞掉异常

### 2.5 数据库规范

- 连接、查询、备份归档操作见 **[Database.md](Database.md)**
- 金额字段：`DECIMAL(12,2)`
- 逻辑删除：`deleted` 字段 + `@TableLogic`
- 时间字段：`LocalDateTime`，数据库 `DATETIME`
- 迁移脚本：只增不改（V1, V2, V3...）

## 3. 前端开发规范

### 3.1 目录约定

| 目录 | 用途 |
|------|------|
| src/api/ | API 请求函数 |
| src/stores/ | Pinia 状态 |
| src/views/ | 页面组件 |
| src/layouts/ | 布局组件 |
| src/components/ | 通用组件 |

### 3.2 新增页面步骤

1. 在 `src/views/` 创建页面组件
2. 在 `src/router/index.ts` 注册路由
3. 在 `src/api/` 添加 API 函数
4. 在 AuthService 菜单配置中添加导航（如需）

### 3.3 权限控制

```vue
<el-button v-if="auth.hasPermission('activity:write')">创建</el-button>
```

### 3.4 代码风格

- 使用 TypeScript
- 组件使用 `<script setup lang="ts">`
- API 调用通过 `src/api/` 封装，不在组件中直接 axios

## 4. 测试要求

### 4.1 联调测试

每次功能变更后运行：

```bash
bash scripts/test-api.sh
```

### 4.2 手动测试清单

- [ ] 三种角色登录后菜单正确
- [ ] 活动创建 → 报名 → 添加共同领队 → 管理名单
- [ ] 装备录入 → 生成二维码 → 扫码查看
- [ ] 财务预算 → 账单 → 提交 → 审核
- [ ] 小程序助手 → 创建任务 → 均衡分组 → 随机/性别匹配 → 成员仅见本人结果
- [ ] 人物贴 → 资料/照片/逐人寄语自动保存 → 进度 → DOCX + 照片 ZIP
- [ ] Excel 名单导出与 Excel 转 Word 下载
- [ ] 模板生成 → 下载文件

## 5. 权限矩阵（MVP）

| 功能 | MEMBER | LEADER | ADMIN |
|------|:------:|:------:|:-----:|
| 查看官网 | ✓ | ✓ | ✓ |
| 活动报名 | ✓ | ✓ | ✓ |
| 创建活动 | ✗ | ✓ | ✓ |
| 装备二维码 | ✗ | ✗ | ✓ |
| 财务审核 | ✗ | ✗ | ✓ |
| 小程序助手 | 相关活动只读，配对仅本人 | 自己管理的活动读写；其他参与活动按成员权限 | 全部活动管理，配对可全量审核 |
| 人物贴 | 参与活动时仅本人投稿 | 管理活动进度/导出；作为参与者时仅本人投稿 | 全部活动进度/导出；非参与时不可投稿 |
| 系统管理 | ✗ | ✗ | ✓ |

## 6. 里程碑

### MVP（当前版本）

官网 + 权限 + 活动 + 装备 + 财务 + 小程序助手 + 模板 + 文件

### 第二阶段

- 流程中心完整流转
- 线路资料库增强
- 人物贴可视化编辑
- 装备维修/盘点
- 小助手活动现场离线能力与按需历史数据导入工具

### 第三阶段

- 数据分析
- 移动端 PWA
- 通知系统

## 7. 参考文档

- [LowLevelDesignDocument.md](LowLevelDesignDocument.md) — 完整系统设计
- [Architecture.md](Architecture.md) — 架构说明
- [API.md](API.md) — 接口文档
- [逐浪小助手集成说明.md](逐浪小助手集成说明.md) — 旧版能力映射、使用与验收
- [Deployment.md](Deployment.md) — 部署指南
