# 曼婷专享港剧云端后台部署说明

本目录提供 Cloudflare Worker + D1 云端服务和手机管理页面。管理员密码、会话密钥和订阅加密密钥不得写入 APK 或公开仓库。

## 功能

- `/admin`：手机管理后台，可维护首页公共信息、分类、影视条目、热门推荐和完整 JSON。
- `/api/catalog`：APP 读取云端目录。
- `/api/analytics`：APP 上报匿名化设备统计事件。
- `/api/admin/stats`：管理员查看设备活跃估算、内容热度和搜索统计。
- 用户代理订阅相关接口仅在用户明确勾选同意后接收订阅链接；该链接可能含访问凭证，启用前必须设置独立 AES-GCM 密钥。

## 自动部署（需要用户自己的 Cloudflare 账号）

仓库提供 GitHub Actions 工作流 `.github/workflows/deploy-manting-cloud.yml`。部署前只需在 GitHub 仓库 **Settings → Secrets and variables → Actions** 添加以下 Secrets（不要把密钥发到聊天，也不要写进源码）：

| Secret 名称 | 用途 |
|---|---|
| `CLOUDFLARE_API_TOKEN` | Cloudflare API Token；首次创建 Worker 需要账户范围的 Workers Admin，D1 迁移需要 D1 Edit。部署完成后可将 Worker 权限收窄为该 Worker 的 Editor |
| `CLOUDFLARE_ACCOUNT_ID` | Cloudflare Account ID |
| `MANTING_D1_DATABASE_ID` | 已创建的 `manting-drama` D1 数据库 ID |
| `MANTING_ADMIN_PASSWORD` | 管理后台强密码 |
| `MANTING_SESSION_SECRET` | 至少32字节随机会话密钥 |
| `MANTING_DEVICE_HASH_SALT` | 独立的至少32字节随机设备哈希盐 |
| `MANTING_SUBSCRIPTION_ENCRYPTION_KEY` | Base64 编码的32字节随机 AES-GCM 密钥 |

先在 Cloudflare 控制台创建一个名为 `manting-drama` 的 D1 数据库，并复制其 Database ID。确认账户已启用 `workers.dev` 子域名。API Token 应限制在该账户及所需权限范围内。

添加 Secrets 后，在 GitHub Actions 中手动运行 **Deploy Manting Cloud Backend**。工作流会填入 D1 ID、应用数据库迁移、部署 Worker、写入密钥，并把 Worker 的 `workers.dev` 地址写入 `catalog/catalog.json`。目录提交后会自动触发 APP 构建。

## 严格零费用设置

- 只使用 **Cloudflare Workers Free**，不要切换到 Workers Paid。Cloudflare 当前 Workers Free 包含每天100,000次请求；D1 Free 包含每天500万行读取、每天100,000行写入，单库上限500MB、账户总计5GB。
- 超出免费额度时，免费计划会限制/拒绝后续请求或数据库查询，直到额度重置；不要为解除限制而自动升级付费计划。
- Workers Paid 的账户最低月费为5美元，因此不符合本项目零费用约束。若账户当前已处于 Paid 计划，先不要部署，确认不会产生费用后再继续。
- 免费额度和限制可能变化，部署前以 Cloudflare 官方价格页面为准。

## 本地部署替代方式

在本目录运行 Wrangler，创建 D1、把返回的 ID 写入 `wrangler.toml`，执行 `wrangler d1 migrations apply manting-drama --remote`，设置上述 Worker secrets 后运行 `wrangler deploy`。部署完成后必须把 Worker HTTPS URL 写入 `catalog/catalog.json` 的 `cloudApiBase`，否则 APP 只会读取静态 GitHub 目录，云端管理和统计不会连通。

## 数据与隐私

统计数据按安装实例/设备哈希估算，不等于真实自然人数。用户清除应用数据或重装后可能被计为新设备。服务端不保存原始设备标识。订阅链接属于敏感凭证；只有用户明确同意后才上传，必须使用加密密钥，并限制后台访问。

## 发布注意

- 管理页面必须使用 HTTPS。
- 不要把任何上述 Secrets 放入 APK、catalog.json、README 或公开仓库。
- 正式开放前应配置登录速率限制，并定期备份 D1。
- CI debug APK 不等于正式 release；正式更新需要用户保管的稳定签名密钥。
