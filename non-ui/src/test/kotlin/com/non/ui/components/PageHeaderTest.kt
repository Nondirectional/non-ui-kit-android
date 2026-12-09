package com.non.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.NonTheme
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * PageHeader 的 Robolectric 契约：蓝本 `PageHeader.test.tsx` 4 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | 渲染标题（h1）与说明 | [rendersTitleAndDescription] | 改写：Compose 无语义 heading 层级，用字号 / 字重锁定层级 |
 * | 无说明时不渲染描述节点 | [omitsDescriptionWhenNull] | 直译 |
 * | 渲染动作槽 | [rendersActionsSlot] | 直译 + 断言贴右边缘 |
 * | className 追加不丢基础类 | [externalModifierAppliesOnTopOfLayout] | 改写：className → modifier |
 * | ——（守卫，无蓝本对应） | [allColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PageHeaderTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun rendersTitleAndDescription() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                PageHeader(title = "商品管理", description = "维护商品基础资料")
            }
        }
        val titleStyle = rule.onNodeWithText("商品管理").textStyle()
        assertEquals(18.sp, titleStyle.fontSize, "text-lg")
        assertEquals(FontWeight.SemiBold, titleStyle.fontWeight, "font-semibold")
        assertEquals(lightColors.fg.toComposeColor(), titleStyle.color, "text-fg")

        val descriptionStyle = rule.onNodeWithText("维护商品基础资料").textStyle()
        assertEquals(12.sp, descriptionStyle.fontSize, "text-xs")
        assertEquals(lightColors.fgMuted.toComposeColor(), descriptionStyle.color, "text-fg-muted")

        // mt-0.5：说明紧贴标题下方 2dp
        assertEquals(
            2f,
            rule.onNodeWithText("维护商品基础资料").topDp() - rule.onNodeWithText("商品管理").bottomDp(),
            TOLERANCE,
            "说明与标题间距 mt-0.5",
        )
    }

    @Test
    fun omitsDescriptionWhenNull() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                PageHeader(title = "商品管理")
            }
        }
        rule.onNodeWithText("商品管理").assertIsDisplayed()
        rule.onAllNodesWithText("说明", substring = true).assertCountEquals(0)
    }

    @Test
    fun rendersActionsSlot() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                PageHeader(title = "商品管理", actions = { Text("新建") })
            }
        }
        val actions = rule.onNodeWithText("新建")
        actions.assertIsDisplayed()
        // justify-between：动作区贴右边缘
        assertEquals(
            rule
                .onRoot()
                .getUnclippedBoundsInRoot()
                .right.value,
            actions.getUnclippedBoundsInRoot().right.value,
            TOLERANCE,
            "动作区两端对齐贴右",
        )
    }

    @Test
    fun externalModifierAppliesOnTopOfLayout() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                PageHeader(title = "x", modifier = Modifier.padding(start = 8.dp))
            }
        }
        assertEquals(8f, rule.onNodeWithText("x").leftDp(), TOLERANCE, "追加布局类生效")
    }

    @Test
    fun allColorsComeFromTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { colors ->
            val style = PageHeaderStyles.resolve(colors, NonTypography())
            val collected = setOf(style.titleColor, style.descriptionColor)
            assertTrue("PageHeader 取色必须 ∈ NonColors：$collected", colors.toColorSet().containsAll(collected))
        }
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

/** 节点上边缘在根坐标系里的位置（dp）。 */
private fun SemanticsNodeInteraction.topDp(): Float = getUnclippedBoundsInRoot().top.value

/** 节点下边缘在根坐标系里的位置（dp）。 */
private fun SemanticsNodeInteraction.bottomDp(): Float = getUnclippedBoundsInRoot().bottom.value

/** 从语义树的文字布局结果里取出实际生效的 TextStyle（断言字号 / 字重 / 颜色的唯一途径）。 */
private fun SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
}
