package com.non.ui.testutil

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager

/**
 * 测试替身：固定输入模态，绕开 Robolectric 无法真实模拟 Tab 遍历的限制（D-6）。
 * 供 InputTest / TextareaTest / NonFocusable 相关焦点环测试共用；放在 testutil
 * 避免跨测试类互相 import 产文件。
 */
class FakeInputModeManager(
    override val inputMode: InputMode,
) : InputModeManager {
    override fun requestInputMode(inputMode: InputMode): Boolean = true
}
