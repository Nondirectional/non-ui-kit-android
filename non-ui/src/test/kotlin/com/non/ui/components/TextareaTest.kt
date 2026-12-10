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
 * 蓝本 `Textarea.test.tsx`（3 条）逐条处置 + R7 守卫/双跑。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - placeholder 透传 → [placeholderTransmits]（平移；按 P1-3 不再塞 contentDescription）
 * - ref 转发到原生 textarea → [focusRequesterReachesTextField]（改写）
 * - className 追加且不丢基础类串 → [externalModifierKeepsBaseStyle]（不迁/转守卫）
 *
 * 额外补测：dense 行高、样式完整性、自定义调色板消费证明（R4 hook）、
 * **真实 Textarea 节点上的键盘/触摸焦点环断言（R3，FocusRingApplied 语义标记）**、
 * 边框颜色从样式产物取值（R2）、onFocusChange 双向通知。
 * Compose 无原生 resize 手柄，蓝本 resize-none 天然成立，样式表无 resize 字段（R2 已删孤儿）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TextareaTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()
    private val customColors = NonTestPalette()

    @Test
    fun placeholderTransmits() {
        lateinit var state: TextFieldState
        val placeholder = "填写进展备注"
        setTextarea {
            state = rememberTextFieldState()
            Textarea(state = state, placeholder = placeholder)
        }
        rule.onNode(hasSetTextAction()).assertIsDisplayed()
        assertEquals("", state.text.toString())
        assertFalse(rule.onNode(isRoot()).printToString().contains(placeholder))
    }

    @Test
    fun focusRequesterReachesTextField() {
        val requester = FocusRequester()
        lateinit var state: TextFieldState
        setTextarea {
            state = rememberTextFieldState()
            Textarea(state = state, placeholder = "备注", focusRequester = requester)
        }
        rule.runOnIdle { requester.requestFocus() }
        val field = rule.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performTextInput("多行\n内容")
        assertEquals("多行\n内容", state.text.toString())
    }

    @Test
    fun externalModifierKeepsBaseStyle() {
        val style =
            TextareaStyles.resolve(TextareaDensity.Normal, lightColors, NonRadius(), NonTypography())
        assertEquals(lightColors.surface.toComposeColor(), style.container)
        assertEquals(lightColors.fg.toComposeColor(), style.content)
        assertEquals(lightColors.borderStrong.toComposeColor(), style.border)
        assertEquals(PaddingValues(horizontal = 12.dp, vertical = 8.dp), style.padding)
        assertEquals(14.sp, style.textStyle.fontSize)
        assertEquals(22.75.sp, style.lineHeight)
        assertEquals(1.dp, style.borderWidth)

        setTextarea {
            Box(Modifier.width(220.dp)) {
                Textarea(
                    state = rememberTextFieldState(),
                    placeholder = "备注",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        rule.onNode(hasSetTextAction()).assertWidthIsEqualTo(220.dp)
    }

    @Test
    fun denseDropsRelaxedLineHeight() {
        val normal = TextareaStyles.resolve(TextareaDensity.Normal, lightColors, NonRadius(), NonTypography())
        val dense = TextareaStyles.resolve(TextareaDensity.Dense, lightColors, NonRadius(), NonTypography())
        assertEquals(22.75.sp, normal.lineHeight)
        assertEquals(20.sp, dense.lineHeight)
        assertEquals(20.sp, dense.textStyle.lineHeight)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toComposeColorSet()
            listOf(TextareaDensity.Normal, TextareaDensity.Dense).forEach { density ->
                val style = TextareaStyles.resolve(density, palette, NonRadius(), NonTypography())
                val used =
                    listOf(
                        style.container,
                        style.content,
                        style.border,
                        style.placeholder,
                        style.cursor,
                        style.focusColor,
                    )
                assertTrue(tokens.containsAll(used), "Textarea 样式出现非令牌颜色：$used")
                assertEquals(2.dp, NonFocusStyles.resolve(lightColors).width)
            }
        }
    }

    @Test
    fun borderColorsComeFromStyleProduct() {
        // R2：inputBorderColor 只吃样式产物（style.border / style.focusColor）。
        val style = TextareaStyles.resolve(TextareaDensity.Normal, lightColors, NonRadius(), NonTypography())
        assertEquals(style.border, NonFocusState().inputBorderColor(style), "未聚焦取 style.border")
        assertEquals(
            style.focusColor,
            NonFocusState().apply { onFocusChanged(true) }.inputBorderColor(style),
            "聚焦取 style.focusColor",
        )
    }

    @Test
    fun customPaletteFlowsThroughResolve() {
        // R4：自定义调色板下断言产物字段 = 自定义值（与默认调色板不同，证明断言有区分度）。
        val style = TextareaStyles.resolve(TextareaDensity.Normal, customColors, NonRadius(), NonTypography())
        assertEquals(customColors.surface.toComposeColor(), style.container)
        assertEquals(customColors.fg.toComposeColor(), style.content)
        assertEquals(customColors.borderStrong.toComposeColor(), style.border)
        assertEquals(customColors.accent.toComposeColor(), style.cursor)
        assertEquals(customColors.accent.toComposeColor(), style.focusColor)
        assertTrue(style.container != lightColors.surface.toComposeColor())
    }

    @Test
    fun rememberTextareaStyleConsumesLocalNonColors() {
        // R4 正面：与组件内部相同的解析入口在自定义调色板下产出自定义值。
        var hooked: TextareaStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides customColors) {
                    Textarea(state = rememberTextFieldState(), placeholder = "自定义")
                    hooked = rememberTextareaStyle(TextareaDensity.Normal)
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
                    Textarea(state = rememberTextFieldState("浅色内容"), placeholder = "浅色占位")
                }
                NonTheme(mode = NonThemeMode.Dark) {
                    darkObserved = LocalNonColors.current
                    Textarea(state = rememberTextFieldState("暗色内容"), placeholder = "暗色占位")
                }
            }
        }
        rule.onNode(hasText("浅色内容")).assertIsDisplayed()
        rule.onNode(hasText("暗色内容")).assertIsDisplayed()
        // 明暗双跑各自解析到对应调色板，不能只断言「渲染出来了」。
        assertEquals(NonLightColors().accent, lightObserved?.accent)
        assertEquals(NonDarkColors().accent, darkObserved?.accent)
    }

    @Test
    fun keyboardFocusDrawsRingOnRealComponent() {
        // R3：在真实 Textarea 节点上断言焦点环语义标记——删掉 Textarea.kt 内的
        // .nonFocusRing(...) 接线会直接让本测试红。
        val requester = FocusRequester()
        setTextarea {
            Textarea(state = rememberTextFieldState(), focusRequester = requester)
        }
        val field = rule.onNode(hasSetTextAction())
        rule.runOnIdle { requester.requestFocus() }
        rule.waitForIdle()
        field.assertIsFocused()
        field.assert(expectValue(FocusRingApplied, true)) { "键盘模态 + 聚焦应画出焦点环（FocusRingApplied=true）" }
    }

    @Test
    fun pointerFocusDoesNotDrawRingOnRealComponent() {
        // R3 反例：Touch 模态下即使聚焦也不画环。
        val requester = FocusRequester()
        rule.setContent {
            CompositionLocalProvider(LocalInputModeManager provides FakeInputModeManager(InputMode.Touch)) {
                NonTheme(mode = NonThemeMode.Light) {
                    Textarea(state = rememberTextFieldState(), focusRequester = requester)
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
        setTextarea {
            Column {
                Textarea(
                    state = rememberTextFieldState(),
                    focusRequester = first,
                    onFocusChange = { changes.add(it) },
                )
                Textarea(state = rememberTextFieldState(), focusRequester = second)
            }
        }
        rule.runOnIdle { first.requestFocus() }
        rule.runOnIdle { second.requestFocus() }
        // 挂载时先发一次 false；关心其后的 true/false 一对。
        assertEquals(listOf(true, false), changes.takeLast(2))
    }

    private fun setTextarea(content: @Composable () -> Unit) {
        rule.setContent { NonTheme(mode = NonThemeMode.Light) { content() } }
    }
}
