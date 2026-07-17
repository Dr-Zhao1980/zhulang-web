# 逐浪平台部署指南

## 1. 部署端口

| 服务 | 默认端口 | 说明 |
|------|----------|------|
| 生产入口 | **8090** | Nginx 静态前端 + `/api` 反向代理 |
| 前端开发 | **5173** | 仅 Debug/Vite 开发模式使用 |
| 后端 | **8080** | Spring Boot API |
| 数据库 | **3306** | MariaDB |

## 2. 环境准备

### 2.1 安装依赖（Ubuntu/Debian）

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk maven mariadb-server nodejs npm
```

### 2.2 创建数据库

```bash
sudo systemctl start mariadb
sudo mysql -e "
  CREATE DATABASE IF NOT EXISTS zhulang CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS 'zhulang'@'localhost' IDENTIFIED BY '<DB_PASSWORD>';
  GRANT ALL PRIVILEGES ON zhulang.* TO 'zhulang'@'localhost';
  FLUSH PRIVILEGES;
"
```

Flyway 会在后端首次启动时自动执行数据库迁移。

> 数据库连接、进入 MySQL 查询、备份归档等完整说明见 **[Database.md](Database.md)**。

### 2.3 快速进入数据库

```bash
# SSH 登录服务器后
mysql -u zhulang -p zhulang    # 密码: <DB_PASSWORD>

# 或直接执行查询
mysql -u zhulang -p<DB_PASSWORD> zhulang -e "SHOW TABLES;"
```

### 2.4 备份归档

```bash
bash scripts/deploy.sh db-export
bash scripts/deploy.sh db-import data/archives/zhulang_YYYYMMDD_HHMMSS.sql.gz
```

详见 [Database.md](Database.md) 第 6 节。

## 3. 构建与启动

### 3.1 一键收口部署脚本（推荐）

推荐优先使用 `scripts/one-click-deploy.sh`。它会在底层调用/复用 `deploy.sh`，并额外完成公网调试最容易漏掉的收尾工作：

- 自动识别当前 cpolar HTTPS 隧道地址；
- 更新 `config/zhulang.env` 中的 `ZHULANG_PUBLIC_URL` / `ZHULANG_PUBLIC_HOST`；
- 构建前后端；
- 刷新 systemd 后端服务与 Nginx 统一入口；
- 重启服务；
- 同步数据库中已有二维码的扫码 URL；
- 写入 `docs/Root管理员账号.md`；
- 运行 API 联调测试和公网 CORS 验证。

```bash
cd /path/to/zhulang

# 日常推荐，一条命令完成部署收口
bash scripts/one-click-deploy.sh

# 首次新机器部署，如缺 Java/Maven/Node/MariaDB/Nginx
bash scripts/one-click-deploy.sh --install-deps

# cpolar 自动识别失败时，手动指定终端 Forwarding 中的 HTTPS 地址
bash scripts/one-click-deploy.sh --public-url https://xxxx.r30.cpolar.top

# 只想部署、不跑联调测试
bash scripts/one-click-deploy.sh --skip-test
```

> cpolar 免费版每次重启可能换域名。换域名后请重新运行 `bash scripts/one-click-deploy.sh`，否则新生成或数据库中保存的二维码扫码地址可能还指向旧域名。

#### cpolar 低功耗单实例运行

不要长期在 Cursor/终端中执行 `cpolar http 8090`。项目提供受 systemd 管理的前台服务模板，并设置 50% 单核 CPU 与 256MB 内存上限：

```bash
bash scripts/cpolar-service.sh install
bash scripts/cpolar-service.sh status
bash scripts/cpolar-service.sh logs
```

安装命令会停止遗留的手工 cpolar 进程，只保留一个开机自启实例，并关闭不需要的 9200 管理面板。隧道仍指向 Nginx 的统一端口 `8090`。服务重启后再运行一次 `one-click-deploy.sh`，同步新的免费域名。

### 3.2 基础部署脚本

主脚本：`scripts/deploy.sh`，支持多种模式；生产后端由 systemd 管理、前端由 Nginx 托管，**IDE/终端关闭后仍可用**。

| 命令 | 说明 |
|------|------|
| `init` | 首次部署：安装依赖 → 建库 → 构建 → 启动 → 测试 |
| `start` | 后台启动全部服务（生产模式，前端用 dist 预览） |
| `debug` | Debug 模式（JDWP 5005 + 详细日志 + 前端 dev） |
| `stop` | 停止全部服务 |
| `restart` | 重启全部服务 |
| `status` | 查看数据库/前后端/PID 状态 |
| `kill-ports` | 杀死占用 8080/5173 的进程 |
| `init-db` | 安装并初始化 MariaDB 数据库 |
| `verify-db` | 验证 Flyway 建表结果 |
| `reset-db` | 重置数据库（需确认） |
| `build` | 构建前后端 |
| `logs [b\|f]` | 实时查看后端/前端日志 |
| `test` | 运行 API 联调测试 |

```bash
cd /path/to/zhulang

# 首次基础部署
bash scripts/deploy.sh init

# 日常启动
bash scripts/deploy.sh start

