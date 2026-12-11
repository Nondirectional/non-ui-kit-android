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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.non.ui.internal.FocusRingApplied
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
import kotlin.math.abs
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
    fun timeInputFiltersNonDigitsOnBlur() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val hour = rule.onNodeWithContentDescription("小时")
        hour.performTextClearance()
        hour.performTextInput("a9b")
        rule.onNodeWithContentDescription("分钟").performClick()
        rule.waitForIdle()
        // 非数字被过滤后只剩 9，补零提交 09；删掉 inputTransformation 这条会红。
        rule.onNodeWithText("2026-08-19 09:30").assertExists()
    }

    @Test
    fun timeInputTruncatesToTwoDigits() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val minute = rule.onNodeWithContentDescription("分钟")
        minute.performTextClearance()
        minute.performTextInput("123")
        rule.onNodeWithContentDescription("小时").performClick()
        rule.waitForIdle()
        // 第三位被截断，只剩 12；去掉 take(TIME_DIGITS) 截断这条会红。
        rule.onNodeWithText("2026-08-19 14:12").assertExists()
    }

    @Test
    fun emptyStartShowsPlaceholdersWithClearedSemantics() {
        setHarness()
        open()
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
        // 未触碰时间行时字段为空、由占位串补位（hasTime 改成恒 true 这条会红）。
        rule.onNodeWithContentDescription("小时").assertTextEquals("")
        rule.onNodeWithContentDescription("分钟").assertTextEquals("")
        // 占位被 clearAndSetSemantics 清了语义（对应蓝本 DOM placeholder 不进语义树）：
        // 合并树 / 未合并树都必须查不到，属性级不存在的断言才能红。
        rule.onAllNodesWithText("09").assertCountEquals(0)
        rule.onAllNodesWithText("00").assertCountEquals(0)
    }

    @Test
    fun parentReplacingValueKeepsTimeDraft() {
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
        rule.runOnIdle { valueState.value = "2026-09-05T21:15" }
        rule.waitForIdle()
        // 触发器展示的永远是父级 value（草稿只作用于「下一次选日期」）。
        rule.onNodeWithText("2026-09-05 21:15").assertExists()
        // 已拍板偏差③（与蓝本 DateTimePicker.tsx:129-131 同源）：LaunchedEffect 只在
        // value 为空时撤销草稿，父级换成另一个非空时间时 timeDraft 仍是 10:30 →
        // 下一次选日期会带出过期时段。本用例把这个已知行为锁成文档，不是认可它；
        // 修复时同步改这里。
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
        rule.onNodeWithContentDescription("2026年8月20日").performClick()
        rule.waitForIdle()
        assertEquals("2026-08-20T10:30", valueState.value, "过期草稿仍在：这就是偏差③")
    }

    @Test
    fun timeRowMatchesPanelWidthAndLeftEdge() {
        setHarness("2026-08-19T14:30")
        open("2026-08-19 14:30")
        val panel = rule.onNodeWithTag(CALENDAR_PANEL_TAG).getUnclippedBoundsInRoot()
        val timeRow =
            rule
                .onNode(SemanticsMatcher.keyIsDefined(TimeRowStyleKey))
                .getUnclippedBoundsInRoot()
        // 时间行锁定在面板宽：恢复 fillMaxWidth 会被 NonPopup(wrapContentSize) 撑到
        // 「窗口宽 - 弹层内距」，这条立刻红。
        assertEquals(PANEL_WIDTH, timeRow.right - timeRow.left, "时间行必须与 256dp 面板同宽，不得吃满弹层宽度")
        assertTrue(
            abs(timeRow.left.value - panel.left.value) < 2f,
            "时间行左缘应与面板对齐：row=${timeRow.left} panel=${panel.left}",
        )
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
        // 焦点环仅在键盘模态生效；令牌映射已由 styleTableColorsAreAllTokens 覆盖，
        // 这里不再重复断言 inputBorderColor 的纯函数映射（对被测组件恒真）。
        hour.assert(expectValue(FocusRingApplied, true))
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
            // 精确取值断言：每个字段指到指定令牌，换错令牌立刻红（全集包含守卫会空转）。
            assertEquals(palette.fgMuted.toComposeColor(), style.labelText)
            assertEquals(palette.border.toComposeColor(), style.divider)
            assertEquals(palette.surface.toComposeColor(), style.fieldContainer)
            assertEquals(palette.fg.toComposeColor(), style.fieldText)
            assertEquals(palette.fgSubtle.toComposeColor(), style.placeholder)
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
