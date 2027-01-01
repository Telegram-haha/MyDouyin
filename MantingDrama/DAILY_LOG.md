# 曼婷专享港剧每日开发记录

## 2027-01-01

- 核对 APK Build run `53071613203`：构建成功；Android 9/API 28 基础安装启动与遥控器按键冒烟步骤通过。
- 核对 PR Check run `53071613211`：Go vet/gofmt 与 PR 门禁通过；Race 检测、工作区单元测试和 Android TV 单元测试仍在运行。
- 修复本地媒体 SAF 大目录扫描的内存峰值风险：将 `DocumentFile.listFiles()` 全量子项数组遍历改为 `DocumentsContract.buildChildDocumentsUriUsingTree()` + `ContentResolver.query()` 游标逐项读取；达到待处理队列上限即停止读取。缓存根目录名称，避免对每个媒体条目重复查询。
- 继续加固 SAF 扫描：新增已调度文档 URI 集合，对重复/循环返回的子文档跳过；先排除重复项再检查待处理队列上限，避免重复项提前耗尽扫描预算。提交 `d727e3f`，并更新工作队列；尚待新 CI 和真实设备扫描验证。
- 按用户最新产品约束收敛视觉设置：主题固定为唯一“月光淡紫”，移除多主题配色切换和自定义图片壁纸上传/权限处理；保留内置壁纸库与恢复默认。该修改尚待新 CI 与 Android 9 页面回归验收。
- 最新提交 `5662f31` 的 APK 工作流在项目自检阶段失败：`verify-project.py` 仍硬编码要求五套主题和自定义壁纸上传，与最新产品约束冲突；现修订自检规则为单一月光淡紫主题、内置壁纸库、禁用自定义上传，不跳过其他完整性检查。
- 本次记录的是代码修改与CI状态；未进行真实 Android 9 全功能逐项点击验收，也未进行康佳 H8 Pro 实机测试。验收矩阵不得据此勾选通过。

- 复核最新 commit `70c2610`：APK Build run `53075156882` 构建与上传成功，Android 9/API 28 模拟器安装、启动和 D-pad smoke job `164352566388` 最终通过；该结果仅是冒烟测试，不等于全部功能入口验收。
- PR Check run `53075156870`：PR 门禁与 Go vet/gofmt 通过；Race detector 失败，定位到 `TestLiveCommentPageReadinessScriptAndDiagnostics` 与 `awaitLiveCommentPage` 之间共享状态的数据竞争。快速测试及 Android JVM 单元测试复核时仍在运行。
- Race/快速测试日志还显示多项 Go 测试失败，包含 WebView bridge 断言不一致、测试 HTTP server 请求超时/镜像不可达、TVBox/YouTube proxy 断言及 `TestContractFixturesInSync` fixture 不同步。上述问题需按实际原因分别处理；本轮没有修改或屏蔽这些测试。
- 本轮未执行 Android 9 全功能逐项点击、USB 实际扫描播放或康佳 H8 Pro 实机测试；验收矩阵不因 APK smoke test 通过而勾选。

- 处理 Race detector 报告：`live_comment.go` 中包级 readiness timeout/poll 原为可变全局变量，测试通过临时改写它们时，与并发直播评论请求的读取发生数据竞争。改为常量默认值，并新增带每次调用 timing 参数的内部 helper；生产调用沿用原 25 秒/400 毫秒设置，测试只传入短时参数，不再写共享全局变量。提交 `ac3dd8c`、`b610959`。
- 上述数据竞争修复尚未经过新 CI 验证；未宣称 Race detector 已通过。其他 WebView bridge/测试服务/fixture 失败仍需结合新 CI 日志逐项确认。

- 复核 PR Check #209（run 53076111407）Race job 日志：此前直播评论 timing race 已不再出现在当前报告中；发现新的 `internal/netproxy.releaseCandidates` URL 指针并发读写竞争，读写分别发生在候选构造 `RawQuery` 赋值和下载 goroutine 的 `URL.String()`。已通过复制 `url.URL` 后再设置 RawQuery 修复，提交 `e2ffb4f`，等待下一轮 Race 结果。
- 同次 Race 日志确认 `internal/core` 仍有多个测试失败：更新镜像本地测试服务器请求超时、镜像路径期望不一致、WebView bridge follow/login 测试失败，以及 contract fixtures 与 Go wire structs 不同步；本轮没有屏蔽这些测试，也未将其标记为通过。
- APK Build #313（head `88849514`）已成功完成构建、APK ZIP 检查、包名/应用标签与 SDK 版本检查、ARMv7/x86_64 ABI 检查、签名验证及签名证书指纹匹配；APK artifact ID `18375852216`，大小 266,206,539 bytes。Android 9/API 28 smoke job 当时仍在执行，尚未记为通过。

