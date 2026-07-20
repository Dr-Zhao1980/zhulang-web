# 逐浪平台 · 数据库使用指南

本文说明逐浪平台数据库的位置、连接方式、日常查询、备份归档与注意事项。

---

## 1. 数据库在哪里

逐浪平台使用 **MariaDB 10.6+**，数据**不在项目代码目录里**，而是由 MariaDB 服务托管。

| 项目 | 值 |
|------|-----|
| 类型 | MariaDB 10.6+ |
| 主机 | `localhost`（仅服务器本机可直连） |
| 端口 | `3306` |
| 库名 | `zhulang` |
| 用户名 | `zhulang` |
| 密码 | `<DB_PASSWORD>` |

### 1.1 相关文件位置

| 内容 | 路径 |
|------|------|
| 后端连接配置 | `backend/src/main/resources/application.yml` |
| Flyway 建表/迁移脚本 | `backend/src/main/resources/db/migration/` |
| 一键导出脚本 | `scripts/db-export.sh` |
| 一键导入脚本 | `scripts/db-import.sh` |
| 归档备份目录 | `data/archives/`（`.sql.gz` 压缩包） |
| MariaDB 数据文件（系统默认） | `/var/lib/mysql/zhulang/` |

### 1.2 后端如何连接

```yaml
# backend/src/main/resources/application.yml
spring:
  datasource:
    url: jdbc:mariadb://localhost:3306/zhulang?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: zhulang
    password: <DB_PASSWORD>
```

表结构由 **Flyway** 在后端启动时自动迁移，脚本顺序：

```text
V1__init_schema.sql                         # 初始业务表结构
V2__seed_data.sql                           # 角色、权限和基础数据
V3__equipment_rental_system.sql             # 装备租赁增强
V4__qr_batch_traceability.sql               # 二维码批次与追溯字段
V5__auth_email_verification.sql             # 邮箱验证码与认证字段
V6__mail_system.sql                         # 邮件配置和发送记录
V7__registration_and_route_tracks.sql       # 三身份注册与线路轨迹
V8__disable_demo_users.sql                  # 禁用公开演示账号
V9__enforce_one_active_qr_per_asset.sql     # 一件装备最多一个活动二维码
V10__require_fresh_scan_for_equipment_return.sql # 归还必须重新定位
V11__disable_seed_admin_without_bootstrap.sql     # 禁用固定种子管理员密码
V12__separate_equipment_role_permissions.sql      # 装备三角色权限隔离
V13__mini_helper_full_integration.sql             # 多领队与逐浪小助手完整集成
V14__member_profiles_and_people_cards.sql         # 成员资料、领队申请与人物贴
```

2026-07-20 已在 MariaDB 10.6 上完成空库及兼容脏数据验收：**V1–V14 全部迁移成功，共 65 张表**；重复助手会话会归并，已取消的领队成员关系会恢复为有效关系。已经发布的迁移文件不得修改；后续结构变化应继续新增 `V15__...sql`。

---

## 2. 如何直接进入数据库查询

### 2.1 第一步：登录服务器

在你本地电脑终端执行（将用户名换成你的 Linux 账号）：

```bash
ssh 你的用户名@YOUR_SERVER_IP
```

### 2.2 第二步：进入 MariaDB 交互模式

**推荐方式**（会提示输入密码，密码为 `<DB_PASSWORD>`）：

```bash
mysql -u zhulang -p zhulang
```

**一行命令**（适合脚本，密码紧跟 `-p` 后，无空格）：

```bash
mysql -u zhulang -p<DB_PASSWORD> zhulang
```

**若上述账号不可用**，可尝试 root：

```bash
sudo mysql zhulang
```

成功后会看到提示符：

```text
MariaDB [zhulang]>
```

### 2.3 第三步：执行 SQL 查询

```sql
-- 查看所有表
SHOW TABLES;

-- 查看表结构
DESCRIBE equipment_item;

-- 用户列表
SELECT id, username, real_name, status FROM sys_user;

-- 装备列表
SELECT id, code, name, status FROM equipment_item LIMIT 20;

-- 租赁订单
SELECT id, order_no, status, applicant_id, created_at
FROM equipment_rental_order
ORDER BY id DESC
LIMIT 10;

-- 活动列表
SELECT id, title, location, status FROM activity;
```

退出数据库：

```sql
exit
```

或按 `Ctrl+D`。

### 2.4 不进入交互模式，直接查一条

