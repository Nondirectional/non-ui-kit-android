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

/** 蓝本 disabled:opacity-50（Input.tsx:6）。 */
private const val DISABLED_ALPHA = 0.5f

/** 蓝本 px-3 py-2：1 Tailwind 单位 = 4px。 */
private val INPUT_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** 蓝本 border = 1px；focus-visible:ring-2 的线宽由 NonFocusStyles 统一给出。 */
private val BORDER_WIDTH = 1.dp

/** 蓝本 text-sm = 14px。 */
private const val TEXT_SIZE_SP = 14

/**
 * Input 的查表样式产物（蓝本 Input.tsx:6 的单条基础类串）：
 * [container] = bg-surface、[content] = text-fg、[border] = border-border-strong、
 * [placeholder] = placeholder:text-fg-subtle、[cursor] = focus:border-accent 同色系的光标、
 * [shape] = rounded-md、[padding] = px-3 py-2、[textStyle] = text-sm。
 *
 * [border] / [focusColor] 是边框颜色的两个真实取值（未聚焦 / 聚焦），由
 * [inputBorderColor] 按焦点态消费；焦点环线宽由 [NonFocusStyles] 统一给出（D-1），
 * 都来自 NonFocusStyles（D-1）。蓝本 `type` 默认 text 由 `keyboardOptions` 参数默认值承担，
 * 样式表不再单列字段。
 */
internal data class InputStyle(
    val container: Color,
    val content: Color,
    override val border: Color,
    val placeholder: Color,
    val cursor: Color,
    val shape: Shape,
    val padding: PaddingValues,
    val textStyle: TextStyle,
    val borderWidth: Dp,
    override val focusColor: Color,
) : NonFocusColorSource

/** Input 无视觉变体（蓝本只有一个 INPUT_CLASS），故样式表为 internal。 */
internal object InputStyles {
    /** 纯函数、非 @Composable：输入只有颜色/圆角/字体令牌，便于样式完整性守卫断言。 */
    fun resolve(
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): InputStyle {
        val focus = NonFocusStyles.resolve(colors)
        return InputStyle(
            container = colors.surface.toComposeColor(),
            content = colors.fg.toComposeColor(),
            border = colors.borderStrong.toComposeColor(),
            placeholder = colors.fgSubtle.toComposeColor(),
            cursor = colors.accent.toComposeColor(),
            shape = RoundedCornerShape(radius.md.dp),
            padding = INPUT_PADDING,
            textStyle = typography.sans.copy(fontSize = TEXT_SIZE_SP.sp),
            borderWidth = BORDER_WIDTH,
            focusColor = focus.color,
        )
    }
}

/**
 * Input 的样式解析 hook（组件内部唯一取色入口）：从三个 CompositionLocal 读令牌后
 * 查表。测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors
 * 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberInputStyle(): InputStyle =
    InputStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)

/**
 * 原生 input 薄封装（蓝本 Input.tsx:8-13）：单行文本、受控值、placeholder 透传、
 * 自绘 border / 圆角 / 内距。用 BasicTextField(state:) 而不是 M3 TextField，避免浮动标签
 * 与带底描边偏离蓝本语义；装饰写在 [TextFieldDecorator] 里，边框与内距仍是单一来源。
 *
 * 蓝本差异：没有 className / ref 概念；外部布局走 [modifier]，焦点可达性走 [focusRequester]，
 * `:focus-visible` 由 [nonFocusRing] 承担（键盘焦点才画 accent 2dp 环，点击不画）。
 */
@Suppress("LongParameterList")
@Composable
fun Input(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
) {
    val style = rememberInputStyle()
    val focusState = rememberNonFocusState()
    // 边框颜色由焦点态从样式产物里取值（未聚焦 style.border / 聚焦 style.focusColor），
    // 保证测试锁定的字段就是渲染消费的字段；蓝本 type 默认 text 由 keyboardOptions 默认值承担。

    BasicTextField(
        state = state,
        modifier =
            modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .nonFocusTracking(focusState, onFocusChange)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .nonFocusRing(focusState, style.shape),
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        inputTransformation = inputTransformation,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style.textStyle.copy(color = style.content),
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
                            color = style.placeholder,
                            style = style.textStyle,
                            maxLines = 1,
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
 * 受控值重载：蓝本 `<Input value={...} onChange={...} />` 的写法。内部仍持有 TextFieldState
 * （R1 的统一基座），外部值变化时同步回状态，用户输入通过 snapshotFlow 回写回调。
 *
 * 参数较多与上面的状态版一致，两个入口只在「状态归谁管」上不同。
 *
 * 注意：外部值变更经 rememberSyncedTextFieldState 写回时会把光标移到末尾并清掉 IME 组词，
 * 宿主对输入做实时变换（千分位、大小写）时需要意识到这一点。
 */
@Suppress("LongParameterList")
@Composable
fun Input(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    Input(
        state = state,
        modifier = modifier,
        enabled = enabled,
        placeholder = placeholder,
        focusRequester = focusRequester,
        onFocusChange = onFocusChange,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        inputTransformation = inputTransformation,
    )
}
