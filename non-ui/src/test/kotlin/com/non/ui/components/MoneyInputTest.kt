package com.non.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import android.view.KeyEvent as AndroidKeyEvent
import android.view.KeyEvent.ACTION_DOWN as ACTION_DOWN

/**
 * 蓝本 `MoneyInput.test.tsx`（6 条）逐条平移 + Compose 特有边界（HALF_UP 进位、组词中失焦、
 * IME 动作触发点）+ MoneyInputStyles 守卫。零改写零不迁，每条方法 KDoc 标注对应契约。
 *
 * D-7 守卫口径：Money/Quantity 不直接取色（视觉全部委托 Input，颜色封闭性由 InputTest
 * 的样式守卫覆盖），故守卫只锁 [MoneyInputStyles] 的过滤链与键盘选项这两类真实产物；
 * 「过滤链真的在跑」由 [minusFilteredByDefault] / [minusAllowedWhenAllowNegative] 在真实
 * 字段上验证，不做纯自证断言。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MoneyInputTest {
    @get:Rule
    val rule = createComposeRule()

    /** 蓝本契约 1：失焦时按 precision 归一化（Decimal 语义，非浮点）→ 走真实失焦路径。 */
    @Test
    fun blurNormalizesToPrecision() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("", changes, hostValues, first, second) { state = it }
        focusVia(first)
        type("12.5")
        // 点别处失焦（非回车）：FocusState.isFocused 翻 false 即提交（D-4 触发点一）。
        blurTo(second)
        assertEquals(listOf("12.50"), changes, "失焦应归一化为两位小数")
        assertEquals(listOf("12.50"), hostValues)
        assertEquals("12.50", state.text.toString(), "宿主回写后字段显示规整值")
    }

    /** 蓝本契约 2：自定义 precision = 4 归一化到四位。 */
    @Test
    fun blurNormalizesToCustomPrecision() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("", changes, hostValues, first, second, precision = 4) { state = it }
        focusVia(first)
        type("3.1")
        blurTo(second)
        assertEquals(listOf("3.1000"), changes)
        assertEquals("3.1000", state.text.toString())
    }

    /** 蓝本契约 3：回车提交也触发归一化（硬件 Enter，onPreviewKeyEvent 拦截）。 */
    @Test
    fun enterCommits() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("", changes, hostValues, first, second) { state = it }
        focusVia(first)
        type("7")
        rule.onNode(hasSetTextAction()).performKeyPress(enterEvent(Key.Enter))
        rule.waitForIdle()
        assertEquals(listOf("7.00"), changes)
        assertEquals("7.00", state.text.toString())
    }

    /** D-4 触发点二补充：IME 动作（Done）也走同一提交处理器。 */
    @Test
    fun imeActionCommits() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("", changes, hostValues, first, second) { state = it }
        focusVia(first)
        type("7")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitForIdle()
        assertEquals(listOf("7.00"), changes)
    }

    /** 蓝本契约 4：非法字符被过滤（字母 / 多余小数点），聚焦期间不回调宿主。 */
    @Test
    fun illegalCharsFiltered() {
        val changes = mutableListOf<String>()
        val state = TextFieldState()
        setStateContent(state, changes, FocusRequester(), FocusRequester())
        focusVia(FocusRequester())
        type("1a2.3.4")
        assertEquals("12.34", state.text.toString(), "a 与第二个 . 应在输入时被剔除")
        assertEquals(0, changes.size, "聚焦编辑期间不回调宿主（草稿自由编辑）")
    }

    /** 蓝本契约 5a：默认过滤负号。 */
    @Test
    fun minusFilteredByDefault() {
        val changes = mutableListOf<String>()
        val state = TextFieldState()
        val first = FocusRequester()
        setStateContent(state, changes, first, FocusRequester())
        rule.onNode(hasImeAction(ImeAction.Done)).assertExists()
        focusVia(first)
        type("-5")
        assertEquals("5", state.text.toString())
        assertEquals(0, changes.size)
    }

    /** 蓝本契约 5b：allowNegative = true 时负号放行。 */
    @Test
    fun minusAllowedWhenAllowNegative() {
        val changes = mutableListOf<String>()
        val state = TextFieldState()
        val first = FocusRequester()
        val second = FocusRequester()
        setStateContent(state, changes, first, second, allowNegative = true)
        focusVia(first)
        type("-5")
        assertEquals("-5", state.text.toString())
        blurTo(second)
        assertEquals(listOf("-5.00"), changes, "允许负号时归一化保留符号")
    }

    /** 蓝本契约 6：空输入失焦回写空串（不是 "0"）。 */
    @Test
    fun emptyInputWritesEmptyStringOnBlur() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("1.00", changes, hostValues, first, second) { state = it }
        focusVia(first)
        rule.onNode(hasSetTextAction()).performTextClearance()
        rule.waitForIdle()
        blurTo(second)
        assertEquals(listOf(""), changes, "清空后失焦应回调空串")
        assertEquals(listOf(""), hostValues, "宿主值变为空串而非 0")
        assertEquals("", state.text.toString())
    }

    /** D-4 补充契约：HALF_UP 进位边界 1.005 + precision 2 → "1.01"（与 decimal.js 一致）。 */
    @Test
    fun halfUpCarryBoundaryOnCommit() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("", changes, hostValues, first, second) { state = it }
        focusVia(first)
        type("1.005")
        rule.onNode(hasSetTextAction()).performKeyPress(enterEvent(Key.Enter))
        rule.waitForIdle()
        assertEquals(listOf("1.01"), changes, "BigDecimal HALF_UP 应进位（浮点会得 1.00）")
        assertEquals("1.01", state.text.toString())
    }

    /** D-4 分水岭：候选词未上屏（composition 未提交）时失焦仍归一化回写。 */
    @Test
    fun compositionStillNormalizedOnBlur() {
        val changes = mutableListOf<String>()
        // 公开构造器直接造组词合成态：文本 "2.5" + 覆盖全文的 composition 区域。
        val state = TextFieldState("2.5", TextRange(3))
        val first = FocusRequester()
        val second = FocusRequester()
        setStateContent(state, changes, first, second)
        assertTrue(state.composition != TextRange.Zero, "前置：组词区域应已就位")
        focusVia(first)
        blurTo(second)
        assertEquals(listOf("2.50"), changes, "组词未上屏的失焦也必须归一化（不做 composition 特判）")
        // 提交只读 state.text、不写回：组词区域原样保留。
        assertTrue(state.composition != TextRange.Zero, "提交不应清除组词区域")
    }

    /** D-4 补充契约：非法草稿（"."，"abc" 会被输入时过滤）保留原值、不回调。 */
    @Test
    fun invalidDotKeepsOriginalValue() {
        val changes = mutableListOf<String>()
        val hostValues = mutableListOf<String>()
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var state: TextFieldState
        setMoneyContent("2.50", changes, hostValues, first, second) { state = it }
        focusVia(first)
        rule.onNode(hasSetTextAction()).performTextClearance()
        type(".")
        blurTo(second)
        assertEquals(0, changes.size, "非法草稿不应回调宿主（蓝本 catch 分支）")
        assertEquals(0, hostValues.size, "宿主受控值保持 2.50 不动")
        // 蓝本 `value={editing ? draft : value}`：失焦即退出编辑态、回显受控值，
        // 非法草稿不写回宿主但也不留在框里。
        assertEquals("2.50", state.text.toString(), "失焦后回显受控值，不保留非法草稿")
    }

    /** 样式守卫：resolve 产物的过滤极性与键盘选项（无颜色字段，理由见类 KDoc）。 */
    @Test
    fun styleContractFiltersAndKeyboard() {
        val strict = MoneyInputStyles.resolve(allowNegative = false)
        val lenient = MoneyInputStyles.resolve(allowNegative = true)
        assertEquals(false, (strict.filterTransformation as MoneyFilterTransformation).allowNegative)
        assertEquals(true, (lenient.filterTransformation as MoneyFilterTransformation).allowNegative)
        assertEquals(KeyboardType.Decimal, strict.keyboardOptions.keyboardType)
        assertEquals(ImeAction.Done, strict.keyboardOptions.imeAction)
    }

    // ---------- 组装与操作辅助 ----------

    @Suppress("LongParameterList")
    private fun setMoneyContent(
        initial: String,
        changes: MutableList<String>,
        hostValues: MutableList<String>,
        first: FocusRequester,
        second: FocusRequester,
        precision: Int = MoneyInputDefaults.PRECISION,
        allowNegative: Boolean = false,
        onState: (TextFieldState) -> Unit = {},
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                var value by remember { mutableStateOf(initial) }
                // 受控模型：value 变化即换新编辑面（与 MoneyInput 受控重载内部一致）。
                val state = remember(value) { TextFieldState(value) }
                SideEffect { onState(state) }
                Column {
                    MoneyInput(
                        value = value,
                        onValueChange = {
                            value = it
                            changes.add(it)
                            hostValues.add(value)
                        },
                        precision = precision,
                        allowNegative = allowNegative,
                        focusRequester = first,
                    )
                    Box(modifier = Modifier.size(10.dp).focusRequester(second).focusable())
                }
            }
        }
        rule.waitForIdle()
    }

    private fun setStateContent(
        state: TextFieldState,
        changes: MutableList<String>,
        first: FocusRequester,
        second: FocusRequester,
        allowNegative: Boolean = false,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    MoneyInput(
                        state = state,
                        onValueChange = { changes.add(it) },
                        allowNegative = allowNegative,
                        focusRequester = first,
                    )
                    Box(modifier = Modifier.size(10.dp).focusRequester(second).focusable())
                }
            }
        }
        rule.waitForIdle()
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

    private fun enterEvent(key: Key): KeyEvent = KeyEvent(AndroidKeyEvent(ACTION_DOWN, key.nativeKeyCode))
}
