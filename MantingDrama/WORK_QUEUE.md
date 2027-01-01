# 曼婷专享港剧制作任务队列

## 用户最新确认的开发优先级（2026-12-30）

本阶段按以下顺序执行，不再按旧的 A-D 并行建议抢占优先级：

1. **A 构建工程先行**：先恢复最新分支可重复构建、签名和 APK 产物门禁；A 未稳定前，D 只做不破坏构建基线的独立修改。
2. **D 首页与本地媒体**：首页参考图重构、主题差异化、全页面毛玻璃、USB状态/授权/插拔、本地音视频扫描和连续播放。
3. **B 互联网浏览器**：在 A、D 达到可交付状态后完成浏览器剩余功能与设备验证。
4. **C 影视/直播/网络音乐**：最后开发；在用户明确要求恢复 C 阶段前，不把 C 的资源接入开发作为 A/D/B 的阻塞项。

**APK交付门槛：** A、D、B代码与必要测试完成后，生成最新源码 APK；至少通过干净构建、签名/ABI/元数据检查、Android 9/API 28模拟器安装启动和主要功能验证。康佳 H8 Pro 实机验收仍须单独标明。交付 APK 不代表 C 已完成；C 仍需后续补齐合法免费资源接入与实际播放验证。


本文件区分“代码已提交”“CI 已构建”“设备已验收”和“外部依赖未配置”，不得把其中一种状态冒充另一种。

## 已提交并通过 CI 编译

- [x] Media3/ExoPlayer 内置播放器框架：HLS、DASH、MP4 与音频播放模块已加入；遥控器控制使用播放器原生控制栏。
- [x] 本机收藏功能。
- [x] 本机观看记录（最多保留最近 100 条）。
- [x] 播放进度本机保存并自动续播；按片名/剧集摘要隔离记录，手动 seek 后保存准确位置。
- [x] 首页热门推荐默认展示3个海报式卡片占位；支持自定义3/4/5/6/8/10个推荐位，管理员配置图片HTTPS地址后按需加载。
- [x] 音乐分类入口；复用 Media3 音频播放能力，未核验曲目保持空目录。
- [x] 仅当免费、授权、可播放三项核验均为真时，才进入内置播放器；官方门户仍作为外部官方入口。
- [x] 多线路备用切换：仅接受 HTTPS 地址；播放失败后尝试备用线路；本机以 URL 哈希记录成功/失败次数并优先排序，不上传原始地址。
- [x] 标准 MacCMS JSON 详情按“剧集→线路”分开选择，避免把所有剧集错误地合并成线路列表。
- [x] 低内存缓冲配置：播放器缓冲窗口限制为5–15秒，目标缓冲约6MB。
- [x] GitHub Actions run `52193272745`（commit `68fe211`）完成 APK 构建/签名，并通过 Android 9 模拟器安装、启动、D-pad up/enter smoke test；仍未替代康佳投影仪实机测试。


## P0 — A构建与工程基线（数字化发布门禁）

- [x] AGP 9.1.1、Gradle 9.3.1、Java 17、compileSdk 37 与 Android 9运行目标（minSdk 26 / targetSdk 28）配置完成。
- [x] GitHub Actions 可安装 Android SDK 37.0平台与 Build Tools 37.0.0（run 52476363882对应步骤通过）。
- [x] CI 可恢复/生成个人测试用 debug keystore（run 52476363882对应步骤通过；不是正式 release key）。
- [x] 项目目录、资源目录、主题与目录自检步骤通过（run 52476363882对应步骤通过）。
- [x] commit f75ed234 的完整Java/资源编译与 APK assembleDebug 通过；该构建包含A/B修复，但不包含之后提交的C/D修改，最新全量源码仍待重建。
- [x] commit f75ed234 APK ABI检查通过，实际包含 arm64-v8a、armeabi-v7a、x86_64；覆盖目标投影仪与API28 CI模拟器。
- [x] commit f75ed234 APK 包名、桌面名、minSdk 26/targetSdk 28、签名证书与keystore一致、APK SHA-256校验通过。
- [x] commit f75ed234 测试APK已上传为GitHub Actions构建产物；当前全量最新源码仍需重新构建后再替换此产物。
- [ ] commit f75ed234 的API 28模拟器已下载APK并开始安装/启动/D-pad smoke test；结果待CI任务完成。最新C/D修改还需随后重新验收。
- [x] API 28验收环境采用 tv_1080p 1080p 横屏硬件配置；CI 实际安装并启动 APK，捕获 1920×1080 横屏截图，执行 D-pad 上/确认键，logcat 无 FATAL EXCEPTION（run 52567906831，commit 783d55b）。
- [ ] 康佳 H8 Pro实机安装、启动、低内存和核心功能验收通过。

