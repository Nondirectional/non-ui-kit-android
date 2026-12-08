# 子任务 3：图标 37 个 ImageVector

> 父任务：`.trellis/tasks/12-08-non-ui-kit`，design §4.8（图标）/ §5.3（守卫）。
> 依赖：子任务 2（已归档：三条守卫测试已生效，扫描范围含本模块）。
> 蓝本源（只读，勿改）：`/home/non/Projects/non-ui-kit-react/src/icons.tsx`。

## Goal

蓝本 37 个线性图标 1:1 迁为 `non-ui-icons` 的 `ImageVector`（一文件一图标 + `Icons.kt` 聚合列表），
并把颜色守卫白名单扩到 icons 模块（`Color.Black` 是 ImageVector 构建期的 stroke 占位，真实颜色由渲染层 tint 覆盖）。

## Requirements

### R1 图标文件（37 个，一文件一图标）

- 路径 `non-ui-icons/src/main/kotlin/com/non/ui/icons/Icon<Name>.kt`，蓝本 `export const Icon<Name>` ↔ Kotlin 顶层 `val Icon<Name>: ImageVector by lazy { ... }`。名字 1:1，37 个名单（照蓝本导出顺序）：
  `IconBoard` `IconUsers` `IconInbox` `IconFeedback` `IconMessage` `IconChart` `IconDeploy` `IconPipeline` `IconChat` `IconPlus` `IconX` `IconSliders` `IconDept` `IconUser` `IconSun` `IconMoon` `IconMonitor` `IconCheck` `IconChevronLeft` `IconChevronDown` `IconCalendar` `IconChevronRight` `IconKey` `IconLogout` `IconMore` `IconBell` `IconDownload` `IconSparkle` `IconBook` `IconClock` `IconShield` `IconInfo` `IconAlertTriangle` `IconBrain` `IconArrowUp` `IconStop` `IconFileText`
- Builder 模板（每文件同构，参数来自蓝本 `icon()` 包装器 icons.tsx:22-33）：

```kotlin
ImageVector.Builder(
    defaultWidth = 16.dp, defaultHeight = 16.dp,
    viewportWidth = 16f, viewportHeight = 16f,
).apply {
    addPath(
        pathNodes = addPathNodes("<蓝本 SVG d 字符串逐字>"),
        fill = null,
        stroke = SolidColor(Color.Black),      // 占位：真实颜色由 Icon(tint=…) 渲染层覆盖
        strokeLineWidth = 1.4f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}.build()
```

- SVG `d` 字符串从蓝本**逐字**贴（`addPathNodes` 是 `androidx.compose.ui.graphics.vector` 内置解析器，支持标准 SVG path 语法：相对指令、隐式连续坐标、多段 M）。
- 蓝本图标含多条 `<path>` 的（如 IconBoard）→ 多次 `addPath`，保持蓝本内顺序。
- KDoc 中文一句话语义；文件头一行注释写明「stroke 用 Color.Black 占位，tint 由调用方 `Icon(imageVector, tint = …)` 覆盖（默认 LocalContentColor）」。

### R2 Icons.kt 聚合

- `non-ui-icons/src/main/kotlin/com/non/ui/icons/Icons.kt`：`val NonIcons: List<ImageVector>` = 37 个 val 按名字字典序；KDoc 说明用途（sample-app 展示 + 测试遍历 + llms 索引）。

### R3 守卫白名单（本任务唯一允许改的既有文件）

- `non-ui-tokens/src/test/kotlin/com/non/ui/tokens/SourceGuard.kt`：**颜色守卫**加路径白名单 `non-ui-icons/src/main/kotlin/com/non/ui/icons/`（整目录）。理由写进注释：ImageVector 构建期需要具体 Brush，`Color.Black` 只是占位，渲染层 tint 覆盖；蓝本 `stroke="currentColor"` 在 Compose 无等价物。
- **暗色守卫 / M3 守卫不豁免 icons**（icons 代码本来就不含这两类违规）。
- 白名单实现沿用文件里「相对路径匹配」的既有模式（子任务 2 建立），不要退回文件名匹配。
- 改完 `:non-ui-tokens:test` 三守卫 + 各自的「故意违规」自证用例必须仍全绿；若自证用例恰好写在白名单目录内，把自证违规文件挪到白名单外的临时路径再断言。

### R4 测试（`non-ui-icons/src/test/kotlin/com/non/ui/icons/`）

- `IconsContractTest`（纯 JVM，Android 库模块的 unit test 可用真实 Compose 类）：
  - `NonIcons.size == 37`；测试内直接 import 37 个 val 组成 expected 列表，断言集合相等且无重复；
  - 每个 vector：`viewportWidth == 16f && viewportHeight == 16f`、`defaultWidth == 16.dp && defaultHeight == 16.dp`；
  - 每个 vector 的每条 path：`strokeLineWidth == 1.4f`、`fill == null`、`stroke is SolidColor`（经 `vector.root` 的 paths 访问；若 `VectorPath` 不公开这些字段 → **降级**：测试读自身源码文件正则断言每个 `Icon*.kt` 含 `strokeLineWidth = 1.4f` / `fill = null` / `viewportWidth = 16f`，并在回报写明走了降级）。
- `IconsRenderSmokeTest`（Robolectric；模块 `testOptions` 与测试依赖子任务 1 已备齐，android-all-36 已在 `~/.m2` 缓存）：
  - `setContent { NonIcons.forEach { Icon(it, contentDescription = null) } }` 渲染不崩；
  - 装饰性：`onAllNodesWithContentDescription` 使用任何字符串匹配数为 0；
  - 统一 `androidx.compose.ui.test.junit4.v2.createComposeRule()`（spec/android/testing.md 约定）。
