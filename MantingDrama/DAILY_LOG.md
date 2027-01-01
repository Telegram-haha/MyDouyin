# 曼婷专享港剧每日开发记录

## 2027-01-01

- 核对 APK Build run `53071613203`：构建成功；Android 9/API 28 基础安装启动与遥控器按键冒烟步骤通过。
- 核对 PR Check run `53071613211`：Go vet/gofmt 与 PR 门禁通过；Race 检测、工作区单元测试和 Android TV 单元测试仍在运行。
- 修复本地媒体 SAF 大目录扫描的内存峰值风险：将 `DocumentFile.listFiles()` 全量子项数组遍历改为 `DocumentsContract.buildChildDocumentsUriUsingTree()` + `ContentResolver.query()` 游标逐项读取；达到待处理队列上限即停止读取。缓存根目录名称，避免对每个媒体条目重复查询。
- 本次记录的是代码修改与CI状态；未进行真实 Android 9 全功能逐项点击验收，也未进行康佳 H8 Pro 实机测试。验收矩阵不得据此勾选通过。
