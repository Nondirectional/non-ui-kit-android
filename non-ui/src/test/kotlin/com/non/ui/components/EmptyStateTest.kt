package com.non.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconChat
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
 * EmptyState 的 Robolectric 契约：蓝本 `EmptyState.test.tsx` 5 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | 渲染标题；无描述/动作时不渲染它们 | [rendersTitleOnly] | 直译 |
 * | 渲染描述与动作槽 | [rendersDescriptionAndAction] | 类串 → 字号 / 字重 / 颜色断言 |
 * | 自定义 icon 覆盖默认 IconInbox | [iconSlotIsFixedSize] | 改写：ImageVector 是装饰性绘制、
 *   不进语义树，改为断言图标槽尺寸与版式不变；本条无法区分自定义与默认图标
 *   （语义树对装饰性 ImageVector 不可区分），仅验证槽位存在与版式 |
 * | className 追加不丢基础类，原生属性透传 | [externalModifierAppliesOnTopOfBasePadding] | 改写：className → modifier |
 * | 暗色容器下类串与亮色逐字一致（无 dark: 分支） | [styleStructureIdenticalInDarkMode] | 改写：类串相同 → 样式结构字段相同 |
 * | ——（守卫，无蓝本对应） | [allColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmptyStateTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun rendersTitleOnly() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                EmptyState(title = "暂无数据")
            }
        }
        rule.onNodeWithText("暂无数据").assertIsDisplayed()
        rule.onAllNodesWithText("描述", substring = true).assertCountEquals(0)
    }

    @Test
    fun rendersDescriptionAndAction() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                EmptyState(
                    title = "暂无商品",
                    description = "先创建商品再回来",
                    action = { Text("新建", Modifier.clickable { }) },
                )
            }
        }
        val titleStyle = rule.onNodeWithText("暂无商品").textStyle()
        assertEquals(14.sp, titleStyle.fontSize, "text-sm")
        assertEquals(FontWeight.Medium, titleStyle.fontWeight, "font-medium")
        assertEquals(lightColors.fg.toComposeColor(), titleStyle.color, "text-fg")

        val descriptionStyle = rule.onNodeWithText("先创建商品再回来").textStyle()
        assertEquals(12.sp, descriptionStyle.fontSize, "text-xs")
        assertEquals(lightColors.fgMuted.toComposeColor(), descriptionStyle.color, "text-fg-muted")

        rule.onNodeWithText("新建").assertIsDisplayed()
    }

    @Test
    fun iconSlotIsFixedSize() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                EmptyState(title = "空", icon = IconChat)
            }
        }
        // 标题顶部 = py-12 (48dp) + 图标 28dp + gap-2 (8dp) = 84dp：
        // 图标是装饰性 ImageVector（无语义节点，无法按 testid 查找），故用图标槽占位高度证明它渲染了且尺寸固定
        assertEquals(84f, rule.onNodeWithText("空").topDp(), TOLERANCE, "图标槽 28dp 存在且版式不随图形变化")
        assertEquals(28.dp, EmptyStateStyles.resolve(lightColors, NonTypography()).iconSize, "蓝本 size={28}")
    }

    @Test
    fun externalModifierAppliesOnTopOfBasePadding() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                EmptyState(title = "空", modifier = Modifier.padding(top = 16.dp))
            }
        }
        // 外部 16dp + 基础 py-12 48dp + 图标 28dp + gap 8dp：两段内距都保留
        assertEquals(100f, rule.onNodeWithText("空").topDp(), TOLERANCE, "追加布局类不丢基础类")
    }

    @Test
    fun styleStructureIdenticalInDarkMode() {
        val light = EmptyStateStyles.resolve(NonLightColors(), NonTypography())
        val dark = EmptyStateStyles.resolve(NonDarkColors(), NonTypography())
        assertEquals(light.gap, dark.gap, "间距不随主题分支")
        assertEquals(light.iconSize, dark.iconSize, "图标槽不随主题分支")
        assertEquals(light.containerPadding, dark.containerPadding, "内距不随主题分支")
        assertEquals(light.descriptionMaxWidth, dark.descriptionMaxWidth, "限宽不随主题分支")
        assertEquals(light.actionTopPadding, dark.actionTopPadding, "动作槽间距不随主题分支")
        assertEquals(light.titleStyle, dark.titleStyle, "字号字重不随主题分支")
        assertEquals(light.descriptionStyle, dark.descriptionStyle, "字号字重不随主题分支")
        assertEquals(NonDarkColors().fg.toComposeColor(), dark.titleColor, "暗色取暗色令牌")
    }

    @Test
    fun allColorsComeFromTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { colors ->
            val style = EmptyStateStyles.resolve(colors, NonTypography())
            val collected = setOf(style.iconTint, style.titleColor, style.descriptionColor)
            assertTrue("EmptyState 取色必须 ∈ NonColors：$collected", colors.toColorSet().containsAll(collected))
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

/** 节点上边缘在根坐标系里的位置（dp）。 */
private fun SemanticsNodeInteraction.topDp(): Float = getUnclippedBoundsInRoot().top.value

/** 从语义树的文字布局结果里取出实际生效的 TextStyle（断言字号 / 字重 / 颜色的唯一途径）。 */
private fun SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
}
