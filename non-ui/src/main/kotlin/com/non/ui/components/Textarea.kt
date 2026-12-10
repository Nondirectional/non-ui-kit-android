package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.internal.NonFocusColorSource
import com.non.ui.internal.NonFocusStyles
import com.non.ui.internal.inputBorderColor
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.internal.rememberSyncedTextFieldState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/** 蓝本 disabled:opacity-50（Textarea.tsx:7）。 */
private const val DISABLED_ALPHA = 0.5f

/** 蓝本 px-3 py-2。 */
private val TEXTAREA_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** 蓝本 border = 1px。 */
private val BORDER_WIDTH = 1.dp

/** 蓝本 text-sm = 14px；leading-relaxed = 1.625 × 14 = 22.75px；dense 回落 20px。 */
private const val TEXT_SIZE_SP = 14
private const val RELAXED_LINE_HEIGHT_SP = 22.75f
private const val DENSE_LINE_HEIGHT_SP = 20

/** 蓝本 max-w 不设限；rows 由调用方通过 [minLines] / [maxLines] 控制。 */
private const val DEFAULT_MIN_LINES = 1

/**
 * 蓝本 Textarea.tsx:6-13 的两档行高：Normal 带 `leading-relaxed`，Dense 去掉它，
 * 让首行高度与 h-9 按钮行对齐（ChatComposer 的 dense 用法）。
 */
enum class TextareaDensity { Normal, Dense }

/**
 * Textarea 的查表样式产物（蓝本 TEXTAREA_CLASS / TEXTAREA_DENSE_CLASS）：
 * 与 [InputStyle] 同源的基础视觉 + [lineHeight]（leading-relaxed）。Compose 无原生 resize
 * 手柄，蓝本 resize-none 天然成立，不设死字段（见组件 KDoc）。
 * [border] / [focusColor] 是边框颜色的两个真实取值（未聚焦 / 聚焦），由
 * [inputBorderColor] 按焦点态消费；焦点环线宽由 [NonFocusStyles] 统一给出（D-1），
 * 都来自 NonFocusStyles（D-1）。
 */
data class TextareaStyle(
    val container: Color,
    val content: Color,
    override val border: Color,
    val placeholder: Color,
    val cursor: Color,
    val shape: Shape,
    val padding: PaddingValues,
    val textStyle: TextStyle,
    val lineHeight: TextUnit,
    val borderWidth: Dp,
    override val focusColor: Color,
) : NonFocusColorSource

/** 有 dense / normal 两档，按 R8 约定公开样式表。 */
object TextareaStyles {
    /** 纯函数、非 @Composable：颜色/圆角/字体令牌全部由调用方注入。 */
    fun resolve(
        density: TextareaDensity,
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): TextareaStyle {
        val focus = NonFocusStyles.resolve(colors)
        val lineHeight =
            if (density == TextareaDensity.Dense) DENSE_LINE_HEIGHT_SP.sp else RELAXED_LINE_HEIGHT_SP.sp
        return TextareaStyle(
            container = colors.surface.toComposeColor(),
            content = colors.fg.toComposeColor(),
            border = colors.borderStrong.toComposeColor(),
            placeholder = colors.fgSubtle.toComposeColor(),
            cursor = colors.accent.toComposeColor(),
            shape = RoundedCornerShape(radius.md.dp),
            padding = TEXTAREA_PADDING,
            textStyle =
                typography.sans.copy(
                    fontSize = TEXT_SIZE_SP.sp,
                    lineHeight = lineHeight,
                ),
            lineHeight = lineHeight,
            borderWidth = BORDER_WIDTH,
            focusColor = focus.color,
        )
    }
}