```bash
mysql -u zhulang -p<DB_PASSWORD> zhulang -e "SHOW TABLES;"
```

```bash
mysql -u zhulang -p<DB_PASSWORD> zhulang -e "SELECT COUNT(*) AS cnt FROM equipment_item;"
```

```bash
mysql -u zhulang -p<DB_PASSWORD> zhulang -e "
SELECT u.username, o.order_no, o.status
FROM equipment_rental_order o
JOIN sys_user u ON u.id = o.applicant_id
ORDER BY o.id DESC
LIMIT 5;"
```

---

## 3. 图形化工具连接（本机电脑）

若希望在 Windows / macOS 上用 **DBeaver、Navicat、DataGrip** 等工具查询，需通过 **SSH 隧道** 连接（**不要**把 3306 端口直接暴露到公网）。

| 配置项 | 值 |
|--------|-----|
| SSH 主机 | `YOUR_SERVER_IP` |
| SSH 用户 | 你的 Linux 账号 |
| 数据库主机 | `127.0.0.1` |
| 数据库端口 | `3306` |
| 数据库名 | `zhulang` |
| 用户名 | `zhulang` |
| 密码 | `<DB_PASSWORD>` |

连接后即可在图形界面中浏览表、编写 SQL、导出结果。

---

## 4. 常用业务表速查

| 模块 | 主要表名 | 说明 |
|------|----------|------|
| 用户与权限 | `sys_user`, `sys_role`, `sys_permission`, `sys_user_role` | 账号、角色、权限 |
| 活动 | `activity`, `activity_member`, `activity_leader` | 活动、报名与多领队 |
| 装备 | `equipment_item`, `equipment_category`, `equipment_qr_code` | 装备台账与二维码 |
| 租赁 | `equipment_rental_order`, `equipment_rental_order_item` | 借用订单与明细 |
| 出库归还 | `equipment_handover_check`, `equipment_handover_check_item` | 扫码交接 |
| 维修盘点 | `equipment_maintenance_record`, `equipment_inventory_task` | 维修与盘点 |
| 财务 | `finance_budget`, `finance_bill` | 预算与账单 |
| CMS | `cms_article`, `cms_banner`, `cms_page` | 官网内容 |
| 小程序助手 | `mini_helper_session`, `mini_helper_task`, `mini_helper_group`, `mini_helper_pairing_batch` | 会话、任务、分组与配对 |
| 人物贴 | `people_card_submission`, `people_card_message` | 本人投稿与逐人寄语 |
| 审计 | `sys_audit_log`, `sys_login_log` | 操作与登录审计 |

当前 V1–V14 完整库为 **65 张表**，可用以下命令确认：

```bash
bash scripts/deploy.sh verify-db
```

---

## 5. 常用查询示例

### 5.1 用户与权限

```sql
-- 所有测试账号
SELECT id, username, real_name FROM sys_user;

-- 某用户的角色
SELECT u.username, r.code AS role
FROM sys_user u
JOIN sys_user_role ur ON ur.user_id = u.id
JOIN sys_role r ON r.id = ur.role_id
WHERE u.username = 'admin';
```

### 5.2 装备与租赁

```sql
-- 可借装备
SELECT code, name, status FROM equipment_item WHERE status = 'AVAILABLE';

-- 进行中的订单
SELECT order_no, status, purpose FROM equipment_rental_order
WHERE status IN ('SUBMITTED', 'APPROVED', 'BORROWED', 'PICKING');

-- 订单及装备明细
SELECT o.order_no, o.status, i.item_name, i.status AS item_status
FROM equipment_rental_order o
JOIN equipment_rental_order_item i ON i.order_id = o.id
WHERE o.id = 1;
```

### 5.3 活动与财务

```sql
-- 活动报名情况
SELECT a.title, COUNT(m.id) AS members
FROM activity a
LEFT JOIN activity_member m ON m.activity_id = a.id
GROUP BY a.id, a.title;

-- 待审核账单
SELECT id, title, total_amount, status FROM finance_bill WHERE status = 'submitted';
```

---

## 6. 备份与归档（服务器空间有限时必用）

项目提供一键导出/导入，归档为 gzip 压缩 SQL，**自动只保留最近 10 份**。

### 6.1 一键导出

```bash
# 在项目根目录执行
bash scripts/deploy.sh db-export

# 或直接调用脚本（可指定输出目录）
bash scripts/db-export.sh
bash scripts/db-export.sh /path/to/backup
```

导出文件示例：

```text
data/archives/zhulang_20260707_142125.sql.gz
```

