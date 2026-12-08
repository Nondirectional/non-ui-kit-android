# design.md — non-ui-kit-android 技术设计

> 父任务设计总纲。每个子任务在自己的 `design.md` 里引用本文的章节号（如「遵循 §3.2 样式对象约定」），
> 只补充该组件特有的契约与难点，不重复总纲。
> 依据：`research/react-blueprint-inventory.md`（蓝本事实）、`research/compose-builtin-capabilities.md`（Compose 能力）、
> `research/high-difficulty-components.md`（9 个高难度件行为契约）。决策编号 D1–D9 见 `prd.md`。

---

## 1. 架构总览

### 1.1 模块图（D5）

```
non-ui-tokens   (kotlin("jvm")，无 Android 依赖)
   ▲         ▲
   │         │
non-ui-icons  │  (com.android.library，ImageVector)
   │         │
   └─── non-ui ──── non-ui-markdown (可选，Markwon)
          ▲
          │
   sample-app (com.android.application，R8 示例，不发布)
```

| 模块 | 插件 | 产物 | 依赖 | 职责 |
|---|---|---|---|---|
| `non-ui-tokens` | `kotlin("jvm")` | jar | 无（纯 Kotlin） | `NonColor`（ULong value class）/ `NonColors`（22 色 × 明暗）/ `NonRadius` / `NonThemeMode`；令牌一致性测试；「无颜色字面量」守卫（llms 双向锁放 `non-ui`，因它要扫 `non-ui` 源码） |
| `non-ui-icons` | `com.android.library` | aar | tokens | 37 个 `ImageVector`（`IconX.kt`，一文件一图标） |
| `non-ui` | `com.android.library` | aar | tokens, icons | 38 组件 + `NonTheme` / `LocalNonColors` / `NonTypography` / `NonColor.toComposeColor()` + 工具函数（date / diff）+ `ChatStreamReducer` + 公共件（`NonPopup` / `NonPickerTrigger` / `SearchableList`）+ llms.txt 双向锁 |
| `non-ui-markdown` | `com.android.library` | aar | tokens, non-ui（InlineCode 等） | `Markdown(content, streaming)` + `MarkwonTheme`；Markwon 依赖隔离于此 |
| `sample-app` | `com.android.application` | apk | 全部 | 对应蓝本 `template/`：每个组件一屏 demo + `NonTheme` 接线 + DataStore 主题持久化示例 |

**为什么 tokens 是纯 JVM，且不依赖任何 Compose artifact**：R6 的令牌一致性测试与「组件源码无颜色字面量」守卫（§5.3）不需要 Android 框架，毫秒级跑完。
核实（`dl.google.com` 的 `ui-graphics-1.13.1.module`）：`androidx.compose.ui:ui-graphics` 只发布 `androidApiElements` + 各平台 **stubs** variants，**没有真正的 JVM 实现**——`kotlin("jvm")` 模块解析它只会拿到空 stubs（编译过、运行 `NoSuchMethodError`）。
因此 tokens 模块自定义 `@JvmInline value class NonColor(val value: ULong)`：`value` = 32 位 ARGB 左移 32 位（高 32 位是 `a<<24|r<<16|g<<8|b`，低 32 位是 Compose `Color` 的 colorSpace 槽位，必须为 0）。**子任务 2 实证**：直接把 32 位 ARGB 当 `ULong` 传给 `Color(value)` 会抛 `ArrayIndexOutOfBoundsException: Index 63`（Compose 会把低位当 colorSpace id 读）。所以 `NonColor.argb(argb: ULong)` 工厂做 `shl 32`，令牌文件直接写 32 位字面量 `NonColor.argb(0xFFF9FAFBUL)`；另有 `argb(alpha, red, green, blue)` 四参工厂按 `(a shl 56) or (r shl 48) or (g shl 40) or (b shl 32)` 打包（与前者数学等价）。`non-ui` 模块提供 `fun NonColor.toComposeColor(): Color = Color(value)`（一行桥接，全仓唯一 `Color(value)` 出现处）。
`NonRadius` / `NonTypography` 同理只用 `Float` / `String` 表达（`NonRadius(sm=6f, md=8f, lg=12f)` 单位 dp；`NonTypography` 不进 tokens 模块——字体是 Compose `TextStyle`，放 `non-ui/theme` 由 `LocalNonTypography` 持有）。
副产品：`Color(0x…)` 字面量在**整个仓库**只在 `non-ui/Light.kt` / `Dark.kt` 的 `toComposeColor()` 桥接处出现，守卫更严。

**版本基线**（来自 `compose-builtin-capabilities.md` §A）：

| 项 | 值 | 依据 |
|---|---|---|
| Compose BOM | **`2026.06.01`**（ui 1.11.4 / material3 1.4.0）—— 子任务 1 实证修正：2026.12.00 的全部 Compose artifact（m3 1.5.0 / ui 1.13.1 / core 1.19.0）在 `aar-metadata.properties` 中要求 **AGP ≥ 9.1.0**，与 AGP 8.x 不兼容（`checkDebugAarMetadata` 硬错误）。2026.06.01 是 AGP 8.x 可用的最新 BOM（实测要求 AGP ≥ 8.6 / compileSdk ≥ 35）。research §A 只查了 minSdk，漏查此项 | A1 + 子任务 1 |
| Kotlin | 2.4.x + `org.jetbrains.kotlin.plugin.compose` | A2 |
| AGP | **8.13.0**（≥ 8.10 是 compileSdk 36 下限；实测用 8.13.0 + Gradle 8.14.3） | A3 + 子任务 1 |
| JDK | 21（本机已是 Temurin 21） | Robolectric sdk=36 需 JDK 21 |
| Robolectric | 4.16+（当前 4.18.x） | A4 |
| ktlint-gradle / detekt | 15.0.0 / 1.23.8 | D3 |
| `compileSdk` / `targetSdk` / `minSdk` | 36 / 36 / 26 | D2 |

