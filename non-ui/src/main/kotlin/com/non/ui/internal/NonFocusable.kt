package com.non.ui.internal

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 焦点环线宽：D-1 规定为 2dp，蓝本 `focus-visible:ring-2` 的等价量级。 */
private const val FOCUS_RING_WIDTH_DP = 2

/**
 * 仅供测试观测的语义标记：nonFocusRing 实际画出焦点环时置 true（测试用 expectValue
 * 断言真实组件节点，删掉接线会红）。正常运行不读它，也不进无障碍播报。
 */
internal val FocusRingApplied = SemanticsPropertyKey<Boolean>("NonFocusRingApplied")

/**
 * 焦点环的样式产物（D-1 单一来源）：只有线宽与颜色两个字段，颜色必须来自
 * [NonColors.accent]。输入件的 focus 边框也取这份产物，避免 Money / Quantity 另写一份。
 */
internal data class NonFocusStyle(
    val color: Color,
    val width: Dp,
)

/** [NonFocusStyle] 唯一查表入口；纯函数、非 @Composable，供样式完整性守卫断言。 */
internal object NonFocusStyles {
    fun resolve(colors: NonColors): NonFocusStyle =
        NonFocusStyle(
            color = colors.accent.toComposeColor(),
            width = FOCUS_RING_WIDTH_DP.dp,
        )
}

/**
 * 全库统一的焦点态（D-1）。
 *
 * 本类只保存「当前节点是否持有焦点」这一件事；输入模态（键盘 / 指针）由 Compose 的
 * [LocalInputModeManager] 统一给出，不再自行用 key / pointer 事件猜测。
 * 原因：Tab / D-pad 前进时按键派发给旧焦点节点，新焦点节点收不到任何 key 事件，
 * 自建模态追踪会让键盘聚焦时环延迟一拍才出现。读取系统的 mutableStateOf inputMode
 * 会自动触发重组，焦点环因此能在首次键盘聚焦时立即绘制。
 */
@Stable
internal class NonFocusState {
    /** 当前节点是否持有焦点。 */
    var isFocused: Boolean by mutableStateOf(false)
        private set

    /** 由 [nonFocusTracking] 的 onFocusChanged 调用。 */
    fun onFocusChanged(focused: Boolean) {
        isFocused = focused
    }

    /**
     * 是否应绘制焦点环：键盘模态 + 有焦点，二者缺一不可。
     * [keyboard] 由 @Composable 的 [nonFocusRing] 从 LocalInputModeManager 读取后传入，
     * 保持本类为普通对象，便于纯 JVM 单元测试与跨组件复用。
     */
    fun showFocusRing(keyboard: Boolean): Boolean = isFocused && keyboard
}

/** 在组合内创建焦点态；每个需要焦点环的控件各自持有一份。 */
@Composable
internal fun rememberNonFocusState(): NonFocusState = remember { NonFocusState() }

/**
 * 把焦点观察接到节点上。调用方仍需自己声明 `focusable()` / `clickable()` / 文本字段的焦点
 * 能力；本 modifier 只更新 [state]，并把焦点变化通知给 [onFocusChange]
 * （MoneyInput 用它做失焦归一化）。输入模态不再在这里观察，见 [nonFocusRing]。
 */
internal fun Modifier.nonFocusTracking(
    state: NonFocusState,
    onFocusChange: ((Boolean) -> Unit)? = null,
): Modifier =
    this.onFocusChanged { focusState ->
        state.onFocusChanged(focusState.isFocused)
        onFocusChange?.invoke(focusState.isFocused)
    }

/**
 * 焦点环本体：键盘模态且拥有焦点时，沿 [shape] 画 D-1 规定的 accent 2dp 描边。
 * 颜色从 LocalNonColors 读取，调用方无需（也不应）传入颜色。
 *
 * 画出环的同时给节点打上 [FocusRingApplied] 语义标记，测试据此在真实组件上断言
 * 「环已挂上/没挂上」，避免只在手工 Modifier 链上自证。
 */
@Composable
internal fun Modifier.nonFocusRing(
    state: NonFocusState,
    shape: Shape,
): Modifier {
    val style = NonFocusStyles.resolve(LocalNonColors.current)
    val keyboard = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val ringVisible = state.showFocusRing(keyboard)
    return if (ringVisible) {
        this
            .border(style.width, style.color, shape)
            .semantics { this[FocusRingApplied] = true }
    } else {
        this
    }
}

/**
 * 输入件边框取色：蓝本 `border-border-strong` 是常态，`focus:border-accent` 由**任何来源**的
 * 焦点触发（蓝本是 `:focus`，不是 `:focus-visible`）。焦点环才区分键盘模态，两者职责分离。
 *
 * 吃样式产物（style.border / style.focusColor）而非重新从调色板取值：保证测试断言的
 * 样式字段就是渲染真实消费的字段，InputStyle 恢复单一来源（R2）。
 */
internal interface NonFocusColorSource {
    /** 未聚焦边框色（蓝本 border-border-strong）。 */
    val border: Color

    /** 聚焦边框色（蓝本 focus:border-accent；与焦点环同色系，D-1）。 */
    val focusColor: Color
}

/** 按焦点态在样式产物的两个取值面之间选；纯函数，供样式完整性守卫断言。 */
internal fun NonFocusColorSource.pickBorder(focused: Boolean): Color = if (focused) focusColor else border

/** 输入件当前边框色：样式产物是唯一来源，不重新读调色板（R2）。 */
internal fun NonFocusState.inputBorderColor(s: NonFocusColorSource): Color = s.pickBorder(isFocused)