下载到本地：

```bash
scp 你的用户名@YOUR_SERVER_IP:/home/zhulang/zhulang/data/archives/zhulang_20260707_142125.sql.gz ./
```

### 6.2 一键导入（从归档恢复）

```bash
# 会提示确认，并自动停止后端、重建库、导入、重启服务
bash scripts/deploy.sh db-import data/archives/zhulang_20260707_142125.sql.gz
```

查看已有归档：

```bash
ls -lh data/archives/
```

### 6.3 建议归档策略

- 重大操作前（批量改数据、升级迁移）先 `db-export`
- 学期末将归档下载到本地或网盘，释放服务器空间
- 服务器上仅保留最近 10 份（脚本自动清理）

---

## 7. 数据库管理命令（deploy.sh）

| 命令 | 说明 |
|------|------|
| `bash scripts/deploy.sh init-db` | 安装/启动 MariaDB 并创建 `zhulang` 库与用户 |
| `bash scripts/deploy.sh verify-db` | 验证表数量与基础数据 |
| `bash scripts/deploy.sh reset-db` | **危险**：清空并重建数据库（需确认） |
| `bash scripts/deploy.sh db-export` | 导出归档 |
| `bash scripts/deploy.sh db-import <文件>` | 从归档恢复 |

---

## 8. 初始化与重置

### 8.1 首次创建数据库

```bash
bash scripts/deploy.sh init-db
```

或手动：

```bash
sudo systemctl start mariadb
sudo mysql -e "
  CREATE DATABASE IF NOT EXISTS zhulang CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS 'zhulang'@'localhost' IDENTIFIED BY '<DB_PASSWORD>';
  GRANT ALL PRIVILEGES ON zhulang.* TO 'zhulang'@'localhost';
  FLUSH PRIVILEGES;
"
```

然后启动后端，Flyway 会自动建表：

```bash
bash scripts/deploy.sh start
```

### 8.2 开发环境重置（清空所有数据）

```bash
bash scripts/deploy.sh reset-db
bash scripts/deploy.sh restart
```

---

## 9. 注意事项

1. **业务查询优先走 API**
   前端与外部系统应通过 `http://服务器:8090/api/...` 访问数据，不要在前端直连数据库。

2. **生产环境请修改默认密码**
   修改 `application.yml` 中 `spring.datasource.password`，并同步更新 MariaDB 用户密码与 `scripts/deploy.sh` 中的 `DB_PASS`。

3. **不要直接改库后忘记备份**
   手工 `UPDATE` / `DELETE` 前务必先 `db-export`。

4. **不要修改已执行的 Flyway 脚本**
   已上线的 `V1`–`V14` 不要改内容；新变更请新增 `V15__xxx.sql`。

5. **3306 不要对公网开放**
   远程查询请用 SSH 或 SSH 隧道，避免数据库被扫描攻击。

6. **导入会覆盖全部数据**
   `db-import` 会 `DROP DATABASE` 后重建，操作前请确认归档文件正确。

---

## 10. 故障排查

### 连接被拒绝

```bash
sudo systemctl status mariadb
sudo systemctl start mariadb
```

### 密码错误或权限不足

```bash
sudo mysql -e "ALTER USER 'zhulang'@'localhost' IDENTIFIED BY '<DB_PASSWORD>'; FLUSH PRIVILEGES;"
```

### 表不存在 / 数量不对

```bash
bash scripts/deploy.sh verify-db
bash scripts/deploy.sh restart   # 触发 Flyway 迁移
```

### 查看 Flyway 迁移历史

```sql
SELECT * FROM flyway_schema_history ORDER BY installed_rank;
```

---

## 11. 快速参考卡片

```bash
# 进入数据库
mysql -u zhulang -p zhulang          # 密码: <DB_PASSWORD>

# 快速查表数量
mysql -u zhulang -p<DB_PASSWORD> zhulang -e "SHOW TABLES;"

# 导出备份
bash scripts/deploy.sh db-export

# 从备份恢复
bash scripts/deploy.sh db-import data/archives/zhulang_YYYYMMDD_HHMMSS.sql.gz

# 验证库状态
bash scripts/deploy.sh verify-db
```

---

## 相关文档

- [Deployment.md](Deployment.md) — 部署与端口说明
- [DevelopmentGuide.md](DevelopmentGuide.md) — 本地开发流程
- [装备租赁设计文档.md](装备租赁设计文档.md) — 装备租赁表结构与业务说明
