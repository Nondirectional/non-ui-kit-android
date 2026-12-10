package com.non.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.non.ui.internal.DecimalNormalize

/** 蓝本 MoneyInput.tsx 的默认 precision（金额场景 2 位小数）。 */
internal object MoneyInputDefaults {
    const val PRECISION = 2
    const val PLACEHOLDER = "0.00"
}

/** 蓝本 QuantityInput.tsx 的默认 precision（计量 4 位小数）。 */
internal const val QUANTITY_PRECISION = 4

/** 蓝本 QuantityInput.tsx 的默认 placeholder。 */
internal const val QUANTITY_PLACEHOLDER = "0.0000"

/**
 * 输入时的非法字符过滤（蓝本 onChange 里的 `sanitize` 步骤，R4）：字母、空格、第二个小数点
 * 在敲键瞬间就被剔除；负号按 [allowNegative] 过滤。作为 InputTransformation 挂在
 * BasicTextField 上，每次缓冲区变化后自动执行。
 */
internal class MoneyFilterTransformation(
    // 非 private：守卫测试要断言产物上的过滤极性。
    val allowNegative: Boolean,
) : InputTransformation {
    // InputTransformation 的 transformInput 在 Kotlin 里以扩展函数形式 override。
    override fun TextFieldBuffer.transformInput() {
        val raw = asCharSequence().toString()
        val sanitized = DecimalNormalize.sanitize(raw, allowNegative)
        if (sanitized != raw) {
            // 0..length 全量替换：过滤只删字符，长度不会越界。
            replace(0, length, sanitized)
        }
    }
}

/**
 * 提交时归一化（蓝本 `commit` 的 Decimal 段，R2）：BigDecimal(HALF_UP) 规整到 [precision] 位；
 * 空白草稿返回 ""（R3，不是 "0"）；非法串返回 null（蓝本 catch 分支：不回调、原值不动）。
 * 抽成 internal 纯函数便于在不渲染的前提下单测判定分支。
 */
internal fun normalizeDraft(
    draft: String,
    precision: Int,
): String? = if (draft.isBlank()) "" else DecimalNormalize.normalize(draft, precision)

/**
 * Money / Quantity 共用的查表样式产物：过滤转换链 + 键盘选项（decimal 键盘、IME 动作 Done）。
 * 视觉（颜色/边框/焦点环）全部复用 Input，故无颜色字段，也就没有「颜色 ∈ NonColors」守卫
 * 可写（D-7 的守卫按「有取色」条件触发）；守卫只锁转换链与键盘选项的真实行为。
 */
internal data class MoneyInputStyle(
    val filterTransformation: InputTransformation,
    val keyboardOptions: KeyboardOptions,
)

/** Money / Quantity 样式表：纯函数、非 @Composable，供守卫断言与组件消费同一产物。 */
internal object MoneyInputStyles {
    fun resolve(allowNegative: Boolean): MoneyInputStyle =
        MoneyInputStyle(
            filterTransformation = MoneyFilterTransformation(allowNegative),
            // IME 动作固定 Done：onKeyboardAction 是单一处理器，Done / Next / Go 任一触发
            // 都走 commit（D-4 触发点二），蓝本无 imeAction 概念，不设参数。
            keyboardOptions =
                KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
        )
}

/**
 * 金额/数量输入的状态版（受控双入口中的非受控侧，蓝本 ref 转发的 Compose 等价物）：
 * 调用方持有 [TextFieldState]，组件只加「草稿 → 归一化」提交状态机，归一化结果经
 * [onValueChange] 回调。测试用它构造组词态（见 MoneyInputTest 的 D-4 用例）。
 *
 * 提交只读 `state.text`、不写回 state——组词（composition）区域在提交后原样保留。
 */
