package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconCalendar
import com.non.ui.internal.NonFocusColorSource
import com.non.ui.internal.NonFocusStyles
import com.non.ui.internal.NonPickerTrigger
import com.non.ui.internal.NonPopup
import com.non.ui.internal.inputBorderColor
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius
import com.non.ui.utils.pad2
import com.non.ui.utils.parseDateTimeInput

/**
 * DateTimePicker 的全部可覆盖文案。日历部分直接复用 [DatePickerLabels]，宿主可一并改掉
 * 月份导航 / "今天"等文案；默认参数即蓝本 DEFAULT 文案的 merge 语义。
 */
data class DateTimePickerLabels(
    val placeholder: String = "选择日期时间",
    val panel: String = "选择日期时间",
    val time: String = "时间",
    val hour: String = "小时",
    val minute: String = "分钟",
    val calendar: DatePickerLabels = DatePickerLabels.Default,
) {
    companion object {
        /** 蓝本默认文案。 */
        val Default = DateTimePickerLabels()
    }
}

/** 只选了日期（时间行未触碰）时的缺省时段（蓝本 DateTimePicker.tsx:21）。 */
private const val DEFAULT_TIME = "09:00"

/** 两位输入的可用数字位上限（蓝本 `.slice(0, 2)`）。 */
private const val TIME_DIGITS = 2
private const val MAX_HOUR = 23
private const val MAX_MINUTE = 59

/** "HH:mm" 中分钟段的起点（跳过两位小时与冒号）。 */
private const val MINUTE_START = 3

/** 蓝本 w-12 / px-1 py-1 / border / text-sm 的 dp/sp 平移。 */
private val FIELD_WIDTH = 48.dp
private val FIELD_PADDING = 4.dp
private val BORDER_WIDTH = 1.dp
private val ROW_GAP = 4.dp
private val FIELD_SIZE = 14.sp
private val LABEL_SIZE = 12.sp

/**
 * 时间行的视觉取值（D-7 桶①）。[border] / [focusColor] 由 [NonFocusColorSource] 统一给
 * D-1 的边框取色逻辑消费，字段全部被 [TimeField] / [DateTimePicker] 真实读取。
 */
internal data class TimeRowStyle(
    val labelText: Color,
    val divider: Color,
    val fieldContainer: Color,
    val fieldText: Color,
    val placeholder: Color,
    override val border: Color,
    override val focusColor: Color,
    val fieldWidth: Dp,
    val fieldShape: Shape,
    val fieldTextStyle: TextStyle,
    val borderWidth: Dp,
    val labelTextStyle: TextStyle,
) : NonFocusColorSource

/** [TimeRowStyle] 唯一查表入口：只吃令牌，颜色全部来自 [NonColors]。 */
internal object DateTimePickerStyles {
    fun resolve(
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): TimeRowStyle {
        val focus = NonFocusStyles.resolve(colors)
        return TimeRowStyle(
            labelText = colors.fgMuted.toComposeColor(),
            divider = colors.border.toComposeColor(),
            fieldContainer = colors.surface.toComposeColor(),
            fieldText = colors.fg.toComposeColor(),
            placeholder = colors.fgSubtle.toComposeColor(),
            border = colors.borderStrong.toComposeColor(),
            focusColor = focus.color,
            fieldWidth = FIELD_WIDTH,
            fieldShape = RoundedCornerShape(radius.sm.dp),
            fieldTextStyle = typography.mono.copy(fontSize = FIELD_SIZE),
            borderWidth = BORDER_WIDTH,
            labelTextStyle = typography.sans.copy(fontSize = LABEL_SIZE),
        )
    }
}

/** 组件内部唯一取色入口；测试在自定义调色板下调它验证消费路径（R4）。 */
@Composable
internal fun rememberTimeRowStyle(): TimeRowStyle =
    DateTimePickerStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)

/** 仅供测试观测：时间行把真实消费的样式产物挂到语义树，明暗双跑据此断言调色板。 */
internal val TimeRowStyleKey = SemanticsPropertyKey<TimeRowStyle>("NonTimeRowStyle")

/** 只保留数字且最多两位，对应蓝本 `replace(/\D/g, '').slice(0, 2)`。 */
private val digitsOnly =
    InputTransformation {
        val current = asCharSequence().toString()
        val cleaned = current.filter { it.isDigit() }.take(TIME_DIGITS)
        if (cleaned != current) replace(0, length, cleaned)
    }

/**
 * 两位数字时段输入：只允许数字，失焦/回车时补零并 clamp 到 [0, max] 后提交。
 * 清空视为放弃编辑并还原为外部值（不派发 onCommit）——这是蓝本 TimeField 的核心语义。
 *
 * 失焦来自 D-1 的 [nonFocusTracking]（任何模态的焦点离开都触发），焦点环由
 * [nonFocusRing] 只在键盘模态绘制；边框取色走 [NonFocusColorSource]，与全库输入件同形。
 */
