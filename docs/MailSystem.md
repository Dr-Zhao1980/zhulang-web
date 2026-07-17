# 逐浪邮件系统设计

## 现状说明：为什么之前发不出邮件？

当前系统**默认不会真实发信**，原因如下：

| 条件 | 当前默认值 | 结果 |
|------|-----------|------|
| `MAIL_DEV_MODE` | `true` | 开发模式，只写日志 |
| `MAIL_HOST` | 空 | 无 SMTP 服务器 |
| `MAIL_ENABLED` | `false` | 未启用发信 |

因此注册时 API 返回 200，但验证码只会出现在 `logs/backend.log`，**不会进入 QQ 邮箱**。

启用真实发信需同时满足：

```
MAIL_ENABLED=true
MAIL_DEV_MODE=false
MAIL_HOST=你的SMTP地址
MAIL_USERNAME=zhulang@你的域名
MAIL_PASSWORD=邮箱密码
```

---

## 架构设计

```
┌─────────────────┐     SMTP:587      ┌──────────────────┐
│  逐浪后端        │ ───────────────▶ │  PMail 自建邮服   │
│  MailSendService│                   │  (Docker 可选)    │
│  zhulang@domain │                   │  发信/收信/DKIM   │
└────────┬────────┘                   └──────────────────┘
         │
         ▼
┌─────────────────┐
│  sys_mail_config │  ← 配置存数据库，随 db-export 迁移
│  sys_mail_log    │  ← 发信日志
└─────────────────┘
         ▲
┌─────────────────┐
│  config/mail.env │  ← 敏感密码放环境变量，随服务器迁移
└─────────────────┘
```

### 配置优先级

1. **环境变量**（`config/mail.env`）— 适合密码、临时覆盖
2. **数据库**（`sys_mail_config`）— 适合域名、端口等，随库迁移
3. **默认值** — 开发模式

### 发件地址规范

推荐格式：**`zhulang@mail.你的域名.com`**

- `zhulang` — 固定发件账号前缀（系统通知）
- `mail.你的域名.com` — PMail 配置的邮件域名

---

## 部署 PMail（推荐）

参考开源项目 [PMail](https://github.com/Jinnrry/PMail) 自建域名邮箱，数据落在 `data/pmail/config`，**迁移时整目录拷贝即可**。

### 1. 启动 PMail

```bash
mkdir -p data/pmail/config
docker compose -f config/docker-compose.mail.yml up -d
```

### 2. 完成引导

浏览器访问 `http://服务器IP:8081`，按 PMail 向导配置：

- 域名：如 `mail.yourdomain.com`
- 创建邮箱账号：`zhulang@mail.yourdomain.com`
- 配置 DKIM / SPF（提高送达率，可用 [mail-tester.com](https://www.mail-tester.com/) 检测）

### 3. 防火墙

需开放：25, 587, 465, 80/443（PMail Web），详见 PMail 文档。

### 4. 配置逐浪发信

复制并编辑：

```bash
cp config/mail.env.example config/mail.env
```

```bash
MAIL_ENABLED=true
MAIL_DEV_MODE=false
MAIL_HOST=127.0.0.1
MAIL_PORT=587
MAIL_FROM=zhulang@mail.yourdomain.com
MAIL_USERNAME=zhulang@mail.yourdomain.com
MAIL_PASSWORD=PMail中设置的密码
MAIL_DOMAIN=mail.yourdomain.com
```

### 5. 重启逐浪

```bash
bash scripts/deploy.sh restart
```

---

## 服务器迁移清单

迁移到新服务器时，按顺序执行：

| 步骤 | 内容 | 路径 |
|------|------|------|
| 1 | 导出数据库（含邮件配置） | `bash scripts/db-export.sh` |
| 2 | 复制邮件环境变量 | `config/mail.env` |
| 3 | 复制 PMail 数据 | `data/pmail/config/` |
| 4 | 复制逐浪平台配置 | `config/zhulang.env` |
| 5 | 新服务器导入数据库 | `bash scripts/db-import.sh xxx.sql.gz` |
| 6 | 启动 PMail + 逐浪 | `deploy.sh init` 或 `restart` |
| 7 | 更新 DNS（A/MX/SPF/DKIM） | 指向新服务器 IP |

---

## API 接口

### 公开

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/auth/mail-status` | 当前发信模式（DEV_LOG / SMTP） |

### 管理员

| 方法 | 路径 | 权限 | 说明 |
|------|------|------|------|
| GET | `/api/admin/mail/settings` | system:admin | 查看邮件配置 |
| PUT | `/api/admin/mail/settings` | system:admin | 更新配置 |
| POST | `/api/admin/mail/test` | system:admin | 发送测试邮件 |
| GET | `/api/admin/mail/logs` | system:admin | 发信日志 |

---

## 开发模式

未配置 SMTP 时，系统自动进入 `DEV_LOG` 模式：

- 验证码写入 `logs/backend.log`
- 同时记录到 `sys_mail_log`（status=DEV）
- 注册流程可正常走完

搜索日志：

```bash
grep -A3 "DEV.*邮件" logs/backend.log
grep "验证码" logs/backend.log
```

---

## 不使用 PMail 的替代方案

任意 SMTP 均可，例如 QQ 邮箱授权码：

```bash
MAIL_HOST=smtp.qq.com
MAIL_PORT=587
MAIL_USERNAME=你的QQ邮箱
MAIL_PASSWORD=QQ邮箱授权码（非登录密码）
MAIL_FROM=你的QQ邮箱
MAIL_ENABLED=true
MAIL_DEV_MODE=false
```

QQ 邮箱需在设置中开启 SMTP 并生成授权码。
