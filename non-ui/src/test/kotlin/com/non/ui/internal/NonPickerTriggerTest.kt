package com.non.ui.internal

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 选择器触发器的 Robolectric 契约：文案 / placeholder / 禁用 / 无障碍名。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NonPickerTriggerTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rendersText() {
        setTrigger(text = "2026-12-08")
        rule.onNodeWithText("2026-12-08").assertIsDisplayed()
    }

    @Test
    fun nullTextRendersPlaceholder() {
        setTrigger(text = null, placeholder = "选择日期")
        rule.onNodeWithText("选择日期").assertIsDisplayed()
    }

    @Test
    fun disabledTriggerDoesNotCallOnOpen() {
        var opens = 0
        setTrigger(text = null, placeholder = "请选择", enabled = false, onOpen = { opens++ })
        rule.onNodeWithText("请选择").performTouchInput { click() }
        assertEquals(0, opens)
    }

    @Test
    fun ariaLabelMergesIntoTriggerSemantics() {
        setTrigger(text = "2026-12-08", ariaLabel = "打开日期选择器")
        rule.onNodeWithContentDescription("打开日期选择器").assertExists()
    }

    private fun setTrigger(
        text: String?,
        placeholder: String = "请选择",
        enabled: Boolean = true,
        ariaLabel: String? = null,
        onOpen: () -> Unit = {},
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NonPickerTrigger(
                    text = text,
                    placeholder = placeholder,
                    onOpen = onOpen,
                    enabled = enabled,
                    ariaLabel = ariaLabel,
                )
            }
        }
    }
}
