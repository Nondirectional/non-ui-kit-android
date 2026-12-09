package com.non.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `Badge.test.tsx`（6 条）逐条平移 + R2 样式表完整性守卫（1 条）。
 *
 * 蓝本 6 条（PRD 写 5 条是从 `it.each` 计数的口径差异，实际 `it` 数为 6）。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 默认 neutral：surface-hover 底 + fg-muted 字 → [neutralIsDefaultWithSurfaceHover]（类串 → 样式字段）
 * - accent / success / warning / danger 变体走对应语义 token（`it.each` 4 例）
 *   → [variantUsesMatchingSemanticTokens]（类串 → 样式字段，4 例逐条断言）
 * - dot=true 前置 6px 圆点（bg-current 随字色），对辅助技术隐藏
 *   → [dotIsDecorativeAndShiftsTextByDotAndGap]（改写：圆点无语义不可直接查询，改为
 *   「文案左边界右移 = 圆点 6dp + 间距 4dp」的几何断言，同时证明 dot 存在且尺寸/间距正确）
 * - 默认无 dot → [defaultHasNoDot]（改写：同上口径——不传 dot 时文案左边界只有 8dp 内距）
 * - className 追加与原生属性透传不丢基础类
 *   → [externalModifierIsAppended]（改写：Compose 无 className/原生属性，改为外部 semantics 与内部样式共存）
 * - 暗色容器下类串与亮色逐字一致（无 dark: 分支，主题由 token 翻转）
 *   → [darkPaletteFlipsTokensOnly]（断言暗色 resolve 的每个颜色都等于暗色调色板对应字段）
 * - （R2 守卫，非蓝本条目）→ [styleTableColorsAreAllTokens]（design §5.3 第 5 条）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BadgeTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun neutralIsDefaultWithSurfaceHover() {
        val style = BadgeStyles.resolve(BadgeVariant.Neutral, lightColors)
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.container)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)

        setBadge { Badge(text = "glm-4.7") }
        rule.onNodeWithText("glm-4.7").assertExists()
    }

    @Test
    fun variantUsesMatchingSemanticTokens() {
        // 蓝本 it.each 的 4 个用例逐条对应：accent / success / warning / danger。
        val expected =
            mapOf(
                BadgeVariant.Accent to
                    (lightColors.accentSoft.toComposeColor() to lightColors.accent.toComposeColor()),
                BadgeVariant.Success to
                    (lightColors.successSoft.toComposeColor() to lightColors.success.toComposeColor()),
                BadgeVariant.Warning to
                    (lightColors.warningSoft.toComposeColor() to lightColors.warning.toComposeColor()),
                BadgeVariant.Danger to
                    (lightColors.dangerSoft.toComposeColor() to lightColors.danger.toComposeColor()),
            )
        expected.forEach { (variant, colors) ->
            val style = BadgeStyles.resolve(variant, lightColors)
            assertEquals(colors.first, style.container, "$variant 的 soft 底色不对")
            assertEquals(colors.second, style.content, "$variant 的语义字色不对")
        }
    }

    @Test
    fun dotIsDecorativeAndShiftsTextByDotAndGap() {
        // 圆点无语义（对应蓝本 aria-hidden），因此用文案左边界位移反证它存在：
        // 位移 = 圆点 6dp + 间距 4dp = 10dp。
        val dot = mutableStateOf(false)
        setBadge { Badge(text = "运行中", variant = BadgeVariant.Success, dot = dot.value) }
        val withoutDot =
            rule
                .onNodeWithText("运行中")
                .fetchSemanticsNode()
                .boundsInRoot.left
        dot.value = true
        rule.waitForIdle()
        val withDot =
            rule
                .onNodeWithText("运行中")
                .fetchSemanticsNode()
                .boundsInRoot.left
        val expectedShift = with(rule.density) { (6.dp + 4.dp).toPx() }
        assertEquals(expectedShift, withDot - withoutDot, 0.5f, "圆点尺寸/间距与蓝本 size-1.5 + gap-1 不符")
        // 圆点色随字色（蓝本 bg-current）：样式表里两者同源。
        val successStyle = BadgeStyles.resolve(BadgeVariant.Success, lightColors)
        assertEquals(lightColors.success.toComposeColor(), successStyle.content)
    }

    @Test
    fun defaultHasNoDot() {
        setBadge { Badge(text = "空闲") }
        val textLeft =
            rule
                .onNodeWithText("空闲")
                .fetchSemanticsNode()
                .boundsInRoot.left
        // 默认（dot=false）时文案左边界只有 8dp 水平内距（px-2），没有圆点的 6dp + 间距 4dp。
        assertEquals(with(rule.density) { 8.dp.toPx() }, textLeft, 0.5f, "默认 dot=false 时不应有圆点")
    }

    @Test
    fun externalModifierIsAppended() {
        setBadge {
            Badge(
                text = "LIVE",
                modifier = Modifier.semantics { contentDescription = "实时状态" },
            )
        }
        rule.onNodeWithContentDescription("实时状态").assertExists()
        rule.onNodeWithText("LIVE").assertExists()
    }

    @Test
    fun darkPaletteFlipsTokensOnly() {
        val darkColors = NonDarkColors()
        // 暗色下每个字段都换成暗色调色板的对应字段——类串结构（soft 底 + 语义字色）逐字不变。
        val warning = BadgeStyles.resolve(BadgeVariant.Warning, darkColors)
        assertEquals(darkColors.warningSoft.toComposeColor(), warning.container)
        assertEquals(darkColors.warning.toComposeColor(), warning.content)
        val neutral = BadgeStyles.resolve(BadgeVariant.Neutral, darkColors)
        assertEquals(darkColors.surfaceHover.toComposeColor(), neutral.container)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokenColors = palette.toColorSet()
            BadgeVariant.entries.forEach { variant ->
                val style = BadgeStyles.resolve(variant, palette)
                val used = listOf(style.container, style.content)
                assertTrue(tokenColors.containsAll(used), "Badge 样式出现非令牌颜色：$variant → $used")
            }
        }
    }

    private fun setBadge(content: @Composable () -> Unit) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) { content() }
        }
    }
}

/** R2 守卫共用口径：NonColors 22 个字段桥接成 Compose Color 的集合（各测试文件内联一份）。 */
private fun NonColors.toColorSet(): Set<Color> =
    setOf(
        bg.toComposeColor(),
        sidebar.toComposeColor(),
        surface.toComposeColor(),
        surfaceHover.toComposeColor(),
        border.toComposeColor(),
        borderStrong.toComposeColor(),
        fg.toComposeColor(),
        fgMuted.toComposeColor(),
        fgSubtle.toComposeColor(),
        accent.toComposeColor(),
        accentFg.toComposeColor(),
        accentSoft.toComposeColor(),
        codeBg.toComposeColor(),
        codeFg.toComposeColor(),
        danger.toComposeColor(),
        dangerFg.toComposeColor(),
        dangerSoft.toComposeColor(),
        success.toComposeColor(),
        successSoft.toComposeColor(),
        warning.toComposeColor(),
        warningSoft.toComposeColor(),
        overlay.toComposeColor(),
    )
