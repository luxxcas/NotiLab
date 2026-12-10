# NotiLab 交接文档

最后整理时间：2026-12-11。当前版本：`v0.1.0-beta40`。  
这份文档面向接手继续开发的 AI / 开发者，目标是让新接手者不需要翻历史对话也能理解现状和边界。

## 1. 项目一句话

NotiLab 在 Android 13–17 上监听通知，按用户定义的规则判断来源应用与关键词，然后替换通知文案/声音、仅记录、仅抑制，或把命中内容转发到外部平台。

## 2. 当前交付状态

- 所有发布都是 prerelease；最新标签 `v0.1.0-beta40`。
- 检查更新只查最新正式版：`/releases/latest` 对纯 prerelease 返回 404，应用显示“暂无正式版，当前已是最新测试版”。这是设计行为，不是网络故障。
- 通知记录导出为格式化 JSON，带 `schemaVersion`、`exportedAt` 和可读 `time`；只导出 `stage=通知` 的原始通知条目，避免把标题正文为 null 的动作日志混进去。
- 防刷屏采用“实时通知采样 + 应用级内容多样性识别 + 关键语义放行”的组合策略。
- 主顶栏是自定义固定高度单行布局，标题、管理文字、管理图标共用一行并底部对齐，不按特定屏幕尺寸写死偏移。

## 3. 模块地图

| 模块 | 职责 | 关键文件 |
| --- | --- | --- |
| `:core` | 纯 Kotlin/JVM，规则引擎、模型、端口接口、编码解码 | `core/engine/RuleEngine.kt`, `core/ConfigCodec.kt` |
| `:storage` | DataStore 配置/记录仓库、EncryptedSharedPreferences 密钥存储 | `storage/DataStoreConfigRepository.kt`, `storage/SecureTokenStore.kt` |
| `:notification` | 系统通知监听、事件映射、快速处理与渠道管理 | `notification/NotificationProcessor.kt` |
| `:forwarding` | 多平台转发网关与平台适配器 | `forwarding/MultiPlatformGateway.kt`, `PlatformForwarders.kt` |
| `:app` | Compose/Miuix UI、状态容器、依赖装配、权限与导入导出 | `app/AppRoot.kt`, `app/AppState.kt`, `app/ui/*` |

依赖方向：`app -> notification/forwarding/storage -> core`。下层不能反向依赖上层。

## 4. 关键链路

### 4.1 通知处理

1. `NotiLabNotificationListenerService` 收到系统回调。
2. `NotificationEventMapper.map` 把 `StatusBarNotification` 转成纯数据 `NotificationEvent`。
3. `NotificationProcessor.onNotificationPosted` 做三层流量控制：
   - 群摘要、自身标记通知直接跳过；
   - 实时/进度型通知（ongoing、transport/progress category、进度文案）按通知 key 30 秒采样；
   - 应用级 30 秒窗口内同类通知达到 6 条且内容高度相似，判定为刷屏源，60 秒内每 30 秒采样一条。
4. 关键语义通知（完成、失败、错误、验证码、支付、新消息等）绕过节流。
5. `RuleEngine.evaluate` 做纯内存判断；安全白名单、自身通知、群摘要、来源应用、关键词、类别、优先级全部在这里。
6. 命中后：转发模式直接 fan-out；影子模式只记录；普通模式先 `cancelNotification`，再从规则独立渠道重发，复用原 `contentIntent`/`deleteIntent` 与分组信息。
7. 任意异常都尝试恢复原通知并记录“失败降级”。

**注意**：`RuleEngine` 当前仍会跳过 `isOngoing` 通知，所以常驻通知可以被采样记录，但不会被规则改写。这是有意的保守策略。

### 4.2 配置与记录

- `AppConfig` 只保存规则、转发配置、设置；不保存平台密钥。
- `ConfigCodec` 是唯一 JSON wire format，导入导出与持久化都走它。
- `PortableConfig` 带 `schemaVersion` 与 `exportedAt`，方便后续兼容迁移。
- `LogEntry` 的 `at` 是原始毫秒时间戳，`time` 是 ISO 可读时间；`stage=通知` 表示原始通知，其余 stage 表示规则动作结果。
- 记录保存的是原始通知标题正文，不受规则改写影响。

