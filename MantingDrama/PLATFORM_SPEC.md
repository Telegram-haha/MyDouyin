# 曼婷专享港剧：免费电视平台实施规格

## 产品目标
一个轻量 Android TV 应用，统一提供传统频道直播、影视点播、官方节目回看、合法直播源管理与统一搜索。主界面以频道编号/短名称为主，不堆叠介绍文字。

## 免费原则
- 优先使用免费开源客户端组件、GitHub 静态文件和可选免费额度云服务。
- 不购买收费直播源、不接入会员充值、不把广告弹窗作为收入依赖。
- 不破解付费内容，不绕过 DRM、登录、订阅或地域版权限制。
- 官方网站入口不等于直播流；网页能打开不等于视频能播放。

## 内容显示门槛（必须全部满足）
每条内容必须由管理员/验证流程明确设置：
- `freeVerified=true`
- `licenseVerified=true`
- `regionVerified=true` 且 `regionAllowed=true`（按目标用户地区记录）
- `playableVerified=true`
- `sourceType=direct_stream` 或 `authorized_stream`
- `playbackUrl` 为 HTTPS 直接媒体地址，或由已授权播放器适配器提供
- `lastVerifiedAt`、`verificationMethod`、`sourceAttribution`
不满足任一条件即隐藏，不显示灰色占位卡，不把门户网页伪装成可播放频道。失效检测应降低可见状态，复测通过才恢复。

## 极简命名与排序
- 中国频道采用 CCTV1、CCTV2、CCTV3……；地方频道使用省/市简称加序号。
- 海外频道使用国家中文简称加序号，例如英国1、英国2、日本1、美国1；详细台名留在详情/节目表，不占主列表。
- `countryCode` + `channelNumber` 决定分组和排序；只对通过显示门槛的频道连续显示序号，隐藏频道不占号。
- 直播主列表每行只显示短名称，播放状态和技术信息不放在首页。

## 功能模块
1. 电视直播：洲/国家/频道分类、遥控器上下换台、收藏、最近观看、节目表。
2. 点播：港剧、日剧、韩剧、泰剧、国产剧、电影、动漫、综艺、纪录片；仅展示免费且授权可播放内容。
3. 回放：仅接入官方授权的 catch-up / replay / time-shift API；没有回放授权则隐藏回放按钮。
4. 直播源：M3U/M3U8/MP4/HLS 等合法源导入、源健康检查、重复检测、最近验证时间、备用授权源。
5. 搜索/收藏/历史：本地优先，云端可选同步。
6. 管理后台：频道、点播、节目表、回放窗口、地区许可、壁纸、分类和源验证状态管理。

## 轻量化与兼容
- 目标 Android 9 / API 28、armeabi-v7a、低内存设备。
- APK 不内置视频、不打包大图海报墙；图片按需加载、缩略图压缩。
- 限制缓冲、禁止后台预加载与多路并发探测；源检测在云端/管理员侧执行。
- 播放器先采用 Android 系统 VideoView/MediaPlayer（HLS/MP4 设备能力受系统解码器影响）；后续若需 DASH 或更广格式再评估轻量依赖。
- 低内存设备只保留一个播放实例，离开播放页释放播放器。

## 云端待用户电脑补齐
- 创建 Cloudflare Worker + D1 数据库并部署。
- 设置 Worker secrets / 管理员认证；密钥绝不写入 APK 或公开仓库。
- 配置 worker URL、数据库绑定和管理员账号。
- 运行 SQL migrations，部署后端和管理页，实测新增/修改/禁用资源。
- 若免费额度或政策变化，先停用可选云端，不自动切换收费方案。

## 发布验收
- Android 9 / armeabi-v7a 构建成功，安装包体积记录。
- 真实电视/投影仪遥控器测试：导航、播放、暂停、返回、切换频道。
- 每个显示的频道/点播条目逐项实际播放验证；验证失败即隐藏。
- 大陆/新加坡等目标地区分别记录访问情况，不能用一个地区结果代表全球。
- 检查 APK 无账号密钥、无收费接口依赖、无自动付费行为。

## Build notes
- The current native VideoView implementation targets system-supported HLS and MP4 playback; DASH support is not claimed in this preview.
