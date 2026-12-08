# Compose 内置组件能力盘点：Material3 / foundation 对 Radix 蓝本的替代评估

> 调研方式：curl 抓取 developer.android.com / Google Maven POM / AAR manifest / androidx googlesource 源码逐项核对，非记忆。
> 版本锚点：Compose BOM `2026.12.00`（Compose UI/foundation/runtime/animation 1.13.1 + material3 1.5.0），BOM 页 Last updated 2026-12-04 UTC。
> 每个结论附官方 URL；未能核实的条目在文末集中列出。

---

## 0. 结论摘要

1. **BOM 2026.12.00 = UI/foundation/runtime 1.13.1 + material3 1.5.0**；material3 1.5.0 AAR 与 ui/foundation 1.13.1 AAR 的 manifest 均为 `minSdkVersion=24`，**minSdk 26 无任何问题**（POM/AAR 直查）。
2. compileSdk 36 的 AGP 最低线是 **AGP 8.10**（8.9 上限 API 35，8.10–8.12 上限 API 36，8.13/9.0 上限 36.1，9.5 上限 37）。
3. 12 个蓝本弹层/交互组件里：**✅ 4 个（Switch/Checkbox/Radio、Tabs、ChatComposer、useStickToBottom 基础件）、🟡 5 个（Dialog、Select、Tooltip、DatePicker、Toast）、❌ 3 个（ConfirmProvider、SplitPane、Table）**——❌ 三项 Compose 全无现成对应，需自建，但手势/文本/滚动等底层 modifier 齐全。
4. **主题必须双轨**：蓝本 22 个语义 token（accent/danger-soft/code-bg 等）与 M3 ColorScheme 角色不一一对应，`darkColorScheme()` 虽可全字段替换但表达不了 `accent-soft`、固定暗底 `code-bg` 这类蓝本语义 → 建议自定义 CompositionLocal 持语义 token + 映射后的 MaterialTheme 喂 M3 兜底组件。
5. **文本输入进入 API 换代期**：material3 1.6.0-alpha01 已把 `TextField(value/onValueChange)` overload 标 deprecated，官方推 TextFieldState 新 API；新库应直接用新 API（BasicTextField state 版 + `TextFieldLineLimits.MultiLine`）。
6. Robolectric **4.16 起支持 SDK 36**（SDK 36 测试需 JDK 21）；4.17 支持 SDK 37；当前稳定线 4.18(.1)。

---

## A. 基座与版本

> **⚠️ 勘误（2026-12-08，子任务 1 实证）**：本节 A1 结论「BOM 2026.12.00 … minSdk 26 无任何问题」**只核实了 minSdk，漏查了 AAR 内 `aar-metadata.properties` 的 `minAndroidGradlePluginVersion`**。
> 实测 `./gradlew :non-ui:checkDebugAarMetadata`：BOM 2026.12.00 的 material3 1.5.0 / ui 1.13.1 / animation 1.13.1 / core 1.19.0 **全部要求 AGP ≥ 9.1.0**，在 AGP 8.13 下硬错误。
> 工程实际锁定 **BOM 2026.06.01（ui 1.11.4 / material3 1.4.0，要求 AGP ≥ 8.6 / compileSdk ≥ 35）**。本报告 §B 的逐组件能力表按 1.5.0 线写成，1.4.0 下部分 API 可能是实验态或签名不同——**以子任务实际 IDE 补全为准**；§B3 提到的 `TooltipScope` / `TooltipBox` 新签名是 1.5.0 新增，1.4.0 无。
> 升级到 2026.12.00+ 需连 AGP 9.x 一起迁（内置 Kotlin、`kotlin-android` 插件消失），是独立后续任务。


### A1. Compose BOM 与库版本

| 项 | 版本 | 依据 |
|---|---|---|
| Compose BOM 最新稳定 | **2026.12.00** | https://developer.android.com/develop/ui/compose/bom （页面示例与 "Stable" 说明，Last updated 2026-12-04 UTC） |
| compose-ui / foundation / runtime / animation | **1.13.1** | BOM POM 直查：`https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2026.12.00/compose-bom-2026.12.00.pom` |
| material3 | **1.5.0**（2026-11-18 发布） | 同上 POM + https://developer.android.com/jetpack/androidx/releases/compose-material3 |
| material-icons-core / -extended | 1.7.8 | 同上 BOM POM |
| **minSdk** | material3 1.5.0 AAR manifest `minSdkVersion=24`；ui-1.13.1.aar / foundation-1.13.1.aar 同为 24 | AAR 内 AndroidManifest.xml 直解（`https://dl.google.com/android/maven2/androidx/compose/material3/material3/1.5.0/material3-1.5.0.aar` 等） |

**结论：minSdk 26 ≥ 24，完全兼容。** 注意：material3 1.6.0-alpha02（不稳定线）发布说明提到 "compileSdk for Compose libraries updated to 37.1"，但稳定线 1.5.0 无此要求（见 A3 备注）。
- https://developer.android.com/jetpack/androidx/releases/compose-material3#1.5.0

### A2. Kotlin / Compose Compiler

- Kotlin 2.x 时代 Compose 编译器随 Kotlin 版本走，用 Gradle 插件 **`org.jetbrains.kotlin.plugin.compose`**，版本号与 Kotlin 版本一致；官方文档示例为 `2.4.10`，配置块为 `composeCompiler { }`。
  - https://developer.android.com/develop/ui/compose/compiler
  - 示例原文：`plugins { id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" }`（"this version matches your Kotlin version"）

### A3. AGP 与 compileSdk 36

