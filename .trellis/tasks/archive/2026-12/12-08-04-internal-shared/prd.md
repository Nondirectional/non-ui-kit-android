# 子任务 4：公共件 NonPopup / NonPickerTrigger / SearchableList / Labels

> 父任务：`.trellis/tasks/12-08-non-ui-kit`，design §3.3（公共件）/ §3.4（无障碍）/ §3.5（文案）/ §4 弹层相关行 / §5.3（守卫）。
> 依赖：子任务 2（守卫 + LocalNonColors 已生效）、子任务 3（并行中——**不要碰 non-ui-icons 模块**，但可 import 它的公开 val，如 `IconChevronDown`；若并行未完成导致 import 不存在，改用本地默认 `icon: ImageVector? = null` 并在回报注明，主会话收口时补）。
> 蓝本参照（只读）：`/home/non/Projects/non-ui-kit-react/src/components/ui/select-search.tsx`（SearchableList 行为来源）、`Select.tsx` / `MultiSelect.tsx` / `DatePicker.tsx`（触发器与弹层形态）、`Pagination.tsx` / `ChatComposer.tsx` / `ThemeToggle.tsx` / `ConfirmProvider.tsx`（文案来源）。
> 调研依据：父任务 `research/high-difficulty-components.md` §8（Select 契约）/ §11（跨组件公共件清单与迁移红利）。

## Goal

`non-ui/src/main/kotlin/com/non/ui/internal/` 四件 **internal** 公共件（不进公开 API，同模块消费方与测试可见），
为子任务 8（AppDialog/Confirm/Toast）、9（Select/MultiSelect/Tabs）、10（DatePicker 系）打底。

## Requirements

### R1 依赖补充（本任务唯一允许改的构建文件）

- `gradle/libs.versions.toml` 加 `compose-material3-window-size-class = { group = "androidx.compose.material3", name = "material3-window-size-class" }`（期望 BOM 2026.06.01 管理版本；若解析不到版本，显式钉 `1.4.0` 并在回报记录）。
- `non-ui/build.gradle.kts` 加 `implementation(libs.compose.material3.window.size.class)`（类型只出现在 internal 签名 → implementation，不进公开 API）。

### R2 `NonPopup.kt`（design §3.3「弹层统一骨架」）

```kotlin
@Composable
internal fun NonPopup(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    useSheet: Boolean? = null,      // null = 按窗口尺寸自动；测试可显式钉死
    animate: Boolean = true,        // 测试传 false 跳过动画
    content: @Composable ColumnScope.() -> Unit,
)
```

- **容器视觉单一来源**（对应蓝本 `POPOVER_SURFACE_CLASS`，select-search.tsx:20-23）：`surface` 底 + `border` 1px 描边 + `LocalNonRadius.current.md` 圆角 + 阴影——全部取 `LocalNonColors.current` / `LocalNonRadius.current`，零颜色字面量（守卫盯着）。
- **尺寸分支**：`useSheet != null` → 显式值；`null` → 优先 `LocalWindowWidthSizeClass`（material3-window-size-class 公开 CompositionLocal，`Compact` → sheet，对应蓝本 <768px 分界）；**若该 API 在 1.4.0 不存在或编译不过** → 降级 `BoxWithConstraints { maxWidth < 600.dp }`。两条路的选型必须写进 KDoc 与回报，收敛到单一内部函数。
- **sheet 路径**：M3 `ModalBottomSheet`（`@OptIn(ExperimentalMaterial3Api::class)` 只写在文件内，不传染调用方）；scrim 用 `overlay` token；`rememberModalBottomSheetState(skipPartiallyExpanded = true)` 贴底（对应蓝本 CSS 媒体查询把 sheet `!important` 钉死的语义，tokens.css:134-155）。
- **popup 路径**：foundation `Popup` + 自定义 `PopupPositionProvider`；外点/Back 关闭由 `Popup(onDismissRequest=…)` 与 `ModalBottomSheet(onDismissRequest=…)` 原生承载，**不重复实现**。
- **定位计算必须是纯函数**（Robolectric 测不了跨窗口 Popup，§11.4 风险；JVM 直测）：

```kotlin
internal fun calculatePopupPosition(anchor: IntRect, windowSize: IntSize, popupSize: IntSize): IntOffset
```

  契约（对应 Radix Popover `side=bottom align=start` + collision padding，蓝本 `sideOffset={4}`）：
  ① 默认：锚点正下方 4dp，左缘对齐锚点左缘；② 下方放不下 → 翻到锚点上方（同 4dp 间距）；③ 右缘溢出窗口 → 右缘对齐锚点右缘；④ 左侧溢出同理收拢；⑤ 极端小窗口兜底不越界（x/y 钳制进窗口）。