### 1.2 包结构

```
com.non.ui                 ← non-ui 模块根（蓝本 package.json name = @non/ui）
  theme/        NonTheme.kt, LocalNonColors.kt, NonTypography.kt, NonColorExt.kt(toComposeColor)
  components/   Button.kt, Badge.kt, Card.kt, ... (38 组件，一组件一文件，套件同文件)
  internal/     NonPopup.kt, NonPickerTrigger.kt, SearchableList.kt, Labels.kt
  utils/        DateUtils.kt, DiffLines.kt
  chat/         ChatStreamReducer.kt
com.non.ui.tokens         ← non-ui-tokens
  NonColor.kt, NonColors.kt, NonRadius.kt, NonThemeMode.kt, Light.kt, Dark.kt
com.non.ui.icons          ← non-ui-icons
  IconX.kt, IconCheck.kt, ... Icons.kt（聚合 val 列表，供 llms 测试遍历）
com.non.ui.markdown       ← non-ui-markdown
  Markdown.kt, MarkwonTheme.kt
```

对应蓝本：`src/components/ui/` ↔ `components/`；`src/theme/` ↔ `theme/`（但 tokens 下沉到独立模块）；`select-search.tsx` ↔ `internal/`（不进公开 API，与蓝本「不进 barrel」一致）。

---

## 2. 令牌系统（`non-ui-tokens`）

### 2.1 结构

```kotlin
// NonColors.kt —— 22 字段，与 tokens.css :root / .dark 一一对应，命名 camelCase
data class NonColors(
    val bg: Color, val sidebar: Color, val surface: Color, val surfaceHover: Color,
    val border: Color, val borderStrong: Color,
    val fg: Color, val fgMuted: Color, val fgSubtle: Color,
    val accent: Color, val accentFg: Color, val accentSoft: Color,
    val codeBg: Color, val codeFg: Color,
    val danger: Color, val dangerFg: Color, val dangerSoft: Color,
    val success: Color, val successSoft: Color,
    val warning: Color, val warningSoft: Color,
    val overlay: Color,
)

object NonLightColors { operator fun invoke(): NonColors }   // tokens.css:26-51
object NonDarkColors  { operator fun invoke(): NonColors }   // tokens.css:53-75

@JvmInline value class NonColor(val value: ULong)                                   // value = ARGB shl 32，与 Compose Color 同格式；工厂 NonColor.argb(0xAARRGGBBUL) 负责 shl 32
data class NonRadius(val sm: Float = 6f, val md: Float = 8f, val lg: Float = 12f)  // tokens.css:109-112，单位 dp（Float 以保持纯 Kotlin）
enum class NonThemeMode { Light, Dark, System }

// —— 以上在 non-ui-tokens；以下在 non-ui/theme ——
fun NonColor.toComposeColor(): Color = Color(value)        // 唯一出现 Color(value) 的地方
data class NonTypography(val sans: TextStyle, val mono: TextStyle)             // tokens.css:106-107；Android 侧 sans = FontFamily.Default + PingFang 回退交系统
data class NonThemeData(val colors: NonColors, val radius: NonRadius, val typography: NonTypography)
```

**`--*-soft` 的 rgba**：`NonColor(0x1A863BFF)`——alpha 直接打进 ULong 高 8 位（0.10 × 255 ≈ 0x1A），alpha 值逐条对照 tokens.css（light 0.1 / dark 0.14 或 0.16）。
**字体**：蓝本 sans 栈是 `-apple-system, Segoe UI, PingFang SC, Microsoft YaHei`；Android 侧 `FontFamily.Default` 即 Roboto + 系统中文回退，**不内置字体文件**。mono = `FontFamily.Monospace`。

### 2.2 主题双轨（关键决策，来自 `compose-builtin-capabilities.md` §C1）

蓝本 22 token 与 M3 `ColorScheme` **不同构**：`sidebar` / `accentSoft` / `codeBg` / `codeFg` / `overlay` / `borderStrong` 在 M3 无槽位。因此：

1. **`LocalNonColors = staticCompositionLocalOf<NonColors>`** 是组件**唯一取色源**。组件代码里禁止出现 `MaterialTheme.colorScheme`（lint 守卫，§5.3）。
2. `NonTheme(mode, content)` 内部**同时**提供 `MaterialTheme(colorScheme = colors.toM3(dark))` 兜底——因为我们底层的 M3 组件（`BasicAlertDialog` / `Switch` / `Checkbox` / `TextField`）内部会读 `LocalColorScheme` / `LocalContentColor` / `LocalTextStyle`。映射 `NonColors.toM3(isDark: Boolean): ColorScheme` 是**一次性、单向、有损**的：取 `darkColorScheme()` / `lightColorScheme()` 基线后 `copy(...)` 覆盖 **36 个槽位**（`primary = accent`、`background = bg`、`surface = surface`、`error = danger`、`outline = borderStrong`、`inverseSurface = fg`、`scrim = overlay`、`surfaceContainer* = sidebar` 等；子任务 2 实现，映射表见 `non-ui/.../theme/ToM3.kt`），12 个 `*Fixed*` 槽位保留 M3 默认；只用于喂 M3，不反向暴露。完整映射表在子任务 2 PRD R2。
3. `NonTheme` 同时提供 `LocalNonRadius` / `LocalNonTypography` / `LocalContentColor = colors.fg`。

