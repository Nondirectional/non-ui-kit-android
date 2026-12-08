# 子任务 2：令牌系统 + NonTheme

> 父任务：`.trellis/tasks/12-08-non-ui-kit`（design.md §2 令牌系统 / §2.2 主题双轨 / §3.2 样式对象 / §5.3 守卫测试）。
> 依赖：子任务 1（已归档，工程可构建）。
> 这是**全库纪律的地基**：22 色令牌是唯一允许出现颜色字面量的地方，守卫测试从本任务开始生效。

## Goal

把蓝本 `tokens.css` 的 22 个语义色 + 3 圆角迁为纯 Kotlin 令牌模块，提供 `NonTheme(mode)` 三态主题入口与 `LocalNonColors` 唯一取色源，并建立 5 条守卫测试中的 3 条（颜色字面量禁令 / 零暗色分支 / 禁 `MaterialTheme.colorScheme`）。

## Requirements

### R1 `non-ui-tokens` 模块（纯 JVM，零 Compose 依赖）

**文件与签名**（design §2.1）：

```kotlin
package com.non.ui.tokens

/** ARGB 打包的 ULong，与 Compose Color 同格式：(a<<56)|(r<<48)|(g<<40)|(b<<32)。 */
@JvmInline value class NonColor(val value: ULong) {
    companion object {
        fun argb(alpha: Int, red: Int, green: Int, blue: Int): NonColor
        fun rgb(red: Int, green: Int, blue: Int): NonColor = argb(0xFF, red, green, blue)
    }
}

/** 22 字段，顺序与命名严格按下表（蓝本 tokens.css:26-75 逐行对应，kebab → camelCase）。 */
data class NonColors(val bg: NonColor, val sidebar: NonColor, val surface: NonColor, val surfaceHover: NonColor, /* ... 22 个 */)

object NonLightColors { operator fun invoke(): NonColors }   // tokens.css:26-51
object NonDarkColors  { operator fun invoke(): NonColors }   // tokens.css:53-75

data class NonRadius(val sm: Float = 6f, val md: Float = 8f, val lg: Float = 12f)   // tokens.css:109-112，单位 dp
enum class NonThemeMode { Light, Dark, System }
```

**22 色取值表**（已从 `tokens.css` 提取并换算为 ARGB；`rgba(r,g,b,a)` 的 alpha 字节 = `round(a × 255)`，**直接用下表的 ULong，不要自己再算**）：

| # | 字段 | light (ULong) | dark (ULong) | 备注 |
|---|---|---|---|---|
| 1 | `bg` | `0xFFF9FAFB` | `0xFF0A0B0D` | |
| 2 | `sidebar` | `0xFFF3F4F6` | `0xFF0D0E11` | |
| 3 | `surface` | `0xFFFFFFFF` | `0xFF101114` | |
| 4 | `surfaceHover` | `0x0A000000` | `0x0BFFFFFF` | rgba α=0.04→0x0A / 0.045→0x0B |
| 5 | `border` | `0xFFE5E7EB` | `0x12FFFFFF` | dark α=0.07→0x12 |
| 6 | `borderStrong` | `0xFFD1D5DC` | `0x1FFFFFFF` | dark α=0.12→0x1F |
| 7 | `fg` | `0xFF101828` | `0xFFE8EAEC` | |
| 8 | `fgMuted` | `0xFF4A5565` | `0xFF9DA1A8` | |
| 9 | `fgSubtle` | `0xFF99A1AF` | `0xFF62666E` | |
| 10 | `accent` | `0xFF863BFF` | `0xFFA06FFF` | 品牌紫 |
| 11 | `accentFg` | `0xFFFFFFFF` | `0xFF1A1030` | |
| 12 | `accentSoft` | `0x1A863BFF` | `0x29A06FFF` | light α=0.10→0x1A；dark α=0.16→0x29 |
| 13 | `codeBg` | `0xFF0D1117` | `0xFF0D1117` | **明暗同值** |
| 14 | `codeFg` | `0xFFC9D1D9` | `0xFFC9D1D9` | **明暗同值** |
| 15 | `danger` | `0xFFE7000B` | `0xFFE5655E` | |
| 16 | `dangerFg` | `0xFFFFFFFF` | `0xFFFFFFFF` | **明暗同值** |
| 17 | `dangerSoft` | `0x1AE7000B` | `0x24E5655E` | light α=0.10→0x1A；dark α=0.14→0x24 |
| 18 | `success` | `0xFF009966` | `0xFF4CC38A` | |
| 19 | `successSoft` | `0x1A009966` | `0x244CC38A` | 同上 |
| 20 | `warning` | `0xFFE17100` | `0xFFE0A83E` | |
| 21 | `warningSoft` | `0x1AE17100` | `0x24E0A83E` | 同上 |
| 22 | `overlay` | `0x4D000000` | `0x99000000` | light α=0.3→0x4D；dark α=0.6→0x99 |

