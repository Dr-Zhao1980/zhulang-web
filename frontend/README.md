# 逐浪平台前端

Vue 3 + TypeScript + Vite + Element Plus 前端。业务入口、环境要求和部署命令统一见仓库根目录 [README.md](../README.md)。

```bash
# 开发
npm ci
npm run dev

# 类型检查与生产构建
npm run build
```

开发模式的 `/api` 代理到 `http://localhost:8080`；生产环境由 Nginx 在同源 `/api` 下反向代理，前端不保存数据库或 SMTP 密钥。