```kotlin
@Composable
fun NonTheme(mode: NonThemeMode = NonThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) { Light -> false; Dark -> true; System -> isSystemInDarkTheme() }
    val colors = if (dark) NonDarkColors() else NonLightColors()
    CompositionLocalProvider(LocalNonColors provides colors, LocalNonRadius provides NonRadius(), ...) {
        MaterialTheme(colorScheme = colors.toM3(), typography = NonTypography().toM3(), content = content)
    }
}
```

**D8c 落实**：持久化不进库。`NonThemeMode` 是纯枚举；`sample-app` 演示 DataStore 存取；README 给 SplashScreen 防白闪接线模板（`values/themes.xml` 按 mode 设 `windowBackground` = `bg` 色）。

---

## 3. 组件 API 形态约定（D8，38 组件统一遵守）

### 3.1 纯受控（D8a）

- 有状态组件签名 = `state: T` + `onStateChange: (T) -> Unit`，**不提供** `defaultXxx` / `initialXxx`。
- 唯一例外：**纯展示态的初始值**（如 `CalendarPanel` 的 `initialMonth`、`Tabs` 无 `value` 时的内部记忆）——用 `rememberSaveable` 在**调用方**写，组件本身不收 `default` 参数。`NonTheme(mode = System)` 的默认值是「无状态参数的默认值」，不违反此条。
- `Open` / `Close` 这类瞬时事件并入 `onStateChange(false)`。

### 3.2 样式对象查表（D8b）

```kotlin
enum class ButtonVariant { Primary, Secondary, Ghost, DangerText, DangerSolid }
enum class ButtonSize { Sm, Md }

data class ButtonStyle(
    val container: Color, val content: Color, val border: BorderStroke?, val shape: Shape,
    val padding: PaddingValues, val textStyle: TextStyle, val minHeight: Dp,
)
object ButtonStyles {
    fun resolve(variant: ButtonVariant, size: ButtonSize, c: NonColors): ButtonStyle = /* when(variant){...} when(size){...} 一次只取一条 */
}

@Composable
fun Button(text: String, modifier: Modifier = Modifier, variant: ButtonVariant = Secondary, size: ButtonSize = Md, enabled: Boolean = true, loading: Boolean = false, onClick: () -> Unit) {
    val style = ButtonStyles.resolve(variant, size, LocalNonColors.current)
    NonSurface(onClick = onClick, modifier = modifier, style = style, ...)   // 内部只消费 style
}
```

规则：
- `XxxStyle` 字段全部是 **Compose 类型**（`Color` / `Dp` / `Shape` / `TextStyle` / `PaddingValues`），不暴露 token 名。
- `resolve()` 是 **纯函数、非 @Composable**，输入只有枚举 + `NonColors`——纯 JVM 测试可断言「全组合的 `Color` 都 ∈ `NonColors` 字段集合」（R6 令牌一致性）。
- `modifier` 参数 **永远在第一位之后、有默认值**，组件内部 `modifier.then(内部样式)`——**先外部后内部**，保证内部 `background` / `padding` 不被外部覆盖（对应蓝本「className 只许布局类」；若外部传 `background` 会被内部覆盖，这与 Tailwind 行为相反但纪律一致）。
- 文字输入类组件（Input / Textarea / ChatComposer / MoneyInput）用 **`TextFieldState` 版 `BasicTextField`**（**foundation** API，与 material3 版本无关；foundation 1.11.4 实测 stable，无需 `@OptIn`。m3 的 `TextField(value/onValueChange)` overload 在 1.6.0-alpha 已 deprecate，新库不用）；组件收 `state: TextFieldState` 而非 `value: String`。

### 3.3 公共件（`internal/`，不进公开 API；来自 `high-difficulty-components.md` §11.3）

| 公共件 | 承载 | 服务于 |
|---|---|---|
| `NonPopup` | 弹层脚手架：锚点定位（下方 / 翻转）、外部点击 / Back 关闭、`Popup` vs 小屏 `ModalBottomSheet` 的 `WindowSizeClass` 分支、进出场动画、token 化容器（surface + border + radius.md + shadow） | AppDialog、Select、MultiSelect、DatePicker、DateTimePicker、Tooltip（Tooltip 用 M3 `TooltipBox` 但容器样式从此取） |
| `NonPickerTrigger` | 「Input 外观 + 右端图标 + placeholder / disabled 视觉」触发器 | DatePicker、DateTimePicker、Select、MultiSelect |
| `SearchableList` | `filterByQuery` + ↑↓Home/End 循环导航 + 高亮 index 钳制 + 高亮项 `bringIntoView`；Enter / Click 语义由调用方注入 | Select(searchable)、MultiSelect(searchable) |
| `Labels` | `LabelsZh` 默认简体中文常量 + `merge(override)` 模式 | Pagination、FilterBar、ChatComposer、ThemeToggle、Confirm、Toast |