> alpha 换算核对：0.04×255=10.2→0x0A；0.045×255=11.5→0x0B；0.07×255=17.85→0x12；0.12×255=30.6→0x1F；0.10×255=25.5→0x1A；0.16×255=40.8→0x29；0.14×255=35.7→0x24；0.3×255=76.5→0x4D；0.6×255=153→0x99。

**规则**：
- 颜色字面量（`0xFF......UL`）**只允许出现在 `NonLightColors.kt` / `NonDarkColors.kt` 两个文件**；其他文件只用 `NonColors` 字段。
- 删除 `non-ui-tokens/src/main/kotlin/com/non/ui/tokens/Placeholder.kt`。
- KDoc 中文，每个字段注释语义（照蓝本 tokens.css 行内注释：如 `codeBg` 「Markdown 代码块固定暗底（github-dark）：亮/暗同值」）。

### R2 `non-ui/theme` 包（design §2.2）

```kotlin
package com.non.ui.theme

/** 全仓库唯一出现 Color(value) 字面量桥接的地方。 */
fun NonColor.toComposeColor(): Color = Color(value)

data class NonTypography(val sans: TextStyle, val mono: TextStyle)
// sans = TextStyle(fontFamily = FontFamily.Default)；mono = TextStyle(fontFamily = FontFamily.Monospace)

val LocalNonColors = staticCompositionLocalOf<NonColors> { error("NonTheme 未提供：请在根部包裹 NonTheme(mode) { }") }
val LocalNonRadius = staticCompositionLocalOf { NonRadius() }
val LocalNonTypography = staticCompositionLocalOf { NonTypography() }

/** 一次性、单向、有损映射：只用于喂底层 M3 组件，不反向暴露。 */
fun NonColors.toM3(): ColorScheme

@Composable
fun NonTheme(mode: NonThemeMode = NonThemeMode.System, content: @Composable () -> Unit)
```

**`toM3()` 映射表**（必须全部来自 `NonColors` 字段，不得引入新字面量）：

| ColorScheme 字段 | ← NonColors | ColorScheme 字段 | ← NonColors |
|---|---|---|---|
| `primary` | `accent` | `onPrimary` | `accentFg` |
| `primaryContainer` | `accentSoft` | `onPrimaryContainer` | `accent` |
| `secondary` | `fgMuted` | `onSecondary` | `bg` |
| `secondaryContainer` | `surfaceHover` | `onSecondaryContainer` | `fg` |
| `tertiary` | `warning` | `onTertiary` | `bg` |
| `tertiaryContainer` | `warningSoft` | `onTertiaryContainer` | `warning` |
| `error` | `danger` | `onError` | `dangerFg` |
| `errorContainer` | `dangerSoft` | `onErrorContainer` | `danger` |
| `background` | `bg` | `onBackground` | `fg` |
| `surface` | `surface` | `onSurface` | `fg` |
| `surfaceVariant` | `sidebar` | `onSurfaceVariant` | `fgMuted` |
| `outline` | `borderStrong` | `outlineVariant` | `border` |
| `inverseSurface` | `fg` | `inverseOnSurface` | `bg` |
| `inversePrimary` | `accent` | `scrim` | `overlay` |
| `surfaceTint` | `accent` | `surfaceBright` / `surfaceDim` / `surfaceContainer*` | `surface` / `sidebar`（按明暗合理性分配） |
| `surfaceContainerLowest` | `surface` | `surfaceContainerLow` | `sidebar` |
| `surfaceContainer` | `sidebar` | `surfaceContainerHigh` | `sidebar` |
| `surfaceContainerHighest` | `sidebar` | `surfaceContainerLow` | `sidebar` |

> 1.4.0 的 `lightColorScheme()` / `darkColorScheme()` 全部 46 个参数都有默认值，**只覆盖上表列出的字段**即可；未列出的（`primaryFixed*` / `tertiaryFixed*` 等）保持默认。用 `if (isDark) darkColorScheme(...) else lightColorScheme(...)`——`isDark` 作为 `toM3(isDark: Boolean)` 参数传入，**不要在 toM3 里判断主题**。

**`NonTheme` 行为**：
- `Light` → `NonLightColors()`；`Dark` → `NonDarkColors()`；`System` → `if (isSystemInDarkTheme()) NonDarkColors() else NonLightColors()`。**`isSystemInDarkTheme()` 只允许出现在 `NonTheme.kt` 这一个文件**。
- 内部：`CompositionLocalProvider(LocalNonColors provides colors, LocalNonRadius provides NonRadius(), LocalNonTypography provides NonTypography(), LocalContentColor provides colors.fg.toComposeColor()) { MaterialTheme(colorScheme = colors.toM3(dark), content = content) }`。
- 不做持久化（D8c）。

