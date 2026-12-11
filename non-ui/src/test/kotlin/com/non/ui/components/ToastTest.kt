package com.non.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.non.ui.icons.IconAlertTriangle
import com.non.ui.icons.IconCheck
import com.non.ui.icons.IconInfo
import com.non.ui.icons.IconX
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `ToastProvider.test.tsx`（8 条）逐条处置 + D-7 守卫。
 *
 * 映射表：error/success/info/warning 的 role=alert/status → [errorUsesAssertiveDangerColors] 等
 * 四条 liveRegion + 语义色断言；点击立即关闭 → [clickDismissesImmediately]；
 * 多条顶部居中堆叠 → [multipleToastsStackTopCenter]；3.5s 自动消失 →
 * [autoDismissesAfter3500ms]；每条独立计时 → [eachToastCountsIndependently]。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ToastTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun errorUsesAssertiveDangerColors() {
        setHost()
        val style = ToastStyles.resolve(ToastLevel.Error, NonTestPalette())
        assertEquals(LiveRegionMode.Assertive, style.liveRegion)
        assertEquals(IconX, style.icon)
        assertLevelColors(style, NonTestPalette().danger.toComposeColor())
        fire("fire-error")
        rule.onNodeWithText(ERROR).assertIsDisplayed()
        assertLiveRegion(LiveRegionMode.Assertive)
    }

    @Test
    fun successUsesPoliteSuccessColors() {
        setHost()
        val style = ToastStyles.resolve(ToastLevel.Success, NonTestPalette())
        assertEquals(LiveRegionMode.Polite, style.liveRegion)
        assertEquals(IconCheck, style.icon)
        assertLevelColors(style, NonTestPalette().success.toComposeColor())
        fire("fire-success")
        rule.onNodeWithText(SUCCESS).assertIsDisplayed()
        assertLiveRegion(LiveRegionMode.Polite)
    }

    @Test
    fun infoUsesPoliteNeutralColors() {
        setHost()
        val style = ToastStyles.resolve(ToastLevel.Info, NonTestPalette())
        assertEquals(LiveRegionMode.Polite, style.liveRegion)
        assertEquals(IconInfo, style.icon)
        assertLevelColors(style, NonTestPalette().fgSubtle.toComposeColor())
        fire("fire-info")
        rule.onNodeWithText(INFO).assertIsDisplayed()
        assertLiveRegion(LiveRegionMode.Polite)
    }

    @Test
    fun warningUsesAssertiveWarningColors() {
        setHost()
        val style = ToastStyles.resolve(ToastLevel.Warning, NonTestPalette())
        assertEquals(LiveRegionMode.Assertive, style.liveRegion)
        assertEquals(IconAlertTriangle, style.icon)
        assertLevelColors(style, NonTestPalette().warning.toComposeColor())
        fire("fire-warning")
        rule.onNodeWithText(WARNING).assertIsDisplayed()
        assertLiveRegion(LiveRegionMode.Assertive)
    }

    @Test
    fun clickDismissesImmediately() {
        setHost()
        fire("fire-error")
        rule.onNodeWithText(ERROR).assertExists()
        rule.onNodeWithText(ERROR).performClick()
        rule.onNodeWithText(ERROR).assertDoesNotExist()
    }

    @Test
    fun multipleToastsStackTopCenter() {
        setHost()
        fire("fire-error")
        fire("fire-error")
        fire("fire-success")
        rule.onAllNodesWithText(ERROR).assertCountEquals(2)
        rule.onNodeWithText(SUCCESS).assertIsDisplayed()
        // 两条同文案 error 各自占一个节点（id 不同，不互相顶替）。
        val boundsA = rule.onAllNodesWithText(ERROR)[0].getUnclippedBoundsInRoot()
        val boundsB = secondBoundsForError()
        val successBounds = rule.onNodeWithText(SUCCESS).getUnclippedBoundsInRoot()
        val centerA = ((boundsA.left + boundsA.right) / 2f)
        val centerB = ((boundsB.left + boundsB.right) / 2f)
        assertTrue(
            kotlin.math.abs(centerA.value - centerB.value) < 1f,
            "多条 Toast 顶部居中：两条中心线 $centerA / $centerB 应重合",
        )
        assertTrue(boundsA.top < successBounds.top, "后发的 Toast 应叠在下方：$boundsA / $successBounds")
        // 「顶部」：容器贴着屏顶（把 contentAlignment 改成 BottomCenter 这条会红）。
        val container = rule.onNodeWithTag(TOAST_CONTAINER_TAG).getUnclippedBoundsInRoot()
        assertTrue(container.top.value < 64f, "Toast 容器应贴顶（top=${container.top}）")
        // 「居中」：容器水平中心 == 屏幕水平中心。
        val root = rule.onNode(isRoot()).getUnclippedBoundsInRoot()
        val containerCenter = ((container.left + container.right) / 2f).value
        val screenCenter = ((root.left + root.right) / 2f).value
        assertTrue(kotlin.math.abs(containerCenter - screenCenter) < 1f, "容器应水平居中")
    }

    @Test
    fun autoDismissesAfter3500ms() {
        setHost()
        fire("fire-error")
        rule.onNodeWithText(ERROR).assertExists()
        // 冻结时钟快进 3.5s：push 的 delay 协程到点触发 dismiss；再解冻让重组落树。
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(3_500)
        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText(ERROR).assertDoesNotExist()
    }

    @Test
    fun eachToastCountsIndependently() {
        setHost()
        fire("fire-error")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1_500)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        fire("fire-success")
        rule.waitForIdle()
        rule.onNodeWithText(ERROR).assertExists()
        rule.onNodeWithText(SUCCESS).assertExists()

        // 第一条到点消失，第二条还剩 2s（共用一个计时器会同时消失）。
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(2_000)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText(ERROR).assertDoesNotExist()
        rule.onNodeWithText(SUCCESS).assertExists()

        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1_500)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText(SUCCESS).assertDoesNotExist()
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        val custom = NonTestPalette()
        val tokens = custom.toComposeColorSet()
        ToastLevel.entries.forEach { level ->
            val style = ToastStyles.resolve(level, custom)
            assertTrue(
                tokens.containsAll(
                    listOf(style.borderColor, style.iconTint, style.container, style.content),
                ),
                "Toast 出现非令牌颜色：$level",
            )
            assertEquals(custom.surface.toComposeColor(), style.container)
            assertEquals(custom.fg.toComposeColor(), style.content)
        }

        // renderInTheme 明暗双跑：同一探针在两种主题下都渲染出四级入口。
        val modeState = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = modeState.value) {
                NonToastHost { ToastProbe() }
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            rule.runOnIdle { modeState.value = mode }
            rule.onNodeWithText("fire-error").assertIsDisplayed()
            rule.onNodeWithText("fire-warning").assertIsDisplayed()
        }
    }

    @Test
    fun labelsDefaultMessagesAreOverridable() {
        setHost(labels = ToastLabels(error = "网络异常", dismiss = "收起"))
        fire("fire-default")
        rule.onNodeWithText("网络异常").assertIsDisplayed()
        // 关闭语义在 clickable 的 onClickLabel 上（不是 contentDescription）：
        // 断言条目本身仍可点，且消息文本没有被 contentDescription 盖掉。
        rule.onNodeWithText("网络异常").assertHasClickAction()
        rule.onAllNodesWithContentDescription("收起").assertCountEquals(0)
    }

    private fun setHost(labels: ToastLabels = ToastLabels.Default) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NonToastHost(labels = labels) { ToastProbe() }
            }
        }
        rule.waitForIdle()
    }

    @Composable
    private fun ToastProbe() {
        // 探针必须自带布局容器：content 槽没有外层布局时多个 Button 会全部堆在原点，
        // 点击注入永远命中第一颗按钮（此前 success/info/warning 用例红就是踩了这里）。
        androidx.compose.foundation.layout.Column {
            val toast = rememberToast()
            androidx.compose.material3.Button(onClick = { toast.error(ERROR) }) { Text("fire-error") }
            androidx.compose.material3.Button(onClick = { toast.success(SUCCESS) }) { Text("fire-success") }
            androidx.compose.material3.Button(onClick = { toast.info(INFO) }) { Text("fire-info") }
            androidx.compose.material3.Button(onClick = { toast.warning(WARNING) }) { Text("fire-warning") }
            androidx.compose.material3.Button(onClick = { toast.error() }) { Text("fire-default") }
        }
    }

    private fun fire(label: String) {
        rule.onNodeWithText(label).performClick()
    }

    /** 两条同文案 error 无法用文本区分，取它们的 testTag 后再按 tag 取第二条的边界。 */
    private fun secondBoundsForError(): androidx.compose.ui.unit.DpRect {
        val tags =
            rule
                .onAllNodesWithText(ERROR)
                .fetchSemanticsNodes()
                .map { it.config[SemanticsProperties.TestTag] }
        return rule
            .onNode(
                androidx.compose.ui.test
                    .hasTestTag(tags[1]),
            ).getUnclippedBoundsInRoot()
    }

    private fun assertLiveRegion(mode: LiveRegionMode) {
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, mode))
            .assertExists()
    }

    private fun assertLevelColors(
        style: ToastStyle,
        semantic: Color,
    ) {
        assertEquals(semantic, style.borderColor)
        assertEquals(semantic, style.iconTint)
        assertEquals(NonTestPalette().surface.toComposeColor(), style.container)
        assertEquals(NonTestPalette().fg.toComposeColor(), style.content)
    }

    private companion object {
        const val ERROR = "操作失败，请稍后重试"
        const val SUCCESS = "草稿已保存"
        const val INFO = "supervisor 已启动"
        const val WARNING = "端口已被占用"
    }
}
