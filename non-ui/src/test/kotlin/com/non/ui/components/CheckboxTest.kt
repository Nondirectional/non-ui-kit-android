package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.theme.LocalNonColors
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
 * 蓝本 `Checkbox.test.tsx`（9 条）逐条处置 + R7 样式守卫/明暗双跑。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - 默认 role=checkbox 未选态 → [defaultUncheckedCheckboxHasRoleAndState]（改写：aria/data-state → semantics）
 * - checked=true → data-state=checked + accent 类命中 + 勾 →
 *   [checkedUsesAccentAndCheckmark]（改写：类串/svg → 颜色字段 + ToggleableState +
 *   StateDescription）
 * - 点击未选 → onCheckedChange(true) → [clickUncheckedDispatchesTrue]（平移）
 * - 点击已选 → onCheckedChange(false) → [clickCheckedDispatchesFalse]（平移）
 * - indeterminate → mixed + 横线可见 → [indeterminateStateUsesMixedSemantics]
 *   （平移：含 checked=null 契约）
 * - disabled 不可交互 → [disabledCannotBeClicked]（平移）
 * - 16px 方块 + 4px 圆角 → [boxSizeAndRadiusInDp]（改写：M3 平台 24dp 实测 + 环圆角字段）
 * - className 只追加布局类不丢基类 → [externalModifierKeepsBaseStyle]（不迁/转守卫）
 * - 暗色容器下受控行为与类串不变 → [renderInThemeKeepsControlledBehavior]（不迁/转守卫：双跑）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CheckboxTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun defaultUncheckedCheckboxHasRoleAndState() {
        setCheckbox { Checkbox(onCheckedChange = {}, contentDescription = "启用") }
        val node = rule.onNodeWithContentDescription("启用")
        node.assertIsDisplayed().assertHasClickAction()
        assertEquals(Role.Checkbox, node.fetchSemanticsNode().config[SemanticsProperties.Role])
        assertEquals(ToggleableState.Off, node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun checkedUsesAccentAndCheckmark() {
        val style = CheckboxStyles.resolve(lightColors)
        assertEquals(lightColors.accent.toComposeColor(), style.checkedBox)
        assertEquals(lightColors.accentFg.toComposeColor(), style.checkmark)
        setCheckbox { Checkbox(checked = TriState.Checked, onCheckedChange = {}, contentDescription = "启用") }
        val node = rule.onNodeWithContentDescription("启用")
        assertEquals(ToggleableState.On, node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        assertEquals("已选", node.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun clickUncheckedDispatchesTrue() {
        var received: Boolean? = null
        setCheckbox { Checkbox(onCheckedChange = { received = it }, contentDescription = "启用") }
        rule.onNodeWithContentDescription("启用").performClick()
        assertEquals(true, received)
    }

    @Test
    fun clickCheckedDispatchesFalse() {
        var received: Boolean? = null
        setCheckbox {
            Checkbox(checked = TriState.Checked, onCheckedChange = { received = it }, contentDescription = "启用")
        }
        rule.onNodeWithContentDescription("启用").performClick()
        assertEquals(false, received)
    }

    @Test
    fun indeterminateStateUsesMixedSemantics() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    Checkbox(checked = null, onCheckedChange = {}, contentDescription = "空值半选")
                    Checkbox(
                        checked = TriState.Indeterminate,
                        onCheckedChange = {},
                        contentDescription = "枚举半选",
                    )
                }
            }
        }
        listOf("空值半选", "枚举半选").forEach { label ->
            val node = rule.onNodeWithContentDescription(label)
            assertEquals(
                ToggleableState.Indeterminate,
                node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState],
            )
            assertEquals("半选", node.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        }
    }

    @Test
    fun disabledCannotBeClicked() {
        var clicks = 0
        val style = CheckboxStyles.resolve(lightColors)
        assertEquals(0.5f, style.disabledAlpha)
        setCheckbox {
            Checkbox(
                onCheckedChange = { clicks++ },
                enabled = false,
                contentDescription = "启用",
            )
        }
        val node = rule.onNodeWithContentDescription("启用")
        node.assertIsNotEnabled()
        node.performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun boxSizeAndRadiusInDp() {
        // 实测渲染值：M3 1.4.0 Checkbox 选项 bounds 24dp = CheckboxKt.CheckboxSize 20dp +
        // CheckboxDefaultPadding 2×2dp（均 private，无法外部覆写），替代蓝本 Web 尺寸 16dp，
        // 属平台适配有意偏差。若本断言红：先更新 D-8 再改断言。
        val style = CheckboxStyles.resolve(lightColors)
        assertEquals(4.dp, style.cornerRadius)
        setCheckbox { Checkbox(onCheckedChange = {}, contentDescription = "启用") }
        rule
            .onNodeWithContentDescription("启用")
            .assertWidthIsEqualTo(24.dp)
            .assertHeightIsEqualTo(24.dp)
    }

    @Test
    fun externalModifierKeepsBaseStyle() {
        setCheckbox {
            Box(Modifier.width(160.dp)) {
                Checkbox(
                    onCheckedChange = {},
                    modifier = Modifier.width(100.dp),
                    contentDescription = "启用",
                )
            }
        }
        val node = rule.onNodeWithContentDescription("启用")
        node.assertWidthIsEqualTo(100.dp).assertHasClickAction()
    }

    @Test
    fun renderInThemeKeepsControlledBehavior() {
        var clicks = 0
        var lightObserved: NonColors? = null
        var darkObserved: NonColors? = null
        rule.setContent {
            Column {
                listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
                    NonTheme(mode = mode) {
                        when (mode) {
                            NonThemeMode.Light -> lightObserved = LocalNonColors.current
                            NonThemeMode.Dark -> darkObserved = LocalNonColors.current
                            NonThemeMode.System -> Unit
                        }
                        Checkbox(
                            onCheckedChange = { clicks++ },
                            contentDescription = if (mode == NonThemeMode.Light) "浅色复选框" else "暗色复选框",
                        )
                    }
                }
            }
        }
        listOf("浅色复选框", "暗色复选框").forEach { label ->
            val node = rule.onNodeWithContentDescription(label)
            node.assertIsDisplayed()
            node.performClick()
            assertEquals(
                ToggleableState.Off,
                node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState],
                "受控铁律：checked 由外部决定",
            )
        }
        assertEquals(2, clicks)
        assertEquals(NonLightColors().accent, lightObserved?.accent)
        assertEquals(NonDarkColors().accent, darkObserved?.accent)
        assertTrue(NonLightColors().accent != NonDarkColors().accent)
    }

    @Test
    fun customPaletteFlowsThroughResolve() {
        // R4：自定义调色板下断言产物字段 = 自定义值（与默认调色板不同，证明断言有区分度）。
        val custom = NonTestPalette()
        val style = CheckboxStyles.resolve(custom)
        assertEquals(custom.accent.toComposeColor(), style.checkedBox)
        assertEquals(custom.borderStrong.toComposeColor(), style.border)
        assertEquals(custom.accentFg.toComposeColor(), style.checkmark)
        assertTrue(style.checkedBox != lightColors.accent.toComposeColor())
    }

    @Test
    fun rememberCheckboxStyleConsumesLocalNonColors() {
        // R4 正面：与组件内部相同的解析入口（rememberCheckboxStyle）在自定义调色板下
        // 产出自定义值，证明组件消费 LocalNonColors 而非硬编码颜色。
        var hooked: CheckboxStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides NonTestPalette()) {
                    Checkbox(onCheckedChange = {}, contentDescription = "自定复选框")
                    hooked = rememberCheckboxStyle()
                }
            }
        }
        rule.waitForIdle()
        val custom = NonTestPalette()
        assertEquals(custom.accent.toComposeColor(), checkNotNull(hooked).checkedBox)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toColorSet()
            val style = CheckboxStyles.resolve(palette)
            val used = listOf(style.checkedBox, style.border, style.checkmark)
            assertTrue(tokens.containsAll(used), "Checkbox 样式出现非令牌颜色：$used")
        }
    }

    private fun setCheckbox(content: @Composable () -> Unit) {
        rule.setContent { NonTheme(mode = NonThemeMode.Light) { content() } }
    }
}

/** 各测试文件内联一份 NonColors → Compose Color 集合（与 ButtonTest 同口径）。 */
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
