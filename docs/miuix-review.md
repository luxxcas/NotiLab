# Miuix 审阅记录

审阅对象：`compose-miuix-ui/miuix`，版本 `0.9.5-rc05`（2026-12-07 最新发布）。除阅读文档与示例外，还解压了 Maven Central 上 `miuix-ui-android` / `miuix-preference-android` / `miuix-icons-symbol-android` 的 sources jar 核对函数签名。

## 依赖坐标

```
top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc05
top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc05
top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc05
```

Android 工程使用 `-android` 后缀构件；`miuix-blur` 要求 minSdk 33，本项目 minSdk 正好是 33，但当前界面未使用模糊效果，故未引入该模块。

## 采用组件

| 场景 | 组件 | 包 |
| --- | --- | --- |
| 主题 | `MiuixTheme(controller)` + `ThemeController(ColorSchemeMode.MonetSystem)` | `theme` |
| 页面骨架 | `Scaffold(topBar, bottomBar, content)` | `basic` |
| 顶部栏 | `SmallTopAppBar(title, navigationIcon)` | `basic` |
| 三 tab | `NavigationBar` + `NavigationBarItem(icon, label, selected, onClick)` | `basic` |
| 卡片 / 输入 | `Card`、`TextField(value, onValueChange, label)`、`Switch`、`Checkbox` | `basic` |
| 按钮 | `Button`、`TextButton`、`FloatingActionButton`、`IconButton` | `basic` |
| 分组标题 / 分隔 | `SmallTitle(text, insideMargin)`、`HorizontalDivider()`；App 层用 `MiuixGroup` / `MiuixGroupDivider` 统一为可见卡片分组 | `basic` + `app/ui` |
| 应用选择 | `OverlayBottomSheet(show, title, onDismissRequest)` | `overlay` |
| 弹窗 | `WindowDialog(show, title, summary, onDismissRequest)` + `LocalDismissState` | `window` |
| 设置页 | `SwitchPreference`、`ArrowPreference`、`OverlayDropdownPreference` | `preference` |
| 图标 | `MiuixIcons.Symbol.*` + `rememberSymbolPainter`，底部 tab 用矢量资源 | `icon` |

## 动效策略

按压反馈、开关过渡、对话框进出、列表滚动回弹、底部页签切换均使用组件内置实现；项目代码不包含 `Animatable`、`updateTransition` 或自定义插值器。Miuix 的 `MiuixTheme` 会注入 `LocalIndication`、`LocalOverscrollFactory` 与显示缺口修正，因此手写动画既没有必要也会破坏一致性。

## 明确不采用

- Material3 组件及其主题；仅使用 Compose Foundation 的布局、`LazyColumn` 与 `Image`。
- 旧版 `miuix-icons` / `MiuixIcons.Light|Normal|Regular|Medium|Demibold` 命名空间——0.9.5 已移除，仅保留 Symbol。
- 手写 settings Row + Text；一律使用 `miuix-preference`。
- `OverlayDialog` 在设置页弹窗场景改为 `WindowDialog`，与工作区现有 Miuix 应用保持一致的窗口级弹窗行为。
