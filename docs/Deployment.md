# 逐浪平台部署指南

## 1. 部署端口

| 服务 | 默认端口 | 说明 |
|------|----------|------|
| 前端 | **5173** | Vue + Vite 开发/预览服务器 |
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
  CREATE USER IF NOT EXISTS 'zhulang'@'localhost' IDENTIFIED BY 'zhulang123';
  GRANT ALL PRIVILEGES ON zhulang.* TO 'zhulang'@'localhost';
  FLUSH PRIVILEGES;
"
```

Flyway 会在后端首次启动时自动执行数据库迁移。

## 3. 构建与启动

### 3.1 一键部署脚本（推荐）

主脚本：`scripts/deploy.sh`，支持多种模式，服务以 daemon 方式运行，**IDE/终端关闭后仍可用**。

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

# 首次部署
bash scripts/deploy.sh init

# 日常启动
bash scripts/deploy.sh start

# 端口被占用时
bash scripts/deploy.sh kill-ports && bash scripts/deploy.sh start
```

服务 PID 保存在 `logs/backend.pid` 和 `logs/frontend.pid`，日志在 `logs/*.log`。

### 3.2 手动启动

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

### 3.3 生产构建

```bash
# 前端静态资源
cd frontend && npm run build
# 产物在 frontend/dist/

# 后端 JAR
cd backend && mvn package -DskipTests
```

## 4. 配置说明

后端配置文件：`backend/src/main/resources/application.yml`

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| server.port | 8080 | 后端端口 |
| spring.datasource.url | jdbc:mariadb://localhost:3306/zhulang | 数据库连接 |
| spring.datasource.username | zhulang | 数据库用户 |
| spring.datasource.password | zhulang123 | 数据库密码 |
| zhulang.jwt.secret | (内置) | JWT 密钥，生产环境务必修改 |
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

服务器公网 IP 示例：`124.223.57.110`

### 6.1 一键配置外网

```bash
bash scripts/deploy.sh setup-external   # Nginx 反向代理 + 防火墙
bash scripts/deploy.sh restart          # 重启使配置生效
```

### 6.2 访问地址

| 入口 | 地址 | 说明 |
|------|------|------|
| **推荐（Nginx）** | c | 外网统一入口，API 自动代理 |
| 直连前端 | http://124.223.57.110:5173 | 需防火墙已开放 5173 |
| 本机调试 | http://localhost:5173 | 仅服务器本地 |

### 6.3 云服务商安全组

除服务器 UFW 防火墙外，还需在**云控制台安全组**中开放：

- TCP **8090**（推荐，Nginx 外网入口）
- TCP **5173**（可选，直连前端）

### 6.4 架构

```
外网用户 → :8090 (Nginx) → /api/* → 后端 :8080
                         → /*     → 前端 :5173
```

配置文件：`config/zhulang.env`（公网 URL）、`config/nginx-zhulang.conf`

## 7. 联调验证

```bash
bash scripts/test-api.sh
```

预期输出 13 项全部 PASS。

也可手动验证：

```bash
# 公开接口
curl http://localhost:8080/api/cms/public/home

# 登录
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}'

# 前端页面
curl -o /dev/null -w '%{http_code}' http://localhost:5173/
```

## 7. 日志

| 日志 | 路径 |
|------|------|
| 后端 | logs/backend.log |
| 前端 | logs/frontend.log |

## 8. 停止服务

```bash
bash scripts/stop.sh
```

## 9. 常见问题

### 数据库连接失败

确认 MariaDB 已启动：`sudo systemctl status mariadb`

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
