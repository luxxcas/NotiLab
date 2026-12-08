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
| 分组标题 / 分隔 | `SmallTitle(text)`、`HorizontalDivider()`；App 层 `MiuixGroup` / `MiuixGroupDivider` 只做组合，不改配色 | `basic` + `app/ui` |

## 官方示例对齐（2026-12-08）

后续 UI 改动以仓库 `docs/demo/src/commonMain/kotlin` 的官方示例为准，不再自造配色或描边：
- `CardDemo.kt`：`Card(insideMargin = PaddingValues(16.dp))` 放表单内容，颜色用默认。
- `TextFieldDemo.kt`：`TextField` 不覆盖 colors。
- `ButtonDemo.kt`：`ButtonDefaults.buttonColors()` / `buttonColorsPrimary()`、`TextButton` 默认或 `textButtonColorsPrimary()`，不自定义颜色。
- `BasicComponentDemo.kt` / `SwitchPreferenceDemo.kt`：设置行用 `ArrowPreference` / `SwitchPreference`，放在默认 `Card` 里。
- `DividerDemo.kt`：分隔线用 `HorizontalDivider()` 默认样式，只调整垂直间距。

曾尝试的 `surfaceContainerHigh` 卡片、`surface` 输入框、手动画 1dp 描边均属自造样式，已在 beta9 全部回退。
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

## HyperOS 风格对齐（beta10）

用户给出的原版 HyperOS 界面确认了 Miuix 的官方设计模型：
- 画布是浅灰，内容卡片是白色；通过 Miuix 官方 `ThemeController(lightColors = lightColorScheme(...))` 设置 `background` / `surfaceContainer`，不在组件上手动画色。
- 分组标题是灰色小字，位于卡片外；卡片内条目用 `ArrowPreference`（右侧 `>`）、`SwitchPreference`（开关）、`NumberPicker`（拨轮）表达可选项。
- 顶栏用官方 `TopAppBar` + `MiuixScrollBehavior`：展开时大标题在左上，滚动后收拢为中间小标题；内容 LazyColumn 通过 `Modifier.nestedScroll` 连接。
- 设置页「时间范围」用 `OverlayBottomSheet` + `NumberPicker`，并提供 1/3/7/30 天快捷项。
- 滚动页底部统一增加安全留白，避免按钮/文字被导航栏遮挡。
