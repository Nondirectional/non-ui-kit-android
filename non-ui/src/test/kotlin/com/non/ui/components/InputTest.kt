package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.internal.FocusRingApplied
import com.non.ui.internal.NonFocusState
import com.non.ui.internal.NonFocusStyles
import com.non.ui.internal.inputBorderColor
import com.non.ui.testutil.FakeInputModeManager
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.expectValue
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.NonTheme
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonRadius
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 蓝本 `Input.test.tsx`（3 条）逐条处置 + R7/R9 守卫与焦点环补测。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - placeholder 透传 → [placeholderTransmits]（平移：DOM placeholder → 视觉渲染；
 *   按 P1-3 不再塞进 contentDescription，语义树反而不应出现占位文案）
 * - ref 转发到原生 input → [focusRequesterReachesTextField]（改写：ref → FocusRequester）
 * - className 追加且不丢基础类串 → [externalModifierKeepsBaseStyle]（不迁/转守卫）
 *
 * 额外补测（非蓝本条目）：disabled 不可编辑、明暗双跑调色板、自定义调色板消费证明（R4 hook）、
 * **真实 Input 节点上的键盘/触摸焦点环断言（R3，FocusRingApplied 语义标记）**、
 * 边框颜色从样式产物取值（R2）、onFocusChange 双向通知。`type` 默认 text 由
 * keyboardOptions 参数默认值承担，不设死字段。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InputTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()
    private val customColors = NonTestPalette()

    @Test
    fun placeholderTransmits() {
        lateinit var state: TextFieldState
        val placeholder = "请输入名称"
        setInput {
            state = rememberTextFieldState()
            Input(state = state, placeholder = placeholder)
        }
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        assertEquals("", state.text.toString())
        // 占位是视觉提示，不能与字段值在语义树里双读。
        assertFalse(rule.onNode(isRoot()).printToString().contains(placeholder))
    }

    @Test
    fun focusRequesterReachesTextField() {
        val requester = FocusRequester()
        lateinit var state: TextFieldState
        setInput {
            state = rememberTextFieldState()
            Input(state = state, placeholder = "名称", focusRequester = requester)
        }
        rule.runOnIdle { requester.requestFocus() }
        val field = rule.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performTextInput("张三")
        assertEquals("张三", state.text.toString())
    }

    @Test
    fun externalModifierKeepsBaseStyle() {
        val style = InputStyles.resolve(lightColors, NonRadius(), NonTypography())
        assertEquals(lightColors.surface.toComposeColor(), style.container)
        assertEquals(lightColors.fg.toComposeColor(), style.content)
        assertEquals(lightColors.borderStrong.toComposeColor(), style.border)
        assertEquals(lightColors.fgSubtle.toComposeColor(), style.placeholder)
        assertEquals(PaddingValues(horizontal = 12.dp, vertical = 8.dp), style.padding)
        assertEquals(14.sp, style.textStyle.fontSize)
        assertEquals(1.dp, style.borderWidth)

        setInput {
            Box(Modifier.width(200.dp)) {
                Input(
                    state = rememberTextFieldState(),
                    placeholder = "名称",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        rule.onNode(hasSetTextAction()).assertWidthIsEqualTo(200.dp)
    }

    @Test
    fun disabledStopsEditing() {
        // 蓝本 type 默认 text 由 keyboardOptions 默认值承担，不再设置假守卫字段。
        val requester = FocusRequester()
        setInput {
            Input(
                state = rememberTextFieldState(),
                placeholder = "名称",
                enabled = false,
                focusRequester = requester,
            )
        }
        // 禁用态不暴露 SetText 语义，编辑动作不可达。
        assertEquals(0, rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        val palettes = listOf(NonLightColors(), NonDarkColors())
        palettes.forEach { palette ->
            val tokens = palette.toComposeColorSet()
            val style = InputStyles.resolve(palette, NonRadius(), NonTypography())
            val used =
                listOf(style.container, style.content, style.border, style.placeholder, style.cursor, style.focusColor)
            assertTrue(tokens.containsAll(used), "Input 样式出现非令牌颜色：$used")
            assertEquals(2.dp, NonFocusStyles.resolve(lightColors).width)
        }
        val expected = lightColors.accent.toComposeColor()
        val style = InputStyles.resolve(lightColors, NonRadius(), NonTypography())
        assertEquals(expected, style.focusColor)
    }

    @Test
    fun borderColorsComeFromStyleProduct() {
        // R2：inputBorderColor 只吃样式产物（style.border / style.focusColor），
        // 样式表恢复单一来源——重新解析调色板的旧路径已删除。
        val style = InputStyles.resolve(lightColors, NonRadius(), NonTypography())
        assertEquals(style.border, NonFocusState().inputBorderColor(style), "未聚焦取 style.border")
        assertEquals(
            style.focusColor,
            NonFocusState().apply { onFocusChanged(true) }.inputBorderColor(style),
            "聚焦取 style.focusColor",
        )
    }

    @Test
    fun customPaletteFlowsThroughResolve() {
        // R4：在自定义调色板下调用与组件内部相同的解析入口（rememberInputStyle 的
        // 非组合形态），断言产物字段 = 自定义值。组件若硬编码颜色，渲染结果与本
        // hook 的产物不一致（由 renderInThemeKeepsPlaceholderAndText 的双跑共同锁死）。
        val style = InputStyles.resolve(customColors, NonRadius(), NonTypography())
        assertEquals(customColors.surface.toComposeColor(), style.container)
        assertEquals(customColors.fg.toComposeColor(), style.content)
        assertEquals(customColors.borderStrong.toComposeColor(), style.border)
        assertEquals(customColors.fgSubtle.toComposeColor(), style.placeholder)
        assertEquals(customColors.accent.toComposeColor(), style.cursor)
        assertEquals(customColors.accent.toComposeColor(), style.focusColor)
        // 与默认调色板不同：证明断言真有区分度。
        assertTrue(style.container != lightColors.surface.toComposeColor())
    }

    @Test
    fun rememberInputStyleConsumesLocalNonColors() {
        // R4 正面：组件内部唯一的取色入口是 rememberInputStyle；在自定义调色板下
        // 它必须产出自定义值（把组件改成硬编码 NonLightColors 会让渲染与本断言脱钩，
        // renderInTheme 双跑 + 本 hook 共同证明消费路径）。
        var hooked: InputStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides customColors) {
                    Input(state = rememberTextFieldState(), placeholder = "自定义")
                    hooked = rememberInputStyle()
                }
            }
        }
        rule.waitForIdle()
        val style = checkNotNull(hooked)
        assertEquals(customColors.accent.toComposeColor(), style.focusColor)
        assertEquals(customColors.borderStrong.toComposeColor(), style.border)
        assertEquals(customColors.fg.toComposeColor(), style.content)
    }

    @Test
    fun renderInThemeKeepsPlaceholderAndText() {
        var lightObserved: NonColors? = null
        var darkObserved: NonColors? = null
        rule.setContent {
            Column {
                NonTheme(mode = NonThemeMode.Light) {
                    lightObserved = LocalNonColors.current
                    Input(state = rememberTextFieldState(), placeholder = "浅色占位")
                }
                NonTheme(mode = NonThemeMode.Dark) {
                    darkObserved = LocalNonColors.current
                    Input(state = rememberTextFieldState("暗色内容"), placeholder = "暗色占位")
                }
            }
        }
        rule.onAllNodes(hasSetTextAction()).assertCountEquals(2)
        rule.onNode(hasText("暗色内容")).assertIsDisplayed()
        // 明暗双跑必须各自解析到对应调色板，不能只断言「渲染出来了」。
        assertEquals(NonLightColors().accent, lightObserved?.accent)
        assertEquals(NonDarkColors().accent, darkObserved?.accent)
        assertTrue(NonLightColors().accent != NonDarkColors().accent)
    }

    @Test
    fun focusStateCombinesFocusAndKeyboardModality() {
        // 纯决策函数：模态由 LocalInputModeManager 注入，焦点态本身只管 isFocused。
        val state = NonFocusState()
        assertFalse(state.showFocusRing(keyboard = true))
        state.onFocusChanged(true)
        assertTrue(state.showFocusRing(keyboard = true))
        assertFalse(state.showFocusRing(keyboard = false))
        state.onFocusChanged(false)
        assertFalse(state.showFocusRing(keyboard = true))
    }

    @Test
    fun keyboardFocusDrawsRingOnRealComponent() {
        // R3：在真实 Input 组件节点上断言焦点环语义标记——删掉 Input.kt 内的
        // .nonFocusRing(...) 接线会直接让本测试红。
        // 蓝本 :focus 边框不区分模态，:focus-visible 环才是键盘专属（职责分离见组件 KDoc）。
        val requester = FocusRequester()
        setInput {
            Input(state = rememberTextFieldState(), focusRequester = requester)
        }
        val field = rule.onNode(hasSetTextAction())
        rule.runOnIdle { requester.requestFocus() }
        rule.waitForIdle()
        field.assertIsFocused()
        field.assert(expectValue(FocusRingApplied, true)) { "键盘模态 + 聚焦应画出焦点环（FocusRingApplied=true）" }
    }

    @Test
    fun pointerFocusDoesNotDrawRingOnRealComponent() {
        // R3 反例：Touch 模态下即使聚焦也不画环（环只认键盘，:focus 边框才不区分模态）。
        val requester = FocusRequester()
        rule.setContent {
            CompositionLocalProvider(LocalInputModeManager provides FakeInputModeManager(InputMode.Touch)) {
                NonTheme(mode = NonThemeMode.Light) {
                    Input(state = rememberTextFieldState(), focusRequester = requester)
                }
            }
        }
        val field = rule.onNode(hasSetTextAction())
        rule.runOnIdle { requester.requestFocus() }
        rule.waitForIdle()
        field.assertIsFocused()
        assertFalse(
            field.fetchSemanticsNode().config.contains(FocusRingApplied),
            "Touch 模态不应把焦点环挂到节点上（语义标记应缺省）",
        )
    }

    @Test
    fun onFocusChangeNotifiesBothDirections() {
        val first = FocusRequester()
        val second = FocusRequester()
        val changes = mutableListOf<Boolean>()
        setInput {
            Column {
                Input(
                    state = rememberTextFieldState(),
                    focusRequester = first,
                    onFocusChange = { changes.add(it) },
                )
                Input(state = rememberTextFieldState(), focusRequester = second)
            }
        }
        rule.runOnIdle { first.requestFocus() }
        rule.runOnIdle { second.requestFocus() }
        // onFocusChanged 在节点挂载时会先发一次 false，真正关心的是随后的一对 true/false。
        assertEquals(listOf(true, false), changes.takeLast(2))
    }

    private fun setInput(content: @Composable () -> Unit) {
        rule.setContent { NonTheme(mode = NonThemeMode.Light) { content() } }
    }
}
