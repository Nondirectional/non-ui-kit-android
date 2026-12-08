# 令牌命名与打包格式

> 依据：子任务 2（12-08-02-tokens）实现与 reviewer 字节码级核实。蓝本来源：`../non-ui-kit-react/src/tokens.css:26-75`。

## `NonColor`：与 Compose `Color` 同格式的 ULong

```kotlin
@JvmInline value class NonColor(val value: ULong) {
    companion object {
        fun argb(argb: ULong): NonColor = NonColor(argb shl 32)   // 令牌文件用这个：NonColor.argb(0xFFF9FAFBUL)
        fun argb(alpha: Int, red: Int, green: Int, blue: Int): NonColor  // 分量工厂，0..255 校验
        fun rgb(red: Int, green: Int, blue: Int): NonColor       // alpha = 0xFF
    }
}
```

**位布局**：`value` 的高 32 位是 `a<<24 | r<<16 | g<<8 | b`，低 32 位必须是 0（Compose `Color` 把低 6 位读成 colorSpace id，`ColorSpaces[value and 63]`）。

> **Gotcha（子任务 2 实证）**：直接把 32 位 ARGB 当 `ULong` 传给 `Color(value)` 会抛 `ArrayIndexOutOfBoundsException: Index 63`——低位 `0xFF…FF & 63 = 63` 被当成 colorSpace 索引。令牌文件**必须**写 `NonColor.argb(0xAARRGGBBUL)`，不要 `NonColor(0xAARRGGBBUL)`。
>
> 位布局由 `NonColorsTest.ULong 打包格式硬锁` 守住（不经过生产工厂，直接断言 `value == 0xFF863BFF00000000UL`）；桥接结果由 `NonThemeTest.tokenBridgeRendersTextWithExactColor` 守住（断言 `alpha/red/green/blue` 四分量）。

**桥接**：`non-ui/.../theme/NonColorExt.kt` 的 `fun NonColor.toComposeColor(): Color = Color(value)` 是全仓唯一 `Color(value)` 出现处。组件只写 `colors.accent.toComposeColor()`，不碰 `NonColor.value`。

## 22 色命名（kebab → camelCase，顺序与 tokens.css 一致）

| # | 字段 | 蓝本 | 语义 |
|---|---|---|---|
| 1 | `bg` | `--bg` | 页面底 |
| 2 | `sidebar` | `--sidebar` | 侧栏 / 控件内凹底 |
| 3 | `surface` | `--surface` | 卡片 / 面板底 |
| 4 | `surfaceHover` | `--surface-hover` | 悬停层 / soft 中性底（半透明） |
| 5 | `border` | `--border` | 常规描边 |
| 6 | `borderStrong` | `--border-strong` | 输入框描边 |
| 7 | `fg` | `--fg` | 主文字 |
| 8 | `fgMuted` | `--fg-muted` | 次要文字 |
| 9 | `fgSubtle` | `--fg-subtle` | 占位 / 弱提示 |
| 10 | `accent` | `--accent` | 品牌紫 / 选中 |
| 11 | `accentFg` | `--accent-fg` | accent 上的文字 |
| 12 | `accentSoft` | `--accent-soft` | accent 淡底 / 焦点环（半透明） |
| 13 | `codeBg` | `--code-bg` | 代码块固定暗底（github-dark），**明暗同值** |
| 14 | `codeFg` | `--code-fg` | 代码前景，**明暗同值** |
| 15 | `danger` | `--danger` | 危险 |
| 16 | `dangerFg` | `--danger-fg` | danger 上的文字，**明暗同值** |
| 17 | `dangerSoft` | `--danger-soft` | danger 淡底（半透明） |
| 18 | `success` | `--success` | 成功 |
| 19 | `successSoft` | `--success-soft` | success 淡底 |
| 20 | `warning` | `--warning` | 警告 |
| 21 | `warningSoft` | `--warning-soft` | warning 淡底 |
| 22 | `overlay` | `--overlay` | 对话框遮罩（半透明黑） |

- 三个「明暗同值」由 `NonColorsTest.代码块与危险前景色明暗同值` 守住。
- 字段名与顺序由 `NonColorsTest.字段集合与顺序严格等于 22 个语义名`（反射 `primaryConstructor.parameters`）守住——**不要增删字段或改顺序**，要加颜色走「新子任务 + 改 PRD 表 + 改本表 + 改测试」。
- `--*-soft` 的 alpha：light 0.10 → `0x1A`；dark 0.14 → `0x24` / 0.16 → `0x29`。字节 = `round(a × 255)`，PRD 表已算好，直接抄。

## 颜色字面量禁令（守卫 `ColorLiteralGuardTest`）

**组件与 internal 代码只允许两个文件写颜色字面量**：`non-ui-tokens/.../NonLightColors.kt` / `NonDarkColors.kt`。

**例外（子任务 3 起）**：`non-ui-icons/src/main/kotlin/com/non/ui/icons/` 整目录豁免颜色守卫——ImageVector 构建期需要具体 Brush，`Color.Black` 只是占位（35 个图标 stroke 占位 / IconMore·IconStop 蓝本实心形态用 fill 占位），真实颜色由渲染层 `Icon(imageVector, tint = …)` 覆盖。暗色守卫 / M3 守卫**不豁免** icons。白名单按相对路径前缀对三个扫描根全局生效——不要在 non-ui / non-ui-markdown 里建 `com/non/ui/icons/` 子目录，否则会被静默豁免。

守卫正则（`non-ui-tokens/src/test/.../SourceGuard.kt`）命中以下任一即红：
- `Color(0x…)` / `Color(1f, 0.5f, 0f)` / `Color(red = …)`——Compose 的三种字面量写法
- `Color.Red` / `.White` / `.Black` / `.Transparent` 等常量
- `android.graphics.Color.parseColor / rgb / argb / RED …`

组件里要自定义颜色 → 从 `LocalNonColors.current` 取字段，或经 `NonColor.argb(…)` 构造（它不匹配守卫正则，但也不该在组件里出现——组件只消费令牌）。

## 圆角与字体

- `NonRadius(sm = 6f, md = 8f, lg = 12f)`：单位 dp，用 `Float` 保持纯 Kotlin；组件里 `.dp` 转换。
- `NonTypography(sans, mono)` 在 `non-ui/theme`（Compose `TextStyle`）；`sans = FontFamily.Default`（系统中文回退），`mono = FontFamily.Monospace`。不内置字体文件。

## 主题映射 `toM3(isDark)`

见 `non-ui/.../theme/ToM3.kt`：36 槽位从 `NonColors` 映射，12 个 `*Fixed*` 保留 M3 默认。**只用于喂底层 M3 组件**，组件不得读 `MaterialTheme.colorScheme`（守卫 `MaterialThemeGuardTest`）。

完整映射表在 `.trellis/tasks/12-08-02-tokens/prd.md` R2。