| AGP | 支持的最大 API level | 来源（release notes Compatibility 表） |
|---|---|---|
| 8.9 | 35 | https://developer.android.com/build/releases/agp-8-9-0-release-notes |
| **8.10 / 8.11 / 8.12** | **36** | https://developer.android.com/build/releases/agp-8-10-0-release-notes （8-11-0、8-12-0 同） |
| 8.13 / 9.0 | 36.1 | https://developer.android.com/build/releases/agp-8-13-0-release-notes |
| 9.5（2026-10） | 37 | https://developer.android.com/build/releases/agp-9-5-0-release-notes |

**结论：compileSdk 36 需 AGP ≥ 8.10。** AGP 9.5 还要求 Gradle ≥ 9.6.0、JDK 17。
- 备注：material3 **1.6.0-alpha02** 的 bug fix 节提到 "compileSdk for Compose libraries updated to 37.1. This will require transitively updating compileSdk"——**仅 alpha 线**；锁 1.5.0 稳定线则 compileSdk 36 够用。

### A4. Robolectric 对 SDK 36

- **4.16 首个支持 SDK 36（Android Baklava）**，官方发布说明原文："Robolectric 4.16 supports Android Baklava (SDK 36), and you need to use JDK 21 if running tests with SDK 36 target"。
  - https://github.com/robolectric/robolectric/releases/tag/robolectric-4.16
- 4.17（2025-09-10）："Robolectric 4.17 supports SDK 37"；https://github.com/robolectric/robolectric/releases/tag/robolectric-4.17
- 当前最新稳定 **4.18.1**（getting-started 示例写 4.18）；4.19-beta-1 已出。
  - https://github.com/robolectric/robolectric/releases ；https://robolectric.org/getting-started/
- 配置要点：`android { testOptions { unitTests { isIncludeAndroidResources = true } } }` + `testImplementation("org.robolectric:robolectric:4.18")`。

**结论：sdk=36 的 Robolectric 单测用 4.16+（建议 4.18.x），并注意 SDK 36 需要 JDK 21 跑测试。**

---

## B. 逐组件对应表

> 满足度：✅ 完全（现成 API + 可完全换皮）/ 🟡 部分（核心能换皮但有明确缺口）/ ❌ 需自建（无现成组件）。
> 除特别标注外，以下 API 均在 **material3 1.5.0 稳定线**（BOM 2026.12.00 锁定）。API 参考：https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary

| 蓝本组件 | Compose 候选 API | 满足度 | 缺口与自建要点 | 文档 URL |
|---|---|---|---|---|
| Dialog（AppDialog） | `AlertDialog` / `BasicAlertDialog` / `ModalBottomSheet` / `DialogProperties` | 🟡 | `BasicAlertDialog`（1.5.0 已 stable）零 chrome 全自定义面板，`DialogProperties(usePlatformDefaultWidth=false, scrimAlpha=…)` 控宽与遮罩；小屏自动切 bottom sheet **无现成机制**，需 WindowSizeClass 自己 if/else（见 B1） | https://developer.android.com/reference/kotlin/androidx/compose/material3/BasicAlertDialog ；https://developer.android.com/reference/kotlin/androidx/compose/ui/window/DialogProperties |
| Select（Radix Select） | `ExposedDropdownMenuBox` + scope `menuAnchor()`/`exposedDropdownSize()` + `ExposedDropdownMenu` | 🟡 | 换皮能力完整（shape/containerColor/tonalElevation/shadowElevation/border 全参数）；**searchable 弹层需自建**（TextField + 过滤 + `ExposedDropdownMenu` 的 `scrollState`，蓝本 select-search.tsx 逻辑平移） | https://developer.android.com/reference/kotlin/androidx/compose/material3/ExposedDropdownMenuBox |
| Tooltip（Radix Tooltip） | `TooltipBox` + `PlainTooltip` / `RichTooltip`（TooltipScope 扩展） | 🟡 | 1.5.0 起有 `TooltipScope`（拿 anchor `LayoutCoordinates` + caret 绘制）、`PlainTooltip(shape, containerColor, contentColor, shadowElevation…)` 全参数换皮、`TooltipState(isPersistent)`；**`TooltipBox` 仍标 `@ExperimentalMaterial3Api`**（androidx-main 源码核对，见 B3） | https://developer.android.com/reference/kotlin/androidx/compose/material3/TooltipBox |
| Tabs | `TabRow` / `PrimaryTabRow` / `SecondaryTabRow`（+ Scrollable 变体）、`TabRowDefaults.PrimaryIndicator/SecondaryIndicator`；pill 分段形态 → `SegmentedButton` | ✅ | indicator 是 slot 参数（`(TabPositions) -> Unit`）可任意自绘，官方也给现成 indicator；蓝本分段控件 pill 形态直接用 `SingleChoiceSegmentedButtonRow`+`SegmentedButton`（M3 现成） | https://developer.android.com/develop/ui/compose/components/tabs |
| Switch / Checkbox / RadioButton | `Switch` + `SwitchDefaults.colors(…16 个颜色槽)`；`Checkbox`/`CheckboxDefaults`；`RadioButton`/`RadioButtonColors` | ✅ | checked/unchecked × thumb/track/icon/border + disabled 全套参数化，可完全换成蓝本 token 色；M3 Switch 1.6.0-alpha01 起还支持 thumb 拖拽动画（不影响 1.5.0 使用） | https://developer.android.com/reference/kotlin/androidx/compose/material3/SwitchDefaults |
| DatePicker / DateTimePicker | `DatePicker(state)`（可脱离 Dialog 单独用）/ `DatePickerDialog` / `DateRangePicker` / `TimePicker` / `TimePickerDialog`；`DatePickerState(yearRange, selectableDates)` | 🟡 | 月历面板单独嵌页面 ✅（`DatePicker` 本体就是 composable）；min/max 用 `yearRange: IntRange` + `SelectableDates{isSelectableDate/isSelectableYear}` ✅；**周起始日不可指定**——内部取 `calendarModel.firstDayOfWeek`（locale 决定），传 `Locale.CHINA` 得周一起始，但无法对任意 locale 强制周一（见 B6） | https://developer.android.com/reference/kotlin/androidx/compose/material3/DatePicker |
| Toast | `Snackbar` + `SnackbarHost`/`SnackbarHostState.showSnackbar(message, actionLabel, withDismissAction, duration)` | 🟡 | 4 级换色 ✅（`Snackbar(containerColor, contentColor, actionContentColor, dismissActionContentColor, shape)` 全参数）；自动消失时长 `SnackbarDuration.Short=4000ms/Long=10000ms/Indefinite`（源码 `toMillis()`），蓝本 3.5s 需自调度；**堆叠需自建**（`SnackbarHostState` 内置 mutex 单条排队）；点击整条关闭需自加 `clickable { snackbarData.dismiss() }` | https://developer.android.com/reference/kotlin/androidx/compose/material3/SnackbarHost |
| ConfirmProvider | 无现成。`suspendCancellableCoroutine` + `BasicAlertDialog`/`AlertDialog` 自建薄层 | ❌ | Compose 无 await-confirm 原语；蓝本 `await confirm() → boolean` 即 Kotlin suspend 函数模式：顶层 `MutableState<ConfirmRequest?>` + `LaunchedEffect` 渲染 + `CompletableDeferred<Boolean>` 回填。Dialog 本身就是 composable，与协程结合无障碍 | https://developer.android.com/develop/ui/compose/components/dialogs/basic （Dialog 基础；Provider 逻辑自建） |
| SplitPane | 无现成。`Modifier.draggable` / `anchoredDraggable` / `pointerInput+detectDragGestures` 自建 | ❌ | foundation 手势齐：`Modifier.draggable(DraggableState, Orientation.Horizontal)`、`anchoredDraggable`（锚点吸附）、`detectDragGestures`；**`Role` 枚举没有 Separator**（只有 Button/Checkbox/Switch/RadioButton/Tab/Image/DropdownList/ValuePicker/Carousel）——蓝本 `role=separator` 在 Compose 无对应，键盘调整需 `onKeyEvent` + 自组 semantics（`PaneTitle` 属性可给面板命名）；material3-adaptive 有 pane 拖拽但面向 list-detail 场景且 `@ExperimentalMaterial3AdaptiveApi`（内部实现正是 `Modifier.draggable(Orientation.Horizontal)`，可作参照） | https://developer.android.com/reference/kotlin/androidx/compose/foundation/gestures/package-summary ；https://developer.android.com/reference/kotlin/androidx/compose/ui/semantics/Role |
| ChatComposer | `BasicTextField`（value 版带 `minLines`/`maxLines`；state 版用 `TextFieldLineLimits.MultiLine(min,max)`）、`KeyboardOptions(imeAction)`、`KeyboardActions`/`KeyboardActionHandler`、`TextFieldValue.composition`、`Modifier.onPreviewKeyEvent` | ✅ | 2–5 行自适应 ✅；`ImeAction.Send` + IME 不提交（不设 Send 时 multi-line Enter 换行）✅；**IME 组成中检测 = `TextFieldValue.composition: TextRange?`（null=无组成）** ✅；硬件 Enter 拦截官方文档明示路径：`onKeyboardAction`（单行）或 `onPreviewKeyEvent`（多行，原文指向 `androidx.compose.ui.input.key.onPreviewKeyEvent`）——见 B10 引文 | https://developer.android.com/reference/kotlin/androidx/compose/foundation/text/input/KeyboardActionHandler ；https://developer.android.com/reference/kotlin/androidx/compose/ui/text/input/TextFieldValue |
| useStickToBottom | `LazyListState.canScrollForward` / `layoutInfo`（`LazyListLayoutInfo`）/ `animateScrollToItem(index, offset)` | ✅（基础件齐，逻辑自写） | "距底 < N px" 判定：`layoutInfo.viewportSize.height + layoutInfo.viewportStartOffset + scrollOffset` 与最后一项 end 对比，或 `canScrollForward == false` 判贴底；自动跟随 = `LaunchedEffect(列表尾部变化)` + `animateScrollToItem`。蓝本 hook 语义（threshold 24px、用户上滚解除）逻辑平移即可 | https://developer.android.com/reference/kotlin/androidx/compose/foundation/lazy/LazyListState |
| 表格 Table（受控排序表头） | 无现成。`LazyColumn` + `Row` 自建 | ❌ | material3 1.5.0 API 全文 0 处 "Table"；`androidx.compose.foundation` 同样无。受控排序状态机 + aria-sort（`semantics { contentDescription/stateDescription }`）+ 排序图标全自建；蓝本"数据重排归消费方"的约定可直接平移 | https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary （无 Table）；https://developer.android.com/develop/ui/compose/lists |
| Markdown | ——（已定 Markwon，任务范围外） | — | 跳过 | — |

### B1. Dialog 细节

- `AlertDialog` 两个 overload：文本按钮型（confirm/dismiss 文案）与 slot 型（icon/title/text/buttons 槽）。**面板内边距、宽高由 M3 规范定死**，适合 ConfirmProvider，不适合 AppDialog 的 width 档 + 自绘 footer。
- `BasicAlertDialog(onDismissRequest, properties, content)`：无任何 M3 chrome，**这就是 AppDialog 的基座**——面板 Column 自己写（width 档 = `Modifier.widthIn(min=…, max=…)` 查表、背景 = `MaterialTheme` 外的自有 token 色）。1.5.0 release notes 明确把 `BasicAlertDialog` 从 experimental 转 stable。
  - https://developer.android.com/jetpack/androidx/releases/compose-material3#1.5.0 （"previously experimental APIs are also now stable: … BasicAlertDialog (If157c)"）