## P0 — 内嵌互联网浏览器（GeckoView / Petal 技术路线）

- [x] 研究 Petal Browser：确认其采用 Mozilla GeckoView 与 Android Components，项目许可证为 GPL-3.0；作为架构参考，不直接复制 Petal 源码，避免把 GPL 衍生代码混入当前应用而未完成许可证合规评估。
- [x] 采用 Mozilla GeckoView 独立嵌入引擎方案；新增 BrowserActivity，网页在「曼婷专享港剧」进程与 APK 内显示，不启动外部浏览器。
- [x] 第一阶段入口和基础能力已提交：网址/关键词输入、Bing/百度/Google/DuckDuckGo 搜索选择、前进/后退/刷新、新建/切换/关闭标签。
- [x] 加入 Mozilla Maven 依赖、Java 17 配置、第三方许可说明；当前 app/build.gradle 实际依赖 GeckoView 162.0.20261218144139，最低系统版本为 Android 8.0/API 26（目标设备 Android 9/API 28 仍满足）。
- [x] commit f75ed234 的GeckoView依赖解析、编译、APK打包、APK上传通过；尚不能代表后续C/D修改后的最新全量源码。
- [x] 网页文件上传代码已提交并在commit f75ed234成功编译入APK：GeckoView PromptDelegate对接Android SAF，支持单文件、多文件和文件夹选择；仍未完成网页表单点击验收。
- [ ] CI编译通过后，在 Android 9/API 28真实点击网页文件上传，分别验证单文件、多文件、文件夹选择、取消及权限失效提示。
- [ ] 继续补齐书签、历史记录、下载管理、文件选择与下载权限、网页权限/弹窗处理、隐私浏览、标签持久化、桌面/遥控器焦点导航、默认搜索设置持久化。
- [ ] 将后续C/D提交合入后的最新全量源码重新进行干净构建、APK签名与产物上传，避免仅用commit f75ed234旧APK替代最新版本。
- [ ] 对国内外网站进行真实连通性测试；不保证绕过网络封锁、网站地区限制、登录或 DRM。
- [ ] 在康佳 H8 Pro 实机验证 ARM ABI、内存占用、冷启动、页面滚动、视频播放和连续多标签；设备 RAM 约 0.8GB，GeckoView 内存压力是发布前重点门禁。
- [ ] 评估 APK 体积与可用存储；GeckoView 引擎会明显增加 APK 大小，不得以删除现有影视功能换取浏览器空间。
- [ ] 确认 GeckoView 对应版本的 MPL-2.0 通知、源代码可获取方式及发行包第三方声明完整；浏览器功能未逐项验收前不得标为完整浏览器。

## P0 — 视觉资源

- [ ] 将原创月夜日本女剑士图加入 APK，压缩并适配投影仪屏幕。原图已在用户文件库找到，尚未写入仓库 APK 资源。
- [ ] 主题收敛为唯一“月光淡紫”：已移除其他配色切换和自定义图片壁纸上传入口，保留内置壁纸库与恢复默认；等待最新 CI 和 Android 9 界面回归，未验收前不计为通过。
- [x] 已取消五套主题差异化开发；只保留月光淡紫唯一主题，不再要求其他配色或独立主题资源。
- [ ] 将原始20幕照片拼图拆分为独立照片壁纸；当前内置20个矢量场景可离线切换，尚未替代用户指定的月夜女剑士原始背景图。
- [ ] 在 Android 9 低内存设备上验证图片加载与内存占用。

## P0 — USB 自动扩展存储与混合音乐队列（新增）
- [ ] 播放队列缓存文件读取保护：2027-01-01 在后台音乐服务与视频播放器中增加 2 MiB 文件长度上限，并在流式读取时累计计数，避免长度检查后的文件变化导致无界读取；提交 `47f9637`、`bfe0406`、`70f6711`、`be01101`。待最新 CI 与异常队列回归验证，未验证前不计入通过。