/**
 * Textarea 的样式解析 hook（组件内部唯一取色入口）：从三个 CompositionLocal 读令牌后
 * 查表。测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors
 * 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberTextareaStyle(density: TextareaDensity): TextareaStyle =
    TextareaStyles.resolve(density, LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)

/**
 * 多行输入（蓝本 Textarea.tsx:15-19 的原生 textarea 薄封装）。
 *
 * 与 [Input] 同形态：BasicTextField + TextFieldState 自绘装饰，不引入 M3 OutlinedTextField
 * （浮动标签与蓝本语义不符）。焦点边框由 D-1 的 NonFocusable 派生，键盘焦点才换 accent。
 * Compose 没有原生 resize 手柄，蓝本 resize-none 天然成立，样式表不设 resize 字段。
 *
 * @param state 由调用方持有的 TextFieldState（受控优先；程序化修改直接作用在 state 上）。
 * @param modifier 外部布局修饰符（蓝本 className 的等价物），内部样式不会被覆盖。
 * @param enabled 可用性；false 时不可编辑、不可聚焦且整体 alpha 0.5。
 * @param placeholder 占位文案，输入为空时显示。
 * @param density Normal 为默认行高，Dense 用于与按钮行对齐的紧凑场景。
 * @param focusRequester 可选焦点请求器（蓝本 ref 转发的 Compose 写法）。
 * @param onFocusChange 焦点变化回调，Money / Quantity 等消费方用它做失焦归一化。
 * @param minLines 最少显示行数（蓝本 rows）。
 * @param maxLines 最多显示行数；超出后内部滚动。
 *
 * 参数超出 detekt 阈值是逐项对齐蓝本 textarea 属性与 Compose 焦点/IME 能力的代价。
 */
@Suppress("LongParameterList")
@Composable
fun Textarea(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    density: TextareaDensity = TextareaDensity.Normal,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    minLines: Int = DEFAULT_MIN_LINES,
    maxLines: Int = Int.MAX_VALUE,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    // 边框颜色由焦点态从样式产物里取值（未聚焦 style.border / 聚焦 style.focusColor），
    // 保证测试锁定的字段就是渲染消费的字段。
    val focusState = rememberNonFocusState()
    val style = rememberTextareaStyle(density)

    BasicTextField(
        state = state,
        modifier =
            modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .nonFocusTracking(focusState, onFocusChange)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .nonFocusRing(focusState, style.shape),
        enabled = enabled,
        inputTransformation = inputTransformation,
        textStyle = style.textStyle.copy(color = style.content),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = TextFieldLineLimits.MultiLine(minLines, maxLines),
        cursorBrush = SolidColor(style.cursor),
        decorator =
            TextFieldDecorator { innerTextField ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(style.container, style.shape)
                            .border(
                                style.borderWidth,
                                focusState.inputBorderColor(style),
                                style.shape,
                            ).padding(style.padding),
                ) {
                    if (state.text.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = style.textStyle,
                            color = style.placeholder,
                            // 占位是纯视觉提示，字段本身已承载文本语义；不清空会与字段值双读。
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                    innerTextField()
                }
            },
    )
}

/**
 * 受控重载：蓝本 `value` + `onChange` 写法的等价物。内部仍用 TextFieldState 承载编辑，
 * 外部值变化时同步进 state，用户输入通过 snapshotFlow 回传，避免消费方各写一份同步。
 * 参数较多与状态版一致，两个入口只在「状态归谁管」上不同。
 * 外部值变更经 rememberSyncedTextFieldState 写回时会把光标移到末尾并清掉 IME 组词，
 * 宿主对输入做实时变换（千分位、大小写）时需要意识到这一点。
 */
@Suppress("LongParameterList")
@Composable
fun Textarea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    density: TextareaDensity = TextareaDensity.Normal,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    minLines: Int = DEFAULT_MIN_LINES,
    maxLines: Int = Int.MAX_VALUE,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    Textarea(
        state = state,
        modifier = modifier,
        enabled = enabled,
        placeholder = placeholder,
        density = density,
        focusRequester = focusRequester,
        onFocusChange = onFocusChange,
        minLines = minLines,
        maxLines = maxLines,
        inputTransformation = inputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
    )
}
