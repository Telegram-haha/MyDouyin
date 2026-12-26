# 曼婷专享港剧云端后台部署说明

本目录提供 Cloudflare Worker + D1 云端服务和手机管理页面。它不会把管理员密码或 API 密钥写入 APK 或公开代码。

## 功能
- `/admin`：手机管理后台，可维护首页公共信息、分类、影视条目、热门推荐，并提供完整 JSON 高级编辑。
- `/api/catalog`：APP 读取云端目录。
- `/api/analytics`：APP 上报匿名化设备统计事件。
- `/api/admin/stats`：管理员查看累计设备、今日/近7日/近30日活跃设备、最近5分钟在线估算和内容热度。

统计口径是安装实例/设备数的估算，不等于真实自然人数；用户清除应用数据或重装后可能被计为新设备。服务端只保存设备标识的 SHA-256 哈希，不保存原始标识。

## 部署（需要管理员自己的 Cloudflare 账号）
1. 安装 Node.js 与 Wrangler：`npm install -g wrangler`，然后执行 `wrangler login`。
2. 进入 `MantingDrama/cloud`。
3. 创建 D1：`wrangler d1 create manting-drama`。把返回的 database_id 填入 `wrangler.toml` 的 `database_id`。
4. 初始化表：`wrangler d1 migrations apply manting-drama --remote`。
5. 设置三个服务器密钥（不要提交到 Git）：
   - `wrangler secret put ADMIN_PASSWORD`：输入一个强管理员密码。
   - `wrangler secret put SESSION_SECRET`：输入至少 32 字节随机值。
   - `wrangler secret put DEVICE_HASH_SALT`：输入另一组至少 32 字节随机值。\n   - `wrangler secret put SUBSCRIPTION_ENCRYPTION_KEY`：输入 `openssl rand -base64 32` 生成的 32 字节密钥，用于 AES-GCM 加密用户主动提交的代理订阅。
6. 部署：`wrangler deploy`。Cloudflare 会给出 `https://manting-drama-cloud.<账号>.workers.dev` 地址。
7. 将这个地址写入 `MantingDrama/catalog/catalog.json` 的 `cloudApiBase`，例如 `https://manting-drama-cloud.example.workers.dev`，提交后 APP 即可发现云端 API。首次启动先从 GitHub 静态目录读取该地址，之后从云端读取最新目录。
8. 打开该 Worker 域名的 `/admin`，用第 5 步设置的管理员密码登录。

## 数据库迁移\n首次部署请执行全部迁移：`wrangler d1 migrations apply manting-drama --remote`。`0002_proxy_subscriptions.sql` 会创建加密订阅和审查日志表；若旧环境已部署，新增迁移后再次执行同一命令即可。\n\n## 发布与统计
后台保存后，目录写入 D1；APP 下次刷新片库即可取得新内容，无需重新安装。统计仅在用户主动到 APP 设置中开启“匿名使用统计”后，且 APP 能连接云端并已获取 cloudApiBase 时开始累积；默认关闭，搜索词和设备活跃信息不会在未同意时上传。在线人数是最近 5 分钟心跳估算，不是精确实时连接数。

## 安全提示
- 管理页面必须使用 HTTPS。
- 不要把 ADMIN_PASSWORD、SESSION_SECRET 或 DEVICE_HASH_SALT 放入 APK、catalog.json、README 或公开仓库。
- 正式开放前应在 Cloudflare 控制台配置登录防护/速率限制，并定期备份 D1。
- 后台目前采用管理员密码 + HttpOnly 签名会话；如需多人分级权限、图片直接上传和操作审计，可在此基础上继续扩展。