- `DialogProperties`（android 变体）参数含 `dismissOnBackPress / dismissOnClickOutside / securePolicy / usePlatformDefaultWidth / decorFitsSystemWindows / scrimAlpha / windowShape / backgroundBlurRadius` 等——`usePlatformDefaultWidth=false` 是解除平台默认宽度限制、实现 width 档位的关键；`scrimAlpha` 可调遮罩透明度（蓝本 overlay token `rgba(0,0,0,0.3/0.6)`）。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/window/DialogProperties
- `ModalBottomSheet`（1.5.0 签名核对 googlesource ModalBottomSheet.kt:96）：`onDismissRequest / sheetState / sheetMaxWidth / sheetGesturesEnabled / shape / containerColor / contentColor / tonalElevation / scrimColor / dragHandle(可 null) / contentWindowInsets / properties`——完全可换皮。但**"小屏自动切 sheet"无官方机制**：需 `material3-window-size-class`（`calculateWindowSizeClass`）或 material3-adaptive 的 `currentWindowAdaptiveInfo()` 在调用点判断宽度分支；蓝本 `@media (max-width:767px)` + `data-mobile-sheet` 的 CSS 机制没有 Compose 对应物。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/ModalBottomSheet
  - https://developer.android.com/develop/ui/compose/material3/window-size-classes

### B2. Select 细节

- 1.5.0 签名（googlesource ExposedDropdownMenu.kt:137）：`ExposedDropdownMenuBox(expanded: Boolean, onExpandedChange: (Boolean) -> Unit, modifier, content: @Composable ExposedDropdownMenuBoxScope.() -> Unit)`——**受控 expanded 完全对齐蓝本受控 open**。
- scope 两个关键 modifier（同文件 :267/:285）：
  - `Modifier.menuAnchor(type: ExposedDropdownMenuAnchorType, enabled)`：触发展开 + 焦点 + 无障碍语义；
  - `Modifier.exposedDropdownSize(matchAnchorWidth = true)`：限制弹层不遮输入框/键盘，`matchAnchorWidth` 对齐蓝本 `w-full`。
- `ExposedDropdownMenuBoxScope.ExposedDropdownMenu(expanded, onDismissRequest, scrollState, matchAnchorWidth, shape, containerColor, tonalElevation, shadowElevation, border, content)`（:345）——**弹层视觉 100% 可换皮**。
- searchable：无现成。自建 = 弹层顶部放过滤 `TextField` + `DropdownMenuItem` 列表（`scrollState` 已由 menu 暴露）；蓝本 `filterByQuery`/`useListNavigation` 是纯逻辑可平移。

### B3. Tooltip 细节

- `TooltipBox(positionProvider: PopupPositionProvider, tooltip, state: TooltipState, content: @Composable TooltipScope.() -> Unit)`（1.5.0 新签名）。
- `TooltipScope`（1.5.0 新增）："used to obtain the LayoutCoordinates of the anchor content, and to draw a caret for the tooltip"——`PlainTooltip`/`RichTooltip` 是其扩展函数，参数含 `shape / containerColor / contentColor / shadowElevation / caret(Shape)` 等，换肤能力覆盖蓝本 token 需求。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary （TooltipScope 定义）
- 1.5.0 release notes："Tooltips are now clamped to window boundaries to prevent viewport clipping (I874b6)"——定位越界自动收拢是官方行为。
- `TooltipState(initialIsVisible, isPersistent, mutatorMutex)`；`rememberTooltipState`；1.6.0-alpha02 修了 "rememberTooltipState losing tooltip visibility across configuration changes"（配置变更保持可见性在 1.5.0 仍有已知问题）。
- **实验性**：androidx-main（1.6.0-alpha02 线）源码 Tooltip.kt:168 `@ExperimentalMaterial3Api public fun TooltipBox(`——**TooltipBox 仍处实验 API**（1.5.0 线发布说明的稳定清单与剩余实验清单均未提及 tooltip，保守按"仍实验"处理）。
  - https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/Tooltip.kt
  - https://developer.android.com/jetpack/androidx/releases/compose-material3#1.5.0

### B4. Tabs / SegmentedButton

- `PrimaryTabRow(selectedTabIndex, containerColor, contentColor, indicator: @Composable (List<TabPosition>) -> Unit, divider, tabs)` —— indicator 是 slot；官方文档给出 Tab/PrimaryTabRow/SecondaryTabRow 组合用法；`TabRowDefaults.PrimaryIndicator / SecondaryIndicator` 是现成 indicator 实现。
  - https://developer.android.com/develop/ui/compose/components/tabs
- Scrollable 变体：`PrimaryScrollableTabRow / SecondaryScrollableTabRow / ScrollableTabRow`（package-summary 签名核对）。
- **分段 pill 形态**：M3 现成 `SegmentedButton` + `SingleChoiceSegmentedButtonRow` / `MultiChoiceSegmentedButtonRow`（package-summary 均有签名）——比自绘 pill indicator 更贴蓝本分段控件；若坚持 TabRow+pill 需自绘 indicator（slot 参数允许）。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary#SingleChoiceSegmentedButtonRow

### B5. Switch / Checkbox / RadioButton 换色

`SwitchDefaults.colors()` 参数全套（googlesource Switch.kt:479-500）：`checkedThumbColor / checkedTrackColor / checkedIconColor / checkedBorderColor / uncheckedThumbColor / uncheckedTrackColor / uncheckedIconColor / uncheckedBorderColor` + `disabledChecked* / disabledUnchecked*`（thumb/track/border/icon 全套）——**16 个状态×部位槽位全部参数化，蓝本 token 可完整注入**。`CheckboxColors` / `RadioButtonColors` 同理为 `CheckboxDefaults.colors()` / `RadioButtonDefaults.colors()`。
- https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/Switch.kt （SwitchDefaults.colors 定义）
- https://developer.android.com/reference/kotlin/androidx/compose/material3/SwitchDefaults

