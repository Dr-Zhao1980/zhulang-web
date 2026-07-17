# 一键启动与 WSL 内网穿透指南

## 1. 推荐入口

项目统一入口是 `scripts/start.sh`，底层由 `scripts/zhulang.sh` 编排已有的构建、部署、数据库、Nginx、systemd 与 cpolar 脚本。

```bash
cd /home/zhulang/zhulang/zhulang

# 交互终端：显示编号菜单
bash scripts/start.sh

# 命令行：快速启动生产服务与公网隧道
bash scripts/start.sh normal
```

无参数时只有真实交互终端会进入菜单；从 CI、管道或定时任务调用且没有参数时只显示帮助，不会意外部署。

首次执行会在终端请求一次 Linux `sudo` 密码，用于管理 systemd、Nginx、MariaDB 和 cpolar。非交互自动化必须预先缓存 sudo，或配置范围受限的 `NOPASSWD` 规则；脚本不会读取、保存或回显 sudo 密码。

## 2. 运行模式

| 命令 | 作用 | 是否构建 | 是否启动 cpolar | 是否运行 API 验收 |
| --- | --- | --- | --- | --- |
| `normal` / `start` | 普通生产启动；已有产物时快速复用 | 首次缺产物时才构建 | 是 | 否 |
| `deploy` | 完整构建、部署、穿透、URL 同步与验收 | 是 | 是 | 默认是 |
| `rebuild` | 删除 `target/dist` 后干净重建并部署 | 是，干净构建 | 是 | 默认是 |
| `restart` | 复用当前产物，重启并刷新免费域名 | 否 | 是 | 否 |
| `local` | 只启动本机生产服务 | 缺产物时构建 | 否 | 否 |
| `debug` / `dev` | Spring Boot DEBUG、Vite HMR、JDWP | 缺产物时构建 | 不修改 | 否 |
| `stop` | 停止后端、Vite 与 cpolar | 否 | 停止 | 否 |

常用示例：

```bash
bash scripts/start.sh deploy --install-deps
bash scripts/start.sh rebuild --skip-test
bash scripts/start.sh restart
bash scripts/start.sh local
bash scripts/start.sh debug
```

## 3. 首次启用 WSL systemd

确认 PID 1：

```bash
ps -p 1 -o comm=
```

如果结果不是 `systemd`，在 `/etc/wsl.conf` 中配置：

```ini
[boot]
systemd=true
```

然后从 Windows PowerShell 执行：

```powershell
wsl --shutdown
```

重新进入 WSL，再运行：

```bash
bash scripts/start.sh doctor
```

脚本不会擅自修改 `wsl.conf`。

## 4. cpolar 前置条件

首次使用前需要完成 cpolar 客户端安装、账号认证，并让 `website` 隧道指向统一入口 `localhost:8090`。确认以下两项存在：

```bash
command -v cpolar
test -f /usr/local/etc/cpolar/cpolar.yml
```

然后让 systemd 接管单实例：

```bash
bash scripts/start.sh tunnel install
```

控制台会：

1. 停止遗留的手工 cpolar 实例；
2. 继承当前 WSL 代理环境；
3. 安装并启动 `cpolar.service`；
4. 保留 50% 单核 CPU、256 MiB 内存和 64 个任务的资源上限；
5. 从面板或当前 systemd 服务启动之后的最近 2,000 行日志识别 HTTPS 地址；
6. 实际请求公网首页，确认可访问后才显示“隧道已就绪”。

隧道管理命令：

```bash
bash scripts/start.sh tunnel status
bash scripts/start.sh tunnel start
bash scripts/start.sh tunnel restart
bash scripts/start.sh tunnel stop
bash scripts/start.sh tunnel logs
```

`tunnel restart` 只负责重启隧道。如果免费域名因此变化，URL 输出会明确标记“与应用配置不一致”；随后执行 `bash scripts/start.sh restart`，即可刷新 CORS 配置并同步已有二维码 URL。

## 5. URL 输出与同步

执行 `normal`、`deploy`、`rebuild`、`restart`、`status` 或 `urls` 后，终端会同时显示：