- [x] 新增 UsbStorageManager：通过 Android 8/9 的 getExternalFilesDirs() 枚举已挂载的应用专属外部卷，排除主内部共享存储，检测可写目录并按剩余空间排序。
- [x] Media3 播放缓存优先写入可写的 USB 应用专属目录；没有可用 USB 时回退内部缓存；缓存上限调整为48MB，避免无限占用。
- [x] PlayerActivity 现有播放列表数据模型可同时承载 HTTPS 在线音频与 SAF content:// 本地音频 URI；允许同一队列混合来源。
- [ ] 将两个 USB 的自动发现结果接入存储管理 UI，显示卷标/可用容量/读写状态，并处理挂载、卸载和卷身份变化。
- [ ] 本地媒体中心展示已检测到的可写USB扩展卷状态与可用容量；验证空设备、单USB、双USB、拔插和实机显示。
- [ ] 对可迁移缓存、封面、缩略图、下载和媒体索引统一配置 USB 优先目录；迁移前校验空间、写入成功后再删除旧缓存，保留内部关键配置副本。
- [ ] 通过系统已授权的媒体树或 Android 9 媒体读取权限扫描用户放入 USB 的歌曲；不能绕过系统权限，也不能承诺未经系统允许访问任意目录。
- [ ] 完成可编辑的混合音乐队列 UI：本地/在线歌曲统一入队、插播下一首、拖动排序、删除、连续播放、断点续播；在线条目只接受通过免费、合法授权和播放验证的来源。
- [ ] 验证 Android 9 实机双 USB 同时挂载时 getExternalFilesDirs() 是否返回两个可写卷；某些厂商系统/USB Hub 可能只暴露一个或不提供应用专属目录。
- [ ] 验证 USB 缓存卸载/断电/空间不足/只读/文件系统损坏时安全回退；正在播放的文件若位于已拔出的 USB，应提示不可用而非崩溃。
- [ ] 低内存设备实测 U 盘读写性能；USB 是扩展存储，不是 RAM，不能消除浏览器/解码器的运行内存需求。

## P0 — 本地媒体中心（新增）
- [x] Android TV/投影仪：通过系统 Storage Access Framework 选择 U 盘或本机文件夹，持久保存用户授权；扫描常见 MP3/M4A 等音频与 MP4/MKV 等视频格式。
- [x] 本地媒体播放：把 SAF 的 content:// 地址交给 Media3 默认数据源处理，保留网络 HTTPS 播放能力；支持音频/视频列表点击播放。
- [x] 本地连续播放队列：从扫描结果按音频/视频类型分别建立播放列表，支持从点选位置开始连续播放；清单写入应用内部缓存文件，避免把大量 URI 塞入 Activity Intent 引发 Binder 大小限制；等待 CI 和实机回归。
- [x] 多个已授权存储位置可累积保存；单次最多列出 1,200 个媒体项目；新增“管理已授权位置”菜单，可逐项移除SAF授权并重新扫描剩余目录，确认移除前明确不会删除U盘/文件夹原始文件（代码提交 b925465a，CI与Android 9点击验收仍待完成）。
- [x] 用户可选择开启“插入新 U 盘时提醒我扫描”；收到设备挂载通知后提示用户选择并授权新设备。
- [ ] 低内存扫描保护：待处理队列上限与 Activity 销毁时停止扫描线程已提交；2027-01-01 新增 SAF `DocumentsContract` 游标逐项读取子文档 ID，避免 `DocumentFile.listFiles()` 一次性构造超大目录数组；后续提交 `d727e3f` 增加文档 URI 去重，避免 SAF provider 重复/循环暴露节点浪费遍历预算。等待新 CI 与 Android 9/康佳实机扫描验证，未验证前不计入通过。
- [ ] 等待 GitHub CI 构建、静态完整性检查和 Android 9 模拟器安装/播放回归。
- [ ] 康佳投影仪实机验证 U 盘识别、MP3、M4A、MP4 播放及拔插行为；尚未实机验收。