**弹层统一骨架**（来自 `compose-builtin-capabilities.md` 发现 2）：`NonPopup` 内部按 `LocalWindowWidthSizeClass`（`material3-window-size-class`）分支——`Compact`（<600dp，对应蓝本 768px）走 `ModalBottomSheet`，否则走 `Popup`；两条路径共享同一 content lambda。小屏 sheet 不是 4 个组件各写一遍 `if/else`。

### 3.4 无障碍

- 蓝本 `aria-*` → Compose `semantics`：`contentDescription`（aria-label）、`stateDescription`（aria-valuenow 等）、`selected`（aria-pressed / aria-current）、`role`（有对应时）。
- `Role` 枚举**无 `Separator`**（SplitPane）→ 用 `semantics { stateDescription = "左侧 ${ratio*100}%" ; progressBarRangeInfo = ProgressBarRangeInfo(ratio, 0f..1f) }` 组合表达。
- 装饰性图形（`Badge.dot`、`Dot`、图标）→ `clearAndSetSemantics { }`（对应蓝本 `aria-hidden`）。
- 状态不单靠颜色（`StatusDot` / `Banner`）→ `contentDescription` 承载文案，照蓝本。

### 3.5 文案

`labels: XxxLabels = XxxLabels()` 参数 + `data class XxxLabels` 字段默认简体中文；内部 `labels = default.merge(labels)`。不接 `stringResource`（库不含 Android 资源，保持纯 Kotlin；宿主可传 `stringResource(R.string.x)` 结果）。

---

## 4. 逐组件基座选择（38 + 工具）

满足度来自 `compose-builtin-capabilities.md` §B：✅ M3 现成可换皮 ｜ 🟡 M3 基座 + 自建缺口 ｜ ❌ 全自建（foundation）。
「内部状态」列：组件内是否需要 `rememberSaveable`（D8a 允许的「纯展示态」）。

### 4.1 表单

| 组件 | 基座 | 满足度 | 内部状态 | 要点 / 子任务边界 |
|---|---|---|---|---|
| Button | 自建（`Surface` + `Row`） | — | 无 | 5×2 `ButtonStyles`；`loading` → 内联 `CircularProgressIndicator` 14dp + `enabled=false` |
| IconButton | 自建 | — | 无 | `contentDescription` **必填**（无默认）；`tooltip: String?` 自动包 `TooltipBox` |
| Input / Textarea | M3 `TextField` / `OutlinedTextField` 都不用——用 **`BasicTextField` + `TextFieldState`** 自绘装饰 | 🟡 | 无 | 蓝本是「原生 input 薄封装」，M3 的浮动标签 / 描边不符；`decorationBox` 内画 border（`borderStrong`）+ padding（对应蓝本 `Input.tsx:10` 单类串） |
| InlineCode | 自建（`Row` + `Text`） | — | 无 | soft 底 + mono + radius.sm |
| Select | `ExposedDropdownMenuBox` + `NonPickerTrigger`；searchable → `NonPopup` + `SearchableList` | 🟡 | `rememberSaveable` 高亮 index | **双路径合并为单一路径**（见 `high-difficulty-components.md` §8）：全部走 `NonPopup` + `SearchableList`，`searchable=false` 只是不渲染搜索框。`value: String`（`""` = 未选，吞掉回灌照蓝本 Select.tsx:92-94） |
| MultiSelect | 同 Select | 🟡 | 同上 | `value: Set<String>`（蓝本 `string[]`）；勾选不关闭弹层；`maxPreview` 截断 |
| RadioGroup / RadioGroupItem | M3 `RadioButton` + `RadioButtonDefaults.colors` 全换色 | ✅ | 无 | `RadioGroup(value, onValueChange, options)`；点击已选项不触发 |
| Checkbox | M3 `Checkbox` + `CheckboxDefaults.colors` | ✅ | 无 | `TriState`（Checked / Unchecked / Indeterminate） |
| Switch | M3 `Switch` + `SwitchDefaults.colors`（16 槽位） | ✅ | 无 | 轨道 36×20 走 M3 默认尺寸，色走 token |
| FormField | 自建 | — | 无 | label + 必填星号 + 控件槽 + error（`role=alert` → `semantics { liveRegion = Alert }`）/ hint |
| DatePicker / CalendarPanel | **月历自建**（`CalendarPanel` 自绘 7 列网格，周一起始是硬契约）；弹层用 `NonPopup` | ❌（月历）/ 🟡（弹层） | `rememberSaveable` 展示月 | **不用 M3 `DatePicker`**：周起始日由 locale 决定不可指定（`compose-builtin-capabilities.md` §B6）。`utils/date.ts` 12 函数 1:1 平移为 `DateUtils.kt`（`java.time`，minSdk 26 原生） |
| DateTimePicker | `CalendarPanel` + 时/分行（两个 `NumberField` 风格输入） | ❌ | 同上 | 「无日期时先记时段不回调」草稿状态机（`high-difficulty-components.md` §2） |
| MoneyInput / QuantityInput | `BasicTextField` + `TextFieldState` | 🟡 | `rememberSaveable` 草稿 | `BigDecimal.setScale(precision, HALF_UP)` 替代 Decimal；过滤跳过 `composition` 区间（IME）；Quantity = Money 预设 |

### 4.2 看板

