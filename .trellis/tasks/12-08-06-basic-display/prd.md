# 子任务 6：基础展示 12 件（双 worker 并行）

> 父任务：`.trellis/tasks/12-08-non-ui-kit`，design §3.1（纯受控）/ §3.2（样式对象）/ §3.4（无障碍）/ §4.1–§4.3（逐件基座）/ §5.3（样式表完整性守卫，本任务**首次落地**）。
> 依赖：子任务 2（LocalNonColors）、3（icons）已归档；守卫测试已生效并扫描本模块。
> 蓝本源（只读）：`/home/non/Projects/non-ui-kit-react/src/components/ui/{Button,IconButton,Badge,Dot,StatusDot,Banner,InlineCode,Card,NavItem,EmptyState,PageHeader,FormField}.tsx` + 同名 `.test.tsx`。
> 调研补充：父任务 `research/react-blueprint-inventory.md`（12 件的 API/测试摘要）。

## Goal

12 个低难度组件迁为 `non-ui/src/main/kotlin/com/non/ui/components/` 下的 **D8 样式对象范式首批实现**：
`XxxStyle` data class + `XxxStyles.resolve()` 纯函数查表 + 组件只消费样式；配套**样式表完整性测试**（全组合颜色 ∈ NonColors 22 字段，design §5.3 第 5 条守卫首次落地）。
**两个 worker 并行**，文件域互斥（见「分工」）。

## 分工（并行，文件域互斥，谁都不许碰对方的组件文件）

| Worker | 组件（各建 `components/` 下同名 .kt + 测试） | 蓝本测试条数 |
|---|---|---|
| **A（按钮/徽记/横幅）** | Button · IconButton · Badge · Dot · StatusDot · Banner | 16+8+5+2+4+4 = **39** |
| **B（容器/版式）** | InlineCode · Card 套件（6 件同文件）· NavItem · EmptyState · PageHeader · FormField | 2+6+4+5+4+5 = **26** |

## Requirements（两组共同遵守）

### R1 通用签名纪律（design §3.1 / §3.2）

- **modifier 位置**：必填参数在前，`modifier: Modifier = Modifier` 紧随其后，其余默认值参数在后；组件内部 `modifier.then(内部样式)`（先外部后内部）。
- **纯受控**：无业务状态；`onClick` / 回调即时派发；组件内部零 `rememberSaveable`（本组 12 件均无内部状态）。
- **样式对象**：有变体的组件定义 `enum XxxVariant` + `data class XxxStyle(...)` + `object XxxStyles { fun resolve(variant..., c: NonColors): XxxStyle }`——`resolve` 是**纯函数、非 @Composable**，`when` 一次只取一条；样式字段全部是 Compose 类型（Color/Dp/Shape/TextStyle/PaddingValues），不暴露 token 名。
- **组件内取色**：只 `LocalNonColors.current`（零 `MaterialTheme.colorScheme`，守卫盯）；圆角走 `LocalNonRadius`；字体走 `LocalNonTypography`。
- 变体/尺寸枚举命名与蓝本字面量对应（蓝本 kebab-case → Kotlin PascalCase，如 `danger-text` → `DangerText`），KDoc 注明对应关系。

### R2 样式表完整性守卫（本任务新落地，design §5.3 第 5 条）

每个**有 `XxxStyles.resolve` 的组件**，在其测试类里加一条「全组合颜色 ∈ NonColors」断言。helper **各自内联**（两 worker 不共享文件）：

```kotlin
private fun NonColors.toColorSet(): Set<Color> = setOf(
    bg.toComposeColor(), sidebar.toComposeColor(), surface.toComposeColor(), surfaceHover.toComposeColor(),
    border.toComposeColor(), borderStrong.toComposeColor(),
    fg.toComposeColor(), fgMuted.toComposeColor(), fgSubtle.toComposeColor(),
    accent.toComposeColor(), accentFg.toComposeColor(), accentSoft.toComposeColor(),
    codeBg.toComposeColor(), codeFg.toComposeColor(),
    danger.toComposeColor(), dangerFg.toComposeColor(), dangerSoft.toComposeColor(),
    success.toComposeColor(), successSoft.toComposeColor(),
    warning.toComposeColor(), warningSoft.toComposeColor(), overlay.toComposeColor(),
)
```

