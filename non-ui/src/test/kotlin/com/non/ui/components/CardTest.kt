package com.non.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.NonTheme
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
import kotlin.test.assertNull

/**
 * Card 套件的 Robolectric 契约：蓝本 `Card.test.tsx` 6 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | 默认变体：rounded-md 描边 + surface 底 + 浅投影 | [defaultVariantMatchesBlueprintClasses] | 改写：类串 → 样式表字段 |
 * | highlight 变体：accent 左边框强调 | [highlightVariantAddsAccentStartBorder] | 同上 |
 * | KPI 用法：className="p-4" 追加内距，基类零冲突保留 | [externalPaddingAppliedAndBaseHasNoPadding] | 改写：className → modifier |
 * | Header 两端对齐 + 各子件自带内距 | [suiteStructureCarriesOwnPaddings] | 内距用节点位置断言；h3/p 无 Compose 等价 |
 * | className 追加透传到各子组件 | [externalModifierPassesThroughToHeader] | 改写：className → modifier |
 * | 暗色容器下类串与亮色逐字一致（无 dark: 分支） | [styleStructureIdenticalInDarkMode] | 改写：类串相同 → 样式结构字段相同（颜色本就随主题） |
 * | ——（守卫，无蓝本对应） | [allVariantColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun defaultVariantMatchesBlueprintClasses() {
        val style = CardStyles.resolve(CardVariant.Default, lightColors, NonRadius())
        assertEquals(lightColors.surface.toComposeColor(), style.container, "bg-surface")
        assertEquals(lightColors.border.toComposeColor(), style.borderColor, "border-border")
        assertEquals(1.dp, style.borderWidth, "border")
        assertEquals(RoundedCornerShape(NonRadius().md.dp), style.shape, "rounded-md")
        assertEquals(1.dp, style.shadowElevation, "shadow-sm")
        assertEquals(PaddingValues(0.dp), style.padding, "基类不带内距")
        assertNull(style.startBorderColor, "默认变体没有 border-l-accent")
    }

    @Test
    fun highlightVariantAddsAccentStartBorder() {
        val style = CardStyles.resolve(CardVariant.Highlight, lightColors, NonRadius())
        assertEquals(2.dp, style.startBorderWidth, "border-l-2")
        assertEquals(lightColors.accent.toComposeColor(), style.startBorderColor, "border-l-accent")
        assertEquals(lightColors.surface.toComposeColor(), style.container, "bg-surface 不变")
    }

    @Test
    fun externalPaddingAppliedAndBaseHasNoPadding() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Card(modifier = Modifier.padding(8.dp)) {
                    Text("1,284")
                }
            }
        }
        // 基类零内距 + 外部 8dp：文字左边缘就是 8dp；若基类自带 p-4 会变成 24dp
        assertEquals(8f, rule.onNodeWithText("1,284").leftDp(), TOLERANCE, "外部内距生效且基类零内距")
    }

    @Test
    fun suiteStructureCarriesOwnPaddings() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                KpiCard()
            }
        }
        val title = rule.onNodeWithText("请求量")
        assertEquals(16f, title.leftDp(), TOLERANCE, "CardHeader p-4")
        assertEquals(16f, title.topDp(), TOLERANCE, "CardHeader p-4")

        val titleStyle = rule.onNodeWithText("请求量").textStyle()
        assertEquals(14.sp, titleStyle.fontSize, "text-sm")
        assertEquals(FontWeight.SemiBold, titleStyle.fontWeight, "font-semibold")
        assertEquals(lightColors.fg.toComposeColor(), titleStyle.color, "text-fg")

        val description = rule.onNodeWithText("近 24 小时")
        val descriptionStyle = description.textStyle()
        assertEquals(12.sp, descriptionStyle.fontSize, "text-xs")
        assertEquals(lightColors.fgMuted.toComposeColor(), descriptionStyle.color, "text-fg-muted")

        val content = rule.onNodeWithText("1,284")
        assertEquals(16f, content.leftDp(), TOLERANCE, "CardContent p-4")
        // 头部 pb-3 (12dp) 是标题块与主体之间唯一的间距；CardContent 自己 pt-0
        assertEquals(12f, content.topDp() - description.bottomDp(), TOLERANCE, "CardHeader pb-3 + CardContent pt-0")

        val footer = rule.onNodeWithText("footer")
        assertEquals(16f, footer.leftDp(), TOLERANCE, "CardFooter p-4")
        // 主体自己的 pb-4 (16dp) 提供与底部的间距；CardFooter 自己 pt-0
        assertEquals(16f, footer.topDp() - content.bottomDp(), TOLERANCE, "CardContent p-4 + CardFooter pt-0")
    }

    @Test
    fun externalModifierPassesThroughToHeader() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Card {
                    CardHeader(modifier = Modifier.padding(start = 8.dp)) {
                        CardTitle("标题")
                    }
                }
            }
        }
        // 外部 start 8dp + 内部 p-4 16dp，两者都不丢
        assertEquals(24f, rule.onNodeWithText("标题").leftDp(), TOLERANCE, "class 追加不丢基础类")
    }

    @Test
    fun styleStructureIdenticalInDarkMode() {
        val light = CardStyles.resolve(CardVariant.Default, NonLightColors(), NonRadius())
        val dark = CardStyles.resolve(CardVariant.Default, NonDarkColors(), NonRadius())
        assertEquals(light.shape, dark.shape, "圆角不随主题分支")
        assertEquals(light.borderWidth, dark.borderWidth, "描边宽度不随主题分支")
        assertEquals(light.shadowElevation, dark.shadowElevation, "投影不随主题分支")
        assertEquals(light.padding, dark.padding, "内距不随主题分支")
        assertEquals(light.startBorderColor, dark.startBorderColor, "变体差异不随主题分支")
        assertEquals(NonDarkColors().surface.toComposeColor(), dark.container, "暗色取暗色令牌")
    }

    @Test
    fun allVariantColorsComeFromTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { colors ->
            val allowed = colors.toColorSet()
            CardVariant.entries.forEach { variant ->
                val style = CardStyles.resolve(variant, colors, NonRadius())
                val collected = listOfNotNull(style.container, style.borderColor, style.startBorderColor).toSet()
                assertTrue("CardVariant.$variant 取色必须 ∈ NonColors：$collected", allowed.containsAll(collected))
            }
        }
    }

    /** 蓝本 `Card.test.tsx:38-57` 的结构样例：Header（标题 + 描述）+ Content + Footer。 */
    @Composable
    private fun KpiCard() {
        Card {
            CardHeader {
                Column {
                    CardTitle("请求量")
                    CardDescription("近 24 小时")
                }
            }
            CardContent {
                Text("1,284")
            }
            CardFooter {
                Text("footer")
            }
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