- [ ] 共享后台音乐播放服务与 MediaSession：2027-01-01 已提交首轮实现（Media3 `media3-session` 依赖、`MantingPlaybackService`/`MediaSession`、Manifest 前台媒体服务声明、LocalMediaActivity 音频队列交给服务播放、MainActivity 通过 MediaController 接通首页上一首/播放暂停/下一首/队列）；首页已补实时 SeekBar、当前/总时长及拖动定位，进度条按秒刷新并在用户拖动时暂停UI覆盖。Build #287（head b24b12e）因 MainActivity 缺少 `java.util.ArrayList` import 编译失败，已在 544939e 修复，等待新 HEAD 门禁复验。当前仅覆盖本地音频队列，PlayerActivity 中的视频/在线媒体仍由 Activity 持有播放器。未验证前不计为完成；还需验证服务通知、退到后台连续播放、进程/任务移除、音频焦点、断点续播与 USB 拔出。
- [ ] USB 状态探测异步化：提交 00d7442 将卷探测移至单线程执行器并丢弃过期结果，提交 3d56f4d 在 Activity 销毁时使待处理回调失效；等待最新提交 CI 编译及 Android 9/实机验证，未验证前不计入通过。
## P0 — 跨平台本地媒体能力设计
- [ ] Windows：通过用户授权文件夹/可移动卷监听，发现新磁盘后按设置提示扫描；支持本地音乐和视频。
- [ ] macOS：使用系统文件选择器和安全书签授权访问文件夹/外置磁盘；用户允许后监听卷挂载。
- [ ] iPhone/iPad：通过“文件”App/文稿选择器访问用户明确选择的文件与外接存储；受 iOS 沙盒与后台限制，不承诺静默扫描整个设备或始终后台扫描。
- [ ] 各平台共用媒体资料模型、扫描状态、去重/增量扫描和播放列表体验；底层文件授权与挂载检测按平台原生 API 实现。
- [ ] 播放兼容范围按容器、音频/视频编码及设备硬件解码能力明确展示；文件被识别不等于所有编码都必然可播放。

## P1 — 合法影视内容与播放

- [ ] 对中日战争题材执行国家/地区中立的史实审核：排除虚构戏说、歪曲史实、煽动国家/民族敌意、刻意抹黑任何国家或把战争当娱乐卖点的作品；只考虑有可靠史料依据、尊重史实的内容。

- [ ] 建立有授权证明或官方明确免费政策的影视/直播来源清单。
- [ ] XMLTV 已实现 channel/start/stop（含时区偏移）及当前/下一档节目显示；本轮进一步修正正则转义与非法日期处理，等待2.7.1 CI样例和Android 9验收。
- [ ] 每条资源记录：名称、分类、官方来源、授权/免费状态、登录/订阅要求、地区限制、直链类型、最近核验时间和实际播放结果。
- [ ] 为每条可播放资源逐条验证 HLS/DASH/MP4；多线路只展示通过播放测试的线路。当前43条目录记录均为官方门户入口，已核验可播放的直连资源为0。
- [ ] 目前目录只有官方门户入口，没有可确认的已授权免费直播放流；不得用虚构地址填充。
- [ ] 设备实测：遥控器播放/暂停/返回/进度、网络中断、内存压力、解码兼容性。版本2.7（commit `68fe211`）API 28 模拟器安装、启动和方向键 smoke test 已通过；2.7.1 的 EPG 修复仍待新一轮 CI。
- [ ] 音乐曲库：只收录免付费且有合法播放授权的曲目，记录来源、地区限制和播放结果。
- [x] 音乐检查状态已明确区分“HTTPS首字节可访问”和“实际音频解码/播放核验”；HTTP响应不能把曲目标记为可播放（提交 `4104d207`、`5ac167f2`）。
- [ ] 为有免费授权依据的候选曲目建立实际解码/播放验证；HTTP可访问但未实播的曲目仍不得进入可播放曲库。
- [ ] 音乐来源每日一次健康检查；HTTP 可达性不能代替实际音频播放验证。

## P1 — Cloudflare 云端后台

- [x] Worker、D1 migration、管理页面和管理员会话代码已存在。
- [ ] 创建并配置 Cloudflare D1 数据库。
- [ ] 在 GitHub Actions Secrets 配置 Cloudflare API token、Account ID、D1 database ID 和后台密钥。
- [ ] 运行云端部署工作流；将 Worker URL 自动写入静态目录，使 APP 能发现云端 API。
- [ ] 实测管理员登录、目录增删改、APP 同步、统计和备份恢复。
- [x] 管理员登录按 IP 哈希限制15分钟内最多5次失败尝试（新 D1 migration，部署后生效）。
- [ ] 正式启用代理订阅加密功能前，配置独立的 AES-GCM 32字节密钥。