- Build #313 的 Android 9/API 28 emulator smoke job `164357102606` 最终通过：模拟器启动、APK 安装成功，`MainActivity` 启动状态为 `ok` 且进程存活；捕获并校验 1920×1080 横屏 PNG 首页截图；执行 D-pad 按键；AndroidRuntime logcat 未发现 `FATAL EXCEPTION`。诊断 artifact `18376750656`（1,198,028 bytes）。此结果仅证明该 APK 在 API 28 模拟器的基础安装/启动/遥控器冒烟路径通过，不代表全部功能逐项点击、播放、USB 扫描或康佳 H8 Pro 实机验收。


- 继续复核 PR Check #212（run 53077245241，head 700c52b9）：Race job `164358494620` 最终失败。日志中未见 `WARNING: DATA RACE` 报告，`internal/netproxy` 测试包通过；`internal/core` 测试包仍有多项失败，因此不能判定 Race job 通过，也不能宣称 URL 竞争修复已完整验收。
- 从 Race job 完整日志进一步分类 `internal/core` 失败：Douyin/YouTube/TVBox bridge 测试实际收到 `webview.proxy`，而测试仍断言 `webview.eval`；更新测试本地 HTTP server 请求多次超时 25/50 秒；移动版镜像回退路径测试观察到额外候选镜像；`TestContractFixturesInSync` 提示 `internal/core/testdata/contract_fixtures.json` 与 Go wire structs 不同步。未找到可安全直接修改的单一根因，本轮未盲目改动业务代码。
- Build #315 的 Android 9/API 28 smoke job `164359124101` 已完成成功：安装 `Status: ok`，首页截图校验为 1920×1080，logcat 无 `FATAL EXCEPTION`，D-pad 步骤执行成功。APK artifact `18376157197`，266,206,539 bytes；该结果不是完整功能验收。
- Build #316（run 53077245229）已完成 APK 构建和上传，artifact `18376573347`，266,206,539 bytes，SHA-256 `97d3ac8eb22b9236b0b29431cdb5d74c4619960d97ad0a6014116544844b2f11`；对应 Android 9 smoke job `164361130426` 尚在排队。本轮 PR Check 的 Go 快速测试及 Android TV JVM 单元测试也仍在运行，未记录最终结论。
- 本轮未执行 Android 9 全功能逐项点击、USB 实际扫描/连续播放或康佳 H8 Pro 实机测试；未修改验收矩阵。

- 继续推进更新测试失败定位：上一轮日志显示多个访问 127.0.0.1 httptest 服务的请求超时，实际原因是 netproxy 将 loopback 请求交给系统/环境代理，导致请求被送往代理而非本地测试服务器。已修改 `internal/netproxy/proxy.go`，对 localhost、127.0.0.0/8 和 ::1 直连，并保留外部地址的显式代理；在 `proxy_test.go` 增加 loopback 直连与非 loopback 显式代理回归测试。提交 `237e244`、`7fcafe6`，尚待 CI 复验。
- 新 HEAD 的 PR Check #213 / Build #317 触发后仍在运行；当前只确认 PR 门禁与 go vet/gofmt 已通过，其余快速测试、Android JVM、Race detector、APK build 和 Android 9 smoke 以最终 CI 结果为准。WebView proxy 握手测试、移动镜像候选断言、contract fixture 不同步仍未修复；未进行 Android 9 全功能点击验收或康佳 H8 Pro 实机测试。


- 继续检查 PR Check #215（run 53078636925）的完整 Race 日志：未发现 `WARNING: DATA RACE`，但 `internal/core` 测试失败使 Race job 仍为 failure。明确失败项包括 `TestImageProxySplitRoutingDomesticDirectOverseasProxied`、Twitch 显式代理 GraphQL/媒体、多个测试未处理先到达的 `webview.proxy` 握手、TVBox/YouTube bridge 测试，以及 `TestContractFixturesInSync`。不能将 Race job 标记为通过。
- 发现上一轮 loopback 修复误把显式配置的 loopback 代理也绕过，造成 YouTube 图片与 Twitch API/媒体错误直连。已调整代理优先级：用户显式 override 始终优先（包括 loopback proxy）；仅自动系统/环境代理对 loopback 目标直连。回归测试同步改为验证显式 loopback proxy 保留及清除 override 后 loopback 直连。提交 `0a07bd1`、`8caad61`。
- Build #319（run 53078636917）APK 构建 job `164364029224` 成功并上传 APK；Android 9/API 28 smoke job `164364803298` 在本轮检查时仍处于安装、启动和 D-pad 测试步骤，尚无最终通过结论。
- 本轮没有修改验收矩阵；没有执行 Android 9 全功能逐项点击、USB 实际媒体播放或康佳 H8 Pro 实机测试。