| 组件 | 基座 | 满足度 | 要点 |
|---|---|---|---|
| Card 套件（6 件） | 自建（`Column` + `Surface`） | — | `CardVariant.Default / Highlight`（accent 左边框） |
| Tabs 套件（4 件） | `SingleChoiceSegmentedButtonRow` + `SegmentedButton`（分段 pill 形态）；`Tabs` / `TabsList` / `TabsTrigger` 是壳，`TabsContent` 可选 | ✅ | 受控 `value` + `onValueChange` |
| Table 套件（6 件） | **全自建**（`Column` + `Row`；M3 无 Table） | ❌ | 受控排序 `sort: SortSpec?` + `onSortChange`；同列翻转 / 新列默认降序；`aria-sort` → `stateDescription`；固定列宽 / 横向滚动用 `horizontalScroll` |
| Badge | 自建 | — | 5 变体 `BadgeStyles`；`dot` → `clearAndSetSemantics` |
| Switch | 见 4.1 | | |

### 4.3 数据视图

| 组件 | 基座 | 要点 |
|---|---|---|
| DataTable | 自建（组装 Table + Pagination + EmptyState） | 泛型 `Column<T>`（`key / title / width / align / sortable / render: @Composable (T) -> Unit`）；骨架屏 `loading` |
| Pagination | 自建 + 内嵌 `Select(width=Auto)` | 5 页窗口算法平移；`PaginationLabels` |
| EmptyState / PageHeader / FilterBar | 自建 | 纯版式；FilterBar 的「回车触发」→ `KeyboardActions(onSearch = ...)` |

### 4.4 通用交互与版式

| 组件 | 基座 | 满足度 | 要点 |
|---|---|---|---|
| NavItem | 自建 | — | `active` → `selected = true`（aria-current=page） |
| Disclosure | 自建 | — | 纯受控 `open` + `onOpenChange`；`animateContentSize` 替代 details 原生展开 |
| ThemeToggle | `IconButton` 组合 | — | 三态循环；`ThemeToggleLabels` |
| JsonView | 自建（`SelectionContainer` + `Text` mono） | — | 序列化失败降级 `value.toString()`（蓝本 `String(value)`） |
| SplitPane | **全自建**：`Modifier.draggable(Orientation.Horizontal)` + `onKeyEvent`（←/→/Home/End） | ❌ | `Role` 无 Separator → `stateDescription` + `progressBarRangeInfo` 组合；ratio 钳制 `[minRatio, maxRatio]`；纯受控 `ratio: Float` + `onRatioChange` |
| DiffView | 自建（`LazyColumn` 行）+ `DiffLines.kt` | ❌（渲染）/ ✅（算法） | LCS + 前后缀裁剪 + **`>=` 回溯偏向保留**（锁「del 在 add 前」契约）；`maxLines=300` |

### 4.5 聊天 UI

| 组件 | 基座 | 满足度 | 要点 |
|---|---|---|---|
| `ChatStreamReducer` | 纯 Kotlin | ✅ | 1:1 平移；`reduce / flushDue / finalize` 三函数；「先 finalize 取终值再删桶」时序写进 KDoc；50ms flush 调度由宿主持有（库提供 `Flow` 扩展 `ChatStreamScheduler` 作示例，非必须） |
| useStickToBottom → `rememberStickToBottom(listState)` | `LazyListState.layoutInfo` 推导距底 | ✅ | 距底 = 最后一项 `end` − (`viewportEndOffset`)；`threshold` 严格小于；`stick()` = `scrollToItem(lastIndex)`；用户上滚解除 = 监听 `isScrollInProgress` + 方向 |
| ChatComposer | `BasicTextField(state)` + `TextFieldLineLimits.MultiLine(2, 5)` + `onPreviewKeyEvent`（硬件 Enter）+ `onKeyboardAction`（IME） | ✅ | `TextFieldValue.composition != null` → IME 合成中不提交；busy → 「停止」替换「发送」；`ChatComposerLabels` |
| Markdown | Markwon + `AndroidView { TextView }` | — | 见 §4.7 |

### 4.6 反馈与浮层

| 组件 | 基座 | 满足度 | 要点 |
|---|---|---|---|
| AppDialog | `BasicAlertDialog` + `DialogProperties(usePlatformDefaultWidth = false)`；小屏经 `NonPopup` 走 `ModalBottomSheet` | 🟡 | `DialogWidth { Sm, Md, Lg, Xl }` 查表（`widthIn` + `fillMaxWidth(fraction)`）；scrim = `overlay` token（`scrimAlpha` 或自绘）；footer 槽 |
| Tooltip | M3 `TooltipBox` + `PlainTooltip`（**仍 `@ExperimentalMaterial3Api`**，组件内 `@OptIn`，不传染调用方） | 🟡 | 反色气泡 `fg` 底 `bg` 字（蓝本 Tooltip.tsx）；`TooltipProvider` 不再需要（Compose 无 Context 要求）——蓝本「缺失 Provider 抛错」契约消失 |
| Dot / StatusDot | 自建 | — | `clearAndSetSemantics` + 外层 `contentDescription` |
| Banner | 自建 | — | `tone { Info, Warning, Danger }` 查表；Warning/Danger → `liveRegion = Alert` |
| ConfirmProvider → `NonConfirmHost` + `rememberConfirm()` | 自建：`MutableState<ConfirmRequest?>` + `LaunchedEffect` + `CompletableDeferred<Boolean>` | ❌ | `suspend fun confirm(request): Boolean`（对应蓝本 `await confirm()`）；`NonConfirmHost` 挂根部（CompositionLocal 注入） |
| ToastProvider → `NonToastHost` + `rememberToast()` | 自建堆叠（不用 `SnackbarHostState`：单条排队无堆叠、Short=4000ms≠3.5s） | ❌ | 4 级 `ToastLevel { Error, Success, Info, Warning }`；`delay(3500)` 自动消失（无障碍下可放大）；点击条目关闭；堆叠 = `AnimatedVisibility` 列表 |

