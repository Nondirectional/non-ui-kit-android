package com.non.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.non.ui.internal.FocusRingApplied
import com.non.ui.internal.NonFocusState
import com.non.ui.internal.inputBorderColor
import com.non.ui.testutil.FakeInputModeManager
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.expectValue
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.NonTheme
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonRadius
import com.non.ui.tokens.NonThemeMode
import com.non.ui.utils.parseDateInput
import com.non.ui.utils.todayInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `DateTimePicker.test.tsx`（8 条）逐条处置 + D-7 守卫。重点锁住草稿状态机：
 * 无日期改时间不回调、点日期保留时段且不收起、清空时间放弃编辑、父级清值撤销草稿。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DateTimePickerTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun valueEchoesWithSpaceAndEmptyShowsPlaceholder() {
        val value = mutableStateOf("2026-08-19T14:30")
        setPicker(valueState = value)
        rule.onNodeWithText("2026-08-19 14:30").assertIsDisplayed()
        rule.runOnIdle { value.value = "" }
        rule.onNodeWithText("选择日期时间").assertIsDisplayed()
    }

    @Test
    fun pickingDateKeepsExistingTimeAndPanelStaysOpen() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        rule.onNodeWithContentDescription("2026年8月20日").performClick()
        // 必锁：时段 14:30 不因换日期而丢失。
        rule.onNodeWithText("2026-08-20 14:30").assertExists()
        // 必锁：选完日期还要校对时间，弹层不自动收起（DatePicker 恰好相反）。
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
    }

    @Test
    fun emptyStartsWithNineAndPickingDateUsesDefaultTime() {
        setHarness()
        open()
        val today = todayInput()
        val parts = checkNotNull(parseDateInput(today))
        rule.onNodeWithContentDescription("${parts.y}年${parts.m}月${parts.d}日").performClick()
        rule.onNodeWithText("$today 09:00").assertExists()
        rule.onNodeWithContentDescription("小时").assertTextEquals("09")
        rule.onNodeWithContentDescription("分钟").assertTextEquals("00")
    }

    @Test
    fun singleDigitHourPadsToTwoDigitsOnBlur() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        hour.performTextInput("9")
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("2026-08-19 09:30").assertExists()
    }

    @Test
    fun hourClampsTo23OnBlur() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        hour.performTextInput("99")
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("2026-08-19 23:30").assertExists()
    }

    @Test
    fun minutePadsToTwoDigitsOnBlur() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val minute = rule.onNodeWithContentDescription("分钟")
        minute.performTextClearance()
        minute.performTextInput("5")
        rule.onNodeWithContentDescription("小时").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("2026-08-19 14:05").assertExists()
    }

    @Test
    fun clearingTimeAbandonsEditAndRestores() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        // 清空不是提交：字段还原 14，回调值保持 14:30。
        hour.assertTextEquals("14")
        rule.onNodeWithText("2026-08-19 14:30").assertExists()
    }

    @Test
    fun noDateTimeDraftDoesNotCallBackUntilDatePicked() {
        val emissions = mutableListOf<String>()
        setPicker(onChange = { emissions.add(it) })
        open()
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        hour.performTextInput("8")
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        assertEquals(emptyList<String>(), emissions, "无日期时改时段只记草稿，不得触发 onChange")

        val today = todayInput()
        val parts = checkNotNull(parseDateInput(today))
        rule.onNodeWithContentDescription("${parts.y}年${parts.m}月${parts.d}日").performClick()
        assertEquals(listOf("${today}T08:00"), emissions)
    }

    @Test
    fun parentClearingValueDropsTimeDraft() {
        val valueState = mutableStateOf("2026-08-19T14:30")
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                DateTimePicker(value = valueState.value, onChange = { valueState.value = it })
            }
        }
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        hour.performTextInput("10")
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        assertEquals("2026-08-19T10:30", valueState.value)

        rule.runOnIdle { valueState.value = "" }
        rule.waitForIdle()
        // 面板仍展示初始月 2026 年 8 月，选该月任一天验证草稿已撤销。
        rule.onNodeWithContentDescription("2026年8月21日").performClick()
        assertEquals("2026-08-21T09:00", valueState.value, "父级清值后草稿应撤销，回到缺省 09:00")
    }

    @Test
    fun disabledTriggerCannotOpenPanel() {
        setPicker(value = "2026-08-19T14:30", enabled = false)
        val trigger = rule.onNodeWithText("2026-08-19 14:30")
        trigger.assertIsNotEnabled()
        trigger.performTouchInput { click() }
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun idLandsOnTriggerAsTestTag() {
        setPicker(id = "dp-expected-at")
        val trigger = rule.onNodeWithTag("dp-expected-at")
        trigger.assertHasClickAction()
        trigger.performClick()
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
    }

    @Test
    fun labelsOverrideEveryString() {
        val labels =
            DateTimePickerLabels(
                placeholder = "选个时间",
                panel = "时间面板",
                time = "时刻",
                hour = "时",
                minute = "分",
                calendar = DatePickerLabels(previousMonth = "上月", today = "当日"),
            )
        setPicker(labels = labels)
        rule.onNodeWithText("选个时间").performClick()
        rule.onNodeWithText("时刻").assertExists()
        rule.onNodeWithContentDescription("时").assertExists()
        rule.onNodeWithContentDescription("分").assertExists()
        rule.onNodeWithContentDescription("上月").assertExists()
        rule.onNodeWithText("当日").assertExists()
        assertEquals("选择日期时间", DateTimePickerLabels.Default.placeholder)
    }

    @Test
    fun timeFieldUsesBlueprintWidthAndKeyboardFocusRing() {
        rule.setContent {
            CompositionLocalProvider(
                LocalInputModeManager provides FakeInputModeManager(InputMode.Keyboard),
            ) {
                NonTheme(mode = NonThemeMode.Light) {
                    DateTimePicker(value = "2026-08-19T14:30", onChange = {})
                }
            }
        }
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.assertWidthIsEqualTo(48.dp)
        hour.performClick()
        hour.assertIsFocused()
        hour.assert(expectValue(FocusRingApplied, true))
        val style = DateTimePickerStyles.resolve(NonLightColors(), NonRadius(), NonTypography())
        assertEquals(
            style.focusColor,
            NonFocusState().apply { onFocusChanged(true) }.inputBorderColor(style),
        )
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toComposeColorSet()
            val style = DateTimePickerStyles.resolve(palette, NonRadius(), NonTypography())
            val used =
                listOf(
                    style.labelText,
                    style.divider,
                    style.fieldContainer,
                    style.fieldText,
                    style.placeholder,
                    style.border,
                    style.focusColor,
                )
            assertTrue(tokens.containsAll(used), "DateTimePicker 出现非令牌颜色：$used")
            assertEquals(palette.fgMuted.toComposeColor(), style.labelText)
            assertEquals(palette.surface.toComposeColor(), style.fieldContainer)
            assertEquals(palette.borderStrong.toComposeColor(), style.border)
            assertEquals(palette.accent.toComposeColor(), style.focusColor)
        }
    }

    @Test
    fun customPaletteFlowsIntoRenderedTimeRow() {
        val custom = NonTestPalette()
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides custom) {
                    DateTimePicker(value = "", onChange = {})
                }
            }
        }
        open()
        val style = renderedTimeStyle()
        assertEquals(custom.surface.toComposeColor(), style.fieldContainer)
        assertEquals(custom.accent.toComposeColor(), style.focusColor)
        assertTrue(style.fieldContainer != NonLightColors().surface.toComposeColor())
    }

    @Test
    fun renderInThemeUsesActualPalettes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                DateTimePicker(value = "", onChange = {})
            }
        }
        rule.onNodeWithText("选择日期时间").performClick()
        val light = renderedTimeStyle()
        rule.runOnIdle { themeMode.value = NonThemeMode.Dark }
        rule.waitForIdle()
        val dark = renderedTimeStyle()
        assertEquals(NonLightColors().surface.toComposeColor(), light.fieldContainer)
        assertEquals(NonDarkColors().surface.toComposeColor(), dark.fieldContainer)
        assertEquals(NonLightColors().fgMuted.toComposeColor(), light.labelText)
        assertEquals(NonDarkColors().fgMuted.toComposeColor(), dark.labelText)
        assertTrue(light.fieldContainer != dark.fieldContainer)
    }

    private fun renderedTimeStyle(): TimeRowStyle =
        rule
            .onNode(SemanticsMatcher.keyIsDefined(TimeRowStyleKey))
            .fetchSemanticsNode()
            .config[TimeRowStyleKey]

    private fun setHarness(initial: String = "") {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                var value by remember { mutableStateOf(initial) }
                DateTimePicker(value = value, onChange = { value = it })
            }
        }
    }

    private fun open(triggerText: String = "选择日期时间") {
        rule.onNodeWithText(triggerText).performClick()
        rule.waitForIdle()
    }

    @Suppress("LongParameterList")
    private fun setPicker(
        value: String = "",
        valueState: MutableState<String>? = null,
        onChange: (String) -> Unit = {},
        enabled: Boolean = true,
        id: String? = null,
        ariaLabel: String? = null,
        labels: DateTimePickerLabels = DateTimePickerLabels.Default,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                DateTimePicker(
                    value = valueState?.value ?: value,
                    onChange = onChange,
                    enabled = enabled,
                    id = id,
                    ariaLabel = ariaLabel,
                    labels = labels,
                )
            }
        }
    }
}