- 继续处理 PR Check #217（run 53079440959，head d5e9197）：确认当前失败簇中多个 bridge 测试将连接时由生产端发出的 webview.proxy 配置请求误当成 webview.eval。核对 Android NativeReverseBridge 的真实响应格式，确认 proxy 握手成功响应为 result {"ok":true}；没有关闭生产代理握手。
- 新增 readBridgeRequest 测试辅助函数：循环读取 bridge 请求，遇到 webview.proxy 即按 Android 协议返回 {"ok":true}，再继续等待目标请求；将 core_test.go、live_comment_test.go、mode_youtube_test.go、web_test.go、mode_tvbox_local_test.go 共 9 处读取改用该 helper。提交 858b4be49a14a01d526ed84245ec5754c0e5e422。等待新 CI 验证，不能提前宣称测试通过。
- 复核 Build #319（run 53078636917）：APK 构建和上传成功；Android 9 API 28 smoke job 164364803298 最终成功，安装/启动/D-pad步骤通过，诊断 artifact 已上传。该结果只覆盖基础冒烟，不等同完整功能验收。
- PR Check #217 的 PR 门禁与 gofmt/cross-platform go vet 已通过；Race detector、快速测试和 Android JVM 单测仍在运行。Build #321 的 APK 构建步骤仍在运行，尚无最终结论。
- 本轮只修改 bridge 测试，不修改 ACCEPTANCE_MATRIX；没有进行 Android 9 全功能点击、USB 实际媒体播放或康佳 H8 Pro 实机测试。


- PR Check #219（run 53079892850）在 gofmt 步骤失败，日志明确指出新增的 internal/core/core_test.go 未格式化；定位到 helper 前一个仅含空格的空白行。已清理该空白字符并提交 81673d4，等待新 CI 复验。该轮 gofmt 失败保留为真实历史结果，不将其覆盖成通过。
- PR Check #219 的 Race detector、快速测试和 Android JVM 单测当时仍在运行，日志尚未生成可读取 Blob；PR gate通过。未提前宣称测试通过。
- 本轮没有执行本地 Go test（当前环境无法在本机运行该仓库的Go/Android CI构建链），没有生成或手工修改 contract fixture；后续应按测试提示由 -update-contract 从 Go wire types 生成并同步 Kotlin ContractJsonTest。
- Build #321 APK构建成功，Android 9/API 28 smoke job仍在执行；尚未将其记为最终通过。没有进行 Android 9 全功能逐项点击、USB实际媒体播放或康佳 H8 Pro实机验收。


- PR Check #221（run 53080008876）复查发现 `internal/core/core_test.go` 仍未通过 gofmt；日志定位为 `dialWS` 与 `readBridgeRequest` 之间多余空行，而非先前空白字符行。已删除多余空行并提交 `999f35860cbf326f3c6027cef62a18e28ca48390`，等待后续 CI 复验。#221 的 PR gate 通过，但 gofmt job失败；快速测试、Race detector、Android JVM 单测当时仍运行，未提前记录结果。
- Build #325 的 APK build/upload job成功，artifact `18377342617`（266,206,539 bytes，SHA-256 `495befa69489125bfe8858b11ae2cb41e39b8910d4c8b8d1092c3bbf041a0db8`）；Android 9/API 28 smoke job `164368756157`仍在执行。本轮未执行Android 9全功能逐项点击、USB实际媒体播放或康佳H8 Pro实机验收，未修改验收矩阵。


