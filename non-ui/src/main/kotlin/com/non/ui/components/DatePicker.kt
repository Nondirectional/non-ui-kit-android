package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconCalendar
import com.non.ui.icons.IconChevronLeft
import com.non.ui.icons.IconChevronRight
import com.non.ui.internal.LabelsZh
import com.non.ui.internal.NonPickerTrigger
import com.non.ui.internal.NonPopup
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius
import com.non.ui.utils.MonthCell
import com.non.ui.utils.addMonths
import com.non.ui.utils.buildMonthMatrix
import com.non.ui.utils.parseDateInput
import com.non.ui.utils.todayInput

/**
 * 周一起始的表头（蓝本 DatePicker.tsx:49；JS getDay 周日=6，故"一"排第一）。
 * 与蓝本同文件导出，属于对外契约（月/周日历视图复用同一惯例）。
 */
val WEEKDAY_LABELS: List<String> = listOf("一", "二", "三", "四", "五", "六", "日")

/** 面板初始展示月；[m] 保持 1 基人类月，与 DateUtils 的 YearMonthDay 同形。 */
data class CalendarMonth(
    val y: Int,
    val m: Int,
)

/**
 * DatePicker / CalendarPanel 的全部可覆盖文案。默认值取自蓝本，调用方只改要改的字段
 * （data class 默认参数即蓝本 `{ ...DEFAULT, ...labels }` 的 merge 语义）。
 * [dayLabel] 是日期格可读语义的名字模板，宿主做国际化时可换掉而不用改渲染代码。
 */
data class DatePickerLabels(
    val placeholder: String = "选择日期",
    val panel: String = "选择日期",
    val clear: String = LabelsZh.CLEAR,
    val today: String = LabelsZh.TODAY,
    val previousMonth: String = "上个月",
    val nextMonth: String = "下个月",
    val selectedState: String = "已选中",
    val dayLabel: (Int, Int, Int) -> String = { y, m, d -> "${y}年${m}月${d}日" },
    val weekdays: List<String> = WEEKDAY_LABELS,
) {
    companion object {
        /** 蓝本默认文案。 */
        val Default = DatePickerLabels()
    }
}

/**
 * 月历面板的全部视觉取值（D-7 桶①）。字段全部被 [CalendarPanel] 真实消费，
 * 不存在"只被测试自证"的死字段；[CalendarPanelStyles.resolve] 是唯一查表入口。
 */
internal data class CalendarPanelStyle(
    val width: Dp,
    val headerText: Color,
    val navTint: Color,
    val weekdayText: Color,
    val dayText: Color,
    val selectedContainer: Color,
    val selectedText: Color,
    val todayAccent: Color,
    val divider: Color,
    val footerText: Color,
    val disabledAlpha: Float,
    val cellSize: Dp,
    val headerHeight: Dp,
    val markWidth: Dp,
    val cellShape: Shape,
    val headerTextStyle: TextStyle,
    val dayTextStyle: TextStyle,
    val weekdayTextStyle: TextStyle,
    val footerTextStyle: TextStyle,
)

/** [CalendarPanelStyles.resolve] 的纯函数查表：只吃令牌，颜色全部来自 [NonColors]。 */
internal object CalendarPanelStyles {
    fun resolve(
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): CalendarPanelStyle =
        CalendarPanelStyle(
            width = PANEL_WIDTH,
            headerText = colors.fg.toComposeColor(),
            navTint = colors.fgMuted.toComposeColor(),
            weekdayText = colors.fgMuted.toComposeColor(),
            dayText = colors.fg.toComposeColor(),
            selectedContainer = colors.accent.toComposeColor(),
            selectedText = colors.accentFg.toComposeColor(),
            todayAccent = colors.accent.toComposeColor(),
            divider = colors.border.toComposeColor(),
            footerText = colors.fgMuted.toComposeColor(),
            disabledAlpha = DISABLED_ALPHA,
            cellSize = CELL_SIZE,
            headerHeight = HEADER_HEIGHT,
            markWidth = MARK_WIDTH,
            cellShape = RoundedCornerShape(radius.sm.dp),
            headerTextStyle = typography.sans.copy(fontSize = HEADER_SIZE),
            dayTextStyle = typography.mono.copy(fontSize = DAY_SIZE),
            weekdayTextStyle = typography.sans.copy(fontSize = WEEKDAY_SIZE),
            footerTextStyle = typography.sans.copy(fontSize = FOOTER_SIZE),
        )
}