## P2 — 发布

- [ ] 在目标 Android 9 / armeabi-v7a / 低内存投影仪实机验收；当前尚无实机通过记录。
- [ ] 创建由用户自己保管的稳定 release keystore；当前 CI 使用缓存的 Android debug keystore，只适合个人测试更新，不是正式发布签名。
- [ ] 完成 APK SHA-256、版本说明、回滚方案和最终发布包。最近 run `52193272745` 的 2.7 APK 构建/签名和 Android 9 模拟器 smoke test 已通过；2.7.1 尚待新一轮验收。

## P3 — 跨平台方向

- [ ] Android TV/投影仪优先完成；后续评估 Windows、iPhone、iPad、Mac 的独立客户端或兼容入口，不把 Android APK 宣称为跨平台完成。

## 目标设备

- Android 9 / API 28
- armeabi-v7a（32-bit ARM）
- RAM 约0.8GB
- DATA 分区约4GB，历史检测剩余空间约1.21GB

## 零费用与版权原则

- 优先免费开源技术、免费官方内容和无需付费 API/服务器/域名的方案。
- 不引入会员、充值或付费订阅；不把用户代理用于绕过 DRM、订阅或地区授权限制。
- 若所有候选来源均收费、无授权或无法稳定播放，则不收录、不展示。
- 视频文件不打包进 APK；只通过合法官方/授权线路播放。


## P0 — 全页面毛玻璃选项框（2026-12-28 新增）
- [x] MainActivity 通用可聚焦选项框改为淡紫半透明圆角玻璃卡片，默认底色不透明度约80%（约20%透光），焦点态保留高亮描边与可读性。
- [x] 设置入口由原生纯文本列表改为逐项独立毛玻璃框，包含壁纸、毛玻璃、数据源、代理、推荐位数量和局域网控制。
- [x] 增加全局玻璃底色浓度滑杆并持久化设置；更改后重建首页应用样式。
- [ ] 将相同样式覆盖到所有 Activity（浏览器、播放器、本地媒体、数据源、收藏/历史、设置子页等），逐页检查所有按钮/选项均为独立玻璃框。
- [ ] 将透明度与背景模糊强度按组件分别保存和应用；当前仅完成全局底色浓度，不能将其称为逐组件独立调节。
- [ ] Android 9 真正实时背景模糊方案仍待实现与性能验证；当前玻璃底色/描边不等同于真实 backdrop blur，不能虚报已完成。
- [ ] 在 Android 9 模拟器及康佳 H8 Pro 实机逐页验收，记录截图、焦点导航、文字对比度和低内存性能。

## P0 — 用户指定首页参考图与逐区域毛玻璃（2026-12-28 明确锁定）

- [x] 用户上传的 1536×864 首页参考图确认为唯一首页布局基准；不得以先前助手生成的通用播放器示意图替代。
- [x] 已开始实现首页五个大快捷卡片：点播影视、电视直播、音乐、收藏、观看历史；每个卡片必须连接真实页面/功能，而不是静态装饰。
- [ ] 首页主视觉需按参考图重构：左侧竖向导航；月夜满月、樱花、古建筑与长黑发持剑女性作为底层背景；顶部快捷卡片覆盖在主视觉前方；不再把人物图单独放进占据首页高度的独立 Hero 图片框。
- [ ] 正在播放面板必须按参考图：圆形真实专辑封面、歌曲名、歌手、来源标签、进度条与时间、上一首/暂停/下一首/队列按钮；不得使用黑胶圆点占位替代专辑封面，也不得改成另一种音乐播放器布局。
  - 实现进展（2027-01-01）：首页已接入 Media3 `MediaMetadata.artworkData`，封面解码最长边采样到约 256px，并对空/异常尺寸数据回退占位；真实音源封面展示与 Android 9 内存回归仍未验收。
