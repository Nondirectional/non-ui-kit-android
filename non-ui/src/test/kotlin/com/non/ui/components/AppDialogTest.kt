package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.LocalNonColors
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
 * 蓝本 `Dialog.test.tsx`（8 条）逐条处置 + D-3 / D-7 / D-8 守卫。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - open 时渲染 title / children / footer / 关闭钮 → [openRendersTitleContentFooterAndClose]
 * - open=false 不渲染任何内容 → [closedRendersNothing]
 * - footer 缺省不渲染底部区 → [missingFooterRendersNoFooterArea]
 * - Esc → onOpenChange(false) → [escapeCallsOnOpenChangeFalse]
 * - 右上关闭钮 → onOpenChange(false) → [closeButtonCallsOnOpenChangeFalse]
 * - 默认 md：max-w-md → [widthTableUsesFourDistinctCaps]
 * - sm/md/lg 档互不残留 → [allFourWidthsAreMeasuredInRender]
 * - xl 档 w-[80vw] 封顶 → [widthTableUsesFourDistinctCaps] + [allFourWidthsAreMeasuredInRender]
 * - （新增）系统返回键 → [backCallsOnOpenChangeFalse]
 * - （新增）窄屏钳制 → [narrowScreenClampsPanelWidth]
 * - （新增）高度上限内滚 → [heightCapScrollsInsidePanel]
 * - （D-7 守卫）样式字段全走令牌 → [styleTableColorsAreAllTokens]
 * - （D-7 守卫）明暗双跑 → [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1200dp-h900dp-mdpi")
class AppDialogTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun openRendersTitleContentFooterAndClose() {
        setDialog(footer = { Text("确定") })
        rule.onNodeWithText(TITLE).assertIsDisplayed()
        rule.onNodeWithText(BODY).assertIsDisplayed()
        rule.onNodeWithText("确定").assertIsDisplayed()
        rule.onNodeWithContentDescription("关闭").assertHasClickAction()
        rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).assertIsDisplayed()
    }

    @Test
    fun closedRendersNothing() {
        setDialog(open = false)
        rule.onNodeWithText(TITLE).assertDoesNotExist()
        rule.onNodeWithText(BODY).assertDoesNotExist()
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertDoesNotExist()
        rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).assertDoesNotExist()
    }

    @Test
    fun footerProvidedRendersFooterArea() {
        setDialog(footer = { Text("确定") })
        rule.onNodeWithTag(APP_DIALOG_FOOTER_TAG).assertIsDisplayed()
    }

    @Test
    fun missingFooterRendersNoFooterArea() {
        setDialog()
        rule.onNodeWithTag(APP_DIALOG_FOOTER_TAG).assertDoesNotExist()
    }

    @Test
    fun escapeCallsOnOpenChangeFalse() {
        val changes = mutableListOf<Boolean>()
        setDialog(onOpenChange = { changes.add(it) })
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).requestFocus()
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).performKeyPress(keyDown(Key.Escape))
        assertEquals(listOf(false), changes)
    }

    @Test
    fun backCallsOnOpenChangeFalse() {
        val changes = mutableListOf<Boolean>()
        setDialog(onOpenChange = { changes.add(it) })
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).requestFocus()
        rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).performKeyPress(keyDown(Key.Back))
        // 只回调一次：面板的 onPreviewKeyEvent 消费按键，DialogWrapper 不再重复派发。
        assertEquals(listOf(false), changes)
    }

    @Test
    fun closeButtonCallsOnOpenChangeFalse() {
        val changes = mutableListOf<Boolean>()
        setDialog(onOpenChange = { changes.add(it) })
        rule.onNodeWithContentDescription("关闭").performClick()
        assertEquals(listOf(false), changes)
    }

    @Test
    fun closeLabelIsOverridable() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                AppDialog(
                    open = true,
                    onOpenChange = {},
                    title = TITLE,
                    content = { Text(BODY) },
                    labels = AppDialogLabels(close = "关掉"),
                )
            }
        }
        rule.onNodeWithContentDescription("关掉").assertHasClickAction()
        rule.onNodeWithContentDescription("关闭").assertDoesNotExist()
    }

    @Test
    fun widthTableUsesFourDistinctCaps() {
        // 蓝本三条宽度类串用例改为纯 JVM dp 断言：宽屏下四档各取自己的上限，
        // 不残留其他档；xl 在 4000dp 屏上命中 1440dp 封顶，360dp 屏走 0.8 分支。
        assertEquals(384.dp, dialogWidthFor(DialogWidth.Sm, 1200.dp))
        assertEquals(448.dp, dialogWidthFor(DialogWidth.Md, 1200.dp))
        assertEquals(512.dp, dialogWidthFor(DialogWidth.Lg, 1200.dp))
        assertEquals(960.dp, dialogWidthFor(DialogWidth.Xl, 1200.dp))
        assertEquals(1440.dp, dialogWidthFor(DialogWidth.Xl, 4000.dp))
        assertEquals(288.dp, dialogWidthFor(DialogWidth.Xl, 360.dp))
    }

    @Test
    fun allFourWidthsAreMeasuredInRender() {
        // 用状态驱动同一棵组合切档（v2 规则的 setContent 每测试只能调一次）；
        // 期望值由实测 scrim 宽度按 D-3 公式手算，不复用被测函数，实现改坏必红。
        val widthState = mutableStateOf(DialogWidth.Sm)
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                AppDialog(
                    open = true,
                    onOpenChange = {},
                    title = TITLE,
                    content = { Text(BODY) },
                    width = widthState.value,
                )
            }
        }
        CAPS.entries.forEach { (width, cap) ->
            rule.runOnIdle { widthState.value = width }
            val panel = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot()
            val scrim = rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).getUnclippedBoundsInRoot()
            val measured = panel.right - panel.left
            val screen = scrim.right - scrim.left
            val expected = minOf(cap, screen - 32.dp).coerceAtLeast(0.dp)
            assertEquals(
                expected.value,
                measured.value,
                1f,
                "面板宽度来自 DialogWidth.$width：min(档位上限 $cap, 实测屏宽 $screen − 32dp)，" +
                    "实测 $measured；若红先查 D-3 宽度契约",
            )
        }
        rule.runOnIdle { widthState.value = DialogWidth.Xl }
        val xlPanel = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot()
        val xlScrim = rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).getUnclippedBoundsInRoot()
        val xlMeasured = xlPanel.right - xlPanel.left
        val xlScreen = xlScrim.right - xlScrim.left
        val xlExpected = minOf(xlScreen * 0.8f, 1440.dp)
        assertEquals(
            xlExpected.value,
            xlMeasured.value,
            1f,
            "xl 面板宽度来自 min(0.8 × 实测屏宽 $xlScreen, 1440dp)，实测 $xlMeasured",
        )
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
    fun narrowScreenClampsPanelWidth() {
        val widthState = mutableStateOf(DialogWidth.Md)
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                AppDialog(
                    open = true,
                    onOpenChange = {},
                    title = TITLE,
                    content = { Text(BODY) },
                    width = widthState.value,
                )
            }
        }
        val panel = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot()
        val scrim = rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).getUnclippedBoundsInRoot()
        val measured = panel.right - panel.left
        val screen = scrim.right - scrim.left
        assertTrue(screen < 448.dp, "窄屏用例的前置条件：scrim 实测 $screen 应小于 md 上限 448dp")
        assertEquals(
            minOf(448.dp, screen - 32.dp).value,
            measured.value,
            1f,
            "窄屏 md 应钳制到 scrim 实测屏宽 $screen − 32dp，实测 $measured",
        )
        rule.runOnIdle { widthState.value = DialogWidth.Xl }
        val xl = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot().let { it.right - it.left }
        assertEquals(
            minOf(screen * 0.8f, 1440.dp).value,
            xl.value,
            1f,
            "窄屏 xl 应取 0.8 × 实测屏宽 $screen，实测 $xl",
        )
    }

    @Test
    fun heightCapScrollsInsidePanel() {
        setDialog(content = { Box(Modifier.height(2000.dp)) {} })
        val panel = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot()
        val scrim = rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).getUnclippedBoundsInRoot()
        val measuredHeight = panel.bottom - panel.top
        val heightCap = scrim.bottom - scrim.top - 64.dp
        assertTrue(
            measuredHeight <= heightCap,
            "面板高度来自 BoxWithConstraints.maxHeight − 64dp（实测 scrim 高度 ${scrim.bottom - scrim.top} → $heightCap），" +
                "实测 $measuredHeight",
        )
        assertTrue(measuredHeight > 300.dp, "2000dp 内容应把面板撑到高度上限附近，实测 $measuredHeight")
        rule.onNode(hasScrollAction()).assertExists()
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        val custom = NonTestPalette()
        val style = AppDialogStyles.resolve(custom)
        val tokens = custom.toComposeColorSet()
        assertTrue(tokens.containsAll(listOf(style.scrim, style.container, style.content)))
        assertEquals(custom.overlay.toComposeColor(), style.scrim)
        assertEquals(custom.surface.toComposeColor(), style.container)
        assertEquals(custom.fg.toComposeColor(), style.content)

        // 组件从 LocalNonColors 取色：注入自定义调色板后渲染不崩且仍挂 scrim / 面板。
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides custom) {
                    AppDialog(open = true, onOpenChange = {}, title = TITLE, content = { Text(BODY) })
                }
            }
        }
        rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).assertIsDisplayed()
    }

    @Test
    fun rendersInBothThemes() {
        val modeState = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = modeState.value) {
                AppDialog(open = true, onOpenChange = {}, title = TITLE, content = { Text(BODY) })
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            rule.runOnIdle { modeState.value = mode }
            rule.onNodeWithText(TITLE).assertIsDisplayed()
            rule.onNodeWithText(BODY).assertIsDisplayed()
            rule.onNodeWithContentDescription("关闭").assertIsDisplayed()
            rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).assertIsDisplayed()
        }
    }

    @Test
    fun defaultWidthIsMd() {
        // 不传 width：默认档必须是 Md（448dp 或屏宽−32dp）。默认值改成 Lg/Xl 这条立刻红。
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                AppDialog(open = true, onOpenChange = {}, title = TITLE, content = { Text(BODY) })
            }
        }
        val scrim = rule.onNodeWithTag(APP_DIALOG_SCRIM_TAG).getUnclippedBoundsInRoot()
        val panel = rule.onNodeWithTag(APP_DIALOG_PANEL_TAG).getUnclippedBoundsInRoot()
        val screen = scrim.right - scrim.left
        assertEquals(
            minOf(448.dp, screen - 32.dp).value,
            (panel.right - panel.left).value,
            "默认档应为 Md（448dp 或屏宽−32dp）",
        )
        val panelCenter = (panel.left + panel.right) / 2f
        val scrimCenter = (scrim.left + scrim.right) / 2f
        assertTrue(kotlin.math.abs(panelCenter.value - scrimCenter.value) < 1f, "面板应水平居中")
    }

    private fun setDialog(
        open: Boolean = true,
        width: DialogWidth = DialogWidth.Md,
        onOpenChange: (Boolean) -> Unit = {},
        footer: (@Composable () -> Unit)? = null,
        content: @Composable () -> Unit = { Text(BODY) },
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                AppDialog(
                    open = open,
                    onOpenChange = onOpenChange,
                    title = TITLE,
                    content = content,
                    footer = footer,
                    width = width,
                )
            }
        }
    }

    private fun keyDown(key: Key): KeyEvent {
        val native = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key.nativeKeyCode)
        return KeyEvent(native)
    }

    private companion object {
        const val TITLE = "新增任务"
        const val BODY = "表单内容"
        val CAPS =
            mapOf(
                DialogWidth.Sm to 384.dp,
                DialogWidth.Md to 448.dp,
                DialogWidth.Lg to 512.dp,
            )
    }
}