/** 组件内部唯一取色入口；测试在自定义调色板下调它验证消费路径（R4）。 */
@Composable
internal fun rememberCalendarPanelStyle(): CalendarPanelStyle =
    CalendarPanelStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)

/**
 * 仅供测试观测的语义标记：面板把真正消费的样式产物挂上来，明暗双跑即可断言
 * "渲染用的调色板"而不是"渲染出来了"。正常运行不读它，也不进无障碍播报。
 */
internal val CalendarPanelStyleKey = SemanticsPropertyKey<CalendarPanelStyle>("NonCalendarPanelStyle")

/** 弹层存在性判据：DatePicker 选完即收起，DateTimePicker 选完仍展开。 */
internal const val CALENDAR_PANEL_TAG = "non-calendar-panel"

/** 周七列表头的可寻址 testTag（D-7 桶③：周一起始靠实测列位置断言）。 */
internal const val WEEKDAY_TAG = "non-weekday"

/** 蓝本 w-64 = 256px，1 Tailwind 单位 = 4px（DateTimePicker 的时间行块同源共用）。 */
internal val PANEL_WIDTH = 256.dp

/** 蓝本 h-8 w-8 的日期格 / h-7 的表头 / ring-1 / px-1 的导航间距。 */
private val CELL_SIZE = 32.dp
private val HEADER_HEIGHT = 28.dp
private val MARK_WIDTH = 1.dp
private val GRID_GAP = 4.dp

/** 蓝本 disabled:opacity-40。 */
private const val DISABLED_ALPHA = 0.4f

/** 蓝本 text-sm / text-xs（跨年翻月的进位实现已收口到 DateUtils.addMonths）。 */
private val HEADER_SIZE = 14.sp
private val DAY_SIZE = 14.sp
private val WEEKDAY_SIZE = 12.sp
private val FOOTER_SIZE = 12.sp

/** 蓝本底栏按钮 `rounded-sm px-2 py-1`（px = 8dp、py = 4dp，原先的 4/2dp 只有蓝本一半）。 */
private val FOOTER_BTN_PADDING_HORIZONTAL = 8.dp
private val FOOTER_BTN_PADDING_VERTICAL = 4.dp

/** 初始展示月：有值取选中值所在月，无值取今天（全部走 DateUtils，不另写日期运算）。 */
private fun defaultViewMonth(value: String): CalendarMonth {
    val parsed = parseDateInput(value)
    if (parsed != null) return CalendarMonth(parsed.y, parsed.m)
    val now = checkNotNull(parseDateInput(todayInput()))
    return CalendarMonth(now.y, now.m)
}