删除 `non-ui/src/main/kotlin/com/non/ui/Placeholder.kt`。

### R3 守卫测试（design §5.3，本任务建 3 条，纯 JVM）

放在 **`non-ui-tokens/src/test/kotlin/com/non/ui/tokens/`**（它要扫 `non-ui` 源码，用相对路径 `../non-ui/src/main`——Gradle 测试工作目录是模块目录，用 `File("../non-ui/src/main/kotlin")`，不存在则 `assumeTrue` 跳过并打印警告）：

| 测试 | 做法 |
|---|---|
| `ColorLiteralGuardTest` | 递归扫 `../non-ui/src/main/**/*.kt`，正则 `Color\(0x[0-9A-Fa-f]+|Color\.(Red\|Green\|Blue\|Black\|White\|Gray\|Yellow\|Cyan\|Magenta)\b` 命中即 fail；**白名单**：`theme/NonColorExt.kt`（含 `Color(value)` 但不匹配 `0x` 字面量，自然通过）。同时扫本模块 `src/main`，白名单 `NonLightColors.kt` / `NonDarkColors.kt` |
| `DarkBranchGuardTest` | 扫 `../non-ui/src/main/**/*.kt`，`isSystemInDarkTheme` **只允许在** `theme/NonTheme.kt`；其他文件出现 `isSystemInDarkTheme\|NonThemeMode\.Dark\|NonThemeMode\.Light` 即 fail（`NonThemeMode` 枚举定义本身在 tokens 模块，不在扫描范围） |
| `MaterialThemeGuardTest` | 扫 `../non-ui/src/main/**/*.kt`，`MaterialTheme\.colorScheme` 出现即 fail（**白名单**：`theme/NonTheme.kt` 内部调 `MaterialTheme(colorScheme = …)` 是构造不是读 `.colorScheme`，正则不命中，无需白名单） |

另加 2 条**令牌一致性测试**（`NonColorsTest.kt`，本模块）：
- ① `NonLightColors()` / `NonDarkColors()` 各 22 字段与上表逐字段 `assertEquals`（锁死取值，防手抄错）。
- ② 用反射（`NonColors::class.memberProperties`）断言字段名集合 == 上表 22 个 camelCase 名；`codeBg` / `codeFg` / `dangerFg` 明暗相等。

### R4 Robolectric 契约测试（`non-ui/src/test/kotlin/com/non/ui/theme/NonThemeTest.kt`）

- `NonTheme(Light) { captured = LocalNonColors.current }` → `captured == NonLightColors()`。
- `NonTheme(Dark) { … }` → `captured == NonDarkColors()`。
- `NonTheme(Light) { Text("x", color = LocalNonColors.current.accent.toComposeColor()) }` 渲染不崩（桥接可用）。
- 无 `NonTheme` 包裹时读 `LocalNonColors.current` 抛 `IllegalStateException`（用 `assertFailsWith` 包 `setContent` 外层——注意 Compose 测试规则下异常会从 `setContent` 抛出）。

### R5 llms.txt 起步

仓库根新建 `llms.txt`（design §6）：引言（定位 + D1–D9 纪律摘要，每条一行）+ 「主题与令牌」区块登记：`non-ui-tokens/.../NonColor.kt`、`NonColors.kt`、`NonLightColors.kt`、`NonDarkColors.kt`、`NonRadius.kt`、`NonThemeMode.kt`、`non-ui/.../theme/NonTheme.kt`、`LocalNonColors.kt`、`NonColorExt.kt`、`toM3.kt`。每条「相对路径链接 + 一句话 API 摘要」。
**双向锁测试本任务不建**（子任务 16 收口时建全量锁；届时组件多了才有意义），但 llms.txt 从现在起必须随手更新——子任务 6 开始的 PRD 会检查。

## Acceptance Criteria

