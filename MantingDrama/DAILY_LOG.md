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