/**
 * 月历面板本体（周一起始 + 上/下月导航 + 今日描边 + 选中实心 + 底部快捷行）。
 * DatePicker / DateTimePicker 的弹层共用；不自带弹层开关语义。
 *
 * "今天"与日期格的禁用判定直接比较 'yyyy-MM-dd' 字符串（定宽格式字典序＝时间序），
 * 闭区间语义由 `iso > max` / `iso < min` 的严格不等号保证，边界当日可选。
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun CalendarPanel(
    value: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    showToday: Boolean = true,
    initialMonth: CalendarMonth? = null,
    max: String? = null,
    min: String? = null,
    labels: DatePickerLabels = DatePickerLabels.Default,
) {
    val style = rememberCalendarPanelStyle()
    var view by remember { mutableStateOf(initialMonth ?: defaultViewMonth(value)) }
    val weeks = buildMonthMatrix(view.y, view.m)
    val today = todayInput()
    val showFooter = onClear != null || showToday

    Column(
        modifier =
            modifier
                .width(style.width)
                .testTag(CALENDAR_PANEL_TAG)
                .semantics { this[CalendarPanelStyleKey] = style },
    ) {
        MonthHeader(
            view,
            labels,
            style,
            // 翻月进位走 DateUtils.addMonths（R6：组件内不自写日期运算）。
            onPrev = {
                view =
                    with(addMonths(view.y, view.m, -1)) {
                        CalendarMonth(y, m)
                    }
            },
            onNext = {
                view =
                    with(addMonths(view.y, view.m, 1)) {
                        CalendarMonth(y, m)
                    }
            },
        )
        WeekdayRow(labels, style)
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DayCell(cell, value, today, max, min, labels, style, onPick)
                    }
                }
            }
        }
        if (showFooter) {
            FooterRow(today, onClear, showToday, max, min, labels, style, onPick)
        }
    }
}

/** 表头：左为"yyyy年m月"，右为上/下月导航（aria-label 由 labels 提供）。 */
@Suppress("LongParameterList")
@Composable
private fun MonthHeader(
    view: CalendarMonth,
    labels: DatePickerLabels,
    style: CalendarPanelStyle,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = GRID_GAP),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("${view.y}年${view.m}月", color = style.headerText, style = style.headerTextStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(GRID_GAP)) {
            Icon(
                imageVector = IconChevronLeft,
                contentDescription = labels.previousMonth,
                modifier =
                    Modifier
                        .size(style.cellSize)
                        .clip(style.cellShape)
                        .clickable(role = Role.Button, onClick = onPrev),
                tint = style.navTint,
            )
            Icon(
                imageVector = IconChevronRight,
                contentDescription = labels.nextMonth,
                modifier =
                    Modifier
                        .size(style.cellSize)
                        .clip(style.cellShape)
                        .clickable(role = Role.Button, onClick = onNext),
                tint = style.navTint,
            )
        }
    }
}

/** 周一起始表头；testTag 让测试用真实布局位置锁列序（不靠硬编码文案比对）。 */
@Composable
private fun WeekdayRow(
    labels: DatePickerLabels,
    style: CalendarPanelStyle,
) {
    Row(modifier = Modifier.fillMaxWidth().height(style.headerHeight)) {
        labels.weekdays.forEachIndexed { index, label ->
            Box(
                modifier = Modifier.weight(1f).testTag("$WEEKDAY_TAG-$index"),
                contentAlignment = Alignment.Center,
            ) {
                // 列序契约由 testTag + 布局位置锁死（周一起始）；文字保留语义
                // （读屏要能念出「一…日」，文案可经 labels.weekdays 覆盖）。
                Text(
                    label,
                    color = style.weekdayText,
                    style = style.weekdayTextStyle,
                )
            }
        }
    }
}

