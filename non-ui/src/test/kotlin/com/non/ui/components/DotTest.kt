package com.non.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 蓝本 `Dot.test.tsx`（2 条）逐条平移。Dot 无变体查表，故不涉及 R2 完整性守卫。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 渲染 8px 危险色圆点（语义 token），圆点本身对辅助技术隐藏 → [rendersEightDpDangerDot]
 *   （改写：Compose 侧「装饰性圆点 + sr-only 文案」合并为一个带 contentDescription 的节点，
 *   故改为「尺寸 8dp + 无障碍名 = label」；危险色来自 LocalNonColors.danger 单一来源）
 * - sr-only 文案对屏幕阅读器可读（状态不单靠颜色传达）→ [labelIsReadableButNotVisibleText]
 *   （无障碍名可查到，且不存在可见文本节点，对应 sr-only 而非正文）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rendersEightDpDangerDot() {
        setDot { Dot(label = "有 2 条待办") }
        val dot = rule.onNodeWithContentDescription("有 2 条待办")
        dot.assertWidthIsEqualTo(8.dp)
        dot.assertHeightIsEqualTo(8.dp)
    }

    @Test
    fun labelIsReadableButNotVisibleText() {
        setDot { Dot(label = "有 3 条待办") }
        rule.onNodeWithContentDescription("有 3 条待办").assertExists()
        // 蓝本 sr-only：文案不进入可见文本，只作为无障碍名存在。
        rule.onNodeWithText("有 3 条待办").assertDoesNotExist()
    }

    private fun setDot(content: @Composable () -> Unit) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) { content() }
        }
    }
}