# 端口被占用时
bash scripts/deploy.sh kill-ports && bash scripts/deploy.sh start
```

兼容 PID 文件保存在 `logs/`。生产后端日志进入 systemd journal，开发/回退模式仍使用 `logs/*.log`。

### 3.3 手动启动

**后端**:

```bash
cd backend
mvn package -DskipTests
java -jar target/zhulang-1.0.0-SNAPSHOT.jar
```

**前端**:

```bash
cd frontend
npm install
npm run dev
```

### 3.4 生产构建

```bash
# 前端静态资源
cd frontend && npm run build
# 产物在 frontend/dist/

# 后端 JAR
cd backend && mvn package -DskipTests
```

## 4. 配置说明

后端配置文件：`backend/src/main/resources/application.yml`

### 4.1 初始管理员

| 项目 | 值 |
|------|----|
| 管理员账号 | `admin` |
| 管理员密码 | 首次部署随机生成，仅保存在服务器本机 |
| 权限范围 | 系统管理、内容管理、装备二维码、活动、线路、财务等全部权限 |

已部署环境以 `config/zhulang.env` 中的 `BOOTSTRAP_ADMIN_PASSWORD` 为准。修改后执行 `bash scripts/deploy.sh restart`，后端会同步新密码。

真实账号文档由部署脚本写入本机 `docs/Root管理员账号.md`（权限 `600`、Git 已忽略）；仓库只提交 [Root管理员账号.example.md](Root管理员账号.example.md)。

### 4.2 后端配置

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| server.port | 8080 | 后端端口 |
| spring.datasource.url | jdbc:mariadb://localhost:3306/zhulang | 数据库连接 |
| spring.datasource.username | zhulang | 数据库用户 |
| spring.datasource.password | <DB_PASSWORD> | 数据库密码 |
| `JWT_SECRET` | 首次部署随机生成 | JWT 密钥，位于 `config/zhulang.env` |
| `BOOTSTRAP_ADMIN_PASSWORD` | 首次部署随机生成 | 初始管理员密码；不得提交 Git |
| `LEADER_INVITE_CODE` / `ADMIN_INVITE_CODE` | 首次部署随机生成 | 受控身份注册邀请码 |
| `REGISTRATION_REQUIRE_EMAIL_CODE` | false | SMTP 完成后可开启邮箱验证注册 |
| zhulang.file.upload-dir | ./data/uploads | 上传目录 |
| zhulang.file.export-dir | ./data/exports | 导出目录 |
| zhulang.qrcode.base-url | http://localhost:5173/equipment/scan | 二维码扫码 URL 前缀 |

前端代理配置：`frontend/vite.config.ts`

```typescript
proxy: {
  '/api': { target: 'http://localhost:8080', changeOrigin: true }
}
```

## 5. Nginx 反向代理（可选）

```nginx
server {
    listen 80;
    server_name zhulang.example.com;

    location / {
        proxy_pass http://127.0.0.1:5173;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
    }
}
```

## 6. 外网访问（服务器部署）

服务器公网 IP 示例：`YOUR_SERVER_IP`

### 6.1 一键配置外网

```bash
bash scripts/deploy.sh setup-external YOUR_SERVER_IP   # Nginx + systemd + 防火墙
bash scripts/deploy.sh restart          # 重启使配置生效
```

### 6.2 访问地址

| 入口 | 地址 | 说明 |
|------|------|------|
| **推荐（Nginx）** | http://YOUR_SERVER_IP:8090 | 外网统一入口，API 自动代理 |
| 直连前端 | http://YOUR_SERVER_IP:5173 | 需防火墙已开放 5173 |
| 本机调试 | http://localhost:5173 | 仅服务器本地 |

### 6.3 云服务商安全组

除服务器 UFW 防火墙外，还需在**云控制台安全组**中开放：

- TCP **8090**（推荐，Nginx 外网入口）
- 不要对公网开放 8080/5173；生产统一从 8090 进入。

### 6.4 架构

```
外网用户 → :8090 (Nginx) → /api/* → 后端 :8080
                         → /*     → /var/www/zhulang 静态资源
```

配置文件：`config/zhulang.env`（权限须为 `600`，含私密参数）、`config/nginx-zhulang.conf`。不要把真实 env 文件提交到 Git。

## 7. 联调验证

```bash
bash scripts/test-api.sh
```

预期输出 19 项全部 PASS。

也可手动验证：

```bash
# 公开接口
curl http://localhost:8080/api/cms/public/home

# 登录
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"<ADMIN_INITIAL_PASSWORD>"}'

# 前端页面
curl -o /dev/null -w '%{http_code}' http://localhost:5173/
```

## 7. 日志

| 日志 | 路径 |
|------|------|
| 生产后端 | `journalctl -u zhulang-backend.service` |
| cpolar | `journalctl -u cpolar.service` |
| 开发/回退前端 | `logs/frontend.log` |

统一查看命令：`bash scripts/deploy.sh logs b`；cpolar 使用 `bash scripts/cpolar-service.sh logs`。

## 8. 停止服务

```bash
bash scripts/stop.sh
```

## 9. 常见问题

### 数据库连接失败

确认 MariaDB 已启动：`sudo systemctl status mariadb`

完整排查与连接方式见 [Database.md](Database.md)。

### 端口被占用

```bash
lsof -i :8080
lsof -i :5173
```

### Flyway 迁移冲突

开发环境可重置数据库：

```bash
sudo mysql -e "DROP DATABASE zhulang; CREATE DATABASE zhulang CHARACTER SET utf8mb4;"
# 重启后端，Flyway 将重新迁移
```

### 前端 API 404

确认后端已启动且 Vite proxy 配置正确。
