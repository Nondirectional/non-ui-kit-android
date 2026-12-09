package com.non.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonRadius
import com.non.ui.tokens.NonThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * InlineCode 的 Robolectric 契约：蓝本 `InlineCode.test.tsx` 2 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | 渲染为 `code` 元素并保留内容 | [textIsRendered] | 改写：Compose 无 `tagName`，断言文本节点可显示 |
 * | 带行内 chip 的基础样式，并可追加布局类 | [chipStyleMatchesBlueprint] | 改写：类串断言换成样式表字段 + 外部 modifier 生效 |
 * | ——（守卫，无蓝本对应） | [allColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InlineCodeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun textIsRendered() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                InlineCode(text = "/remember 内容")
            }
        }
        rule.onNodeWithText("/remember 内容").assertIsDisplayed()
    }

    @Test
    fun chipStyleMatchesBlueprint() {
        val style = InlineCodeStyles.resolve(NonLightColors(), NonRadius(), NonTypography())
        // 蓝本类串：rounded-sm bg-surface-hover px-1 font-mono
        assertEquals(NonLightColors().surfaceHover.toComposeColor(), style.container, "bg-surface-hover")
        assertEquals(RoundedCornerShape(NonRadius().sm.dp), style.shape, "rounded-sm")
        assertEquals(PaddingValues(horizontal = 4.dp), style.padding, "px-1")
        assertEquals(FontFamily.Monospace, style.textStyle.fontFamily, "font-mono")
        assertEquals(NonLightColors().fg.toComposeColor(), style.content, "文字色继承 fg")

        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                InlineCode(text = "/compact", modifier = Modifier.padding(start = 8.dp))
            }
        }
        // 「可追加布局类」= 外部 modifier 生效（蓝本 className="ml-1"）
        // 文字语义节点在 Text 自身 padding 之内，所以左边缘 = 外部 8dp + 内部 px-1 的 4dp
        assertEquals(12f, rule.onNodeWithText("/compact").leftDp(), TOLERANCE, "外部 modifier 生效且内部 px-1 保留")
    }

    @Test
    fun allColorsComeFromTokens() {
        val style = InlineCodeStyles.resolve(NonLightColors(), NonRadius(), NonTypography())
        val collected = setOf(style.container, style.content)
        assertTrue("InlineCode 取色必须 ∈ NonColors：$collected", NonLightColors().toColorSet().containsAll(collected))
        val darkStyle = InlineCodeStyles.resolve(NonDarkColors(), NonRadius(), NonTypography())
        val darkCollected = setOf(darkStyle.container, darkStyle.content)
        assertTrue(
            "InlineCode 暗色取色必须 ∈ NonDarkColors：$darkCollected",
            NonDarkColors().toColorSet().containsAll(darkCollected),
        )
    }
}

private const val TOLERANCE = 0.5f

/** 与 design §5.3 一致的允许色集合：22 个令牌字段的 Compose 桥接结果。 */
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

/** 节点左边缘在根坐标系里的位置（dp）。 */
private fun SemanticsNodeInteraction.leftDp(): Float = getUnclippedBoundsInRoot().left.value

/** 从语义树的文字布局结果里取出实际生效的 TextStyle（类是断言字号 / 字重 / 颜色的唯一途径）。 */
private fun SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
}