### 4.7 Markdown（`non-ui-markdown`，D7）

- `Markdown(content: String, streaming: Boolean = false, modifier: Modifier)`：`AndroidView(factory = { TextView })` + `remember(content, colors) { markwon.render(markwon.parse(content)) }`。
- `MarkwonTheme` 从 `LocalNonColors` 取值生成 span 颜色（`fg` 正文、`codeBg` / `codeFg` 代码块、`accent` 链接、`border` 引用边、`accentSoft` 行内 code 底）；对应蓝本 `markdown.css` 的 token 引用清单（`high-difficulty-components.md` §7）。
- `streaming = true` → 末尾 `AnnotatedString` 追加 `▍` + `TextView.blink()`（或 `AlphaAnimation`）对应 `.streaming-cursor`。
- 依赖：`io.noties.markwon:core` + `ext-tables` + `ext-tasklist` + `ext-strikethrough` + `syntax-highlight` + Prism4j。

### 4.8 图标（`non-ui-icons`）

- 37 个 `ImageVector`，`ImageVector.Builder(defaultWidth = 16.dp, defaultHeight = 16.dp, viewportWidth = 16f, viewportHeight = 16f)` + `addPath(stroke = SolidColor(Color.Black), strokeLineWidth = 1.4f, strokeLineCap = Round, strokeLineJoin = Round, fill = null)`。
- **tint 随前景色**：`Icon(imageVector, contentDescription = null, tint = LocalContentColor.current)`——`ImageVector` 本身 stroke 用 `Color.Black` 占位，渲染时 `Icon()` 的 `tint` 覆盖。
- 源：蓝本 `icons.tsx` 的 SVG path 字面量直接翻译成 `PathNode` 列表（SVG path `d` 字符串 → `addPathNodes("...")` 解析器是 `androidx.compose.ui.graphics.vector` 内置的，**可以原样贴 SVG d 字符串**）。
- `Icons.kt` 导出 `val NonIcons: List<ImageVector>` 供 llms 测试遍历 + 供 sample-app 展示。

### 4.9 工具函数（`non-ui` `utils/`）

- `DateUtils.kt`：15 声明 1:1（11 函数 + YearMonthDay/MonthCell/DateTimeParts/DateRange 四类型；`parseDateInput` / `buildMonthMatrix` / `todayInput` / `addDaysInput` / `presetRange` …），**保留蓝本的宽松入参契约**（非法输入原样返回 / 回退当月）。`java.time.LocalDate`。
- `DiffLines.kt`：`fun diffLines(a: String, b: String): DiffResult`，`DiffResult(lines, added, removed)`；LCS DP + 前后缀裁剪 + `>=` 偏向。
- `cn` 不迁（Compose `Modifier` 链天然有序）。

---

## 5. 测试策略（D6）

### 5.1 分层

| 层 | 模块 | 框架 | 覆盖 | 速度 |
|---|---|---|---|---|
| 纯 JVM | tokens | kotlin.test / JUnit5 | `NonLightColors()` / `NonDarkColors()` 各 22 字段非透明非法；22 字段名与 tokens.css 清单一致（用反射遍历 `NonColors::class.memberProperties`）；llms.txt 双向锁；「无颜色字面量」源码守卫 | ms |
| 纯 JVM | non-ui（纯函数部分） | 同上 | `DateUtils`（32 条测试平移）、`DiffLines`（6 条）、`ChatStreamReducer`（20 条）、各 `XxxStyles.resolve()` 全组合 ∈ NonColors | ms |
| Robolectric | non-ui / markdown | `@RunWith(RobolectricTestRunner)` `@Config(sdk = [36])` + `createComposeRule()` | 组件行为契约（蓝本 45 个 `*.test.tsx` 平移）；暗色主题下语义树与亮色一致（`renderInTheme` helper 平移为 `composeTestRule.setContent { NonTheme(mode) { ... } }` 双跑） | 2-5 s/类 |

### 5.2 测试位置

同目录共置：`components/Button.kt` ↔ `components/ButtonTest.kt`（`src/test/kotlin/...`，与蓝本「同目录」精神一致——Android 工程惯例是 `src/test` 与 `src/main` 平行，**包路径相同**即视为共置）。

### 5.3 守卫测试（纯 JVM，`non-ui-tokens` 模块，R6 核心）

