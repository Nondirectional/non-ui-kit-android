package com.non.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.non.ui.icons.IconChat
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
import kotlin.test.assertNull

/**
 * NavItem 的 Robolectric 契约：蓝本 `NavItem.test.tsx` 4 条逐条平移。
 *
 * | 蓝本 it 描述 | Kotlin 测试方法 | 备注 |
 * |---|---|---|
 * | 默认未选中：弱化字色 + hover 换底，无 aria-current | [inactiveUsesMutedForeground] | hover → 样式表字段 |
 * | active：accent soft 底 + accent 字色 + aria-current=page | [activeUsesAccentAndSelected] | → selected 语义 |
 * | 渲染图标槽并透传点击 | [rendersIconSlotAndForwardsClick] | data-testid 无 Compose 等价 → 用图标槽占位宽度断言 |
 * | 默认 type=button，className 追加不丢基础类 | [roleIsButtonAndExternalModifierApplies] | type=button → `Role.Button` |
 * | ——（守卫，无蓝本对应） | [allVariantColorsComeFromTokens] | design §5.3 样式表完整性 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavItemTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun inactiveUsesMutedForeground() {
        val style = NavItemStyles.resolve(active = false, lightColors, NonRadius(), NonTypography())
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content, "text-fg-muted")
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.hoverContainer, "hover:bg-surface-hover")
        assertEquals(lightColors.fg.toComposeColor(), style.hoverContent, "hover:text-fg")
        assertNull(style.container, "未选中静止态没有底色")

        var clicks = 0
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NavItem(icon = IconChat, label = "对话", onClick = { clicks++ })
            }
        }
        // 蓝本 `not.toHaveAttribute('aria-current')`：Compose 侧等价于「语义树里根本没有 selected」
        rule.onNodeWithText("对话").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
        assertEquals(
            lightColors.fgMuted.toComposeColor(),
            rule.onNodeWithText("对话", useUnmergedTree = true).textStyle().color,
            "弱化字色",
        )
        assertEquals(0, clicks, "构造时不触发点击")
    }

    @Test
    fun activeUsesAccentAndSelected() {
        val style = NavItemStyles.resolve(active = true, lightColors, NonRadius(), NonTypography())
        assertEquals(lightColors.accentSoft.toComposeColor(), style.container, "bg-accent-soft")
        assertEquals(lightColors.accent.toComposeColor(), style.content, "text-accent")

        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NavItem(icon = IconChat, label = "设置", onClick = {}, active = true)
            }
        }
        rule.onNodeWithText("设置").assertIsSelected()
        assertEquals(
            lightColors.accent.toComposeColor(),
            rule.onNodeWithText("设置", useUnmergedTree = true).textStyle().color,
            "accent 字色",
        )
    }

    @Test
    fun rendersIconSlotAndForwardsClick() {
        var clicks = 0
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NavItem(icon = IconChat, label = "笔记", onClick = { clicks++ })
            }
        }
        rule.onNodeWithText("笔记").performClick()
        assertEquals(1, clicks, "点击回调即时派发")
        // 行内距 8dp + 图标槽 16dp + 间距 8dp = 32dp：证明图标槽真的占了位
        assertEquals(32f, textLeftDp("笔记"), TOLERANCE, "图标槽 size-4 + gap-2")
    }

    @Test
    fun roleIsButtonAndExternalModifierApplies() {
        val style = NavItemStyles.resolve(active = false, lightColors, NonRadius(), NonTypography())
        assertEquals(PaddingValues(horizontal = 8.dp, vertical = 6.dp), style.padding, "基础内距 px-2 py-1.5")

        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NavItem(
                    icon = IconChat,
                    label = "记忆",
                    onClick = {},
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        rule
            .onNodeWithText("记忆")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        // 外部 8dp + 内部 8dp + 图标槽 16dp + 间距 8dp
        assertEquals(40f, textLeftDp("记忆"), TOLERANCE, "追加布局类不丢基础类")
    }

    @Test
    fun allVariantColorsComeFromTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { colors ->
            val allowed = colors.toColorSet()
            listOf(true, false).forEach { active ->
                val style = NavItemStyles.resolve(active, colors, NonRadius(), NonTypography())
                val collected =
                    listOfNotNull(
                        style.container,
                        style.content,
                        style.hoverContainer,
                        style.hoverContent,
                    ).toSet()
                assertTrue("active=$active 取色必须 ∈ NonColors：$collected", allowed.containsAll(collected))
            }
        }
    }

    /** 取未合并树里文字节点的左边缘（合并树拿到的是整行，量不到图标槽）。 */
    private fun textLeftDp(label: String): Float =
        rule
            .onNodeWithText(label, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
            .left.value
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

/** 从语义树的文字布局结果里取出实际生效的 TextStyle（断言字号 / 字重 / 颜色的唯一途径）。 */
private fun SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
}