- `d` 字符串数据**不做自动快照锁**（37 条手抄成本高且脆）——正确性由 reviewer 对照蓝本抽查 ≥ 5 个（含多 path 图标 2 个），worker 无需为此写测试，但回报里要列出多 path 图标清单。

### R5 detekt 命名

- 顶层 PascalCase val（`val IconCheck`）若被 detekt `PropertyNaming` 标红：在 `config/detekt/detekt.yml` 加**窄**豁免（`PropertyNaming` 对 `**/com/non/ui/icons/**` excludes），并在回报记录。**不得改名躲**——与蓝本名字 1:1 是硬契约（蓝本消费方以 `IconBoard` 等名字引用）。

## Acceptance Criteria

- [x] **AC1** `./gradlew :non-ui-icons:test` 全绿。
- [x] **AC2** `./gradlew :non-ui-tokens:test` 全绿（颜色守卫对 icons 豁免生效；暗色/M3 守卫对 icons 仍生效不误报）。
- [x] **AC3** `./gradlew build ktlintCheck detekt` 全库绿。
- [x] **AC4** `NonIcons` 37 个无重复，名字与蓝本 37 导出 1:1。
- [x] **AC5** `publishToMavenLocal` 后 `~/.m2/repository/com/non/ui/non-ui-icons/0.1.0/` 的 aar 内 classes.jar 含 37 个 `Icon*.class` + `IconsKt.class`。
- [x] **AC6** KDoc 全覆盖 + 每文件头 tint 占位注释。
- [x] **AC7** worker 回报：白名单 diff 摘要、结构断言走 API 还是降级、detekt 是否加豁免、多 path 图标清单、与 PRD 的全部偏差。

## 实际偏差（2026-12-08 收口）

- Builder 实参名是 `pathData`（PRD 模板写 `pathNodes`，Compose 1.11.4 实名）。
- 蓝本 15 个图标含 24 个 rect/circle 节点（无 d 字符串）→ 几何等价转 path 圆弧/矩形；reviewer 全量复算坐标一致。
- **IconMore / IconStop 蓝本是实心**（fill="currentColor" stroke="none"）：worker 按 PRD 硬契约强制描边是视觉偏差，主会话裁决改回实心（`fill = SolidColor(Color.Black), stroke = null`）；契约测试改双模式断言，`FILLED_ICONS = {IconMore, IconStop}` 两层锁定。
- **IconDownload 蓝本 d 坐标本就越界**（24 系贴 16 viewport，React 侧同样被裁剪）→ bug-for-bug 逐字保留，蓝本固有 quirk。
- Robolectric 冒烟用模块内自建最小 `Icon` helper（模块无 material3 依赖且 PRD 禁改构建文件），真实走 rememberVectorPainter 绘制。
- detekt `PropertyNaming` 未触发（PascalCase val 未标红），R5 豁免未加、`config/detekt/detekt.yml` 未动。
- AC3 收口时全库 `build ktlintCheck detekt` 已绿（worker 期间的全库失败是并行任务时序假象）。
- reviewer 全量（非抽样）核对 37 个 d 字符串零偏差；自证用例证明白名单只放行 icons 目录。

## Out of Scope

- `llms.txt` 图标区块登记——**主会话收口时统一登记**（三个并行子任务不并发写 llms.txt）。
- sample-app demo、`Icon()` 包装组件（组件层后续任务的事）。
- 蓝本 icons.tsx 的 `cn('inline-block align-[-0.125em]')` 基线语义（Compose 基线处理不同，由消费方 Modifier 决定）。
- 蓝本 `size` 参数（Compose 侧 `Icon(modifier = Modifier.size(x.dp))` 由消费方控制，ImageVector 的 defaultWidth 只是默认）。

## 已知风险

| 风险 | 应对 |
|---|---|
| detekt `PropertyNaming` 标 PascalCase val | R5 窄豁免，不改名 |
| `addPathNodes` 对个别语法解析失败 | 记录该图标 + 手写 `PathNode` 列表逐条对照，回报列明 |
| 并行子任务占用 Gradle 锁 | 轮询耐心放大（见派发纪律），不做任何「锁超时」误判 |
| 纯 JVM 测试里 Compose 类可用性 | Android 库模块 unit test 拿真实 AAR classes，不是 stubs（子任务 2 已在 non-ui 模块验证同机制）；若意外报 `NoSuchMethodError`，把结构断言挪进 Robolectric 测试类 |

## 派发纪律

- **禁止嵌套派发**：不要调用 acp_delegate / trellis_subagent 再派子代理，全部工作由你自己完成。
- **不 git commit**（主会话统一提交）。
- 任何 `./gradlew` 一律 `nohup ./gradlew … > /tmp/st3-*.log 2>&1 &` 后台 + 轮询（`grep -E "BUILD (SUCCESSFUL|FAILED)"`），**轮询上限 15 分钟**再判卡死（并行子任务可能持 Gradle 锁）。
- 不动 `llms.txt` / README / CHANGELOG / journal / 他人模块文件（唯一例外：R3 的 SourceGuard.kt、R5 的 detekt.yml）。本任务**不需要**改 `gradle/libs.versions.toml` 或任何 build.gradle.kts；若认为需要，停下写进回报而不是自己改。
- 新代码被三条守卫扫：除 R3 白名单说明的 `Color.Black` 占位外，零 `Color(0x…)` / 零 `isSystemInDarkTheme` / 零 `MaterialTheme.colorScheme`。
