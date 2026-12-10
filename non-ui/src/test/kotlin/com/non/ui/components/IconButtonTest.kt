package com.non.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.non.ui.icons.IconX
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
 * 蓝本 `IconButton.test.tsx`（8 条）逐条平移 + R2 样式表完整性守卫（1 条）。
 *
 * | 蓝本 `it(...)` 描述 | 本类方法 | 备注 |
 * |---|---|---|
 * | 默认 ghost：图标底色透明、hover 换底 | ghostIsDefaultTransparentWithHover | 类串 → 样式字段 |
 * | active：accent soft 底 + accent 字色 | activeUsesAccentSoftContainer | 类串 → 样式字段 |
 * | danger：hover 才转危险色 | dangerTurnsDangerOnlyOnHover | 类串 → 样式字段 |
 * | sm：28px 紧凑尺寸 | smIsCompactSize | 类串 → size 字段（md 为移动端 44dp） |
 * | 默认 type=button，避免表单内误提交 | defaultsToButtonRole | 改写：Compose 无表单提交概念，改为「语义角色为 Button」 |
 * | 点击回调透传 | clickDispatchesCallback | 语义树（点击） |
 * | aria-label 必填透传，图标 aria-hidden 不影响命名 | contentDescriptionNamesButtonAndIconIsDecorative | 语义树（无障碍名唯一） |
 * | className 追加不丢基础类 | externalModifierIsAppended | 改写：className → 外部 Modifier；断言外部语义与内部点击动作共存 |
 * | （R2 守卫，非蓝本条目） | styleTableColorsAreAllTokens | design §5.3 第 5 条 |
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IconButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun ghostIsDefaultTransparentWithHover() {
        val style = IconButtonStyles.resolve(IconButtonVariant.Ghost, IconButtonSize.Md, lightColors)
        assertNull(style.container)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)
        assertEquals(44.dp, style.size)
        // hover:bg-surface-hover hover:text-fg
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.hoverContainer)
        assertEquals(lightColors.fg.toComposeColor(), style.hoverContent)

        setIconButton { IconButton(icon = IconX, contentDescription = "删除", onClick = {}) }
        rule.onNodeWithContentDescription("删除").assertIsDisplayed()
    }

    @Test
    fun activeUsesAccentSoftContainer() {
        val style = IconButtonStyles.resolve(IconButtonVariant.Active, IconButtonSize.Md, lightColors)
        assertEquals(lightColors.accentSoft.toComposeColor(), style.container)
        assertEquals(lightColors.accent.toComposeColor(), style.content)
    }

    @Test
    fun dangerTurnsDangerOnlyOnHover() {
        val style = IconButtonStyles.resolve(IconButtonVariant.Danger, IconButtonSize.Md, lightColors)
        // 常态与 ghost 同色，hover 才转 danger（hover:bg-danger-soft hover:text-danger）。
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)
        assertNull(style.container)
        assertEquals(lightColors.dangerSoft.toComposeColor(), style.hoverContainer)
        assertEquals(lightColors.danger.toComposeColor(), style.hoverContent)
    }

    @Test
    fun smIsCompactSize() {
        val sm = IconButtonStyles.resolve(IconButtonVariant.Ghost, IconButtonSize.Sm, lightColors)
        val md = IconButtonStyles.resolve(IconButtonVariant.Ghost, IconButtonSize.Md, lightColors)
        assertEquals(28.dp, sm.size)
        assertTrue(sm.size != md.size, "sm 必须与 md 不同尺寸")
    }

    @Test
    fun defaultsToButtonRole() {
        setIconButton { IconButton(icon = IconX, contentDescription = "删除", onClick = {}) }
        rule
            .onNodeWithContentDescription("删除")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun clickDispatchesCallback() {
        var clicks = 0
        setIconButton { IconButton(icon = IconX, contentDescription = "删除", onClick = { clicks++ }) }
        rule.onNodeWithContentDescription("删除").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun contentDescriptionNamesButtonAndIconIsDecorative() {
        setIconButton { IconButton(icon = IconX, contentDescription = "关闭面板", onClick = {}) }
        // 无障碍名只出现一次：按钮节点承载它，图标本身没有 contentDescription。
        rule.onAllNodesWithContentDescription("关闭面板").assertCountEquals(1)
        rule.onNodeWithContentDescription("关闭面板").assertHasClickAction()
    }

    @Test
    fun externalModifierIsAppended() {
        setIconButton {
            IconButton(
                icon = IconX,
                contentDescription = "删除",
                onClick = {},
                modifier = Modifier.semantics { contentDescription = "删除这一行" },
            )
        }
        // 外部 modifier 生效，内部点击动作与尺寸样式不被覆盖。
        rule.onNodeWithContentDescription("删除这一行").assertHasClickAction()
    }

    @Test
    fun tooltipShowsBubbleOnLongPress() {
        setIconButton {
            IconButton(
                icon = IconX,
                contentDescription = "删除",
                onClick = {},
                tooltip = "删除这一条",
            )
        }
        assertEquals(0, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("删除").performTouchInput { longClick() }
        assertEquals(1, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
    }

    @Test
    fun emptyTooltipKeepsClickUnaffected() {
        var nullClicks = 0
        var emptyClicks = 0
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    IconButton(
                        icon = IconX,
                        contentDescription = "空值按钮",
                        onClick = { nullClicks++ },
                        tooltip = null,
                    )
                    IconButton(
                        icon = IconX,
                        contentDescription = "空串按钮",
                        onClick = { emptyClicks++ },
                        tooltip = "",
                    )
                }
            }
        }
        // 空 label 不包 Tooltip：没有气泡语义节点，手势层也不吞点击。
        assertEquals(0, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("空值按钮").performClick()
        rule.onNodeWithContentDescription("空串按钮").performClick()
        assertEquals(1, nullClicks)
        assertEquals(1, emptyClicks)
    }

    @Test
    fun tooltipDoesNotChangeTouchBounds() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    IconButton(
                        icon = IconX,
                        contentDescription = "带提示按钮",
                        onClick = {},
                        tooltip = "删除这一条",
                    )
                    IconButton(
                        icon = IconX,
                        contentDescription = "无提示按钮",
                        onClick = {},
                    )
                }
            }
        }
        val wrapped = rule.onNodeWithContentDescription("带提示按钮").getUnclippedBoundsInRoot()
        val bare = rule.onNodeWithContentDescription("无提示按钮").getUnclippedBoundsInRoot()
        assertEquals(bare.right - bare.left, wrapped.right - wrapped.left)
        assertEquals(bare.bottom - bare.top, wrapped.bottom - wrapped.top)
        assertEquals(44.dp, bare.right - bare.left, "md 档 44dp 触控下限不变")
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokenColors = palette.toColorSet()
            IconButtonVariant.entries.forEach { variant ->
                IconButtonSize.entries.forEach { size ->
                    val style = IconButtonStyles.resolve(variant, size, palette)
                    val used = listOfNotNull(style.container, style.content, style.hoverContainer, style.hoverContent)
                    assertTrue(
                        tokenColors.containsAll(used),
                        "IconButton 样式出现非令牌颜色：$variant/$size → $used",
                    )
                }
            }
        }
    }

    private fun setIconButton(content: @Composable () -> Unit) {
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