### 4.3 转发

- `ForwardingConfig` 只保存平台 id、模式、地址、内容类型，不保存 enum 或密钥。
- 平台适配由 `PlatformSender` 实现，新增平台优先加 adapter 和 UI 元数据，不改规则 schema。
- WxPusher 的 APP_TOKEN、各平台密钥在 `SecureTokenStore`，不随 JSON 导出。

## 5. UI 约定

- 所有可见控件和交互来自 Miuix；主题在 `ui/theme/AppTheme.kt`，基于 HyperOS 明暗色板。
- 主页面左右卡片边距 16dp；二级页面和浮窗内容区 4dp + 组件自身 16dp padding，目的是让白卡离屏幕边缘更近；后续调整要真机核对，不要只改单个页面。
- 主顶栏固定 72dp：`AppRoot.MainTopBarContent` 把标题、管理文字、管理图标放在同一 Row 内底部对齐。不要恢复 `TopAppBar.bottomContent` 方案，曾导致多尺寸不对齐；也不要移除列表滚动，曾有回归。
- 描述文字必须紧贴对应功能项：`RuleEditorSheet` 的“更多条件”把说明合并进功能项标题，不要拆成独立段落。
- 弹窗统一使用 `WindowDialog(insideMargin = DpSize(16.dp, 16.dp))`，避免文字离卡片边缘过远。
- 拨轮振动用 `NumberPickerWithHaptics`，振动绑定数值变化，不依赖拖拽手势或组件边界内部状态。

## 6. 构建与发布

```bash
./gradlew :core:test
./gradlew :app:assembleDebug
```

- `ci.yml`：push main / PR / 手动 → `:core:test` + `:app:assembleDebug`。
- `release.yml`：`v*` tag → 签名 Release APK 并创建 GitHub Release。
- 签名 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_PASSWORD`、`KEY_ALIAS`。不要把密钥写进仓库或文档。
- 本仓库发布流程通常是：本地提交 → CI 通过 → 创建/重建 `v*` tag → 等待 Release workflow → 下载 APK 真机验证。

## 7. 已知取舍与风险

- **正式版更新**：目前只有测试版，所以检查更新永远提示“暂无正式版”；发布第一个 stable release 后才会有真正的新版本提示。
- **防刷屏阈值**：30 秒 6 条、内容相似度阈值是经验值。极端场景下可能漏记或仍偏多，调整时应同时跑模拟通知和真机观察。
- **常驻通知不改写**：为了避免误伤媒体/系统常驻通知，`RuleEngine` 跳过 ongoing；如需支持改写，必须重新设计白名单和最小影响策略。
- **顶栏固定高度**：当前放弃了大标题折叠动画，换取稳定对齐和列表可滚动；若要恢复折叠，必须把标题与操作项放进同一个可测量布局，并重新验证多屏幕尺寸。
- **Miuix 版本敏感**：`0.9.5-rc05` 的组件 API 与旧版差异较大，升级前先跑 CI 与关键页面截图。
- **通知平台差异**：不同 Android 版本/厂商的 ongoing、group、category 标记不完全一致，节流判断不能只依赖单一字段。

## 8. 接手后推荐顺序

1. 先跑测试和 Debug 构建，确认环境可用。
2. 读 `NotificationProcessor.kt` 和 `RuleEngine.kt`，理解记录与改写边界。
3. 改 UI 前先跑真机截图，确认基线；本项目历史上多次因单屏幕微调引入别处回归。
4. 任何涉及 JSON schema 的改动都要兼容旧文件读取。
5. 每次发布后更新 `CHANGELOG.md`，面向用户的文案保持简洁，不写实现细节。

## 9. 相关文档

- [`architecture.md`](architecture.md)：模块、构建基线、关键路径与设计取舍。
- [`miuix-review.md`](miuix-review.md)：Miuix 组件审阅记录。
- [`../CHANGELOG.md`](../CHANGELOG.md)：版本历史。
