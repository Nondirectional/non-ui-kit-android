package com.non.ui.internal

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * 受控输入件（Input / Textarea 的 `value` + `onValueChange` 重载，以及子任务 11 的
 * Money / Quantity）共用的状态同步。
 *
 * 外部值变化时写回 TextFieldState，用户输入通过 snapshotFlow 回调给宿主；回写时比较
 * 当前文本，值未变则不通知宿主，避免「宿主回写 → 回调 → 再回写」的死循环。
 *
 * 注意：写回调用的是 `setTextAndPlaceCursorAtEnd`，因此光标会移到末尾、IME 正在进行的
 * 组词（composing region）会被清掉。宿主若对输入做实时变换（千分位、大小写等），要意识到
 * 每次受控值变更都会重置光标与组词，这不是 bug 而是 TextFieldState 的既定行为。
 */
@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val latestValue = rememberUpdatedState(value)
    val latestOnChange = rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != latestValue.value) {
            state.setTextAndPlaceCursorAtEnd(latestValue.value)
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != latestValue.value) latestOnChange.value(text)
        }
    }
    return state
}