## 2027-01-01 最新分支与 CI 对齐复核
- 核对分支 `manting-acceptance-fix` 当前 HEAD 为 `b8f6a5802ea415df6214b511a8f0c8e6d5ab2bfe`；PR #10 的 head 也指向该提交。工作队列当前共有 146 个 checkbox，其中 56 个已勾选，总进度按队列口径为 38.4%。此前 45/111 的 40.5% 属于旧基线，不再作为当前总进度。
- PR Check run `53082978843` 与 APK Build run `53082978839` 实际触发时记录的 head SHA 是父提交 `e2294e1b364ff3d4949de5727bd1ed3fb88e9d23`，早于自动生成 contract fixture 的提交 `b8f6a580`；因此这两轮 CI 不能作为最新 HEAD 的验收证据。
- 旧 SHA 的 Race detector job `164376920290` 失败，日志明确报告 `TestContractFixturesInSync` fixture 与 Go wire structs 不同步；同一日志未检索到 `WARNING: DATA RACE`，但因测试 job 失败，Race 检查仍记为失败，不能勾选通过。该结果与其 checkout 早于 fixture 自动提交的时间线一致，需在 b8f6a580 之后的新 PR run 复验。
- 旧 SHA 的 gofmt / 跨平台 go vet job `164376920438` 成功；PR 描述与产物门禁 job `164376920267` 成功。Go 快速测试 job `164376920272` 与 Android JVM 单元测试 job `164376920084` 在本次复核时仍运行中。APK Build job `164378086305` 的 APK 编译步骤成功，上传步骤当时仍运行中；这些均不是最新 HEAD 的最终结论。
- 本次仅追加复核记录，没有改写此前日期条目，也没有修改验收矩阵或把基础 APK smoke test 记作完整功能验收。Android 9 全功能逐项点击/截图、USB 实际扫描与连续播放、康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 首页音乐专辑封面实现
- [ ] 在 `MainActivity` 首页音乐面板中，原实现只显示“暂无封面”占位文字，没有消费 Media3 `MediaMetadata.artworkData`。本轮新增嵌入式专辑封面读取与显示：对图片做尺寸采样（最长边限制约 256px）、限制输入字节大小，使用圆形裁切的 ImageView 展示；无有效封面时回退到占位文案。提交 `6ccf344a4db4da95fa613213fd78a7314a570173`。这是代码实现，不代表真实曲目封面已通过设备验收。
- [x] 在前一提交 `abbc4bba2f903e13d7ae1207960ee709605d438a` 的 PR Check 中，Race detector job `164379082973` 成功，跨平台 go vet/gofmt job `164379082980` 成功，PR gate job `164379083046` 成功。
- [ ] 同一轮的 Go 快速测试 job `164379082632` 与 Android JVM 单测 job `164379082988` 在提交封面实现时仍运行中；APK Build run `53083664760` 的 APK 构建仍运行中。新提交 `6ccf344` 的测试/构建结果待确认，不得沿用父提交结果替代。
- [ ] 尚未执行真实音频文件专辑封面显示、后台播放/切歌/Seek 操作的 Android 9 全功能验收；USB扫描和康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 本地媒体播放队列内存保护
- [x] 在 `MantingPlaybackService.loadPlaylist()` 与 `PlayerActivity.loadPlaylistFromCacheFile()` 中加入内部播放队列 JSON 文件大小上限：超过 2 MiB 即拒绝读取；仍只接受应用缓存目录内的队列文件。这样可避免异常/损坏队列文件被无界读入内存，对低内存 Android TV 设备提供额外保护。提交：`47f96372c9b2b3af11d7a2d5e308e8920cf9ac2b`、`bfe04061bebe410cbebc9cb77d7daa785e87e5e2`。
- [ ] 该保护尚未通过最新 Android JVM/模拟器回归验证；不能将代码提交记为播放功能验收通过。最新 HEAD 为 `bfe04061bebe410cbebc9cb77d7daa785e87e5e2`，PR Check run `53084485458` 与 APK Build run `53084485465` 已创建，当前均为 pending。
- [ ] USB 实际扫描、音频后台连续播放、视频连续播放、首页封面真实显示和康佳 H8 Pro 实机验收仍需设备验证。


