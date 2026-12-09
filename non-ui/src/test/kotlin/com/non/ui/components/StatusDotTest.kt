package com.non.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 蓝本 `StatusDot.test.tsx`（4 条）逐条平移 + R2 状态色表完整性守卫（1 条）。
 *
 * | 蓝本 `it(...)` 描述 | 本类方法 | 备注 |
 * |---|---|---|
 * | on：实心 success 圆点，aria-hidden | onUsesSolidSuccessCircle | 类串 → 样式字段 + 8dp 几何 |
 * | off：实心中性灰圆点 | offUsesSolidFgSubtleCircle | 类串 → 样式字段 |
 * | unknown：空心圆（描边透底，与 off 实心灰形态可区分） | unknownIsHollowWithFgSubtleBorder | 类串 → 「无填充 + 1dp 描边」字段组合 |
 * | sr-only 文案对屏幕阅读器可读（状态不单靠颜色/形态传达） | labelIsReadableButNotVisibleText | 无障碍名可查，无可见文本节点 |
 * | （R2 守卫，非蓝本条目） | stateTableColorsAreAllTokens | design §5.3 第 5 条 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StatusDotTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun onUsesSolidSuccessCircle() {
        val style = StatusDotStyles.resolve(StatusDotState.On, lightColors)
        assertEquals(lightColors.success.toComposeColor(), style.container)
        assertNull(style.border)

        setDot { StatusDot(state = StatusDotState.On, label = "可连通") }
        val node = rule.onNodeWithContentDescription("可连通")
        node.assertWidthIsEqualTo(8.dp)
        node.assertHeightIsEqualTo(8.dp)
    }

    @Test
    fun offUsesSolidFgSubtleCircle() {
        val style = StatusDotStyles.resolve(StatusDotState.Off, lightColors)
        assertEquals(lightColors.fgSubtle.toComposeColor(), style.container)
        assertNull(style.border)
    }

    @Test
    fun unknownIsHollowWithFgSubtleBorder() {
        val style = StatusDotStyles.resolve(StatusDotState.Unknown, lightColors)
        // 空心：无填充 + 1dp fgSubtle 描边（与 off 的实心灰在任意主题下都可区分）。
        assertNull(style.container)
        assertEquals(lightColors.fgSubtle.toComposeColor(), style.border)
        assertEquals(1.dp, style.borderWidth)
    }

    @Test
    fun labelIsReadableButNotVisibleText() {
        setDot { StatusDot(state = StatusDotState.On, label = "可连通") }
        rule.onNodeWithContentDescription("可连通").assertExists()
        // 蓝本 sr-only：文案不进入可见文本。
        rule.onNodeWithText("可连通").assertDoesNotExist()
    }

    @Test
    fun stateTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokenColors = palette.toColorSet()
            StatusDotState.entries.forEach { state ->
                val style = StatusDotStyles.resolve(state, palette)
                val used = listOfNotNull(style.container, style.border)
                assertTrue(tokenColors.containsAll(used), "StatusDot 状态色表出现非令牌颜色：$state → $used")
            }
        }
    }

    private fun setDot(content: @Composable () -> Unit) {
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