### B6. DatePicker / TimePicker 细节

- **月历面板单独用**：`DatePicker(state: DatePickerState, …)` 是普通 composable（googlesource DatePicker.kt:185 `public fun DatePicker(state: DatePickerState, …)` 无 Dialog 依赖）；`DatePickerDialog(onDismissRequest, confirmButton, dismissButton, shape, tonalElevation, colors, properties, content)` 是薄 Dialog 壳（DatePickerDialog.kt common expect + android actual），`content` 即放 `DatePicker`。
- **min/max**：`DatePickerState(locale, initialSelectedDateMillis, yearRange: IntRange, selectableDates: SelectableDates)`；`SelectableDates { isSelectableDate(utcTimeMillis) / isSelectableYear(year) }`（DatePicker.kt:303-320）——蓝本 min/max 完整对应。
- **周起始日**：不可参数化。周头渲染取 `calendarModel.firstDayOfWeek`（DatePicker.kt:1895 `WeekDays()` 内部），由 locale 决定（DatePickerState 构造第一个参数就是 `locale`）。**传 `Locale.CHINA` 得 ISO 周一起始；无法对任意 locale 强制周一**。蓝本固定"周一起始"若要求跨 locale 一致，需自绘月历或自定义 formatter/calendar 桥（这是唯一硬缺口）。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/DatePickerState （yearRange / selectableDates 属性）
  - 源码：https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/material3/material3/src/commonMain/kotlin/androidx/compose/material3/DatePicker.kt
- `TimePicker(state, is24Hour, colors, layoutType)` + `TimePickerDialog`；`TimePickerState(initialHour, initialMinute, is24Hour)`——DateTimePicker 蓝本（月历 + 时分行）可拼 `DatePicker + TimePicker` 两个面板自组。
- 另有 java.time 版本构造：`@RequiresApi(26) DatePickerState(locale: Locale, initialSelectedDate: LocalDate?, …)`——minSdk 26 正好解锁（package-summary 核对）。

### B7. Toast（Snackbar）细节

- `SnackbarHostState.showSnackbar(message, actionLabel=null, withDismissAction=false, duration)`（googlesource SnackbarHost.kt:100）返回 `SnackbarResult.ActionPerformed / Dismissed`——**suspend 调用 + 结果枚举**，与蓝本 promise 风格相近。
- 时长（同文件 :306 `toMillis`）：`Short = 4000ms`、`Long = 10000ms`、`Indefinite = MAX`；且会经 `AccessibilityManager.calculateRecommendedTimeoutMillis` 放大（无障碍下更长）。**蓝本 3.5s ≠ 4000ms**：要么接受 4s，要么 `Indefinite` + 自己 `delay(3500)` 后 `snackbarData.dismiss()`。
- 4 级（error/success/info/warning）：`Snackbar(modifier, actionOnNewLine?, shape, containerColor, contentColor, actionContentColor, dismissActionContentColor)`——按 level 传 token 色即可，**换色完全可行**。
- 堆叠：`SnackbarHostState` 内部 mutex 保证**同时只有一条**（SnackbarHost.kt:125 `mutex.withLock`）；蓝本堆叠式 Toast 需自建 overlay（Column + 动画 + 每条独立计时），Snackbar 只适合"单条队列"语义。
- 点击关闭：`withDismissAction=true` 给出关闭钮；点整条关闭需在自定义 `SnackbarHost(snackbarHostState){ snackbarData -> Snackbar(…, modifier = Modifier.clickable { snackbarData.dismiss() }) }`（SnackbarHost 的 content slot 签名核对）。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/SnackbarHostState#showSnackbar

### B8. ConfirmProvider

- 无任何现成 API（package-summary 全文无 confirm/await 类原语）。自建模式：`interface ConfirmRequest(title, description, danger…)` + `suspend fun confirm(req): Boolean = CompletableDeferred<Boolean>` + 顶层 `BasicAlertDialog` 渲染 current request；取消/返回键映射 `complete(false)`。`DialogProperties.dismissOnBackPress/dismissOnClickOutside` 已覆盖蓝本关闭路径。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/AlertDialog

### B9. SplitPane

- foundation 手势全齐（gestures package-summary 签名核对）：`Modifier.draggable(state, Orientation, …)`、`Modifier.draggable2D`、`Modifier.anchoredDraggable(AnchoredDraggableState, Orientation, …)`（锚点吸附天然对应蓝本 min/max 钳制）、`detectDragGestures / detectDragGesturesAfterLongPress`（pointerInput）。
  - https://developer.android.com/reference/kotlin/androidx/compose/foundation/gestures/package-summary
- **无障碍**：`Role` 枚举全表 = Button / Checkbox / Switch / RadioButton / Tab / Image / DropdownList / ValuePicker / Carousel（Role 页 + SemanticsProperties.kt:883 源码核对）——**没有 Separator**。蓝本 `role=separator` + `aria-valuenow` 的等价物需自组：`semantics { paneTitle = …; stateDescription = "50%" }` + `onClick(label="调整宽度")` 键盘动作 + `Modifier.onKeyEvent` 方向键。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/semantics/Role
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/semantics/SemanticsProperties （`PaneTitle` 属性存在）
- 参照物：material3-adaptive 的 pane expansion 拖拽手柄内部就是 `Modifier.draggable(state.draggableState, Orientation.Horizontal)` + settle 锚点 + semantics（googlesource PaneExpansionDraggableModifier.kt:47-63）——证明 draggable 路线可承载此场景；但 `paneExpansionDraggable` 是 internal 且绑定 ThreePaneScaffold，不可直接复用。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/adaptive/layout/package-summary （ListDetailPaneScaffold/SupportingPaneScaffold 均为 `@ExperimentalMaterial3AdaptiveApi`）

