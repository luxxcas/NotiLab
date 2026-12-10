# NotiLab 接手说明（给后续 AI / 开发者）

先读 [`docs/handoff.md`](docs/handoff.md)，再改代码。本文只列最重要的约束。

## 项目定位

NotiLab 是 Android 通知改写工具：按规则监听指定应用，命中关键词后替换通知文案/渠道声音，或仅记录、仅抑制、转发到平台。包名 `com.luxxcas.notilab`，当前交付版本 `v0.1.0-beta40`，全部为 prerelease。

## 不要破坏的约束

- `:core` 是纯 Kotlin/JVM 模块，禁止引入 Android 类型；规则判断必须保持无 I/O、无副作用。
- 平台密钥永远不进入 `AppConfig`、导出 JSON 或日志，只能存 `SecureTokenStore`。
- 改写失败必须恢复原通知；电话、短信、闹钟、系统界面等 `SafePackages` 永不改写。
- 主界面使用 Miuix 组件与 HyperOS 色板，不混用 Material3 手写控件。
- 不要再引入 Hilt、Room、网络库；当前规模下 DataStore + 手工装配更简单。
- 检查更新只查最新正式版，`/releases/latest` 对纯 prerelease 返回 404 是预期行为。

## 常用命令

```bash
./gradlew :core:test
./gradlew :app:assembleDebug
```

发布：推送 `main` 触发 CI；推送 `v*` 标签触发签名 Release。签名密钥只通过 GitHub Actions Secrets 注入，不要写入仓库。

## 已知敏感点

- `NotificationProcessor` 是快速通道：节流、规则命中、取消/重发、失败降级都在这里，改动要格外小心。
- `AppRoot` 的主顶栏是自定义固定 72dp 单行布局，标题与管理操作共用一行做底部对齐；不要回退到 Miuix `bottomContent` 方案，曾出现多屏比例不对齐。
- `RuleEditorSheet` 的更多条件把说明合并在功能项标题里，删除了重复描述；不要再把说明拆成独立段落。
- 防刷屏有两层：单条通知 30 秒去重，以及应用级 30 秒内容多样性识别；关键语义通知绕过节流。

## 交付前检查

1. 跑 `:core:test` 与 `:app:assembleDebug`。
2. 真机确认权限、规则命中、记录、导入导出、检查更新。
3. 更新 `CHANGELOG.md`，CI 通过后打 `v*` tag。
4. 不要在仓库、日志、回复中出现 token、密码或密钥。