- [ ] 热门推荐在正在播放面板右侧，使用纵向海报卡片与标题，两个面板保持参考图中的大块连续毛玻璃布局。
- [ ] 参考图左侧导航项目、顶部状态栏、品牌标识及底部“作者：穆青”位置与视觉层级需对齐。
- [ ] 设置中提供壁纸库：壁纸只绘制在最底层，前景所有按钮、文本、面板与毛玻璃不被壁纸覆盖；支持随时切换和恢复默认。
- [ ] 用户提到的“MOYUBULUO”图片是独立内置壁纸资源，不是另一套主题；必须取得该图片的原始文件/明确资源后才能打包进 APK，不能把搜索缩略图或临时示意图冒充为已内置壁纸。
- [ ] 每个页面及每个可调组件均可分别设置背景透明度、背景模糊强度；至少包括侧栏、五个快捷卡片、正在播放面板、热门推荐面板、海报卡片、详情面板、浏览器面板、设置面板；两个参数独立保存。
- [ ] 默认模糊强度约 20%；Android 9/API 28 必须使用兼容实现并实测，禁止用纯半透明色块冒充背景模糊。
- [x] 已按用户最新要求移除自定义图片上传/自定义壁纸入口；壁纸只从内置壁纸库选择，组件布局、前景层级与毛玻璃保持独立。等待 Android 9 截图验收。
- [ ] 完成后在 Android 9 模拟器与康佳 H8 Pro 实机逐一验收首页五个快捷键、音乐控件、壁纸切换、各组件透明度/模糊滑杆，并保存每项真实原始截图。


#### 2026-12-30 本轮拆分验收项
- [x] 51ed293：月夜女剑士背景移至整屏根背景层，移除独立窄幅 Hero 横幅；API 28 模拟器已安装启动并保存截图。
- [x] 51ed293：顶部增加 Wi-Fi/网络状态和本地时钟，底部增加作者署名，并可恢复首页默认背景；已由 API 28 模拟器截图核对。
- [ ] 6c67ca3 / 5aa1310：首页内容与分类结果分层，默认首页隐藏片库/公共信息/最近观看区块；等待最新 API 28 截图及分类入口点击验证。
- [ ] 6c67ca3 / 5aa1310：音乐面板改用当前主题毛玻璃，移除黑胶伪封面；真实后台播放、专辑封面和首页控制仍待 MediaSession 接入。

## 2027-01-01 最新 CI 复核（commit 70c2610）
- [x] 最新单一月光淡紫主题自检、APK 构建与 APK 上传通过（Build run 53075156882；APK artifact 18374534256）。
- [x] Android 9/API 28 模拟器安装、启动及 D-pad 冒烟测试通过（同一 run 的 Android 9 job 164352566388）。这不是全部页面/功能逐项验收，也未验证 USB 实际扫描播放。
- [x] PR 门禁与 Go vet/gofmt 通过（PR Check run 53075156870）。
- [ ] Race detector 失败：发现 `TestLiveCommentPageReadinessScriptAndDiagnostics` 与 `awaitLiveCommentPage` 对共享状态存在数据竞争；另有多项既有 Go 测试因 WebView bridge 期望不一致、测试 HTTP server 超时/镜像不可达、TVBox/YouTube proxy 断言和 contract fixture 不同步而失败。需逐项分类修复，不得跳过测试或计为通过。
- [ ] Fast tests 与 Android JVM unit tests 在本次复核时仍运行中；等待最终结果。
- [ ] Android 9 全功能点击验收、USB 实际扫描/播放与康佳 H8 Pro 实机验收仍未完成。

- [ ] 2027-01-01：Race detector 定位到直播评论 readiness 测试通过修改包级 timeout/poll 变量，与并发请求读取同一变量发生数据竞争。已将超时/轮询配置改为每次调用参数，生产默认值保持常量，测试不再修改共享全局变量；提交 `ac3dd8c`、`b610959`。等待新 CI Race/单测复验，未验证前不勾选通过。


## 2027-01-01 最新 CI 复核与后续修复（commit e2ffb4f）
- [ ] PR Check #209（run 53076111407）Race detector 新发现 `internal/netproxy.releaseCandidates` 数据竞争：多个并发请求共享 `releaseFile` 中的 URL 指针，函数直接改写 `RawQuery`，与其他 goroutine 的 `URL.String()` 并发读写冲突。已在 `internal/netproxy/mirror.go` 的候选构造函数中先复制 URL，再修改副本，提交 `e2ffb4f`；等待新 Race CI 复验，不得提前勾选通过。
- [ ] 同一 Race run 的 `internal/core` 另有独立失败：更新检查测试的本地 HTTP 请求超时、镜像路径断言不匹配、WebView bridge 测试超时/断言不匹配、`TestContractFixturesInSync` fixture 不同步。需分别调查，不得把它们归为已解决。
- [x] 最新 APK Build #313（run 53076111389，head `88849514`）构建成功，APK ZIP 完整性、包名/应用标签、minSdk 26、targetSdk 28、`armeabi-v7a`/`x86_64` ABI、APK 签名及与 CI keystore 指纹一致均通过；APK artifact `18375852216`（266,206,539 bytes）。
- [x] Build #313 的 Android 9/API 28 emulator smoke job `164357102606` 已完成成功：API 28 模拟器启动，APK 安装成功，MainActivity `Status: ok`，进程存活；采集并校验 1920×1080 横屏 PNG 截图，D-pad 按键步骤执行，logcat 未发现 `FATAL EXCEPTION`。这仅为安装/启动/遥控器冒烟测试，不等于全部功能入口逐项验收、媒体播放验收或康佳 H8 Pro 实机验收。诊断 artifact `18376750656`（1,198,028 bytes）。


