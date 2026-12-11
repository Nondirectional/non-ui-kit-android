package com.non.ui.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.sp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `ConfirmProvider.test.tsx`（5 条）逐条平移 + D-7 守卫。
 *
 * 映射表：点确认 resolve(true) → [confirmResolvesTrueAndCloses]；
 * 点取消 resolve(false) → [cancelResolvesFalseAndCloses]；
 * Esc resolve(false) → [escapeResolvesFalseAndCloses]；
 * danger 红按钮 / 默认 primary → [dangerUsesDangerSolidConfirmButton] /
 * [defaultUsesPrimaryConfirmButton]；
 * 弹窗打开期间再次 confirm 立刻 false → [secondConfirmWhileOpenResolvesFalseImmediately]。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConfirmTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun confirmResolvesTrueAndCloses() {
        val results = mutableListOf<Boolean>()
        setHost(results = results)
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithText(TITLE).assertIsDisplayed()
        rule.onNodeWithText(DESCRIPTION).assertIsDisplayed()
        rule.onNodeWithTag(CONFIRM_OK_TAG).performClick()
        rule.waitUntil(5_000) { results.size == 1 }
        assertEquals(listOf(true), results)
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun cancelResolvesFalseAndCloses() {
        val results = mutableListOf<Boolean>()
        setHost(results = results)
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithTag(CONFIRM_CANCEL_TAG).performClick()
        rule.waitUntil(5_000) { results.size == 1 }
        assertEquals(listOf(false), results)
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun escapeResolvesFalseAndCloses() {
        val results = mutableListOf<Boolean>()
        setHost(results = results)
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).requestFocus()
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).performKeyPress(keyDown(Key.Escape))
        rule.waitUntil(5_000) { results.size == 1 }
        assertEquals(listOf(false), results)
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun dangerUsesDangerSolidConfirmButton() {
        val request = ConfirmRequest(TITLE, confirmText = "删除", danger = true)
        setHost(request = request, results = mutableListOf())
        rule.onNodeWithText("open").performClick()
        rule
            .onNodeWithTag(CONFIRM_OK_TAG)
            .assert(SemanticsMatcher.expectValue(ConfirmButtonVariant, ButtonVariant.DangerSolid))
            .assertHasClickAction()
    }

    @Test
    fun defaultUsesPrimaryConfirmButton() {
        setHost(results = mutableListOf())
        rule.onNodeWithText("open").performClick()
        rule
            .onNodeWithTag(CONFIRM_OK_TAG)
            .assert(SemanticsMatcher.expectValue(ConfirmButtonVariant, ButtonVariant.Primary))
            .assertHasClickAction()
    }

    @Test
    fun secondConfirmWhileOpenResolvesFalseImmediately() {
        val results = mutableListOf<Boolean>()
        setHost(results = results)
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithText(DESCRIPTION).assertIsDisplayed()

        // 首个弹窗未结算时再次触发：第二次立即 resolve(false)，不排队、不顶替。
        rule.onNodeWithText("open").performClick()
        rule.waitUntil(5_000) { results.size == 1 }
        assertEquals(listOf(false), results)
        rule.onNodeWithText(DESCRIPTION).assertIsDisplayed()

        rule.onNodeWithTag(CONFIRM_OK_TAG).performClick()
        rule.waitUntil(5_000) { results.size == 2 }
        assertEquals(listOf(false, true), results)
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertDoesNotExist()
    }

    @Test
    fun hostRemovalResolvesPendingConfirmWithFalse() {
        // 必锁契约「deferred 不泄漏」：宿主离开组合时挂起的 confirm 必须以 false 结算。
        // 调用方协程故意用组合外的 scope —— 组合内 scope 会随宿主一起被取消，
        // 那样 await 之后的代码根本不执行，测不出「有没有漏 resolve」。
        val results = mutableListOf<Boolean>()
        val hostVisible = mutableStateOf(true)
        val callerScope = CoroutineScope(Dispatchers.Unconfined)
        lateinit var api: ConfirmApi
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                if (hostVisible.value) {
                    NonConfirmHost {
                        api = rememberConfirm()
                        Button(
                            text = "open",
                            onClick = { callerScope.launch { results.add(api.confirm(ConfirmRequest(TITLE))) } },
                        )
                    }
                }
            }
        }
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithText(TITLE).assertIsDisplayed()
        rule.runOnIdle { hostVisible.value = false }
        rule.waitForIdle()
        assertEquals(listOf(false), results, "宿主移除时挂起的 confirm 应以 false 结算，不能永远挂着")
    }

    @Test
    fun labelsAreOverridable() {
        setHost(
            results = mutableListOf(),
            request = ConfirmRequest(TITLE),
            labels = ConfirmLabels(confirm = "删除", cancel = "再想想"),
        )
        rule.onNodeWithText("open").performClick()
        rule.onNodeWithText("删除").assertHasClickAction()
        rule.onNodeWithText("再想想").assertHasClickAction()
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        val custom = NonTestPalette()
        val style = ConfirmStyles.resolve(custom)
        assertTrue(custom.toComposeColorSet().contains(style.content))
        assertEquals(custom.fgMuted.toComposeColor(), style.content)
        assertEquals(14.sp, style.textStyle.fontSize)

        val modeState = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = modeState.value) {
                NonConfirmHost {
                    val confirm = rememberConfirm()
                    val scope = rememberCoroutineScope()
                    Button(
                        text = "open",
                        onClick = { scope.launch { confirm.confirm(ConfirmRequest(TITLE)) } },
                    )
                }
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            rule.runOnIdle { modeState.value = mode }
            rule.onNodeWithText("open").assertIsDisplayed()
        }
    }

    private fun setHost(
        results: MutableList<Boolean>,
        request: ConfirmRequest = ConfirmRequest(TITLE, DESCRIPTION, confirmText = "删除"),
        labels: ConfirmLabels = ConfirmLabels.Default,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NonConfirmHost(labels = labels) {
                    val confirm = rememberConfirm()
                    val scope = rememberCoroutineScope()
                    Button(
                        text = "open",
                        onClick = { scope.launch { results.add(confirm.confirm(request)) } },
                    )
                }
            }
        }
    }

    private fun keyDown(key: Key): KeyEvent {
        val native = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key.nativeKeyCode)
        return KeyEvent(native)
    }

    private companion object {
        const val TITLE = "确认操作"
        const val DESCRIPTION = "删除这条记录？"
    }
}