@Composable
@Suppress("LongParameterList")
fun MoneyInput(
    state: TextFieldState,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    precision: Int = MoneyInputDefaults.PRECISION,
    placeholder: String? = MoneyInputDefaults.PLACEHOLDER,
    allowNegative: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val style = MoneyInputStyles.resolve(allowNegative)
    // 记录「当前是否聚焦」，用于识别聚焦 → 失焦的下降沿：挂载时的初始 false 不算失焦，
    // 否则组件一挂载就会对宿主值做一次多余的归一化回调。
    var hasFocus by remember { mutableStateOf(false) }
    // 去重基线：上次已回调宿主的值（提交不改写 state，草稿会保留，重复失焦时靠它去重）。
    var lastEmitted by remember { mutableStateOf<String?>(null) }

    // 提交动作（失焦 / IME 动作 / 硬件 Enter 共用，蓝本 commit）：归一化草稿后回调宿主。
    // 与上次回调值相同则跳过（等值噪声抑制；受控重载另由 remember(value) 重建兕底）。
    fun commit() {
        val normalized = normalizeDraft(state.text.toString(), precision) ?: return
        if (normalized != lastEmitted) {
            lastEmitted = normalized
            onValueChange(normalized)
        }
    }

    Input(
        state = state,
        modifier =
            modifier
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                // 硬件 Enter（含小键盘）：preview 阶段拦截（蓝本 onKeyDown Enter → commit）。
                .onPreviewKeyEvent { event ->
                    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (event.type == KeyEventType.KeyDown && enter) {
                        commit()
                        true
                    } else {
                        false
                    }
                },
        enabled = enabled,
        placeholder = placeholder,
        focusRequester = focusRequester,
        onFocusChange = { focused ->
            // D-4 触发点一：任何来源的失焦（点别处 / IME 收起 / Tab 走焦）都归一化。
            // 不看 composition：组词未上屏时失焦同样回写（R5 的分水岭行为）。
            if (hasFocus && !focused) commit()
            hasFocus = focused
        },
        keyboardOptions = style.keyboardOptions,
        onKeyboardAction = {
            // D-4 触发点二：IME 动作（Done / Next / Go 任一都落到这个单一处理器）。
            commit()
        },
        inputTransformation = style.filterTransformation,
    )
}

/**
 * 金额输入（蓝本 MoneyInput.tsx）：聚焦时用原始草稿自由编辑，失焦或回车时归一化到
 * [precision] 位小数回写——受控 value 始终是规整字符串。非法/空输入保持原值不变。
 * 基座与视觉完全复用 [Input]（同款边框/焦点环/占位），本组件只加「草稿→归一化」状态机。
 *
 * 归一化触发点（D-4 拍板，三者任一）：`FocusState.isFocused` 变 false ∪ IME 动作
 * （Done / Next / Go）∪ 硬件 Enter（onPreviewKeyEvent）。**不做 composition 特判**：
 * 组词未上屏时失焦也照常归一化回写，否则会制造「点击别处不回写」的静默不一致。
 *
 * 受控同步模型（蓝本 `editing ? draft : value` 的等价物）：state 按 [value] 重建——外部
 * 值变化即整体重放（光标到末尾、进行中的组词被清空，与 React 换受控 value 重挂同构）；
 * 键入不改受控值，只有 commit 回调后宿主 setState 才会让 value（进而 state）更新。
 *
 * @param value 受控值（归一化后的字符串，如 "12.50"）。
 * @param onValueChange 归一化后的值回调（失焦 / 回车时触发；空输入回调 ""）。
 * @param precision 小数位，默认 2（金额）；数量场景用 [QuantityInput] 的 4 位预设。
 * @param allowNegative 允许负数（默认 false，输入中的负号会被过滤）。
 */
@Composable
@Suppress("LongParameterList")
fun MoneyInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    precision: Int = MoneyInputDefaults.PRECISION,
    placeholder: String? = MoneyInputDefaults.PLACEHOLDER,
    allowNegative: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    // key = value：受控值变化时重建编辑面（见 KDoc 的受控同步模型）。
    val state = remember(value) { TextFieldState(value) }
    MoneyInput(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        precision = precision,
        placeholder = placeholder,
        allowNegative = allowNegative,
        focusRequester = focusRequester,
    )
}

/**
 * QuantityInput 的重载在 QuantityInput.kt：MoneyInput 的计量精度预设，本体不在此重复。
 */