## 2027-01-01 播放队列读取上限加固
- [ ] 在上一轮 2 MiB 文件长度检查基础上，进一步为 `MantingPlaybackService` 与 `PlayerActivity` 的队列流式读取增加累计字节计数；即使文件在长度检查后发生变化，读取累计超过 2 MiB 也立即抛出 IOException 并停止继续分配内存。提交：`70f6711`、`be01101`。等待最新 PR CI、Android 构建与模拟器回归，未验证前不计为完成。
- [ ] 本轮开始时 HEAD `e59c635d` 的 PR Check run `53084543523` 仍在运行，APK Build run `53084543538` 仍 pending；后续两个代码提交会触发新一轮验证。USB 实际扫描/播放、真实专辑封面和康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 最新 CI 复核（HEAD 88e76726）
- [x] 最新 HEAD 的 APK Build run 53084727148 已完成：APK 构建与上传成功，artifact ID 18380030868（266,208,140 bytes）；Android 9/API 28 模拟器基础 smoke job 164384477235 成功，完成 APK 安装、启动和 D-pad 步骤。该结果不代表全部功能逐项验收、USB 实际扫描播放或康佳 H8 Pro 实机验收。
- [x] 同一 HEAD 的 PR Check 中，PR 门禁、跨平台 go vet/gofmt 与 Race detector 均成功；Race detector 本轮通过。
- [ ] PR Check run 53084727107 最终失败，不能记为整体验收通过。Go 快速测试仅发现一项失败：`TestDyMusicLoop1481` 在点击“单曲循环”时被同屏提示层遮挡，测试报告点击位置不是目标控件；需进一步区分界面遮挡问题与测试时钟/提示消退机制问题，不得直接跳过测试。
- [ ] Android JVM 单元测试完成 1309 项，其中 2 项失败：`BiliSponsor1140Test.tvSkipsBiliSponsorsWithItsOwnSwitchColorsTheBarAndOkTakesASkipBack`（IllegalArgumentException，BiliSponsor1140Test.kt:112）和 `PhoneZhihu1318Test.phoneZhihuFeedRendersRecommendAndHotAndOpensVerticalDetailNotNovelReader`（AssertionError，PhoneZhihu1318Test.kt:497）。当前 CI 日志只给出失败位置，尚未取得足够信息确认根因；不得猜测修复或屏蔽测试。
- [ ] Android 9 全功能入口逐项点击及截图、后台音乐连续播放与首页控件、USB 双盘/实际扫描播放、康佳 H8 Pro 实机验收仍未完成。
- 工作队列本次复核仍为 56 项已完成、91 项未完成，共 147 项（38.1%）；本轮只追加真实 CI 记录，不改变任务总数，不将构建或 smoke 结果重复计入已完成项。


## 2027-01-01 最新分支复核与三项测试问题追踪（12:13）
- 重新核对分支 `manting-acceptance-fix`：当前 HEAD 为 `7840b655f8e77a46a71dc92119ef2dac93c5ef6b`，高于上一条记录的 `88e76726`。该提交只修改 `PhoneZhihu1318Test.kt`，在等待首条回答正文后，新增等待“全部回答 · 288 · 4,520 个关注 ›”问题元数据出现的同步步骤；这属于针对异步加载时序的测试修正，尚未取得新 CI 结果，不能标记通过。
- 新 HEAD 的 PR Check run `53086762873`（#243）仍为 pending，尚未返回 job 列表/结果；APK Build run `53086762887`（#347）正在执行“Build APK with bounded automatic recovery”，APK 上传与 Android 9 smoke 尚未开始，不能报告本轮构建成功。
- 回看上一轮 Go 快速测试完整日志：`TestDyMusicLoop1481` 失败时，提示层“顺序播放：播完接着放下一首”仍在屏幕上，点击坐标落到提示层而不是“单曲循环”目标。当前分支测试源码已包含等待提示消退的代码，但本轮新提交并未修改该 Go 测试；必须等待新 PR Check 确认此修正是否生效，不把旧失败覆盖为成功。
- Android JVM 的 Zhihu 测试上一轮在问题元数据断言前失败；新提交已经补上等待条件，但仍待 run `53086762873` 实测。B站测试仍停在 `BiliSponsor1140Test.kt:112` 的 `pixelsLike()` helper；旧 CI 日志只提供异常类型和行号，没有完整异常原因。当前 helper 会读取 Compose 语义节点并对根 View 执行截图取像，现有证据不足以判断是截图/视图尺寸、Robolectric 图形环境还是其他原因；本轮不猜测修改，也不屏蔽该测试。
- 本轮只做分支、提交差异、CI状态与失败日志核对，没有改动业务代码、WORK_QUEUE 或 ACCEPTANCE_MATRIX；总进度仍按最后核实口径 56/147（38.1%）。下一步等待当前 PR Check / APK Build 返回结果，再根据可读取的失败栈或测试报告继续定位 B站问题，并复核 Go 与 Zhihu 两项是否通过。
- Android 9 全功能逐项点击及截图、USB 实际扫描与连续播放、康佳 H8 Pro 实机验收仍未完成；基础 smoke 不替代这些验收。


