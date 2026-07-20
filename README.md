# 逐浪一体化网站平台

上海大学户外社团「逐浪」一体化网站平台，将官网展示、社团业务管理、装备一物一码、财务归档、模板生成、人物贴、小程序助手等能力统一整合在同一网站中。

## 快速开始

### 环境要求

| 组件 | 版本 |
|------|------|
| JDK | 17+ |
| Maven | 3.6+ |
| Node.js | 18+ |
| MariaDB | 10.6+ |

### 一键部署

```bash
# 推荐：打开交互式 WSL 控制台
bash scripts/start.sh

# 普通启动：生产服务 + cpolar，已有产物时不重建
bash scripts/start.sh normal

# 首次完整部署：构建、Nginx、systemd、cpolar、URL 同步与验收
bash scripts/start.sh deploy --install-deps

# 清理旧产物后重新构建并部署
bash scripts/start.sh rebuild

# 其他常用命令
bash scripts/start.sh status                    # 状态与全部 URL
bash scripts/start.sh debug                     # Vite + 本地 JDWP
bash scripts/start.sh logs backend --follow     # 持续查看后端日志
bash scripts/start.sh restart                   # 重启服务、刷新并同步公网域名
bash scripts/start.sh db backup                 # 数据库备份
bash scripts/start.sh stop                      # 停止应用与隧道
```

详见 [一键启动与WSL穿透指南.md](docs/一键启动与WSL穿透指南.md) 和 [Deployment.md](docs/Deployment.md)。

当前 RC 验收基线：后端单元测试、部署后 API 冒烟、前端类型检查/生产构建和 V1–V14 数据库迁移均纳入自动验收。真实手机摄像头与实体标签打印仍需现场签收，详见验收报告。

### 访问地址

| 场景 | 地址 |
|------|------|
| **cpolar 公网入口（推荐）** | 运行 `bash scripts/start.sh urls` 查看当前 HTTPS 域名 |
| 固定公网 IP 入口 | http://YOUR_SERVER_IP:8090 |
| 本机生产入口 | http://localhost:8090 |
| Vite 开发入口 | http://localhost:5173（仅 debug） |
| 本机后端 API | http://localhost:8080/api |

> WSL 内网穿透直接运行 `bash scripts/start.sh normal`；只有使用固定公网 IP 直连时，才需运行 `bash scripts/deploy.sh setup-external 你的公网IP或域名` 并在云安全组开放 TCP 8090。

### 初始账号与三身份注册

- 管理员账号为 `admin`；首次部署会生成强随机密码，并只写入本机、权限为 `600` 的 `docs/Root管理员账号.md`。
- 仓库仅提供不含凭据的 [Root管理员账号.example.md](docs/Root管理员账号.example.md)，真实账号文档已被 Git 忽略。
- 已部署环境以 `config/zhulang.env` 中的 `BOOTSTRAP_ADMIN_PASSWORD` 为准；修改后执行 `bash scripts/start.sh restart`。
- 首次运行会生成 `config/zhulang.env`（权限 `600`），领队/管理员邀请码保存在该文件中。
- 普通队员可直接用邮箱和密码注册；领队、管理员从各自入口注册时必须填写对应邀请码。
- 邮箱验证码发送链路已经具备，但当前默认 `REGISTRATION_REQUIRE_EMAIL_CODE=false`。SMTP 测试通过后再切换为 `true`。
- 公开示例领队/队员账号会由数据库迁移禁用，不能用于生产登录。
- 不得把 `config/zhulang.env` 或真实管理员文档提交到 GitHub。

## 项目结构

```
zhulang/
├── backend/          # Spring Boot 后端（模块化单体）
├── frontend/         # Vue 3 + TypeScript 前端
├── docs/             # 项目文档
├── scripts/          # 启动、停止、测试脚本
├── data/             # 文件上传与导出目录
└── logs/             # 运行日志
```

## MVP 功能范围

- **官网展示**：首页、逐浪介绍、活动风采、招新页
- **权限体系**：三身份独立登录/注册入口 + 邀请码隔离 + JWT/RBAC
- **活动管理**：创建活动、报名、多领队与成员名单管理
- **装备租赁系统 v1**：二维码品类批量生成 → 贴码后绑定唯一实物 → 二维码/序列号定位当前装备后直接借出 → 再次定位后归还，以及维修、盘点和统计
- **线路资料库**：线路信息维护与 GPX/KML/KMZ/GeoJSON 轨迹文件上传
- **数据库归档**：`db-export` / `db-import` 一键导出导入，详见 [Database.md](docs/Database.md)
- **财务系统**：活动预算、账单、审核、结算
- **逐浪小助手**：按活动管理队伍与任务、均衡随机分组、随机/性别天使主人、成员私密结果、XLSX 导出、Excel 转 Word
- **人物贴与浪人图鉴**：成员资料、照片与逐人寄语自动保存、收集进度、DOCX + 照片 ZIP 导出
- **模板中心**：占位符模板生成文件
- **文件中心**：上传与下载

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue 3 + TypeScript + Vite + Element Plus + Pinia |
| 后端 | Spring Boot 3.2 + MyBatis-Plus + Spring Security + JWT |
| 数据库 | MariaDB + Flyway 迁移 |
| 工具 | ZXing（二维码）、Apache POI（Excel 导出） |

## 文档索引

| 文档 | 说明 |
|------|------|
| [装备租赁设计文档.md](docs/装备租赁设计文档.md) | 装备租赁系统详细设计 |
| [装备系统三角色权限设计与验收.md](docs/装备系统三角色权限设计与验收.md) | 普通队员、领队、管理员三套装备工作台与强制权限边界 |
| [二维码与身份系统使用指南.md](docs/二维码与身份系统使用指南.md) | 三身份认证与一物一码操作手册 |
| [Architecture.md](docs/Architecture.md) | 架构说明 |
| [API.md](docs/API.md) | API 接口文档 |
| [逐浪小助手集成说明.md](docs/逐浪小助手集成说明.md) | 旧助手能力映射、权限边界、使用与验收说明 |
| [Database.md](docs/Database.md) | **数据库使用指南**（连接、查询、备份归档） |
| [Deployment.md](docs/Deployment.md) | 部署指南 |
| [一键启动与WSL穿透指南.md](docs/一键启动与WSL穿透指南.md) | 交互控制台、运行模式、cpolar 与日志指南 |
| [DevelopmentGuide.md](docs/DevelopmentGuide.md) | 开发规范与流程 |
| [装备租赁V1验收报告.md](docs/装备租赁V1验收报告.md) | v1 范围、自动化验证与人工签收项 |
| [性能与低功耗运行报告.md](docs/性能与低功耗运行报告.md) | CPU/内存根因、优化结果与运维命令 |

## 开发流程

1. 阅读 [LowLevelDesignDocument.md](docs/LowLevelDesignDocument.md) 了解业务设计
2. 按 [DevelopmentGuide.md](docs/DevelopmentGuide.md) 搭建本地环境
3. 后端修改后执行 `(cd backend && mvn verify)`，前端修改后执行 `(cd frontend && npm run build)`
4. 提交前运行 `bash scripts/test-api.sh` 确认联调通过

## 许可证

本项目为上海大学户外社团逐浪内部使用。