### B10. ChatComposer

- **行数自适应**：value 版 `BasicTextField(value, onValueChange, …, minLines: Int, maxLines: Int, …)`（package-summary 签名核对，两个 Int 即 min/maxLines）；state 版（推荐）用 `TextFieldLineLimits.MultiLine(minHeightInLines, maxHeightInLines)`，源码约束 `1 ≤ min ≤ max`（TextFieldLineLimits.kt）。
  - https://developer.android.com/reference/kotlin/androidx/compose/foundation/text/package-summary#BasicTextField
- **IME 行为**：`KeyboardOptions(capitalization, autoCorrectEnabled, keyboardType, imeAction, showKeyboardOnFocus, hintLocales)`（KeyboardOptions 页构造核对）；`ImeAction.Send / Done / Search / None` 齐全（ImeAction.kt 源码）。multi-line 不设 imeAction 时回车默认换行（"ImeAction.Default … mostly show one of Done or None based on the single/multi line configuration"）——蓝本"IME 不提交"即保持默认。
- **Enter 提交的官方三条路径**（KeyboardActionHandler 页原文，2026-06-24 更新）：
  1. 软件 IME action → `KeyboardActionHandler.onKeyboardAction(performDefaultAction)`（新 API）或 `KeyboardActions(onSend/onDone…)`（value 版）；
  2. 硬件回车："enter key is pressed on a hardware keyboard **when the associated TextField is configured as single line**" 也会走 onKeyboardAction；
  3. 多行 + 硬件回车拦截："If you do not [want] this callback to trigger when enter key is pressed on a single line TextField, refer to **androidx.compose.ui.input.key.onPreviewKeyEvent** on how to intercept key events."
  - https://developer.android.com/reference/kotlin/androidx/compose/foundation/text/input/KeyboardActionHandler
- **IME 组成中检测**：`TextFieldValue.composition: TextRange?`——"Composition range created by IME"，`composition != null` 即输入法合成中（官方页原文："null means empty composition"）。这是蓝本 `isComposing` 的直接对应。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/text/input/TextFieldValue
- ⚠️ API 换代：material3 1.6.0-alpha01 起 "Deprecated the TextField and OutlinedTextField overloads that take value/onValueChange … Use the TextFieldState overloads"（release notes）。新库的 Input/ChatComposer 建议直接落 `TextFieldState`/`BasicTextField(state=…)` 新 API。
  - https://developer.android.com/jetpack/androidx/releases/compose-material3#1.6.0-alpha01

### B11. useStickToBottom

- `LazyListState`：`canScrollForward / canScrollBackward`（LazyListState.kt:531-534）；`layoutInfo: LazyListLayoutInfo`（:284，含 `visibleItemsInfo / viewportSize / viewportStartOffset / totalItemsCount`）——"距底 < N px"可精确计算（最后可见项 end 与视口底的距离）；`suspend scrollToItem(index, offset)`（:448）与 `suspend animateScrollToItem(index, offset)`（:642）承担跟随。
  - 源码：https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/foundation/foundation/src/commonMain/kotlin/androidx/compose/foundation/lazy/LazyListState.kt
  - https://developer.android.com/reference/kotlin/androidx/compose/foundation/lazy/LazyListState
- 蓝本 hook 的 `isNearBottom(threshold=24px) → stick()` 状态机逻辑平移为：`derivedStateOf { 计算距底 }` + 用户上滚（`canScrollBackward` 变化/手势检测）解除跟随 + 新消息 `LaunchedEffect` 触发 `animateScrollToItem`。

### B13. 表格

- material3 1.5.0 package-summary 全文 `Table` 出现次数 = 0；foundation 同样无表格组件（无 androidx 官方 Table）。受控排序表头（`sort + onSortChange`、`aria-sort`、chevron 图标、数据重排归消费方）全部自建：`LazyColumn` 行 + `Row` 列网格（`Modifier.layoutId`/`subcomposeLayout` 或固定列宽权重），排序语义用 `semantics { stateDescription = "按名称升序" }`。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary
  - https://developer.android.com/develop/ui/compose/lists

---

## C. 主题机制

### C1. MaterialTheme vs 自定义 CompositionLocal（22 token）

- `darkColorScheme() / lightColorScheme()` 可自定义**全部 46 个 M3 颜色字段**（package-summary 构造函数逐项核对：primary…tertiaryFixedVariant）——"M3 ColorScheme 能否被完全替换"答案为**能**。
  - https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary#darkColorScheme
  - https://developer.android.com/develop/ui/compose/designsystems/material3 （MaterialTheme(colorScheme, typography, shapes) 三子系统；自定义会自动反映到 M3 组件）
- **但蓝本 22 token 与 M3 角色不同构**：`--accent-soft`（淡底/焦点环）、`--code-bg`（固定暗底、明暗同值）、`--sidebar`、`--overlay` 在 M3 无一一对应槽位；硬映射（如 accent→primary、danger→error）能喂饱 M3 组件的默认色，却表达不了 soft 变体与固定色。
- **推荐双轨**（蓝本语义保真优先）：
  1. 自定义 `LocalNonUiKitColors`（CompositionLocal）持 22 token 明暗两套对象——库内组件直接读它，与蓝本类名语义 1:1；
  2. 同时由 token 构造 `MaterialTheme colorScheme` 喂给底层 M3 兜底组件（Snackbar/ExposedDropdownMenu 默认色等），保证第三方 M3 组件在库主题下不突兀。
  - CompositionLocal 是 Compose 官方"透传主题数据"机制；`isSystemInDarkTheme` 文档注释亦建议顶层构建 theming 对象下发（见 C2）。
- 取舍对比：