## 2027-01-01 自动测试修复跟进（本轮）
- 复核最新上一轮 PR Check run `53086992705`（HEAD `2bf6221f`）：PR 门禁、跨平台 go vet/gofmt、Race detector 均成功；Go 快速测试因 `TestDyMusicLoop1481` 仍在等待错误的“顺序播放”提示文案，实际屏幕上的提示是“单曲循环：播完重新播放这一首”，因此提示仍遮挡“下一首”按钮；Android JVM 1309 项中仅剩 `BiliSponsor1140Test` 一项失败，知乎测试已通过。
- 已修正 `internal/app/dy_music_1481_test.go`：等待实际出现的单曲循环提示消退后再点击“下一首”，不再检查不相关的顺序播放提示。提交 `84c48189b2bd686e7739cc8c0cf91c7d8df29d8c`。
- 已调整 `BiliSponsor1140Test.kt` 的像素取色测试：改用 Compose 测试接口 `captureToImage().toPixelMap()` 获取界面图像，不再直接调用 Android View 的 `drawToBitmap()`。原失败落在旧截图取色 helper 第114行；这次改动只替换测试截图方式，仍保留对赞助区实际绿色像素数量的断言，没有删除或放宽功能断言。提交 `aa5e84a9f76a80a7eb4facce0ef14abc85740625`。
- 最新分支 HEAD 为 `aa5e84a9f76a80a7eb4facce0ef14abc85740625`。对应 PR Check run `53091942597` 已启动，包含 Go 快速测试、Race detector、Android JVM 单测和跨平台检查；APK Build run `53091942596` 已启动。当前检查仍在运行，本轮两处修复均未提前宣称通过。
- 上一轮 Build run `53086992573` 已成功完成 APK 构建、签名/产物上传，并通过 Android 9/API 28 模拟器基础安装、启动和 D-pad smoke；APK artifact `18380502362`（266,208,140 bytes），Android 9 smoke diagnostics artifact `18380667644`。仅属基础冒烟，不代表全功能点击验收、USB 实际扫描播放或康佳 H8 Pro 实机验收。
- 工作队列和验收矩阵未修改；总进度仍按已核实口径 56/147（38.1%），没有将本轮测试修正、APK 构建或 smoke 重复计入完成项。


## 2027-01-01 最新 APK 与 API 28 smoke 复验
- 分支 `manting-acceptance-fix` 当前 HEAD：`ae80784ac1549d32fd2a8586eaba795fe450aa41`。本轮测试修正提交分别为 `84c48189b2bd686e7739cc8c0cf91c7d8df29d8c`（音乐循环提示等待）和 `aa5e84a9f76a80a7eb4facce0ef14abc85740625`（B站测试截图改用 Compose captureToImage），最新 HEAD 另追加本轮日志备份提交；未改业务代码。
- APK Build run `53091990564` 的构建步骤成功，APK 上传成功，artifact `18382562135`，大小 `266,208,140 bytes`；诊断 artifact `18383475029`。该 APK 对应 HEAD `ae80784a`。
- Android 9/API 28 模拟器 smoke job `164407775616` 已开始执行，正在下载 APK，后续安装、启动和 D-pad 检查尚未完成，不能标记通过。
- PR Check run `53091990623`：PR 门禁、跨平台 go vet/gofmt、Race detector 已成功；Go 快速测试与 Android JVM 单元测试仍在运行，尚无最终结论。两处测试修复仍待完整 CI 验证。
- WORK_QUEUE / ACCEPTANCE_MATRIX 未修改；总进度保持 `56/147（38.1%）`，不把 APK 构建或基础 smoke 重复计入完成项。Android 9 全功能逐项点击截图、USB 实际扫描与连续播放、康佳 H8 Pro 实机验收仍未完成。


## 2027-01-01 最新 CI 结果复核与失败项定位（13:24）
- 重新核对分支 `manting-acceptance-fix`：当前 HEAD 为 `a75f135fa909657f6a89e1b1dd4cb6e18b2674e0`，该提交是本轮日志备份；未发现本轮业务代码已修复的证据。
- PR Check run `53092789486` 最终失败。已通过：PR 模板/产物门禁、跨平台 go vet/gofmt、Race detector。失败：Go 快速测试与 Android TV JVM 单元测试。
- Go 快速测试完整日志确认两项失败：
  1. `TestDyMusicLoop1481`（`internal/app/dy_music_1481_test.go:242`）：测试等待“单曲循环：播完重新播放这一首”提示消失 5 秒仍未消失，故未能继续验证下一首/上一首及循环状态。当前证据说明是提示消退/测试时钟同步问题，尚未证明生产播放循环逻辑错误；需检查 toast 的真实生命周期与测试窗口时钟，不可删除等待或跳过该测试。
  2. `TestCompanionTwitterSyncAndNonDestructivePluginAuthMerge`（`internal/core/companion_test.go:824`）：配对步骤等待 WebSocket 的 `EvToast` 事件时，读取事件超时（reader context deadline exceeded）。测试代码在配对 API 返回后立即等待事件；目前尚未确认事件未发送、事件顺序变化还是测试读取竞态，需检查配对 handler 的事件发送与 websocket reader。
