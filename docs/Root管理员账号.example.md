# Root 管理员账号（本机模板）

真实管理员登录信息由部署脚本写入同目录下的 `Root管理员账号.md`。真实文件权限为 `600`，并已加入 `.gitignore`，不得上传到 GitHub。

首次部署后执行：

```bash
bash scripts/one-click-deploy.sh
chmod 600 docs/Root管理员账号.md
```

随后只在服务器本机查看：

```bash
sed -n '1,24p' docs/Root管理员账号.md
```

管理员密码的唯一配置来源是被 Git 忽略的 `config/zhulang.env` 中的 `BOOTSTRAP_ADMIN_PASSWORD`。请勿在 README、提交记录、Issue 或聊天截图中粘贴真实密码。