| 方案 | 做法 | 改动面 | 风险 |
|---|---|---|---|
| 纯 MaterialTheme 映射 | 22 token 硬映射进 `lightColorScheme/darkColorScheme` 全字段，组件读 `MaterialTheme.colorScheme` | 小（无新机制） | 语义错位：`accent-soft`/`code-bg`/`overlay` 无槽位；M3 组件间默认色联动（surfaceTint 等）可能带出非预期色；后续 M3 组件越多越受 M3 语义牵制 |
| 纯 CompositionLocal | 完全不用 MaterialTheme 颜色，自持 22 token | 中 | 任何 M3 兜底组件（menu/snackbar/dialog 默认色）不跟随库主题，需逐一显式传色 |
| **双轨（推荐）** | Local 22 token 为主 + 映射 colorScheme 喂 M3 兜底 | 中 | 需维护一张 token→M3 映射表（一次性成本，写进 spec） |

### C2. isSystemInDarkTheme() 与 AppCompat

- `isSystemInDarkTheme()` 定义于 **androidx.compose.foundation**（`DarkTheme.kt`）：`@Composable @ReadOnlyComposable fun isSystemInDarkTheme(): Boolean`，KDoc："Returns whether the operating system is in dark theme … recommended … to create theming objects such as a set of colors"，即官方推荐在顶层读它构建颜色对象下发。
  - 源码：https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/foundation/foundation/src/commonMain/kotlin/androidx/compose/foundation/DarkTheme.kt
  - API 索引：https://developer.android.com/reference/kotlin/androidx/compose/foundation/package-summary#isSystemInDarkTheme()
- 宿主为 AppCompat 时：`AppCompatDelegate.setDefaultNightMode(mode)` 是设置暗色的官方入口（API 参考确认存在），其生效路径是改变 Activity 的 uiMode Configuration 并 recreate——Compose 端 `LocalConfiguration`/`isSystemInDarkTheme()` 随新 Configuration 重组，因此**两者天然协同**（宿主库负责"设置"，Compose 负责"读取"）。库自身不要绕过它去写 Activity recreate 逻辑。
  - https://developer.android.com/reference/androidx/appcompat/app/AppCompatDelegate#setDefaultNightMode(int)
- （库定位注意：若 non-ui-kit-android 是纯 Compose 库不引 AppCompat，暗色开关应由宿主传入 `darkTheme: Boolean = isSystemInDarkTheme()`，与蓝本"组件零 dark: 分支"同构——分支只发生在顶层主题装配处。）

### C3. Color 与 alpha

- Compose `Color` 是 64-bit 打包色（官方页 "A Color always defines a color using 4 components packed in a single 64 bit long value"）；构造 `Color(0xFF0000FF)`（ARGB int/long）或 `Color(red=, green=, blue=, alpha=)`；`copy(alpha: Float = this.alpha, …)` 官方签名存在；`alpha: Float` 取值 [0..1]。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/Color
- 蓝本 `--accent-soft: rgba(134,59,255,0.1)` 的 Kotlin 表达：`val Accent = Color(0xFF863BFF); val AccentSoft = Accent.copy(alpha = 0.1f)`（0.1 = 10% × 0–1 float；注意 float 精度与 CSS 8 位 alpha 的舍入差，视觉无差）。**可用 ✅**

---

## D. 其他

### D1. 图标：ImageVector 手写 vs SVG→VectorDrawable

- **ImageVector.Builder 完全支持手写 stroke 路径**：`addPath(pathData: List<PathNode>, pathFillType, name, fill, fillAlpha, stroke, strokeAlpha, strokeLineWidth, strokeLineCap, strokeLineJoin, strokeLineMiter, trimPathStart/End/Offset)`——蓝本 `stroke 1.4 / 16px` 对应 `strokeLineWidth = 1.4f` + `defaultWidth/defaultHeight = 16.dp`。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/vector/ImageVector.Builder
- **SVG 导入官方支持**：Android Studio Vector Asset Studio "import Scalable Vector Graphic (SVG) and Adobe Photoshop Document (PSD) files … as vector drawable resources"（内置工具，无需插件）。
  - https://developer.android.com/studio/write/vector-asset-studio
- 运行时加载转换产物：`ImageVector.vectorResource(R.drawable.ic_xxx)`（compose ui-res）。
  - https://developer.android.com/reference/kotlin/androidx/compose/ui/res/package-summary#(androidx.compose.ui.graphics.vector.ImageVector.Companion).vectorResource(kotlin.Int)
- 建议路径：37 个 stroke 1.4 线性图标 → SVG 一份为源 → Vector Asset Studio 导入为 XML 资产 → `vectorResource` 加载；若要"无资源依赖的纯 Kotlin 库"，则脚本把 SVG path 转 `ImageVector` DSL（`PathNode` 逐条映射；转换器属一次性工具，社区脚本常见但非官方——官方未提供 SVG→ImageVector DSL 的转换器，此句为事实陈述）。
- BOM 亦含 `material-icons-core/extended 1.7.8`（预置图标集），但蓝本 37 图标是自有设计，应走上述自有管线。

### D2. maven-publish（Android AAR）与 JitPack

- AGP 7.1+ 官方口径（JitPack Android 文档原文引用）：
  ```kotlin
  android {
      publishing {
          singleVariant("release") { withSourcesJar() }
      }
  }
  afterEvaluate {
      publishing {
          publications {
              register<MavenPublication>("release") {
                  from(components["release"])
                  groupId = "com.github.YourUsername"; artifactId = "YourLibrary"; version = "1.0"
              }
          }
      }
  }
  ```
  验证命令 `./gradlew publishToMavenLocal`。
  - https://docs.jitpack.io/android/ （"Publish an Android library" 全节，含 AGP 8+ 需 `jitpack.yml` 指定 `jdk: [openjdk17]`）