- Android JVM 单元测试 1309 项中 3 项失败：
  1. `PhoneLongPlayerTest.douyinLiveRoomSendsACommentIntoItsChatOnce`：等待 `liveChatItems` 非空超时。测试 MockWebServer 已提供 `/api/v1/live/comment` 响应；需要追查客户端请求是否成功及响应 item 是否被解析/追加，不能仅增加任意延时。
  2. `BiliSponsor1140Test.tvSkipsBiliSponsorsWithItsOwnSwitchColorsTheBarAndOkTakesASkipBack`：失败位置已从旧截图 helper 移到 `captureToImage().toPixelMap()`（第116行），说明此前替换 `drawToBitmap()` 并未解决截图异常；需获取完整异常栈或改为对明确的进度条节点进行稳定截图，保留绿色像素断言。
  3. `TvSingleModeSearchAndContextMenuTest.touchSearchRetainsCursorAndCardsAcrossVerification`：Compose 等待搜索请求/分页状态超时（第213行附近）；测试连续提交两次查询以触发第二页和验证流程，需核对请求先后、加载状态与错误恢复，不得放宽结果断言。
- APK Build run `53092789515` 成功：APK artifact `18383550512`，大小 `266,208,140 bytes`；Android 9/API 28 模拟器基础 smoke job `164409577828` 成功。仅确认安装、启动和 D-pad 冒烟步骤，不等于全部功能逐项点击验收。
- 本轮完成了 CI 结果与失败位置的进一步核实，没有修改业务代码、`WORK_QUEUE.md` 或 `ACCEPTANCE_MATRIX.md`；任务总数仍为 147，完成 56、未完成 91，进度仍为 38.1%。未把构建、Race 通过或 smoke 结果重复计入项目完成数。
- 待办：逐项取得上述 5 项失败的完整根因证据，针对生产逻辑/测试同步问题作最小修复，再跑新一轮 PR Check；之后继续 Android 9 全功能逐项点击并保存真实截图、USB 实际扫描播放和康佳 H8 Pro 实机验收。


## 2027-01-01 本轮继续推进：Android 测试环境阻塞核查（13:31）
- 本轮先核对最新分支与 CI：开始时 HEAD 为 `cbb98af2455cb85a5b17d8e51f76a16d139559fb`。PR Check run `53094326102` 正在执行，PR gate 已成功；Go 快速测试、Race detector、跨平台 go vet/gofmt 尚在运行。
- Android TV unit tests job `164412810125` 已失败，但失败发生在 Gradle 项目配置阶段，测试用例尚未开始执行：`tv/android/build.gradle.kts:1` 无法解析插件 `org.jetbrains.kotlin.plugin.compose:2.4.21`，Gradle 搜索 Google、Maven Central、Gradle Plugin Portal 后均未解析到插件工件。日志没有给出更具体的网络状态码/仓库响应，因此目前只能确认“插件解析失败”，不能断言是版本不存在或网络故障。没有擅自改 Kotlin/Compose 版本，避免引入不兼容升级/降级。
- 对照已成功的 APK 构建 run `53092789515`：它构建的是 `MantingDrama` 子工程，执行 `gradle -p MantingDrama assembleDebug`，不是 `tv/android` 工程；因此 APK 成功不能证明 `tv/android` JVM 单测构建配置正常。Android 9/API 28 smoke job `164409577828` 已成功完成安装、启动和 D-pad 基础冒烟，但仍不是全功能验收。
- 本轮尚未修改业务代码、Gradle 依赖版本、WORK_QUEUE 或 ACCEPTANCE_MATRIX；因当前 Android 测试在测试执行前就被插件解析挡住，缺少证据决定安全修复版本。需要继续取得插件仓库元数据/Gradle --info 解析细节，确认 2.4.21 工件的真实发布情况或是否为仓库访问故障，再决定修复。
- 总进度维持 56/147（38.1%）。本轮未把 APK 构建或 API 28 smoke 重复计入项目完成项。待办仍包括：解决 tv/android 插件解析；验证 Go 两项既有失败（音乐循环提示计时、配对 WebSocket EvToast 读取）；恢复并跑完 Android JVM 用例（直播评论、B站截图、搜索分页）；完成 Android 9 全功能逐项点击截图、USB 实际扫描/连续播放及康佳 H8 Pro 实机验收。