- 生产网站：`http://localhost:8090`；
- 后端 API：`http://localhost:8080/api`；
- Debug 前端（运行时）：`http://localhost:5173`；
- 当前经过 HTTP 验证的 cpolar HTTPS 域名。

```bash
bash scripts/start.sh urls
bash scripts/start.sh health
```

免费域名变化时，生产模式会更新 `config/zhulang.env`，重启后端使 CORS 生效，并同步数据库中已有二维码的扫码 URL。无法取得可访问的新域名时，公网模式返回失败，不会拿旧域名冒充部署成功。

如使用 cpolar 保留域名或已绑定到当前隧道的自定义 HTTPS 域名：

```bash
bash scripts/start.sh deploy --public-url https://example.com
```

控制台会保留已验证的自定义域名，不会在后续 `normal/restart` 时被 cpolar 的随机免费域名覆盖；URL 输出会同时列出自定义域名与 cpolar 自动域名，便于排查绑定状态。

## 6. Debug 模式

```bash
bash scripts/start.sh debug
```

| 服务 | 地址 |
| --- | --- |
| Vite HMR | `http://localhost:5173` |
| Spring Boot API | `http://localhost:8080/api` |
| Java JDWP | `127.0.0.1:5005` |

JDWP 可以执行调试代码，所以只绑定 WSL 本机回环地址。Debug 模式不会把 Vite `5173`、后端 `8080` 或 JDWP `5005` 暴露到 cpolar；公网隧道始终只转发 Nginx `8090`。

切回生产模式：

```bash
bash scripts/start.sh normal
```

## 7. 日志模式

默认只显示有限行快照，不会长期占用终端：

```bash
bash scripts/start.sh logs backend
bash scripts/start.sh logs frontend
bash scripts/start.sh logs nginx
bash scripts/start.sh logs cpolar
bash scripts/start.sh logs all --lines 200
```

持续跟踪需显式添加 `--follow`，按 `Ctrl+C` 只退出日志查看：

```bash
bash scripts/start.sh logs backend --follow
```

## 8. 构建、验收与数据库

```bash
# 只构建，不重启服务
bash scripts/start.sh build

# 清理旧 target/dist 后重新构建，但不部署
bash scripts/start.sh clean-build

# 19 项 API 验收；会登录管理员并新增一条登录审计记录
bash scripts/start.sh test

# 数据库
bash scripts/start.sh db status
bash scripts/start.sh db backup
bash scripts/start.sh db restore data/archives/zhulang_YYYYMMDD_HHMMSS.sql.gz
```

`db reset` 和 `db restore` 都是高风险操作，底层脚本会要求确认。生产操作前先执行 `db backup`。

## 9. 全局选项

| 选项 | 说明 |
| --- | --- |
| `--install-deps` | 部署时安装缺失依赖 |
| `--public-url URL` | 指定公网 URL |
| `--skip-test` | `deploy/rebuild` 跳过 API 验收 |
| `--run-test` | `normal/restart` 后也执行 API 验收 |
| `--skip-qr-sync` | 不更新数据库中的二维码 URL |
| `--dry-run` | 只展示计划执行的底层命令 |
| `--follow` | 持续跟踪日志 |
| `--lines N` | 设置日志快照行数 |

选项可以放在子命令前后：

```bash
bash scripts/start.sh --dry-run rebuild --skip-test
```

## 10. 故障诊断

```bash
bash scripts/start.sh doctor
bash scripts/start.sh status
bash scripts/start.sh health
```

`doctor` 会检查 WSL、systemd、Java、Maven、Linux Node/npm、MariaDB、Nginx、cpolar、私密文件权限以及固定端口一致性。当前模板完整支持的端口是后端 `8080`、Vite `5173`、统一入口 `8090`；修改这些值需要同步调整 Spring、Vite、Nginx 和 cpolar，诊断命令会对不一致配置报警。

如果 WSL 的 `npm` 指向 `/mnt/c` 或 `/mnt/d` 下的 Windows 程序，脚本会拒绝用它安装依赖，避免 UNC 路径构建失败；请安装原生 Linux Node/npm。
