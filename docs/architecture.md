# NotiLab 架构说明

## 平台与构建基线（2026-12-07 核实）

| 项 | 值 | 说明 |
| --- | --- | --- |
| Android | minSdk 33 / targetSdk 37 / compileSdk 37.2 | 最近 5 个大版本：Android 13–17；37.2 是 Miuix 0.9.5 的最低编译要求 |
| Kotlin | 2.5.0 | AGP 9 使用内置 Kotlin；仅 `:core` 显式应用 KGP |
| Gradle | 9.7.0 | wrapper 已固定并校验 SHA-256 |
| AGP | 9.5.3 | 稳定版；不要应用 `org.jetbrains.kotlin.android` |
| Compose BOM | 2026.11.01 | Compose 1.13.0，与 Miuix 基线一致 |
| Miuix | 0.9.5-rc05 | 0.9.4 无 `miuix-icons-symbol-android`；0.9.5 RC 与当前文档/示例一致 |

## 模块与依赖方向

```
:app  ──> :notification ──> :core
  │  ──> :storage ───────> :core
  │  ──> :forwarding ────> :core
  └──> :core
```

- `:core`：纯 Kotlin JVM。规则模型、条件/动作 sealed 类型、规则引擎、模板渲染、安全白名单、端口接口。没有 Android 类型，单元测试可直接跑。
- `:storage`：DataStore 实现配置与日志仓库。配置在内存里保存快照，磁盘写入异步进行。
- `:notification`：NLS 服务、通知事件映射、规则级渠道、取消 + 重发快速通道。
- `:forwarding`：`MultiPlatformGateway` + 平台 sender，支持 WxPusher、企业微信、飞书、钉钉、Telegram、Bark、Server酱。各平台凭证按 `platform_field` 存在 `SecureTokenStore`（EncryptedSharedPreferences），不进 AppConfig、导出文件或日志。
- **多平台扩展**：`ForwardingConfig` 只保存 `ForwardTarget(platform, mode, address, contentType)`，platform/mode/contentType 都是 adapter 拥有的稳定字符串 id，不是 core 的 enum。每个 adapter 实现 `ForwardingCapabilities` 声明支持的模式、地址标签、内容格式与校验规则；新平台（钉钉/企微/Webhook 等）只加 adapter + UI 渲染数据，不改规则模型或序列化 schema。
- **内容格式**：每个平台单独选择纯文本或 Markdown；WxPusher 仍映射为 `contentType=3/1`。平台适配器负责把标题、正文、规则名和来源应用渲染成对应格式。
- `:app`：手工组装 `AppContainer`、Compose/Miuix 界面、权限与导入导出。

下层不得 import 上层。新依赖必须先在对应模块的 `build.gradle.kts` 显式声明。

## 关键路径

1. `onNotificationPosted` 映射为纯数据 `NotificationEvent`。
2. 同步段调用 `RuleEngine.evaluate`：白名单、自身通知、常驻/分组摘要、幂等标记、来源应用、条件、优先级，全部在内存中完成。
3. 命中后 `cancelNotification(key)` 做瞬时抑制，再以 `notilab_rule_<id>` 渠道重发；`contentIntent`/`deleteIntent` 复用原通知。
4. 任一步失败则尝试重发原通知，并记录“失败降级”——宁可放过，不吞消息。
5. 渠道只创建一次，且初始无声；之后用户修改的声音由系统保存，App 不重置。
6. 规则动作含 `Forward` 且 `forwardPlatforms` 非空时，命中链路在重发后异步 fan-out 到用户勾选的平台；每个平台单独记录成功/失败与业务码，不记凭证。
7. 重发时保留原通知的 contentIntent / deleteIntent、category、group、groupSummary、sortKey、ongoing、onlyAlertOnce 与 extras，避免点击跳转和分组丢失。接口返回 `code=1000` 仅代表任务受理，不代表送达。

## 设计取舍

- **规则是唯一配置对象**：没有全局应用页/声音页，避免用户心智与数据模型分裂。
- **sealed 类型 + 穷尽 `when`**：新增条件或动作时编译器会指出所有需要更新的位置；不使用运行时注册表。
- **快慢通道分离**：NLS 回调不做磁盘/网络 I/O；日志与持久化走后台协程。
- **不引入 Hilt / Room / 网络库**：配置规模小，DataStore + 手工组装的维护成本更低；转发真正实现时再评估网络层。
- **VM 替代方案**：使用 Application 持有的普通状态容器 + StateFlow，避免为简单界面引入额外生命周期层。

## 记录节流与防刷屏

通知记录在进入规则引擎前经过三层筛选：

1. 群摘要和本应用重发标记直接跳过，避免反馈环。
2. 实时/进度型通知（ongoing、transport/progress category、进度文案）按「包名 + 通知 key」30 秒采样一次。
3. 应用级 30 秒滑动窗口统计内容去噪后的种类；同类通知达到 6 条且去重后不足三分之一，判定为刷屏源，60 秒内每 30 秒采样一条。

完成、失败、错误、验证码、支付、新消息等关键语义通知绕过节流。`RuleEngine` 仍跳过 ongoing 通知，因此常驻通知只记录、不改写。

## UI 与动效约束

所有可见控件与交互动效来自 Miuix 组件，不手写按压动画、不混用 Material3。主顶栏是自定义固定 72dp 单行布局，标题、管理文字、管理图标在同一个 Row 内底部对齐，适配不同屏幕比例；不要恢复 `TopAppBar.bottomContent` 方案。规则编辑浮窗中的说明文字归入对应功能项，避免重复描述。逐组件审阅记录见 [`miuix-review.md`](miuix-review.md)。

## CI

- `ci.yml`：push main / PR / 手动 → `:core:test` + `:app:assembleDebug`，上传 Debug APK。
- `release.yml`：`v*` 标签 → 签名 Release APK 并创建 GitHub Release；手动触发为 debug 签名的开发包。
- 发布密钥通过 Actions Secrets 注入：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_PASSWORD`、`KEY_ALIAS`。
