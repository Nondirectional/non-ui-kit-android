package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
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
 * FormField 的 Robolectric 契约：蓝本 `FormField.test.tsx` 5 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | label 与 htmlFor 关联控件 | [labelAndControlStayAssociated] | **改写**：Compose 无 htmlFor，关联由控件的 contentDescription 承担 |
 * | required 追加红色星号 | [requiredAppendsDangerStar] | 类串 → 星号文案 + danger 色 |
 * | error 优先于 hint，role=alert | [errorReplacesHintAndIsLiveRegion] | role=alert → `liveRegion = Assertive` |
 * | 无 error 时展示 hint | [hintShownWhenNoError] | 类串 → 字号 / 颜色 + 无 liveRegion |
 * | className 追加不丢基础类 | [externalModifierAppliesOnTopOfBaseSpacing] | 改写：className → modifier |
 * | ——（守卫，无蓝本对应） | [allColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FormFieldTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun labelAndControlStayAssociated() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                FormField(label = "名称") {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .semantics { contentDescription = "名称输入框" },
                    )
                }
            }
        }
        rule.onNodeWithText("名称").assertExists()
        // 子控件自己的无障碍名必须原样保留（FormField 不 mergeDescendants，不吞语义）
        rule.onNodeWithContentDescription("名称输入框").assertExists()
        // space-y-1：标签与控件之间固定 4dp
        assertEquals(
            4f,
            rule.onNodeWithContentDescription("名称输入框").topDp() - rule.onNodeWithText("名称").bottomDp(),
            TOLERANCE,
            "标签 / 控件间距 space-y-1",
        )
    }

    @Test
    fun requiredAppendsDangerStar() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                FormField(label = "编码", required = true) {
                    Text("控件")
                }
            }
        }
        rule.onNodeWithText("*").assertExists()
        assertEquals(
            lightColors.danger.toComposeColor(),
            rule.onNodeWithText("*").textStyle().color,
            "必填星号 text-danger",
        )
    }

    @Test
    fun errorReplacesHintAndIsLiveRegion() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                FormField(label = "金额", error = "金额不能为空", hint = "最多两位小数") {
                    Text("控件")
                }
            }
        }
        rule
            .onNodeWithText("金额不能为空")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        rule.onAllNodesWithText("最多两位小数").assertCountEquals(0)
        assertEquals(
            lightColors.danger.toComposeColor(),
            rule.onNodeWithText("金额不能为空").textStyle().color,
            "错误文案 text-danger",
        )
    }

    @Test
    fun hintShownWhenNoError() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                FormField(label = "金额", hint = "最多两位小数") {
                    Text("控件")
                }
            }
        }
        val hintStyle = rule.onNodeWithText("最多两位小数").textStyle()
        assertEquals(12.sp, hintStyle.fontSize, "text-xs")
        assertEquals(lightColors.fgSubtle.toComposeColor(), hintStyle.color, "text-fg-subtle")
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).assertCountEquals(0)
    }

    @Test
    fun externalModifierAppliesOnTopOfBaseSpacing() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                FormField(label = "x", modifier = Modifier.padding(start = 8.dp)) {
                    Text("控件")
                }
            }
        }
        assertEquals(8f, rule.onNodeWithText("x").leftDp(), TOLERANCE, "追加布局类生效")
        assertEquals(
            4f,
            rule.onNodeWithText("控件").topDp() - rule.onNodeWithText("x").bottomDp(),
            TOLERANCE,
            "基础间距 space-y-1 保留",
        )
    }

    @Test
    fun allColorsComeFromTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { colors ->
            val style = FormFieldStyles.resolve(colors, NonTypography())
            val collected =
                setOf(style.labelColor, style.requiredMarkColor, style.errorColor, style.hintColor)
            assertTrue("FormField 取色必须 ∈ NonColors：$collected", colors.toColorSet().containsAll(collected))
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
