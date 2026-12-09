# 样式对象范式

> 依据：子任务 6 首批 12 件落地 + reviewer 双半区评审。

## XxxStyle / XxxStyles 数据类与查表实现

```kotlin
enum class ButtonVariant { Primary, Secondary, Ghost, DangerText, DangerSolid }

data class ButtonStyle(
    val container: Color?,          // null = 无底色（ghost）
    val content: Color,
    val border: BorderStroke?,      // null = 无描边
    val shape: Shape,
    val padding: PaddingValues,
    val textStyle: TextStyle,        // 只带字号/字重，颜色单独放 content 字段
    val minHeight: Dp,
    val hoverContainer: Color?,     // hover 态色（蓝本 hover:bg-* 的承载）
    val hoverContent: Color?,
)

object ButtonStyles {
    fun resolve(
        variant: ButtonVariant,
        size: ButtonSize,
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): ButtonStyle   // 纯函数、非 @Composable；when 一次只取一条
}
```

- **resolve 是纯函数**：带默认值的 radius/typography 参数不破坏纯度（组件传 Local 值、测试用默认值断言）；后续组件照抄此形状。
- **hover 色进样式表**（hoverContainer/hoverContent 字段），组件内 `collectIsHoveredAsState` 消费；不要在组件里散写 hover 分支。
- **可见性约定**：有变体组件的 Style/Styles 公开（design §3.2 模式，llms.txt 登记时含它们）；无变体件的样式表 internal（InlineCode/EmptyState/PageHeader/FormField 先例）。
- **modifier 位置**：必填参数在前 → `modifier: Modifier = Modifier` 紧随 → 其余默认值参数；内部 `modifier.then(内部样式)`。

## 完整性守卫（design §5.3 第 5 条，子任务 6 落地）

每个有 `resolve` 的组件，测试里断言「全组合 × 明暗两套，样式对象的每个 Color 字段 ∈ NonColors 22 色」：

```kotlin
private fun NonColors.toColorSet(): Set<Color> = setOf(
    bg.toComposeColor(), sidebar.toComposeColor(), /* …22 个字段硬列，不用反射 */ …
)

@Test
fun styleTableColorsAreAllTokens() {
    ButtonVariant.entries.forEach { variant ->
        ButtonSize.entries.forEach { size ->
            val style = ButtonStyles.resolve(variant, size, NonLightColors())
            val used = listOfNotNull(style.container, style.content, style.hoverContainer, style.hoverContent)
            assertTrue("Button 样式出现非令牌颜色", NonLightColors().toColorSet().containsAll(used))
        }
    }
}
```

- **22 色硬列不用反射**：字段增删时编译期强引导更新（忘了改测试会漏，但守卫本身防塞私藏颜色）。
- `containsAll(used)` 方向别反写；**每个** Color 字段都要收集（含 hover 与边框 brush 里的色）。
- 新组件一律照抄：变体枚举全组合 × `NonLightColors()` + `NonDarkColors()` 双套。

## 已知边界（评审拍板记录）

- **spinner 可读**：Button loading 的 CircularProgressIndicator 保留 indeterminate 进度语义（蓝本 aria-hidden 是有意偏差，loading 态读屏可感知更优）；`trackColor` 透明化对齐蓝本单环——写法 `colors.fgSubtle.toComposeColor().copy(alpha = 0f)`（**不能写 `Color.Transparent`**，颜色守卫连注释一起扫）。
- **Dot/StatusDot 用 clearAndSetSemantics**：蓝本组件不透传 props，clear 恰是忠实等价；会吞调用方 modifier 里的语义——蓝本本来就不接受外部语义。
- **几何断言**：`getUnclippedBoundsInRoot()` 的字段是 Dp 且**没有 height/width 属性**——用 `bounds.bottom - bounds.top`；一个 test 方法只能 `setContent` 一次（组合里多放节点，别二次 setButton）。
- **行长**：detekt MaxLineLength=120（ktlint 不查），KDoc 中文映射表行是重灾区——写映射表时主动折行。
- **焦点环缺口**：Button/IconButton/NavItem 均未实现蓝本 `focus-visible:ring-2 ring-accent-soft`（Compose 无 focus-visible 等价）；键盘焦点反馈留待统一焦点策略任务。