- **动画**：popup 路径 `AnimatedVisibility` + `fadeIn`（对应蓝本 `select-in 120ms ease-out`）；sheet 自带动画不叠加。`animate = false` 供测试。
- KDoc 写明：本件是 4 个弹层组件（AppDialog/Select/MultiSelect/DatePicker 系）的唯一弹层骨架，改视觉只改这里（对应蓝本防漂移动机）。

### R3 `NonPickerTrigger.kt`

```kotlin
@Composable
internal fun NonPickerTrigger(
    text: String?,               // null → placeholder 态（fgSubtle）
    placeholder: String,
    onOpen: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = IconChevronDown,   // 子任务 3 并行中则 null（见 PRD 头注）
    ariaLabel: String? = null,   // 无障碍名，null 时回退 placeholder
    modifier: Modifier = Modifier,
)
```

- 视觉（对应蓝本 `TRIGGER_CLASS` 家族：Select.tsx:47-49 / MultiSelect.tsx:50-53 / DatePicker.tsx:29-37）：Input 外观 = `surface` 底、`borderStrong` 1px、`radius.md`、文案 `fg`、placeholder `fgSubtle`、右端 icon `fgMuted`。内边距量级：横向 12dp、纵向 8dp（蓝本 px-3 py-2）——**自定合理值，KDoc 记蓝本 px 来源，不做像素强锁**。
- disabled → 整体 alpha 0.5 + 点击不触发 `onOpen`（对应蓝本 `disabled:cursor-not-allowed`）。
- 语义：`clickable` + 无障碍名 = `ariaLabel ?: placeholder`（`semantics { contentDescription }` 或 `Modifier.semantics` 合并）。
- 焦点视觉：focus 边框换 `accent`（对应蓝本 focus-visible 环；实现自选 `Modifier.focusable` + `focusBorder`，KDoc 记录）。

### R4 `SearchableList.kt`（蓝本 select-search.tsx 1:1 行为）

```kotlin
internal data class SearchOption(val value: String, val label: String, val disabled: Boolean = false)

@Composable
internal fun SearchableList(
    options: List<SearchOption>,
    query: String,
    onQueryChange: (String) -> Unit,
    highlightIndex: Int,
    onHighlightChange: (Int) -> Unit,
    selected: Set<String>,        // 已勾选（MultiSelect 场景）；单选场景传空集
    onPick: (String) -> Unit,     // Enter / Click 的选中语义由调用方注入
    searchable: Boolean = true,   // false = 不渲染搜索行（Select 统一路径用）
    modifier: Modifier = Modifier,
)
```

- **过滤**：`filterByQuery(options, query)` 写成**内部纯函数**单独可测——大小写不敏感子串匹配 `label`，query trim 后为空返回全量（照蓝本 select-search.tsx:71-76）。蓝本的 `searchText === null`（非纯文本项不参与过滤）本期不实现——Select/MultiSelect 全是文本项，留 TODO 注释引用蓝本行号。
- **键导航**（照蓝本 useListNavigation）：↑/↓ 在**可见且非禁用**项间循环（末尾回开头），Home/End 跳首/末可用项；键事件挂在列表容器（`onPreviewKeyEvent` 或 `Modifier.onKeyEvent`，worker 选型并记录）。
- **高亮视觉钳制**：渲染时 clamp 到 `[0, 可见非禁用数-1]`，**不回写调用方状态**（纯受控纪律 D8a；对应蓝本 useEffect 钳制，select-search.tsx:85-87）。
- **高亮行 bringIntoView**：`Modifier.bringIntoViewRequester`（Requester 存 `remember { mutableMapOf<Int, BringIntoViewRequester>() }`，高亮变化时 `LaunchedEffect` 触发）。
- **选中语义注入**：Enter → `onPick(可见高亮项.value)`；Click 行 → `onPick(该项.value)`；「选中后关弹层」由调用方处理（照蓝本分工：单选关闭、多选不关闭）。
- **行视觉**（对应 `SELECT_ITEM_CLASS`，select-search.tsx:47-49）：高亮 `surfaceHover` 底、勾选 `FontWeight.Medium`、禁用 alpha 0.5 不可点、行圆角 `radius.sm`、左缩进 8dp 量级。
- **空态行**：`NoMatchRow`——`fgSubtle` 文案从蓝本抄原文（select-search.tsx 内的「无匹配」文案），不可点无语义。
- **限高**：列表区最大高 288dp + `verticalScroll`（对应 `max-h-72`）；**不做**蓝本的 popper available-height 变量分支（Compose 无此问题，research §11.4 红利 2），KDoc 记录该简化。
- aria 结构：容器列表 + 行 `selectable`/`onClickLabel` 语义（蓝本 role=listbox/option/activedescendant 的 Compose 等价取舍 worker 记录进 KDoc，research §11「待确认」明示此处无标准答案）。