| 守卫 | 做法 | 对应蓝本 |
|---|---|---|
| 颜色字面量禁令 | 扫描 `non-ui/src/main/**/*.kt`，正则 `Color\(0x|Color\.(Red\|Blue\|...)` 命中即失败；白名单：`non-ui-tokens/Light.kt` / `Dark.kt` | 「颜色字面量只在 tokens.css」 |
| 零暗色分支 | 扫描组件源码无 `isSystemInDarkTheme` / `NonThemeMode.Dark` / `LocalNonColors.current == dark` 等；暗色只在 `NonTheme` 一处解析 | 「组件零 dark: 分支」 |
| 禁用 MaterialTheme.colorScheme | 正则扫描 `non-ui` 源码无 `MaterialTheme.colorScheme`（组件只许 `LocalNonColors.current`） | 主题双轨纪律 |
| llms.txt 双向锁 | ① 索引每个相对链接指向真实文件；② `non-ui/src/main/.../components/*.kt` 每个公开 `@Composable` / 公开 fun 都被索引；③ tokens / README / CHANGELOG 在索引内 | `src/test/llms.test.ts:44-64` |
| 样式表完整性 | 对每个有 `XxxStyles.resolve` 的组件，枚举全组合，断言返回的每个 `Color` ∈ `NonColors` 实例的字段集合 | 「变体完整类串查表」 |

### 5.4 不可 Robolectric 验证、需 instrumented 抽查的契约（记入各子任务 PRD「已知盲区」）

- IME composition 跨输入法行为（ChatComposer / MoneyInput）
- 真实渲染像素（所有「视觉一致」断言只能靠语义树 + 样式对象断言间接保证）
- `PointerInput` 拖拽的真实手感（SplitPane）
- `LazyListState` 距底推导在真实滚动惯性下的准确性（useStickToBottom）

---

## 6. 文档与索引（R7）

- **KDoc 即文档**：每个公开 `@Composable` / fun / class 带中文 KDoc，结构对照蓝本 JSDoc（一句定位 + 参数语义 + 设计动机 / 坑）。
- **`llms.txt`**（仓库根）：引言（定位 + D1–D9 纪律摘要）+ 分区块（表单 / 看板 / 数据视图 / 交互版式 / 聊天 / 反馈浮层 / 图标 / 主题 / 工具 / 规约），每条「源文件相对链接 + 一句话 API 摘要」。由 §5.3 双向锁守护。
- **README**：安装（`mavenLocal()` 接线）、`NonTheme` 接线、DataStore 主题持久化示例、SplashScreen 防白闪模板、Markdown 可选依赖。
- **CHANGELOG**：语义化版本；每个条目标明「消费方是否需改动」（蓝本惯例）。
- `sample-app` 即 `template/`：每组件一屏，`NavHost` 列表 → 详情。

---

## 7. 关键取舍记录

| 取舍 | 选择 | 放弃的 | 理由 |
|---|---|---|---|
| 主题 | `LocalNonColors` 唯一取色 + `toM3()` 有损映射兜底 | 把 22 token 塞进 M3 `ColorScheme` 46 槽位 | token 与 M3 角色不同构；强塞会让 `sidebar` / `accentSoft` 等丢失语义 |
| 文本输入 API | `TextFieldState` 版 `BasicTextField`（foundation 1.11.4 **已 stable**，`TextFieldState` / `TextFieldLineLimits.MultiLine` / `KeyboardActionHandler` 全部无实验注解——reviewer 源码核实） | `value/onValueChange` | 后者在 m3 1.6.0-alpha 已 deprecate；新库不做 1 年内迁移 |
| Compose BOM 版本 | `2026.06.01`（m3 1.4.0 / ui 1.11.4）锁 AGP 8.x | `2026.12.00`（m3 1.5.0）+ AGP 9.x | 后者要求 AGP ≥ 9.1（内置 Kotlin、配置模型重构，大版本迁移）；本库 0.1.0 不做 AGP 9 迁移。**代价（reviewer 逐函数源码核实）**：① `BasicAlertDialog` 与 `ExposedDropdownMenuBox` 从 1.5.0 的 stable 退回 **`@ExperimentalMaterial3Api`** → 组件内一行 `@OptIn` 隔离（AppDialog 子任务 8；Select 已决定不用 ExposedDropdownMenuBox，无影响）；② `TooltipBox` / `PlainTooltip` / `ModalBottomSheet` 两版都是实验态且**签名逐字相同**，`TooltipScope` 在 1.4.0 已存在；③ `SegmentedButton` 系、`Switch`/`Checkbox`/`RadioButton` + 16 槽位 colors、foundation `TextFieldState` API 全部 stable；④ `material3-window-size-class` 1.4.0 存在，`NonPopup` 的 Compact 分支不受影响。**结论：不改任何架构决策。** research §B3「TooltipBox 1.5.0 新签名」表述不准确，以本行为准 |
| 月历 | 自建 `CalendarPanel` | M3 `DatePicker` | 周起始日不可指定（locale 决定）；蓝本「周一起始」是硬契约 |
| Select | 单一路径（`NonPopup` + `SearchableList`，`searchable` 只控搜索框） | 蓝本双路径（Radix 原生 / 自研 searchable） | M3 `ExposedDropdownMenu` 不支持弹层内嵌输入框，与 Radix 同病；合并减少一半维护面 |
| Toast | 自建堆叠 | `SnackbarHost` | 单条排队无堆叠；Short=4000ms≠3.5s；点击关闭需自加 |
| 弹层 | `NonPopup` 统一 WindowSizeClass 分支 | 4 组件各写 if/else | 小屏 sheet 在 Compose 无开箱机制，集中一次 |
| Tooltip | M3 `TooltipBox`（`@OptIn` 实验注解包在组件内） | 自建 `Popup` | 换皮能力够（`PlainTooltip` 全参数），定位 / 越界收拢是官方行为；实验注解不传染调用方 |
| tokens 模块 | `kotlin("jvm")` + 自定义 `NonColor(ULong)` + `non-ui` 一行 `toComposeColor()` 桥接 | `com.android.library`；或依赖 `ui-graphics` | 后者只发 stubs 无 JVM 实现（已核实 .module）；守卫测试不起 Robolectric |`Color(value)` 字面量全仓只在一处 |
| 字体 | `FontFamily.Default`（系统中文回退） | 内置 PingFang / 思源 | 不增加 aar 体积；Android 无 PingFang |
| 图标 | SVG `d` 字符串 → `addPathNodes()` | XML VectorDrawable 资源 | 纯 Kotlin 无 res 依赖；`vectorResource` 需要 `R` 和 Android 模块 |