断言：枚举 `XxxVariant` 全组合 `resolve(...)`，把返回 `XxxStyle` 里的**每个 Color 字段**收集进集合，`assertTrue(colorSet.containsAll(collected))`。
- A 组必须覆盖：ButtonStyles（5×2 全组合）、BadgeStyles、BannerStyles（tone 表）、StatusDot 状态色表。
- B 组必须覆盖：CardStyles（2 变体）、NavItemStyles（active 两态）。InlineCode / EmptyState / PageHeader / FormField 无变体查表，不强制。

### R3 测试（蓝本逐条平移 + Robolectric 契约）

- 每个组件的蓝本 `*.test.tsx` **逐条**翻译为 `XxxTest.kt`（`non-ui/src/test/kotlin/com/non/ui/components/`），断言语义对准蓝本期望；测试类文件头注释列「蓝本 it 描述 → Kotlin 方法名」映射表。
- Robolectric 照 `spec/android/testing.md`：`junit4.v2.createComposeRule()` + `@Config(sdk = [36])`，用 `NonTheme(mode = Light)` 包裹内容。
- 个别蓝本条目依赖 DOM 概念无法直译（如 FormField 的 htmlFor 关联、Button 的 className 追加）→ 改写为 Compose 等价断言，并在映射表标注「改写 + 理由」。

### R4 KDoc 即文档

每个公开 composable / 样式类 / 枚举带中文 KDoc：一句定位 + 参数语义 + 蓝本行号锚点（file:line）。

## 逐件契约（蓝本行为是唯一事实；签名是 Kotlin 侧定稿方向，与蓝本冲突时以蓝本为准并回报）

### Worker A

1. **Button**（蓝本 79 行，16 条）：`Button(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, variant: ButtonVariant = Secondary, size: ButtonSize = Md, enabled: Boolean = true, loading: Boolean = false)`；`ButtonStyle(container, content, border, shape, padding, textStyle, minHeight)` + `ButtonStyles.resolve(variant, size, c)`（5 变体 × 2 尺寸查表，对照蓝本 VARIANT_CLASSES）；`loading` → 内联 `CircularProgressIndicator` 14dp + 视觉禁用，蓝本 loading 语义照原文。
2. **IconButton**（58 行，8 条）：`IconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)`——**contentDescription 必填**（无障碍名，design §4.1）；尺寸/变体对照蓝本 props。**tooltip 参数不实现**（Tooltip 属子任务 7，Out of Scope，回报注明蓝本有此参数）。
3. **Badge**（50 行，5 条）：`Badge(text: String, modifier: Modifier = Modifier, variant: BadgeVariant = Default, dot: Boolean = false)`；5 变体查表；`dot` 是装饰性 → `clearAndSetSemantics { }`（aria-hidden 对应）。
4. **Dot**（15 行，2 条）：`Dot(label: String, ...)`——蓝本 15 行原文为准（色 + sr-only label 组合），label 走 `contentDescription`，点体装饰性。
5. **StatusDot**（32 行，4 条）：`StatusDot(state: StatusDotState, label: String, ...)`；`StatusDotState` 照蓝本 type；state→色查表纳入 R2 完整性断言；`label` 是 sr-only 文案 → `contentDescription`（无障碍不单靠颜色，design §3.4）。
6. **Banner**（39 行，4 条）：`Banner(modifier: Modifier = Modifier, tone: BannerTone = Info, content: @Composable RowScope.() -> Unit)`；`TONE_META` 查表（soft 底 + 同语义字色 + 前置图标，info 中性）；前置图标用 icons 模块现成 `IconInfo` / `IconAlertTriangle`（danger 图标对照蓝本选型）；Warning/Danger → `semantics { liveRegion = LiveRegionMode.Assertive }`（蓝本 role=alert 对应）。

