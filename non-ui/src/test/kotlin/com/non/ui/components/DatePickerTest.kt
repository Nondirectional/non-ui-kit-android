package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.hasNoStateDescription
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
 * 蓝本 `DatePicker.test.tsx`（17 条）逐条处置 + D-7 守卫：
 * - 类串/尺寸 → [CalendarPanelStyles.resolve] 字段断言 + 实测 dp（周一起始锁列位置）；
 * - 无障碍 → 语义树的 contentDescription / stateDescription / Selected / Disabled；
 * - className 追加 → 外部 Modifier 生效且触发器仍可寻址、可点击；
 * - 每件必带样式完整性守卫 + renderInTheme 明暗双跑（实际调色板断言）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatePickerTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun valueEchoesToTriggerAndEmptyShowsPlaceholder() {
        val value = mutableStateOf("2026-08-19")
        setPicker(valueState = value)
        rule.onNodeWithText("2026-08-19").assertIsDisplayed()
        rule.runOnIdle { value.value = "" }
        rule.onNodeWithText("选择日期").assertIsDisplayed()
    }

    @Test
    fun pickDateCallsBackAndClosesPanel() {
        val changes = mutableListOf<String>()
        setPicker(value = "2026-08-19", onChange = { changes.add(it) })
        open("2026-08-19")
        rule.onNodeWithText("2026年8月").assertIsDisplayed()
        rule.onNodeWithContentDescription("2026年8月20日").performClick()
        assertEquals(listOf("2026-08-20"), changes)
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun weekStartsOnMondayAugustFirstIsSixthColumn() {
        assertEquals(listOf("一", "二", "三", "四", "五", "六", "日"), WEEKDAY_LABELS)
        setPicker(value = "2026-08-19")
        open("2026-08-19")
        val first = rule.onNodeWithContentDescription("2026年8月1日").getUnclippedBoundsInRoot()
        val sixth = rule.onNodeWithTag("$WEEKDAY_TAG-5").getUnclippedBoundsInRoot()
        val firstCol = rule.onNodeWithTag("$WEEKDAY_TAG-0").getUnclippedBoundsInRoot()
        val center = { b: DpRect -> (b.left + b.right) / 2f }
        assertTrue(
            abs(center(first).value - center(sixth).value) < 2f,
            "周一起始下 8 月 1 日（周六）应落在第 6 列：day=${center(first)} col6=${center(sixth)}",
        )
        assertTrue(center(first) > center(firstCol) + 100.dp, "8 月 1 日不应落在首列（周日起始会红）")
        // 渲染直连：表头文字「六」必须与 8 月 1 日同列。只改 WEEKDAY_LABELS 常量或
        // 列序号 tag 而不把周六真画到第 6 列，这条会红；周头文字清了语义，走未合并树。
        val saturday = rule.onNodeWithText("六", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(
            abs(center(saturday).value - center(first).value) < 2f,
            "表头「六」应与 8 月 1 日同列：weekday=${center(saturday)} day=${center(first)}",
        )
    }

    @Test
    fun previousMonthSwitchesHeaderAndCanPick() {
        val changes = mutableListOf<String>()
        setPicker(value = "2026-08-19", onChange = { changes.add(it) })
        open("2026-08-19")
        rule.onNodeWithContentDescription("上个月").performClick()
        rule.onNodeWithText("2026年7月").assertIsDisplayed()
        rule.onNodeWithContentDescription("2026年7月15日").performClick()
        assertEquals(listOf("2026-07-15"), changes)
    }

    @Test
    fun nextMonthCrossesYear() {
        val changes = mutableListOf<String>()
        setPicker(value = "2026-12-15", onChange = { changes.add(it) })
        open("2026-12-15")
        rule.onNodeWithContentDescription("下个月").performClick()
        rule.onNodeWithText("2027年1月").assertIsDisplayed()
        rule.onNodeWithContentDescription("2027年1月8日").performClick()
        assertEquals(listOf("2027-01-08"), changes)
    }

    @Test
    fun todayButtonCallsBackWithLocalToday() {
        val changes = mutableListOf<String>()
        setPicker(onChange = { changes.add(it) })
        open()
        rule.onNodeWithText("今天").performClick()
        assertEquals(listOf(todayInput()), changes)
    }

    @Test
    fun clearCallsBackEmptyAndClosesPanel() {
        val changes = mutableListOf<String>()
        setPicker(value = "2026-08-19", onChange = { changes.add(it) })
        open("2026-08-19")
        rule.onNodeWithText("清除").performClick()
        assertEquals(listOf(""), changes)
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun clearableFalseHidesClearButton() {
        setPicker(value = "2026-08-19", clearable = false)
        open("2026-08-19")
        rule.onNodeWithText("清除").assertDoesNotExist()
    }

    @Test
    fun maxDisablesLaterDaysButAllowsMaxDay() {
        setPicker(value = "2026-08-19", max = "2026-08-19")
        open("2026-08-19")
        rule.onNodeWithContentDescription("2026年8月20日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月31日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月19日").assertIsEnabled()
    }

    @Test
    fun todayButtonRespectsMax() {
        val max = mutableStateOf<String?>("2020-01-01")
        setPicker(maxState = max)
        open()
        rule.onNodeWithText("今天").assertIsNotEnabled()
        rule.runOnIdle { max.value = "2999-12-31" }
        rule.onNodeWithText("今天").assertIsEnabled()
    }

    @Test
    fun minDisablesEarlierDaysButAllowsMinDay() {
        setPicker(value = "2026-08-19", min = "2026-08-19")
        open("2026-08-19")
        rule.onNodeWithContentDescription("2026年8月18日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月1日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月19日").assertIsEnabled()
        rule.onNodeWithContentDescription("2026年8月20日").assertIsEnabled()
    }

    @Test
    fun minAndMaxLeaveOnlyClosedRangeEnabled() {
        setPicker(value = "2026-08-19", min = "2026-08-10", max = "2026-08-20")
        open("2026-08-19")
        rule.onNodeWithContentDescription("2026年8月9日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月21日").assertIsNotEnabled()
        rule.onNodeWithContentDescription("2026年8月10日").assertIsEnabled()
        rule.onNodeWithContentDescription("2026年8月20日").assertIsEnabled()
    }

    @Test
    fun todayButtonRespectsMin() {
        val min = mutableStateOf<String?>("2999-12-31")
        setPicker(minState = min)
        open()
        rule.onNodeWithText("今天").assertIsNotEnabled()
        rule.runOnIdle { min.value = "2020-01-01" }
        rule.onNodeWithText("今天").assertIsEnabled()
    }

    @Test
    fun canNavigateBeforeMinButDaysStayDisabled() {
        setPicker(value = "2026-08-19", min = "2026-08-15")
        open("2026-08-19")
        rule.onNodeWithContentDescription("上个月").performClick()
        rule.onNodeWithText("2026年7月").assertIsDisplayed()
        rule.onNodeWithContentDescription("2026年7月31日").assertIsNotEnabled()
    }

    @Test
    fun disabledTriggerCannotOpenPanel() {
        setPicker(value = "2026-08-19", enabled = false)
        val trigger = rule.onNodeWithText("2026-08-19")
        trigger.assertIsNotEnabled()
        trigger.performTouchInput { click() }
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun idLandsOnTriggerAsTestTag() {
        setPicker(id = "tf-due")
        val trigger = rule.onNodeWithTag("tf-due")
        trigger.assertHasClickAction()
        trigger.performClick()
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
    }

    @Test
    fun ariaLabelBecomesTriggerAccessibilityName() {
        setPicker(ariaLabel = "日报日期")
        rule.onNodeWithContentDescription("日报日期").assertHasClickAction()
    }

    @Test
    fun labelsOverrideAllCalendarStrings() {
        val labels =
            DatePickerLabels(
                placeholder = "选个日子",
                clear = "清空",
                today = "当日",
                previousMonth = "上月",
                nextMonth = "下月",
                selectedState = "已定",
                dayLabel = { y, m, d -> "$y/$m/$d" },
                weekdays = listOf("甲", "乙", "丙", "丁", "戊", "己", "庚"),
            )
        setPicker(value = "2026-08-19", labels = labels)
        // 有值时触发器显示值而不是 placeholder；「placeholder 被覆盖后根本不渲染」
        // 是恒真式，真正的契约另见 emptyStartShowsOverriddenPlaceholder。
        rule.onNodeWithText("选个日子").assertDoesNotExist()
        rule.onNodeWithText("2026-08-19").performClick()
        rule.onNodeWithText("清空").assertExists()
        rule.onNodeWithText("当日").assertExists()
        rule.onNodeWithContentDescription("上月").assertExists()
        rule.onNodeWithContentDescription("下月").assertExists()
        rule.onNodeWithText("甲").assertExists()
        rule.onNodeWithContentDescription("2026/8/20").assertExists()
        assertEquals("一", WEEKDAY_LABELS.first(), "导出件默认值不应被单次覆盖改写")
    }

    @Test
    fun emptyStartShowsOverriddenPlaceholder() {
        val labels = DatePickerLabels(placeholder = "选个日子")
        setPicker(value = "", labels = labels)
        // 空值起步必须真的渲染覆盖后的 placeholder（忽略 labels 字段这条会红）。
        rule.onNodeWithText("选个日子").assertIsDisplayed()
    }

    @Test
    fun showTodayFalseHidesTodayButton() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CalendarPanel(
                    value = "2026-08-19",
                    onPick = {},
                    onClear = null,
                    showToday = false,
                    initialMonth = CalendarMonth(2026, 8),
                )
            }
        }
        rule.onNodeWithText("今天").assertDoesNotExist()
        rule.onNodeWithText("清除").assertDoesNotExist()
    }

    @Test
    fun dayCellsExposeReadableSemantics() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CalendarPanel(
                    value = "2026-01-20",
                    onPick = {},
                    initialMonth = CalendarMonth(2026, 1),
                )
            }
        }
        // initialMonth 必须生效（传当前月、忽略该参数也会绿，换成固定月才能锁死）。
        rule.onNodeWithText("2026年1月").assertIsDisplayed()
        val cell = rule.onNodeWithContentDescription("2026年1月20日")
        cell.assertIsSelected()
        cell.assert(hasStateDescription("已选中"))
        val other = rule.onNodeWithContentDescription("2026年1月1日")
        // 非今天非选中不设置 StateDescription（属性不存在），而不是写入空串。
        other.assert(hasNoStateDescription())
    }

    @Test
    fun todayAndSelectedStateDescriptionIsJoined() {
        // 「今天 + 已选中」同时成立时按「先今天后选中」拼接（另一面契约）。
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CalendarPanel(value = todayInput(), onPick = {})
            }
        }
        val today = checkNotNull(parseDateInput(todayInput()))
        rule
            .onNodeWithContentDescription("${today.y}年${today.m}月${today.d}日")
            .assert(hasStateDescription("今天，已选中"))
    }

    @Test
    fun weekdayHeaderUsesDedicatedStyle() {
        setPicker(value = "2026-08-19")
        open("2026-08-19")
        assertEquals(
            12.sp,
            rule.onNodeWithText("一", useUnmergedTree = true).textStyle().fontSize,
            "周头走专用 weekdayTextStyle（text-xs = 12sp），不再复用 footerTextStyle",
        )
    }

    @Test
    fun panelUsesBlueprintDpSizes() {
        setPicker(value = "2026-08-19")
        open("2026-08-19")
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertWidthIsEqualTo(256.dp)
        rule.onNodeWithTag("$WEEKDAY_TAG-0").assertHeightIsEqualTo(28.dp)
        rule
            .onNodeWithContentDescription("2026年8月19日")
            .assertWidthIsEqualTo(32.dp)
            .assertHeightIsEqualTo(32.dp)
    }

    @Test
    fun externalModifierKeepsTriggerAddressableAndClickable() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Box(Modifier.width(200.dp)) {
                    DatePicker(value = "", onChange = {}, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        rule
            .onNodeWithText("选择日期")
            .assertWidthIsEqualTo(200.dp)
            .assertHasClickAction()
        rule.onNodeWithText("选择日期").performClick()
        rule.onNodeWithTag(CALENDAR_PANEL_TAG).assertExists()
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toComposeColorSet()
            val style = CalendarPanelStyles.resolve(palette, NonRadius(), NonTypography())
            val used =
                listOf(
                    style.headerText,
                    style.navTint,
                    style.weekdayText,
                    style.dayText,
                    style.selectedContainer,
                    style.selectedText,
                    style.todayAccent,
                    style.divider,
                    style.footerText,
                )
            assertTrue(tokens.containsAll(used), "CalendarPanel 出现非令牌颜色：$used")
            // 精确取值断言：每个字段指到指定令牌，换错令牌立刻红（全集包含守卫会空转）。
            assertEquals(palette.fg.toComposeColor(), style.headerText)
            assertEquals(palette.fgMuted.toComposeColor(), style.navTint)
            assertEquals(palette.fgMuted.toComposeColor(), style.weekdayText)
            assertEquals(palette.fg.toComposeColor(), style.dayText)
            assertEquals(palette.accent.toComposeColor(), style.selectedContainer)
            assertEquals(palette.accentFg.toComposeColor(), style.selectedText)
            assertEquals(palette.accent.toComposeColor(), style.todayAccent)
            assertEquals(palette.border.toComposeColor(), style.divider)
            assertEquals(palette.fgMuted.toComposeColor(), style.footerText)
        }
    }

    @Test
    fun customPaletteFlowsIntoRenderedPanel() {
        val custom = NonTestPalette()
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides custom) {
                    DatePicker(value = "", onChange = {})
                }
            }
        }
        rule.onNodeWithText("选择日期").performClick()
        val style = renderedPanelStyle()
        assertEquals(custom.accent.toComposeColor(), style.selectedContainer)
        assertEquals(custom.fgMuted.toComposeColor(), style.navTint)
        assertTrue(style.selectedContainer != lightColors.accent.toComposeColor())
    }

    @Test
    fun renderInThemeUsesActualPalettes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                DatePicker(value = "", onChange = {})
            }
        }
        rule.onNodeWithText("选择日期").performClick()
        val light = renderedPanelStyle()
        rule.runOnIdle { themeMode.value = NonThemeMode.Dark }
        rule.waitForIdle()
        val dark = renderedPanelStyle()
        assertEquals(NonLightColors().fg.toComposeColor(), light.headerText)
        assertEquals(NonDarkColors().fg.toComposeColor(), dark.headerText)
        assertEquals(NonLightColors().accent.toComposeColor(), light.selectedContainer)
        assertEquals(NonDarkColors().accent.toComposeColor(), dark.selectedContainer)
        assertTrue(light.headerText != dark.headerText)
        assertTrue(light.selectedContainer != dark.selectedContainer)
    }

    private fun renderedPanelStyle(): CalendarPanelStyle =
        rule
            .onNode(SemanticsMatcher.keyIsDefined(CalendarPanelStyleKey))
            .fetchSemanticsNode()
            .config[CalendarPanelStyleKey]

    /** 从语义树的文字布局结果里取出实际生效的 TextStyle（断言字号的唯一途径）。 */
    private fun SemanticsNodeInteraction.textStyle(): TextStyle {
        val layouts = mutableListOf<TextLayoutResult>()
        val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
        checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
        return layouts.first().layoutInput.style
    }

    private fun open(triggerText: String = "选择日期") {
        rule.onNodeWithText(triggerText).performClick()
        rule.waitForIdle()
    }

    @Suppress("LongParameterList")
    private fun setPicker(
        value: String = "",
        valueState: MutableState<String>? = null,
        onChange: (String) -> Unit = {},
        enabled: Boolean = true,
        clearable: Boolean = true,
        max: String? = null,
        maxState: androidx.compose.runtime.MutableState<String?>? = null,
        min: String? = null,
        minState: androidx.compose.runtime.MutableState<String?>? = null,
        id: String? = null,
        ariaLabel: String? = null,
        labels: DatePickerLabels = DatePickerLabels.Default,
        modifier: Modifier = Modifier,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                DatePicker(
                    value = valueState?.value ?: value,
                    onChange = onChange,
                    modifier = modifier,
                    enabled = enabled,
                    clearable = clearable,
                    max = maxState?.value ?: max,
                    min = minState?.value ?: min,
                    id = id,
                    ariaLabel = ariaLabel,
                    labels = labels,
                )
            }
        }
    }
}