/** 单个日期格：补位格只占位不参与语义；在月格按选中/今天/禁用三态渲染并给可读语义。 */
@Suppress("LongParameterList")
@Composable
private fun DayCell(
    cell: MonthCell,
    value: String,
    today: String,
    max: String?,
    min: String?,
    labels: DatePickerLabels,
    style: CalendarPanelStyle,
    onPick: (String) -> Unit,
) {
    if (!cell.inMonth) {
        Spacer(Modifier.size(style.cellSize))
        return
    }
    val iso = cell.toString()
    val isSelected = iso == value
    val isToday = iso == today
    val disabled = (max != null && iso > max) || (min != null && iso < min)
    val shape = style.cellShape

    Box(
        modifier =
            Modifier
                .size(style.cellSize)
                .clip(shape)
                .then(if (isSelected) Modifier.background(style.selectedContainer, shape) else Modifier)
                .then(
                    if (isToday && !isSelected) {
                        Modifier.border(style.markWidth, style.todayAccent, shape)
                    } else {
                        Modifier
                    },
                ).alpha(if (disabled) style.disabledAlpha else 1f)
                .clickable(enabled = !disabled, role = Role.Button) { onPick(iso) }
                .semantics {
                    contentDescription = labels.dayLabel(cell.y, cell.m, cell.d)
                    selected = isSelected
                    // 非今天非选中不设置 stateDescription，避免读屏播报空串。
                    dayStateDescription(isSelected, isToday, labels)?.let { stateDescription = it }
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cell.d.toString(),
            color =
                if (isSelected) {
                    style.selectedText
                } else if (isToday) {
                    style.todayAccent
                } else {
                    style.dayText
                },
            style = style.dayTextStyle,
            // 日期文本并进父节点的 contentDescription 播报（蓝本 button 自文本），
            // 子 Text 不再单独成节点，避免读屏双读；测试走 contentDescription 匹配不受影响。
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/**
 * 日期格状态播报：选中与今天可同时成立，按“先今天后选中”拼接；两者都不是时返回 null
 * （调用方不设置该属性，而不是写入空串）。
 */
private fun dayStateDescription(
    isSelected: Boolean,
    isToday: Boolean,
    labels: DatePickerLabels,
): String? =
    buildList {
        if (isToday) add(labels.today)
        if (isSelected) add(labels.selectedState)
    }.joinToString("，").ifEmpty { null }

/** 底部快捷行：清除在左、今天在右；今天的禁用条件与日期格同一套 min/max 判定。 */
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun FooterRow(
    today: String,
    onClear: (() -> Unit)?,
    showToday: Boolean,
    max: String?,
    min: String?,
    labels: DatePickerLabels,
    style: CalendarPanelStyle,
    onPick: (String) -> Unit,
) {
    Spacer(Modifier.height(GRID_GAP))
    Box(Modifier.fillMaxWidth().height(style.markWidth).background(style.divider))
    Spacer(Modifier.height(GRID_GAP))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        if (onClear != null) {
            Text(
                text = labels.clear,
                color = style.footerText,
                style = style.footerTextStyle,
                modifier =
                    Modifier
                        .clickable(role = Role.Button, onClick = onClear)
                        .padding(horizontal = FOOTER_BTN_PADDING_HORIZONTAL, vertical = FOOTER_BTN_PADDING_VERTICAL),
            )
            Spacer(Modifier.weight(1f))
        }
        if (showToday) {
            val todayDisabled = (max != null && today > max) || (min != null && today < min)
            Text(
                text = labels.today,
                color = style.footerText,
                style = style.footerTextStyle,
                modifier =
                    Modifier
                        .alpha(if (todayDisabled) style.disabledAlpha else 1f)
                        .clickable(enabled = !todayDisabled, role = Role.Button) { onPick(today) }
                        .padding(horizontal = FOOTER_BTN_PADDING_HORIZONTAL, vertical = FOOTER_BTN_PADDING_VERTICAL),
            )
        }
    }
}

/**
 * 全站日期选择基础组件（蓝本 DatePicker.tsx:169-232）：自建周一起始月历 + NonPopup 弹层。
 * 触发器是 NonPickerTrigger 的 Input 外观按钮，日历图标对齐蓝本 IconCalendar。
 *
 * [id] 是蓝本 `id`（label htmlFor / E2E locator）的 Compose 等价物：落到触发器的 testTag；
 * [ariaLabel] 走 NonPickerTrigger 既有的 contentDescription 约定。选定即收起，与
 * DateTimePicker 的"选完还要校对时间、保持展开"相反。
 */
@Suppress("LongParameterList")
@Composable
fun DatePicker(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    clearable: Boolean = true,
    max: String? = null,
    min: String? = null,
    id: String? = null,
    ariaLabel: String? = null,
    labels: DatePickerLabels = DatePickerLabels.Default,
) {
    var open by remember { mutableStateOf(false) }
    NonPickerTrigger(
        text = value.ifEmpty { null },
        placeholder = labels.placeholder,
        onOpen = { open = true },
        enabled = enabled,
        icon = IconCalendar,
        ariaLabel = ariaLabel,
        modifier = if (id != null) modifier.testTag(id) else modifier,
    )
    if (open) {
        NonPopup(
            onDismissRequest = { open = false },
            modifier = Modifier.semantics { contentDescription = labels.panel },
        ) {
            CalendarPanel(
                value = value,
                onPick = { picked ->
                    onChange(picked)
                    open = false
                },
                onClear =
                    if (clearable) {
                        {
                            onChange("")
                            open = false
                        }
                    } else {
                        null
                    },
                max = max,
                min = min,
                labels = labels,
            )
        }
    }
}