### Worker B

7. **InlineCode**（23 行，2 条）：`InlineCode(text: String, modifier: Modifier = Modifier)`——`accentSoft` 底 + `accent` 字 + mono + `radius.sm`，对照蓝本类串。
8. **Card 套件**（87 行，6 条，**六件同文件 `Card.kt`**）：`Card(modifier, variant: CardVariant = Default, content: @Composable ColumnScope.() -> Unit)` + `CardHeader / CardTitle / CardDescription / CardContent / CardFooter` 薄壳；`CardVariant { Default, Highlight }`，Highlight = accent 左边框（蓝本类串为准）；`CardStyles.resolve` 纳入 R2。
9. **NavItem**（39 行，4 条）：`NavItem(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false, enabled: Boolean = true)`；`active` → `semantics { selected = true }`（aria-current=page 对应）；active/inactive 两态色表纳入 R2。
10. **EmptyState**（36 行，5 条）：`EmptyState(title: String, modifier: Modifier = Modifier, description: String? = null, icon: ImageVector? = null, action: (@Composable () -> Unit)? = null)`。
11. **PageHeader**（30 行，4 条）：`PageHeader(title: String, modifier: Modifier = Modifier, description: String? = null, actions: (@Composable RowScope.() -> Unit)? = null)`。
12. **FormField**（53 行，5 条）：`FormField(label: String, modifier: Modifier = Modifier, required: Boolean = false, error: String? = null, hint: String? = null, content: @Composable () -> Unit)`；label `fgMuted` 小字 + 必填红星 `danger`；`error` 存在时**取代** hint 展示且 `liveRegion = Assertive`（role=alert 对应）；**htmlFor 不迁**（Compose 无 htmlFor 机制，无障碍关联由控件自身 contentDescription 承担——对应测试条目改写注明）。

## Acceptance Criteria

- [x] **AC1** A 组 39 条蓝本测试逐条翻译全绿（映射表进回报，改写条目注明理由）。
- [x] **AC2** B 组 26 条同上。
- [x] **AC3** `./gradlew build ktlintCheck detekt` 全库绿（并行 worker 可能持锁，轮询耐心）。
- [x] **AC4** `:non-ui-tokens:test` 三守卫全绿（新组件零颜色字面量 / 零暗色分支 / 零 colorScheme）。
- [x] **AC5** R2 样式表完整性测试落地：A 覆盖 Button/Badge/Banner/StatusDot，B 覆盖 Card/NavItem。
- [x] **AC6** KDoc 中文全覆盖 + 蓝本 file:line 锚点；modifier 参数位置纪律全组一致。
- [x] **AC7** `llms.txt` **不动**（主会话收口统一登记 12 件）。
- [x] **AC8** worker 回报：逐条测试映射表、签名终稿、样式表字段清单、与蓝本的全部偏差（IconButton tooltip / FormField htmlFor 两处已预授权，另发现的一并报）。

## 实际偏差（2026-12-08 收口）

