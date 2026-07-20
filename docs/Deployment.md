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

> 数据库连接、进入 MariaDB 查询、备份归档等完整说明见 **[Database.md](Database.md)**。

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

### 3.1 WSL 一键控制台（推荐）

推荐优先使用 `scripts/start.sh`。无参数时显示交互菜单，带子命令时可以在终端或自动化脚本中直接使用：

```bash
cd /path/to/zhulang

bash scripts/start.sh                         # 交互菜单
bash scripts/start.sh normal                  # 快速生产启动 + cpolar
bash scripts/start.sh deploy --install-deps   # 首次完整部署
bash scripts/start.sh rebuild                 # 干净重建并部署
bash scripts/start.sh restart                 # 重启并刷新免费域名
bash scripts/start.sh debug                   # Vite + 本地 JDWP
bash scripts/start.sh status                  # 状态与所有 URL
bash scripts/start.sh logs backend --follow   # 后端日志
```

统一控制台会编排 `deploy.sh`、`one-click-deploy.sh` 和 `cpolar-service.sh`，完成：

- 检查 WSL systemd 与原生 Linux 工具；
- 启动或接管 cpolar 单实例，并等待当前 HTTPS 地址真实可访问；
- 更新 `config/zhulang.env` 中的 `ZHULANG_PUBLIC_URL` / `ZHULANG_PUBLIC_HOST`；
- 按 normal/deploy/rebuild 模式复用、构建或干净重建前后端；
- 刷新 systemd 后端服务与 Nginx 统一入口；
- 重启服务；
- 同步数据库中已有二维码的扫码 URL；
- 写入 `docs/Root管理员账号.md`；
- 运行 API 联调测试和公网 CORS 验证。

公网模式在拿不到可访问的新域名时会返回失败，不会用可能过期的旧域名冒充成功。完整模式、Debug 安全边界、日志和数据库命令见 [一键启动与WSL穿透指南.md](一键启动与WSL穿透指南.md)。

`scripts/one-click-deploy.sh` 仍作为底层非交互部署器保留。需要直接调用时，使用 `--with-cpolar` 才会主动启动和等待隧道：

```bash
bash scripts/one-click-deploy.sh --with-cpolar
bash scripts/one-click-deploy.sh --with-cpolar --clean-build
bash scripts/one-click-deploy.sh --with-cpolar --skip-build --skip-runtime-install --skip-test
```

#### cpolar 低功耗单实例运行

不要长期在 Cursor/终端中执行 `cpolar http 8090`。项目提供受 systemd 管理的前台服务模板，并设置 50% 单核 CPU 与 256MB 内存上限：

```bash
bash scripts/start.sh tunnel install
bash scripts/start.sh tunnel status
bash scripts/start.sh tunnel logs
```

安装、启动或重启命令会清理遗留的手工 cpolar 进程，只保留一个开机自启实例，并关闭不需要的管理面板。隧道仍指向 Nginx 的统一端口 `8090`；控制台会在终端显示经过访问验证的最新域名。

### 3.2 基础部署脚本

主脚本：`scripts/deploy.sh`，支持多种模式；生产后端由 systemd 管理、前端由 Nginx 托管，**IDE/终端关闭后仍可用**。

| 命令 | 说明 |
|------|------|
| `init` | 首次部署：安装依赖 → 建库 → 构建 → 启动 → 测试 |
| `start` | 后台启动全部服务（生产模式，前端用 dist 预览） |
| `debug` | Debug 模式（JDWP 仅 `127.0.0.1:5005` + 详细日志 + 前端 dev） |
| `stop` | 停止后端与 Vite；保留共享 Nginx/MariaDB |
| `restart` | 重启全部服务 |
| `status` | 查看数据库/前后端/PID 状态 |
| `kill-ports` | 杀死占用 8080/5173 的进程 |
| `init-db` | 安装并初始化 MariaDB 数据库 |
| `verify-db` | 验证 Flyway 建表结果 |
| `reset-db` | 重置数据库（需确认） |
| `build` | 构建前后端 |
| `rebuild` | 清理 `target/dist` 后重新构建 |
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

已部署环境以 `config/zhulang.env` 中的 `BOOTSTRAP_ADMIN_PASSWORD` 为准。修改后执行 `bash scripts/start.sh restart`，后端会同步新密码。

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

预期输出 21 项全部 PASS。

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

统一查看命令：

```bash
bash scripts/start.sh logs backend
bash scripts/start.sh logs nginx
bash scripts/start.sh logs cpolar
bash scripts/start.sh logs all --follow
```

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