## 2027-01-01 本轮继续推进：最新 CI 复查（13:31）
- 最新分支 HEAD 为 `cdb4f2214cd3e60ebe49f159586acf15dfd87d08`。对应 PR Check run `53094514223`：Race detector、PR 门禁、跨平台 go vet/gofmt 已通过；Android TV 单元测试已进入实际运行步骤（不再停留在 Gradle 插件解析阶段）；Go 快速测试仍运行中。
- APK Build run `53094514230` 仍处于 pending，尚未开始/完成构建，不能宣称已有新 APK。
- 本轮未改业务代码、WORK_QUEUE 或 ACCEPTANCE_MATRIX；总进度保持 56/147（38.1%）。测试结果尚未最终确定，原有失败项是否解决仍待本轮 CI 完成后核对。
- 本轮尝试读取运行中 job 的实时日志，GitHub 日志存储暂返回 BlobNotFound；当前只依据 GitHub job/step 状态汇报，不推断测试通过。待 CI 完成后继续检查 Android/Go 测试结果与 APK 构建产物。
- Android 9 全功能逐项点击截图、USB 实际扫描/连续播放、康佳 H8 Pro 实机验收仍未完成；不将基础构建或 smoke 重复计入项目完成项。


## 2027-01-01 本轮继续推进：最新 PR Check 失败项复核（13:4x）
- 最新分支 HEAD（本轮日志提交前）为 `a7c335e0cadd5c19f5943c853905e8ce28d6a7dd`。PR Check run `53094919282` 已结束并失败；Android 测试已实际运行 12分48秒，1309 项中 3 项失败；Go 快速测试也失败。Race detector、跨平台 go vet/gofmt、PR 门禁通过。
- Android 失败项已确认：`BiliSponsor1140Test.tvSkipsBiliSponsorsWithItsOwnSwitchColorsTheBarAndOkTakesASkipBack` 在 `captureToImage().toPixelMap()` helper 第116行仍抛 `IllegalArgumentException`；`HongguoWatchedEpisodesTest.episodesPlayedThroughShowWatchedOnTheDetailPage` 在第127行断言失败（当前日志只提供 AssertionError 行号，需取得更完整报告/断言现场）；`TvSingleModeSearchAndContextMenuTest.touchSearchRetainsCursorAndCardsAcrossVerification[26]` 在第213行等待 Compose 状态超时。此前 `PhoneLongPlayerTest` 本轮未出现在失败清单，说明该测试在本轮已通过；但不据此推断全部直播评论功能验收完成。
- Go 快速测试本轮明确失败仅见 `TestDyMusicLoop1481`：`dy_music_1481_test.go:242`，等待“单曲循环：播完重新播放这一首”提示在5秒内消失失败。配对 WebSocket `EvToast` 测试本轮未出现在失败输出，先前该项失败不再复现；但音乐提示消退问题仍存在。测试中使用真实 `time.Now()` deadline 与 `tt.Frame()` 混合等待，当前只能确认 toast 未按测试预期从命中区域消失，尚未证实是生产 toast 定时器还是测试时钟/渲染同步问题，不盲目放宽超时。
- 最新 APK Build run `53094919270` 已成功完成构建、上传；Android 9 API 28 模拟器基础 smoke（安装、启动、D-pad）成功。该检查不覆盖全功能逐项点击和真实设备媒体/USB验收。
- 读取了上述失败测试源码，确认 B站测试仍对实际绿色像素作断言、没有删断言；红果测试在关闭播放器后检查第2集观看标记保留、第3集未标记；搜索测试通过MockWebServer验证分页游标、验证恢复后第二页结果。当前缺少B站异常完整栈、红果失败时的语义树/实际值及搜索超时的异步请求现场，证据不足以安全改生产逻辑。本轮未修改业务代码、WORK_QUEUE 或 ACCEPTANCE_MATRIX。
- 总进度仍为 `56/147（38.1%）`。待办：补足三个 Android 失败的现场证据并做最小修复；查清音乐 toast 定时器/测试时钟交互；重新跑全量 CI。继续完成 Android 9 全功能逐项点击及截图、USB 实际扫描连续播放、康佳 H8 Pro 实机验收。日志追加不改变任务完成数。