### R5 `Labels.kt`

- `internal object LabelsZh`：集中**跨组件**默认中文文案，每条 `const val` + KDoc 注明蓝本 file:line。本期收集范围：
  - Confirm/对话框通用：确认、取消（蓝本 ConfirmProvider.tsx 默认按钮文案）
  - 搜索空态：无匹配选项（select-search.tsx）
  - 搜索占位：搜索…（同上，若蓝本有）
  - 其余 Pagination/FilterBar/ChatComposer/ThemeToggle 的**专属** labels 不进本文件（各组件 PRD 时自带 data class），但 `merge` 模式约定写进本文件 KDoc：`fun XxxLabels.merge(overrides: XxxLabels?): XxxLabels = overrides ?: this`（对应蓝本 `DEFAULT_LABELS + {...DEFAULT, ...labels}`，ChatComposer.tsx:38-44 模式）。
- 从蓝本源码**逐字**抄文案（含省略号等标点），不要自行措辞。

### R6 测试（`non-ui/src/test/kotlin/com/non/ui/internal/`）

| 测试类 | 框架 | 断言（≥） |
|---|---|---|
| `PopupPositionTest` | 纯 JVM | `calculatePopupPosition` ①下方常规 ②放不下翻上 ③右溢出收右缘 ④小窗兜底不越界 |
| `NonPopupTest` | Robolectric | `useSheet=true` → content 存在显示；`useSheet=false` → 渲染不崩（**跨窗口语义树不做存在性断言**，§11.4 风险）；`animate=false` 可用 |
| `NonPickerTriggerTest` | Robolectric | text 渲染；null → placeholder 渲染；disabled 点击不回调 `onOpen`；ariaLabel 合并生效 |
| `SearchableListTest` | Robolectric | 空 query 全量；过滤大小写不敏感；↓ 末项循环回首；↑ 首项循环回末（含禁用项跳过）；Home/End；Enter 回调高亮项；Click 回调该项；高亮越界钳制不崩；空态行文案；`searchable=false` 无搜索行 |
| `LabelsTest` | 纯 JVM | LabelsZh 常量抽查 ≥ 3 条硬断言（防手抄漂移） |

- Robolectric 照 `spec/android/testing.md`：`@RunWith(RobolectricTestRunner)` + `@Config(sdk = [36])` + `androidx.compose.ui.test.junit4.v2.createComposeRule()`。

### R7 守卫纪律

- internal 文件被三条守卫扫：零 `Color(0x…)`、零 `isSystemInDarkTheme`、零 `MaterialTheme.colorScheme`——全部走 `LocalNonColors.current`。
- 实验注解 `@OptIn(ExperimentalMaterial3Api::class)` 写在文件内、internal 函数上，不外泄（internal 天然不进公开 API）。

## Acceptance Criteria

- [x] **AC1** `./gradlew :non-ui:testDebugUnitTest` 全绿（R6 表全部测试）。
- [x] **AC2** `./gradlew build ktlintCheck detekt` 全库绿。
- [x] **AC3** `./gradlew :non-ui-tokens:test` 三守卫全绿（internal 新文件零违规）。
- [x] **AC4** `calculatePopupPosition` 是纯函数且 JVM 直测 ≥ 4 分支。
- [x] **AC5** 尺寸分支选型（LocalWindowWidthSizeClass vs BoxWithConstraints）写进 KDoc + 回报。
- [x] **AC6** `LabelsZh` 每条常量带蓝本 file:line 注释，文案逐字。
- [x] **AC7** worker 回报：测试清单与条数、NonPopup/SearchableList 签名终稿、自定视觉尺寸值清单、键事件选型、与 PRD 的全部偏差。

## 实际偏差（2026-12-08 收口）