## 2027-01-01 CI 复核补充（PR Check #212 / Build #316）
- [ ] PR Check #212（run 53077245241，head 700c52b9）Race job `164358494620` 已结束失败。日志没有 `WARNING: DATA RACE` 报告，`internal/netproxy` 包测试通过；但 `internal/core` 包多项测试失败，因此不能将 Race 检查视为通过，也不能据此确认此前 `mirror.go` 并发修复已通过完整复验。
- [ ] `internal/core` 失败已进一步确认：多项 Douyin/YouTube/TVBox 测试仍期待旧 `webview.eval` 路径，实际调用为 `webview.proxy`；更新测试的本地 HTTP server 请求发生 25 秒/50 秒超时；`TestUpdateMobileMirrorFallbackUsesMobileLatestReleaseTag` 收到额外镜像路径，与测试预期不一致；`TestContractFixturesInSync` 仍报告 fixture 与 Go wire structs 不同步。需逐类修复，不能屏蔽测试或直接把失败归因于 race。
- [ ] PR Check #212 的 Go 快速测试与 Android TV JVM 单元测试在本轮复核时仍运行中，尚无最终结论；日志 Blob 暂不可读取，等待 job 完成后复核。
- [x] Build #315（run 53076925903，head `2ec783dd`）APK 构建成功，Android 9/API 28 模拟器冒烟测试最终通过：APK 安装、MainActivity 启动状态 `ok`、进程存活、1920×1080 横屏截图、D-pad 步骤及无 `FATAL EXCEPTION` 检查通过。APK artifact `18376157197`（266,206,539 bytes）；此结果仅为基础冒烟测试。
- [x] Build #316（run 53077245229，head `700c52b9`）APK 构建与上传成功，APK artifact `18376573347`（266,206,539 bytes，SHA-256 digest `97d3ac8eb22b9236b0b29431cdb5d74c4619960d97ad0a6014116544844b2f11`）。Android 9/API 28 smoke job `164361130426``当前排队，尚未验收。
- [ ] Android 9 全功能入口逐项点击、媒体后台连续播放/SeekBar实际操作、USB大目录真实扫描及播放、康佳 H8 Pro 实机验收均未完成；不得将 Build #315/#316 的 smoke test 计入这些验收项。