- [x] **AC1** `./gradlew :non-ui-tokens:test` 全绿，含 `NonColorsTest`（取值 + 字段名）+ `ColorLiteralGuardTest` + `DarkBranchGuardTest` + `MaterialThemeGuardTest` + 原有 `SmokeTest`。
- [x] **AC2** `./gradlew :non-ui:testDebugUnitTest` 全绿，含 `NonThemeTest` 4 条 + 原有 `RobolectricSmokeTest`。
- [x] **AC3** `NonColors` 恰好 22 个 `NonColor` 字段；`grep -rn "0x[0-9A-Fa-f]\{6,10\}u\?l\?" non-ui-tokens/src/main non-ui/src/main` 只命中 `NonLightColors.kt` / `NonDarkColors.kt`。
- [x] **AC4** `grep -rn "isSystemInDarkTheme" non-ui/src/main` 只命中 `theme/NonTheme.kt`；`grep -rn "MaterialTheme.colorScheme" non-ui/src/main` 为空。
- [x] **AC5** `./gradlew build ktlintCheck detekt` 全绿零告警。
- [x] **AC6** `publishToMavenLocal` 后 `~/.m2/.../non-ui-tokens/0.1.0/non-ui-tokens-0.1.0.jar` 含 `com/non/ui/tokens/{NonColor,NonColors,NonRadius,NonThemeMode,NonLightColors,NonDarkColors}.class`；`non-ui-0.1.0.aar` 含 `com/non/ui/theme/*`。
- [x] **AC7** `llms.txt` 存在，含引言 + 「主题与令牌」区块，所有相对链接指向真实文件（`for f in $(grep -oE '\]\([^)]+\.kt\)' llms.txt | sed 's/](\(.*\))/\1/'); do test -f "$f" || echo "DEAD: $f"; done` 零输出）。
- [x] **AC8** 守卫测试有**至少一条「故意违规 → 测试红」的自证**：在测试里用临时目录写一个含 `Color(0xFF000000)` 的 `.kt` 字符串，调用扫描函数，断言它报违规（证明守卫不是空转）。
- [x] **AC9** worker 回报：实际文件清单、守卫测试各自扫了多少文件、`toM3()` 实际覆盖的 ColorScheme 字段数、与 PRD 的偏差。

## 实际偏差（2026-12-08 收口）

- **PRD 表的 ULong 是 32 位 ARGB，Compose `Color(ULong)` 要求 ARGB 在高 32 位**——worker 发现并加 `NonColor.argb(ULong)` 工厂做 `shl 32`；design §2.1 已同步。主会话补了「ULong 打包格式硬锁」测试锁住位布局。
- 守卫扫描范围从 `non-ui` 扩到 `non-ui` / `non-ui-icons` / `non-ui-markdown` 三模块（父任务 AC5 ① 要求，PRD 漏写）；白名单按相对路径而非文件名；找不到根目录时默认 fail（`-Dnon.ui.guard.skip=true` 才跳过），不再静默跳过。
- 颜色守卫正则扩展：补 `Color(1f, 1f, 1f)` / `Color(red = …)` / `android.graphics.Color.*`；暗色守卫补 `NonDarkColors()` / `NonLightColors()`；M3 守卫补 `LocalColorScheme.current`。
- 文件名：`LocalNon.kt` / `ToM3.kt`（PRD 写 `LocalNonColors.kt` / `toM3.kt`），llms 指向真实文件。
- `toM3()` 覆盖 36 槽位（1.4.0 有 48，PRD 写 46 笔误）。
- `.editorconfig`：`ktlint_code_style` 改为有效的 `ktlint_official`（子任务 1 遗留的无效值），加 `ktlint_function_naming_ignore_when_annotated_with = Composable`；`detekt.yml` 加 `FunctionNaming.ignoreAnnotated: [Composable]`——后续 38 个 `@Composable` 不用逐个 `@Suppress`。
- `non-ui/build.gradle.kts` 加 `testImplementation(libs.kotlin.test)`（Float 绝对误差断言）。
- `non-ui-tokens/build.gradle.kts` 加 `testImplementation(kotlin("reflect"))`（字段名反射锁）。

## Out of Scope

- `NonTypography().toM3()` 的 M3 Typography 映射（字体走 `FontFamily.Default`，M3 默认 Typography 不改——子任务 6 若发现需要再补）。
- `XxxStyles.resolve()` 样式对象（子任务 6 起）。
- llms 双向锁测试（子任务 16）。
- 任何组件。

## 已知风险

| 风险 | 应对 |
|---|---|
| 守卫测试跨模块扫源码的路径（`../non-ui/src/main`）在 Gradle 工作目录下可能不对 | 测试里用 `File("src/../..")` 相对推算 + `assumeTrue(file.exists())`，并在 CI 命令里显式 `-Dnon.ui.root=<repoRoot>` 兜底 |
| `staticCompositionLocalOf` 默认值抛异常 vs `compositionLocalOf` | 用 `staticCompositionLocalOf { error(...) }`（design §2.2），读不到就是用法错误，早崩 |
| 1.4.0 `ColorScheme` 的 `surfaceBright` / `surfaceDim` / `surfaceContainer*` 字段名 | 以 IDE 补全为准；若 1.4.0 无某字段，跳过并在回报里写明 |
| Robolectric 下 `isSystemInDarkTheme()` 默认值 | 用 `@Config(qualifiers = "night")` / `"notnight"` 控制；本任务 `NonTheme(System)` 不做断言（只断 Light/Dark） |

## 派发纪律（从子任务 1 学到）

- 首次 `./gradlew :non-ui:testDebugUnitTest` 已有 android-all 缓存，不会再长下载；但任何 gradle 命令仍用 `nohup … &` + 轮询日志，不要阻塞等。
- 不 commit（主会话做）。