- **禁用项导航语义（reviewer 阻塞项，主会话裁决改码）**：PRD R4 写「↑/↓ 在可见且非禁用项间循环」与蓝本矛盾——蓝本 `useListNavigation(filtered.length)` 的 count **含禁用项**、高亮可停禁用项（Select.tsx:296-300 `data-highlighted` 照挂）、Enter 时 Select 自查 `!item.disabled`（Select.tsx:241，Select.test.tsx:225 有测试锁定）。已改对齐蓝本：导航在全部可见项间循环、`onPick` 原样交出高亮项（调用方自查 disabled）、空态条件改 `visible.isEmpty()`（蓝本 Select.tsx:284：全禁用仍渲染禁用行）。新增 3 条测试锁新语义；**子任务 9 翻译 Select.test.tsx:225 时前提可复现**。蓝本 MultiSelect.tsx:227 的 Enter 未查 disabled 是蓝本自身 bug，Kotlin 侧建议两处都自查。
- **R1 依赖全回滚**：`LocalWindowWidthSizeClass` 在 1.4.0 不存在（reviewer 解包 AAR 实证只有 WindowSizeClass/calculateFromSize），BoxWithConstraints(<600dp) 降级生效后该依赖零使用——主会话删除 alias 与 implementation 行；「仅 internal 弹层尺寸分支使用」注释误导一并移除。未来 NonTheme 全局提供 WindowSizeClass 时再加。
- 文件名 `Labels.kt` → `LabelsZh.kt`（ktlint 单声明文件名规则）；常量 UPPER_SNAKE_CASE（`LabelsZh.CONFIRM` 等）。
- `calculatePopupPosition` 额外提供带 `gapPx` 四参重载（高密度屏 4dp 换算 px），三参 PRD 签名保留。
- `SEARCH_PLACEHOLDER` 蓝本原文是「搜索」无省略号（select-search.tsx:129，PRD 示意里的省略号作废）。
- 键事件：Home/End 用 `Key.MoveHome` / `Key.MoveEnd`（`Key.Home` 是系统键 1.11.4 编译期禁用）；容器双挂 `onPreviewKeyEvent` + `onKeyEvent`。
- 弱测试修复（reviewer 应修）：删 `animateFalseIsAcceptedOnBothPaths`（与既有用例参数全同的冗余条目）；新增 Enter 落禁用项仍回调、全禁用列表仍渲染行、导航 helper 对 Enter 返回 null 三条——SearchableListTest 13 条。
- `NonPickerTrigger.icon` 默认值接线 `IconChevronDown`（PRD 头注的降级方案收口）；icon 渲染断言**有意跳过**（图标是 `clearAndSetSemantics` 装饰性，Robolectric 语义树断不出存在性，强写必脆；留给子任务 9 组件级测试）。
- SearchRow 补「搜索」contentDescription（reviewer 建议 6）。
- **留给子任务 9**（reviewer 建议 4/5/7，本子任务不返工）：勾选行 checkmark 视觉与蓝本 pl-8(=32px) 缩进位、sheet 分支内阴影、触发器物理键盘 Enter。
- 主会话收口重建 SearchableList.kt 时一次工具写入损坏，已从 worker 原稿逐字重建 + 精确替换（构建全绿自证，无行为漂移）。

## Out of Scope

- 四个消费组件本身（AppDialog / Select / MultiSelect / DatePicker，子任务 8/9/10）。
- `WindowSizeClass` 在 `NonTheme` 全局提供（后续组件任务再定）。
- `llms.txt` 登记——internal 不进公开索引；主会话收口统一处理。
- 限高的 popper available-height 变量分支（蓝本因 DOM 生的复杂度，Compose 无此问题）。

## 已知风险 / 盲区（design §5.4）

| 风险 | 应对 |
|---|---|
| `LocalWindowWidthSizeClass` 在 1.4.0 是否公开 | R2 双路径，选型写进 KDoc 与回报 |
| Robolectric 下 Popup 跨窗口语义树 | 定位改纯函数测；popup 路径只测「不崩」 |
| sheet 拖拽关闭手感 | 不测（instrumented 盲区，design §5.4 记录） |
| `bringIntoView` 真实滚动 | Robolectric 只测高亮变化不崩，不验证滚动到位 |
| 键事件注入在 Compose 测试的稳定性 | `performKeyPress`；若个别键在 Robolectric 不触发，记入回报「已知盲区」并保证纯逻辑（导航计算）单独可测 |

## 派发纪律

- **禁止嵌套派发**：不要调用 acp_delegate / trellis_subagent 再派子代理，全部工作由你自己完成。
- **不 git commit**（主会话统一提交）。
- 任何 `./gradlew` 一律 `nohup … > /tmp/st4-*.log 2>&1 &` 后台 + 轮询（`grep -E "BUILD (SUCCESSFUL|FAILED)"`），**轮询上限 15 分钟**再判卡死（并行子任务可能持 Gradle 锁）。
- 不动 `llms.txt` / README / CHANGELOG / journal；不改 `non-ui-icons` / `non-ui-tokens`（除守卫测试已归子任务 3 管）与 `non-ui/src/main/kotlin/com/non/ui/{utils,chat}`（归子任务 5 管）的任何文件。构建文件只许改 R1 列的两个。
- 新代码被三条守卫扫（R7）。
