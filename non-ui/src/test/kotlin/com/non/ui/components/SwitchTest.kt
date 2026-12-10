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
 * 蓝本 `Switch.test.tsx`（8 条）逐条处置 + R7 样式守卫/明暗双跑。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - 默认 role=switch 未选态 → [defaultUncheckedSwitchHasRoleAndState]
 * - checked=true + 轨道 accent → [checkedUsesAccentAndKeepsToggleState]
 * - 点击未选 → true / 点击已选 → false → [clickUncheckedDispatchesTrue] / [clickCheckedDispatchesFalse]
 * - disabled 不可交互 → [disabledCannotBeClicked]
 * - 轨道 36×20 + 滑块 16dp → [trackAndThumbSizesInDp]（改为实测渲染值：M3 平台尺寸 52×32）
 * - className 布局追加 → [externalModifierKeepsTrackStyle]（外部 Modifier + bounds 实测）
 * - 暗色容器受控切换 → [renderInThemeKeepsControlledBehavior]（双跑 + 调色板断言）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SwitchTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun defaultUncheckedSwitchHasRoleAndState() {
        setSwitch { Switch(checked = false, onCheckedChange = {}, contentDescription = "自动刷新") }
        val node = rule.onNodeWithContentDescription("自动刷新")
        node.assertIsDisplayed().assertHasClickAction()
        assertEquals(Role.Switch, node.fetchSemanticsNode().config[SemanticsProperties.Role])
        assertEquals(ToggleableState.Off, node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun checkedUsesAccentAndKeepsToggleState() {
        val style = SwitchStyles.resolve(lightColors)
        assertEquals(lightColors.accent.toComposeColor(), style.checkedTrack)
        assertEquals(lightColors.accent.toComposeColor(), style.checkedBorder)
        assertEquals(lightColors.fg.toComposeColor(), style.checkedThumb)

        setSwitch { Switch(checked = true, onCheckedChange = {}, contentDescription = "自动刷新") }
        val node = rule.onNodeWithContentDescription("自动刷新")
        assertEquals(ToggleableState.On, node.fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
        assertEquals("已开启", node.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun clickUncheckedDispatchesTrue() {
        var received: Boolean? = null
        setSwitch { Switch(checked = false, onCheckedChange = { received = it }, contentDescription = "自动刷新") }
        rule.onNodeWithContentDescription("自动刷新").performClick()
        assertEquals(true, received)
    }

    @Test
    fun clickCheckedDispatchesFalse() {
        var received: Boolean? = null
        setSwitch { Switch(checked = true, onCheckedChange = { received = it }, contentDescription = "自动刷新") }
        rule.onNodeWithContentDescription("自动刷新").performClick()
        assertEquals(false, received)
    }

    @Test
    fun disabledCannotBeClicked() {
        var clicks = 0
        val style = SwitchStyles.resolve(lightColors)
        assertEquals(0.5f, style.disabledAlpha)
        setSwitch {
            Switch(
                checked = false,
                onCheckedChange = { clicks++ },
                enabled = false,
                contentDescription = "自动刷新",
            )
        }
        val node = rule.onNodeWithContentDescription("自动刷新")
        node.assertIsNotEnabled()
        node.performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun trackAndThumbSizesInDp() {
        // 实测渲染值：M3 1.4.0 Switch 平台尺寸 52×32dp 替代蓝本 Web 尺寸 36×20dp，
        // 属平台适配有意偏差；52/32 对应 M3 私有 token SwitchTokens.TrackWidth /
        // SwitchTokens.TrackHeight（无法外部覆写）。若本断言红：先更新 D-8 再改断言。
        setSwitch { Switch(checked = false, onCheckedChange = {}, contentDescription = "自动刷新") }
        rule
            .onNodeWithContentDescription("自动刷新")
            .assertWidthIsEqualTo(52.dp)
            .assertHeightIsEqualTo(32.dp)
    }

    @Test
    fun externalModifierKeepsTrackStyle() {
        setSwitch {
            Box(Modifier.width(200.dp)) {
                Switch(
                    checked = false,
                    onCheckedChange = {},
                    modifier = Modifier.width(120.dp),
                    contentDescription = "自动刷新",
                )
            }
        }
        val node = rule.onNodeWithContentDescription("自动刷新")
        node.assertWidthIsEqualTo(120.dp).assertHasClickAction()
        node.performClick()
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
                        Switch(
                            checked = false,
                            onCheckedChange = { clicks++ },
                            contentDescription = if (mode == NonThemeMode.Light) "浅色开关" else "暗色开关",
                        )
                    }
                }
            }
        }
        listOf("浅色开关", "暗色开关").forEach { label ->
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
        val style = SwitchStyles.resolve(custom)
        assertEquals(custom.accent.toComposeColor(), style.checkedTrack)
        assertEquals(custom.surfaceHover.toComposeColor(), style.uncheckedTrack)
        assertEquals(custom.fg.toComposeColor(), style.checkedThumb)
        assertEquals(custom.borderStrong.toComposeColor(), style.uncheckedBorder)
        assertEquals(custom.accentFg.toComposeColor(), style.icon)
        assertTrue(style.checkedTrack != lightColors.accent.toComposeColor())
    }

    @Test
    fun rememberSwitchStyleConsumesLocalNonColors() {
        // R4 正面：与组件内部相同的解析入口（rememberSwitchStyle）在自定义调色板下
        // 产出自定义值，证明组件消费 LocalNonColors 而非硬编码颜色。
        var hooked: SwitchStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides NonTestPalette()) {
                    Switch(checked = false, onCheckedChange = {}, contentDescription = "自定开关")
                    hooked = rememberSwitchStyle()
                }
            }
        }
        rule.waitForIdle()
        val custom = NonTestPalette()
        assertEquals(custom.accent.toComposeColor(), checkNotNull(hooked).checkedTrack)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toColorSet()
            val style = SwitchStyles.resolve(palette)
            val used =
                listOf(
                    style.checkedTrack,
                    style.uncheckedTrack,
                    style.checkedThumb,
                    style.uncheckedThumb,
                    style.checkedBorder,
                    style.uncheckedBorder,
                    style.icon,
                )
            assertTrue(tokens.containsAll(used), "Switch 样式出现非令牌颜色：$used")
        }
    }

    private fun setSwitch(content: @Composable () -> Unit) {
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