## 2027-01-01 继续修复更新测试的本地代理问题
- [ ] PR Check #213（run 53078162680）仍在运行：PR 门禁通过，跨平台 go vet/gofmt 已通过；Go 快速测试、Android JVM 单元测试和 Race detector 尚未全部结束。Build #317（run 53078162659）也在运行，不能提前记录结果。
- [ ] 追查上一轮更新测试 25/50 秒超时：本地 httptest 请求被 netproxy 的系统/环境代理设置接管，日志中本应访问 127.0.0.1 的请求被发往代理端口。已在 Resolver.Proxy 对 localhost、IPv4 loopback 和 IPv6 loopback 强制直连，保留非 loopback 请求的显式代理行为；新增回归测试覆盖三类 loopback 地址及非 loopback 显式代理。提交 `237e244`、`7fcafe6`，等待 CI 验证。
- [ ] WebView 测试收到 `webview.proxy` 的兼容处理、镜像路径测试断言、contract fixture 同步仍未修复；本轮不将它们误记为已解决。Android 9 全功能验收与康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 显式代理与回环目标修正（最新复核）
- [ ] PR Check #215（run 53078636925，head `f0af699c`）Race job 失败；日志未出现 `WARNING: DATA RACE`，但 `internal/core` 多项测试失败，不能计为 Race 通过。失败包括图片代理路由、Twitch 显式代理、WebView `webview.proxy` 握手未被测试响应、TVBox/YouTube bridge 断言，以及 contract fixture 不同步。
- [x] 进一步确认 loopback 直连规则过宽：它在显式代理 override 之前执行，错误地绕过用户明确配置的本地代理服务器，导致 YouTube 图片和 Twitch API/媒体测试落到 origin。已调整 `Resolver.Proxy` 优先尊重用户显式代理，再对系统/环境自动代理的 loopback 目标直连；同步重写回归测试，覆盖显式 loopback proxy 保留及清除 override 后的 loopback 直连。提交 `0a07bd1`、`8caad61`。
- [ ] 新提交尚待 CI 复验；WebView 握手测试、contract fixture、移动镜像 fallback 与 companion proxy 同步断言仍未解决。
- [ ] Build #319 APK 构建成功；Android 9 API 28 emulator smoke job当时仍在安装/启动/D-pad执行中，最终结果待复核。该测试不是全功能点击验收。
- [ ] Android 9 全功能入口逐项验收、USB 实际扫描/播放与康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 WebView bridge 测试握手兼容（commit 858b4be）
- [ ] 修复 `webview.proxy` 握手被旧 WebView 测试误当成 `webview.eval` 的问题：新增共享测试读取辅助函数，先识别并响应 proxy 配置消息（`result: {ok:true}`），再将真正的 eval 请求交给原测试断言；覆盖 `core_test.go`、`live_comment_test.go`、`mode_youtube_test.go`、`web_test.go`、`mode_tvbox_local_test.go` 中共 9 处 bridge 读取。提交 `858b4be`。该修改只调整测试端协议处理，不关闭或削弱生产端代理握手。
- [ ] 等待新 CI 验证该测试修复；contract fixture、移动镜像 fallback、Companion proxy URL 同步断言仍需独立处理，不能视为已解决。
- [x] Build #319（run `53078636917`）Android 9/API 28 emulator smoke job `164364803298` 最终成功：APK 下载、安装、启动与 D-pad 步骤通过，诊断上传成功。仅基础冒烟测试。
- [ ] PR Check #217（run `53079440959`）截至本轮复核仍在运行：PR gate 与 gofmt/go vet 已通过；Race detector、快速测试、Android JVM 单测仍在运行。Build #321（run `53079440972`）APK build 仍在执行，尚未确认 APK 上传或 Android 9 smoke 结果。
- [ ] Android 9 全功能入口逐项点击及截图、USB 实际扫描/播放、康佳 H8 Pro 实机验收未完成；不得将基础 smoke 计入完整验收。


## 2027-01-01 WebView bridge 测试格式修正（commit 81673d4）
- [ ] PR Check #219 的 gofmt 检查指出 internal/core/core_test.go 新增 helper 含一个空白字符行；已清理该空白行并提交 81673d4。此前 #219 的 gofmt 失败仍属于该轮已发生的失败，需以新提交 CI 复验，不回写成通过。
- [ ] 新一轮 CI 需验证 bridge helper 及其余 Go 测试；contract fixture 尚未生成更新，需用仓库指定的 go test ./internal/core -run TestContractFixturesInSync -update-contract 从 Go wire types 生成，不能手工猜写。
- [ ] Build #321 的 APK 构建已成功，Android 9 smoke job仍在执行；Build #323/#322 状态以最新workflow为准。完整功能验收、USB播放与康佳 H8 Pro 实机验收未完成。


## 2027-01-01 gofmt 复查补充（commit 999f358）
- [ ] PR Check #221（run 53080008876）再次指出 `internal/core/core_test.go` 未执行 gofmt；检查发现 `dialWS` 与新增 `readBridgeRequest` 之间存在多余空行。已删除多余空行并提交 `999f358`，等待新一轮 gofmt、vet、快速测试及 Race 检查验证。此前 #221 gofmt 失败保留为真实历史结果，不覆盖为通过。
- [x] Build #325（run 53080008920，head `5712237c`）APK 构建和上传成功，artifact `18377342617`，266,206,539 bytes，SHA-256 `495befa69489125bfe8858b11ae2cb41e39b8910d4c8b8d1092c3bbf041a0db8`；Android 9/API 28 smoke job `164368756157`仍在执行，尚未计为通过。
