package com.non.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * 蓝本 `QuantityInput.test.tsx`（2 条）逐条平移（零改写零不迁）：默认 4 位小数、占位
 * "0.0000"、不允许负数；自定义 precision 生效。数值归一化逻辑在 MoneyInputTest 已覆盖，
 * 这里锁 QuantityInput 的「预设」本体。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuantityInputTest {
    @get:Rule
    val rule = createComposeRule()

    /** 蓝本契约 7：默认 4 位小数、占位 0.0000，不允许负数。 */
    @Test
    fun defaultPrecisionFourPlaceholderAndNoNegative() {
        val changes = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var value: String
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                var v by remember { mutableStateOf("") }
                value = v
                Column {
                    QuantityInput(
                        value = v,
                        onValueChange = {
                            v = it
                            changes.add(it)
                        },
                        focusRequester = first,
                    )
                    Box(modifier = Modifier.size(10.dp).focusRequester(second).focusable())
                }
            }
        }
        rule.waitForIdle()
        // 占位是视觉提示，不进语义树（子任务 7 的无障碍裁决：占位 Text clearAndSetSemantics），
        // 因此这里断言字段初始文本为空——占位文案由 MoneyInputTest 的默认值守卫覆盖。
        rule.onNode(hasSetTextAction()).assertTextEquals("")
        focusVia(first)
        type("-2.5")
        // 负号被过滤、聚焦期间不回调宿主（蓝本 expect input.value === '2.5'）。
        assertEquals("", value, "聚焦编辑期间受控值应保持空串")
        rule.onNode(hasSetTextAction()).assertTextEquals("2.5")
        blurTo(second)
        assertEquals(listOf("2.5000"), changes, "失焦按默认 4 位小数归一化")
    }

    /** 蓝本契约 8：自定义 precision 生效。 */
    @Test
    fun customPrecisionApplies() {
        val changes = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                var v by remember { mutableStateOf("") }
                QuantityInput(
                    value = v,
                    onValueChange = {
                        v = it
                        changes.add(it)
                    },
                    precision = 2,
                    focusRequester = first,
                )
                Box(modifier = Modifier.size(10.dp).focusRequester(second).focusable())
            }
        }
        rule.waitForIdle()
        focusVia(first)
        type("8")
        blurTo(second)
        assertEquals(listOf("8.00"), changes)
    }

    /** 清空后失焦回写空串（R3 硬断言在 Quantity 侧的对应物）。 */
    @Test
    fun emptyInputWritesEmptyStringOnBlur() {
        val changes = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                var v by remember { mutableStateOf("1.0000") }
                QuantityInput(
                    value = v,
                    onValueChange = {
                        v = it
                        changes.add(it)
                    },
                    focusRequester = first,
                )
                Box(modifier = Modifier.size(10.dp).focusRequester(second).focusable())
            }
        }
        rule.waitForIdle()
        focusVia(first)
        rule.onNode(hasSetTextAction()).performTextClearance()
        rule.waitForIdle()
        blurTo(second)
        assertEquals(listOf(""), changes, "清空后失焦应回调空串而非 0")
    }

    private fun focusVia(requester: FocusRequester) {
        rule.runOnIdle { requester.requestFocus() }
        rule.waitForIdle()
    }

    private fun blurTo(second: FocusRequester) {
        rule.runOnIdle { second.requestFocus() }
        rule.waitForIdle()
    }

    private fun type(text: String) {
        rule.onNode(hasSetTextAction()).performTextInput(text)
        rule.waitForIdle()
    }
}