- **JitPack 对 group/artifact 的要求**：GitHub 源默认 `groupId = com.github.<Username>`、`artifactId = <Repo 或自定义>`；其他 Git 托管（BitBucket/GitLab/Gitee/Azure）有各自 groupId 前缀（com.gitlab./org.bitbucket./…）；可用自有域名映射 groupId（企业域名组织）。消费方加 `maven("https://jitpack.io")` + `implementation("com.github.<user>:<repo>:<tag>")`。
  - https://docs.jitpack.io/ （Other Git hosts / Custom domain name 节）
- 结论：`singleVariant("release") + withSourcesJar()` + `com.github.<user>` groupId 即满足；tag 即版本，与蓝本"git tag 分发"习惯一致。

### D3. ktlint / detekt 插件版本

| 工具 | 插件 | 最新版本 | 依据 |
|---|---|---|---|
| ktlint | `org.jlleitschuh.gradle.ktlint`（ktlint-gradle） | **15.0.0** | Gradle Plugin Portal metadata `<latest>15.0.0</latest>`：https://plugins.gradle.org/m2/org/jlleitschuh/gradle/ktlint-gradle/maven-metadata.xml |
| ktlint 引擎 | —（CLI/规则引擎） | **2.0.0**（2026-12-07 发布） | https://github.com/pinterest/ktlint/releases （GitHub API latest tag） |
| detekt | `io.gitlab.arturbosch.detekt` | **1.23.8**（2025-02-21，Portal 标 "latest"） | https://plugins.gradle.org/plugin/io.gitlab.arturbosch.detekt ；https://github.com/detekt/detekt/releases |

- ktlint-gradle 15.x 支持 Kotlin 2.x / Gradle 8.x 线（Portal 版本列表含 15 系列，与 Kotlin 2.x 时代同代发布）；detekt 1.23.8 为当前唯一稳定线（2.x 尚未发布）。两者均可在 Kotlin 2.x + Gradle 8.x 直接用。
- （R8/工具链附注：AGP 8.13 内置 R8 8.13.19 "supports Kotlin 2.3"——https://developer.android.com/build/releases/agp-8-13-0-release-notes ，佐证 Kotlin 2.x 生态与 AGP 8.1x+ 兼容成熟。）

---

## ✅/🟡/❌ 计数与对 design 影响最大的发现

**计数（B 节 12 个有效行，Markdown 跳过）：✅ 4 ｜ 🟡 5 ｜ ❌ 3**

- ✅：Tabs（含 SegmentedButton 分段形态）、Switch/Checkbox/RadioButton、ChatComposer、useStickToBottom
- 🟡：Dialog（缺小屏自动切 sheet）、Select（缺 searchable）、Tooltip（仍 @ExperimentalMaterial3Api）、DatePicker（缺可指定周起始日）、Toast（缺堆叠、时长 4s≠3.5s）
- ❌：ConfirmProvider、SplitPane、Table（全自建；底层 modifier/semantics 齐全）

### 对 design.md 影响最大的 3 条

1. **主题必须双轨（C1）**：22 个蓝本语义 token 与 M3 ColorScheme 角色不同构，`accent-soft / code-bg / overlay / sidebar` 在 M3 无槽位。design 应定义 `LocalNonUiKitColors`（22 token）为组件唯一取色源，另维护一张一次性 token→M3 colorScheme 映射表喂 M3 兜底组件。这决定所有组件的取色 API 形态，必须在 design 定稿前拍板。
2. **浮层基建要统一自建（B1/B2/B7）**：小屏自动切 bottom sheet、Toast 堆叠、Select 搜索弹层——三类"浮层"诉求 Compose 均无开箱即用机制。design 应引入一个共享"浮层骨架"（WindowSizeClass 分支 + overlay host + 弹层容器 token 化），Dialog/Select/Toast 三个组件复用同一基建，而不是各写各的。
3. **文本输入直接落 TextFieldState 新 API（A1/B10/D3）**：material3 1.6.0-alpha01 已 deprecate `value/onValueChange` overload，官方转向 `TextFieldState` + `TextFieldLineLimits` + `KeyboardActionHandler`；新库 0.1.0 就用新 API，可避免 1 年内的全量迁移。ChatComposer 的 Enter 提交按官方 `onKeyboardAction`（单行/IME）+ `onPreviewKeyEvent`（多行硬件键）双路径设计，`TextFieldValue.composition` 做 IME 合成中检测。

---

## 未能核实 / 待确认

1. **1.5.0 稳定线上各 API 的实验注解未逐条反编译确认**（googlesource androidx-main = 1.6.0-alpha02 开发线，1.5.0 tag 未在 googlesource 暴露）。依据 1.5.0 release notes"New M3 Components 已稳定 + 剩余实验清单"与 API 文档，判定 ModalBottomSheet/ExposedDropdownMenuBox/TabRow 系/DatePicker 系/Dialog 系/Switch 系/Snackbar 系为稳定；**TooltipBox 按 androidx-main 源码仍标 `@ExperimentalMaterial3Api`，按"仍实验"处理**（保守结论，有源码依据但非 1.5.0 线直证）。
2. **`ExposedDropdownMenuAnchorType` 的枚举值**（Primary/Editable 等）在 1.5.0 的精确取值未逐一列出（源码只核对了 menuAnchor 签名），写组件时以 IDE 补全为准。
3. JitPack 构建 AGP 9.x 的兼容性（JitPack 文档只写明 AGP 8+ 需 openjdk17；AGP 9/Gradle 9.6 组合在 JitPack 构建机上的实测状态未查到官方说明）——若用 AGP 9.x 需先发一个 tag 实测。
4. Compose 官方未提供 SVG→ImageVector DSL 的转换器（只有 SVG→VectorDrawable XML 的 Studio 工具）；"脚本转换 DSL"为社区做法，非官方能力，报告按事实标注。