---

## 8. 兼容性与回滚

- **消费方接入**：`implementation("com.non.ui:non-ui:0.1.0")`（transitive 带 tokens + icons）；`NonTheme(mode) { ... }` 包裹根；可选 `non-ui-markdown`。
- **M3 版本**：库编译 against BOM **2026.06.01**（m3 1.4.0 / ui 1.11.4）；宿主若有更低版本会 Gradle 冲突——README 写明「宿主 BOM ≥ 2026.06.01 或排除库传递依赖」。**升级到 2026.12.00+ 需要连 AGP 9.x 一起迁**，是独立的后续任务。
- **实验 API**：`TooltipBox` 实验注解变动风险 → 子任务内用 `@OptIn` 隔离 + 一条 Robolectric 测试锁定行为，M3 升级时该测试先红。
- **回滚粒度**：每组件一文件一样式对象，单独组件可整体删除不影响其他（无跨组件状态耦合；仅 DataTable → Table / Pagination / EmptyState、DateTimePicker → CalendarPanel、ThemeToggle → IconButton 有编译依赖，子任务排序保证被依赖者先做）。
- **`TextFieldState` API 风险**：foundation `BasicTextField(state)` 需 foundation ≥ 1.4（2024 起）；宿主 BOM 过旧会 Gradle 冲突 → `api(platform(bom))` 让解析期直接报错而非运行时崩。

---

## 9. 子任务地图（父任务 `implement.md` 据此排序）

| # | 子任务 | 模块 | 依赖 | 产出 |
|---|---|---|---|---|
| 1 | 工程脚手架 + SDK 安装 + spec 骨架 | 全部 | — | 4 模块 + sample-app 空壳可构建；版本目录；ktlint / detekt；Robolectric 冒烟测试；`publishToMavenLocal` 跑通；`spec/{android,tokens,components,markdown}/index.md` 骨架；Git init |
| 2 | 令牌系统 + `NonTheme` | tokens, non-ui/theme | 1 | `NonColors` / `NonRadius` / `NonTypography` / `NonThemeMode` / `NonTheme` / `toM3()`；守卫测试 5 条 |
| 3 | 图标 37 个 | icons | 2 | `ImageVector` × 37 + `NonIcons` 列表 |
| 4 | 公共件 `NonPopup` / `NonPickerTrigger` / `SearchableList` / `Labels` | non-ui/internal | 2 | internal 件 + Robolectric 契约 |
| 5 | 工具函数 `DateUtils` / `DiffLines` / `ChatStreamReducer` | non-ui/utils, chat | 1（只需工程） | 纯函数 + 58 条测试平移 |
| 6 | 基础展示：Button · IconButton · Badge · Dot · StatusDot · Banner · InlineCode · Card 套件 · NavItem · EmptyState · PageHeader · FormField | non-ui/components | 2, 3 | 12 低难度件 + 样式对象 + 契约测试 |
| 7 | 表单基座：Input · Textarea · Switch · Checkbox · RadioGroup · Tooltip | non-ui/components | 6 | 6 件 |
| 8 | 浮层：AppDialog · `NonConfirmHost` · `NonToastHost` | non-ui/components | 4, 7 | 3 件 |
| 9 | 选择器：Select · MultiSelect · Tabs 套件 | non-ui/components | 4, 7 | 3 件 |
| 10 | 日期：DatePicker · CalendarPanel · DateTimePicker | non-ui/components | 5, 9 | 3 件（月历自建） |
| 11 | 精度输入：MoneyInput · QuantityInput | non-ui/components | 7 | 2 件 |
| 12 | 数据表格：Table 套件 · Pagination · DataTable · FilterBar | non-ui/components | 9 | 4 件 |
| 13 | 版式交互：Disclosure · ThemeToggle · JsonView · SplitPane · DiffView | non-ui/components | 5, 6 | 5 件 |
| 14 | 聊天：ChatComposer · `rememberStickToBottom` | non-ui/components | 7, 13 | 2 件 |
| 15 | Markdown | markdown | 6, 8 | `Markdown` + `MarkwonTheme` |
| 16 | 文档与收口：llms.txt 全量索引 + 双向锁 · README · CHANGELOG · sample-app 补齐全部 demo · `00-bootstrap-guidelines` 规范回填 | 全部 | 1–15 | 父任务最终集成评审 |

**排序原则**：被依赖者先做（2 → 3 → 6 → 7 → 9 → 10）；纯函数（5）无 UI 依赖可随时插入；高难度件（10 / 13 / 14 / 15）各自独立，互不阻塞。
**子任务粒度**：上表 16 个；每个子任务 PRD 里列出所含组件的蓝本 `*.test.tsx` 契约清单（从 `high-difficulty-components.md` / 蓝本测试文件直接引用）作为验收标准。