- **30 分钟看门狗杀了两轮**：双 worker 产出已 95% 完成（12 源码 + 77 测试全绿）后死于收尾静态检查；`resumeFrom` 续跑修完静态 + 补回报，主会话收尾。**教训进 spec**：行长 ≤120 字符（detekt 查、ktlint 不查，KDoc 中文映射表是重灾区）。
- 蓝本实数是 **40+26=66 条 it**（PRD 表按 Badge 5 条计 39——`it.each` 拆 6 条，口径差已在测试头注明）；Kotlin 侧 45+32=77 条，含 12 条 R2 完整性守卫（IconButton 与四个无变体件按 R2 总则超额覆盖）。
- **主会话裁决（reviewer 提出的灰色点全部定案）**：① spinner 保留 indeterminate 进度语义（蓝本 aria-hidden）是有意偏差——loading 态读屏可感知，track 透明化对齐蓝本单环；② Dot/StatusDot 的 clearAndSetSemantics 保留（蓝本组件不透传 props，clear 是忠实等价）；③ ghost/danger-text 统一 disabled alpha 0.5（无障碍一致性优先，KDoc 注明）。
- **样式可见性约定**（llms 登记口径）：有变体组件的 Style/Styles 公开（Button/IconButton/Badge/StatusDot/Banner/Card/NavItem），无变体件 internal（InlineCode/EmptyState/PageHeader/FormField）。
- **未迁项**（KDoc 逐处注明）：IconButton tooltip（子任务 7）；FormField htmlFor（Compose 无机制）；NavItem focus-visible 焦点环、PageHeader flex-wrap、CardHeader gap-3 保底间距（平台边界）；Button/IconButton focus 环缺口全组性记录，留待后续统一焦点策略任务。
- **reviewer 应修全落地**：NavItem 禁用态 alpha 顺序 bug（background 前）；Button spinner trackColor；ButtonTest it14/it16 断言补强（单行上界证据 + fillMaxWidth 实宽）；InlineCodeTest 补 Dark 套；Banner BODY_GAP 与 Card gap-3 注释如实化。
- InlineCode 配色契约与蓝本不符处以蓝本为准（surfaceHover 底 + fg 字色，PRD 初稿写 accentSoft/accent 是笔误）；Banner danger 前置图标蓝本实为 IconX（worker 正确对照蓝本而非 PRD 清单）。
- Banner content 槽为 ColumnScope（蓝本块级容器，PRD 初稿写 RowScope 是错的）。

## Out of Scope

- `llms.txt` / README / CHANGELOG / journal / spec / 任何 build 文件与版本目录（不需要新依赖；若认为需要，停下回报）。
- `non-ui` 的 theme/ internal/ utils/ chat/ 目录与 `non-ui-icons`、`non-ui-tokens` 模块（归已完成子任务或并行 worker 管）。
- IconButton 的 `tooltip` 参数（子任务 7，Tooltip 组件落地时补）。
- 对方 worker 的组件文件（分工表为硬边界）。

## 已知风险

| 风险 | 应对 |
|---|---|
| detekt `LongMethod`（60 行）/ `LongParameterList` | 组件拆小函数；签名参数多时 `@Suppress("LongParameterList")`（NonPickerTrigger 先例） |
| 蓝本条目依赖 DOM 概念（htmlFor / className 追加 / CSS 类断言） | 改写为语义树等价断言，映射表标注 |
| Robolectric 下 `CircularProgressIndicator` 渲染 | 无风险（纯 Compose 件）；loading 断言用语义树「spinner 节点存在」或 `onNodeWithContentDescription`，以蓝本测试意图为准 |
| 并行 Gradle 锁 | nohup + 轮询上限 15 分钟 |
| Banner 前置图标选型 | icons 模块 37 个里选最贴近蓝本的（IconInfo / IconAlertTriangle 已存在），回报注明 |

## 派发纪律

- **禁止嵌套派发**：不要调用 acp_delegate / trellis_subagent 再派子代理，全部工作由你自己完成。
- **不 git commit**（主会话统一提交）。
- 任何 `./gradlew` 一律 `nohup … > /tmp/st6{a,b}-*.log 2>&1 &` 后台 + 轮询（`grep -E "BUILD (SUCCESSFUL|FAILED)"`），**轮询上限 15 分钟**（并行 worker 可能持 Gradle 锁）。
- 只写分工表里你名下的组件文件与其测试；`components/` 下其他文件是并行 worker 的产出，**不要读后改、不要顺手修**。
- 新代码被三条守卫扫：零 `Color(0x…)` / 零 `isSystemInDarkTheme` / 零 `MaterialTheme.colorScheme`。
