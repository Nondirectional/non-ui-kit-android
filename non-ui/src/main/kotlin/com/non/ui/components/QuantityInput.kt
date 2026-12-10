package com.non.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester

/**
 * QuantityInput 受控入口（蓝本 QuantityInput.tsx）：[MoneyInput] 的计量精度预设——
 * 默认 4 位小数、占位 "0.0000"、不允许负数；数值归一化逻辑完全复用
 * （Decimal 精度、草稿编辑、失焦回写），语义区别于金额输入，参数形状与 MoneyInput 对齐。
 */
@Composable
@Suppress("LongParameterList")
fun QuantityInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    precision: Int = QUANTITY_PRECISION,
    placeholder: String? = QUANTITY_PLACEHOLDER,
    focusRequester: FocusRequester? = null,
) {
    MoneyInput(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        precision = precision,
        placeholder = placeholder,
        // 蓝本固定 allowNegative={false}：数量场景不允许负数。
        allowNegative = false,
        focusRequester = focusRequester,
    )
}

/**
 * QuantityInput 状态版：调用方持有 [TextFieldState]，其余同受控入口。
 */
@Composable
@Suppress("LongParameterList")
fun QuantityInput(
    state: TextFieldState,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    precision: Int = QUANTITY_PRECISION,
    placeholder: String? = QUANTITY_PLACEHOLDER,
    focusRequester: FocusRequester? = null,
) {
    MoneyInput(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        precision = precision,
        placeholder = placeholder,
        allowNegative = false,
        focusRequester = focusRequester,
    )
}