@Suppress("LongParameterList")
@Composable
private fun TimeField(
    value: String,
    placeholder: String,
    label: String,
    max: Int,
    onCommit: (String) -> Unit,
    style: TimeRowStyle,
    modifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(value)
    val focus = rememberNonFocusState()
    val latestValue = rememberUpdatedState(value)
    val latestCommit = rememberUpdatedState(onCommit)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    val commit = {
        val raw = state.text.toString()
        val number = raw.toIntOrNull()
        if (raw.isEmpty() || number == null) {
            state.setTextAndPlaceCursorAtEnd(latestValue.value)
        } else {
            val clamped = pad2(number.coerceIn(0, max))
            state.setTextAndPlaceCursorAtEnd(clamped)
            if (clamped != latestValue.value) latestCommit.value(clamped)
        }
    }
    BasicTextField(
        state = state,
        modifier =
            modifier
                .width(style.fieldWidth)
                .semantics { contentDescription = label }
                .nonFocusTracking(focus) { focused ->
                    if (!focused) commit()
                }.nonFocusRing(focus, style.fieldShape),
        enabled = true,
        inputTransformation = digitsOnly,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        // 蓝本回车 preventDefault：不调用 Compose 默认动作，只提交本字段。
        onKeyboardAction = KeyboardActionHandler { commit() },
        textStyle = style.fieldTextStyle.copy(color = style.fieldText),
        decorator =
            TextFieldDecorator { innerTextField ->
                Box(
                    modifier =
                        Modifier
                            .clip(style.fieldShape)
                            .background(style.fieldContainer, style.fieldShape)
                            .border(style.borderWidth, focus.inputBorderColor(style), style.fieldShape)
                            .padding(FIELD_PADDING),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = style.placeholder,
                            style = style.fieldTextStyle,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
            },
    )
}

/**
 * 日期时间选择（蓝本 DateTimePicker.tsx:108-191）：月历面板 + 底部"时 : 分"两位输入。
 *
 * 草稿状态机（必锁）：[timeDraft] 为 null 表示时间行未被提交过。尚无日期时改时间只记草稿、
 * 不派发 onChange；选日期时把草稿时段（缺省 09:00）一并汇总。父级把值清成空串时撤回草稿，
 * 再次选日期回到缺省 09:00。选日期不收起弹层（还要校对时间），与 DatePicker 相反。
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun DateTimePicker(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    id: String? = null,
    ariaLabel: String? = null,
    labels: DateTimePickerLabels = DateTimePickerLabels.Default,
) {
    var open by remember { mutableStateOf(false) }
    var timeDraft by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(value) {
        if (value.isEmpty()) timeDraft = null
    }
    val parsed = parseDateTimeInput(value)
    val datePart = parsed?.date ?: ""
    val shownTime = timeDraft ?: parsed?.time ?: DEFAULT_TIME
    val hasTime = parsed != null || timeDraft != null
    val style = rememberTimeRowStyle()

    NonPickerTrigger(
        text = value.ifEmpty { null }?.replace('T', ' '),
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
            // 整块限宽到面板宽：NonPopup 容器是 wrapContentSize，时间行不锁宽会被
            // Row(SpaceBetween) + fillMaxWidth 撑到「窗口宽 - 弹层内距」，与 256dp 的
            // CalendarPanel 错位（标签贴左缘、字段贴右缘）。宽度契约由本组件自己兑。
            Column(modifier = Modifier.width(PANEL_WIDTH)) {
                CalendarPanel(
                    value = datePart,
                    onPick = { date -> onChange("${date}T$shownTime") },
                    labels = labels.calendar,
                )
                Spacer(Modifier.height(ROW_GAP))
                Box(Modifier.fillMaxWidth().height(BORDER_WIDTH).background(style.divider))
                Spacer(Modifier.height(ROW_GAP))
                Row(
                    modifier =
                        Modifier
                            .width(PANEL_WIDTH)
                            .semantics { this[TimeRowStyleKey] = style },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(labels.time, color = style.labelText, style = style.labelTextStyle)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimeField(
                            value = if (hasTime) shownTime.take(2) else "",
                            placeholder = DEFAULT_TIME.take(2),
                            label = labels.hour,
                            max = MAX_HOUR,
                            onCommit = { hour ->
                                val next = "$hour:${shownTime.drop(MINUTE_START)}"
                                timeDraft = next
                                if (datePart.isNotEmpty()) onChange("${datePart}T$next")
                            },
                            style = style,
                        )
                        // 冒号纯装饰（蓝本 span aria-hidden），清掉语义避免读屏播报冒号。
                        Text(
                            ":",
                            color = style.labelText,
                            style = style.fieldTextStyle,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                        TimeField(
                            value = if (hasTime) shownTime.drop(MINUTE_START) else "",
                            placeholder = DEFAULT_TIME.drop(MINUTE_START),
                            label = labels.minute,
                            max = MAX_MINUTE,
                            onCommit = { minute ->
                                val next = "${shownTime.take(2)}:$minute"
                                timeDraft = next
                                if (datePart.isNotEmpty()) onChange("${datePart}T$next")
                            },
                            style = style,
                        )
                    }
                }
            }
        }
    }
}
