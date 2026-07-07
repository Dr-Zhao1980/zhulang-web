# 逐浪一体化网站平台

上海大学户外社团「逐浪」一体化网站平台，将官网展示、社团业务管理、装备一物一码、财务归档、模板生成、人物贴、小程序助手等能力统一整合在同一网站中。

## 快速开始

### 环境要求

| 组件 | 版本 |
|------|------|
| JDK | 17+ |
| Maven | 3.6+ |
| Node.js | 18+ |
| MariaDB / MySQL | 8.0+ |

### 一键部署

```bash
# 首次完整初始化（依赖 + 数据库 + 构建 + 启动 + 测试）
bash scripts/deploy.sh init

# 后台启动（IDE/终端关闭后仍运行）
bash scripts/deploy.sh start

# 其他常用命令
bash scripts/deploy.sh status      # 查看状态
bash scripts/deploy.sh restart     # 重启
bash scripts/deploy.sh debug       # Debug 模式 (JDWP:5005)
bash scripts/deploy.sh kill-ports  # 释放占用端口
bash scripts/deploy.sh stop        # 停止
bash scripts/deploy.sh logs        # 查看日志
bash scripts/deploy.sh test        # API 联调测试
```

详见 [docs/Deployment.md](docs/Deployment.md)。

### 访问地址

| 场景 | 地址 |
|------|------|
| **外网访问（推荐）** | http://124.223.57.110:8090 |
| 本机前端 | http://localhost:5173 |
| 本机后端 API | http://localhost:8080/api |

> 外网访问需先运行 `bash scripts/deploy.sh setup-external`，并在云安全组开放 TCP 8090。

### 测试账号

| 用户名 | 密码 | 角色 |
|--------|------|------|
| admin | admin123 | 管理员 |
| leader | leader123 | 领队 |
| member | member123 | 普通用户 |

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
- **权限体系**：JWT 登录 + RBAC（普通用户 / 领队 / 管理员）
- **活动管理**：创建活动、报名、名单查看
- **装备系统**：装备录入、二维码生成、扫码查看、批量导出
- **财务系统**：活动预算、账单、审核、结算
- **小程序助手**：助手会话、任务、随机分组、天使主人匹配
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
| [LowLevelDesignDocument.md](docs/LowLevelDesignDocument.md) | 系统设计文档（v3.0） |
| [Architecture.md](docs/Architecture.md) | 架构说明 |
| [API.md](docs/API.md) | API 接口文档 |
| [Deployment.md](docs/Deployment.md) | 部署指南 |
| [DevelopmentGuide.md](docs/DevelopmentGuide.md) | 开发规范与流程 |

## 开发流程

1. 阅读 [LowLevelDesignDocument.md](docs/LowLevelDesignDocument.md) 了解业务设计
2. 按 [DevelopmentGuide.md](docs/DevelopmentGuide.md) 搭建本地环境
3. 后端修改后执行 `mvn package`，前端修改后 Vite 热更新
4. 提交前运行 `bash scripts/test-api.sh` 确认联调通过

## 许可证

本项目为上海大学户外社团逐浪内部使用。
