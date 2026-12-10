package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import com.non.ui.utils.DiffLine
import com.non.ui.utils.DiffLineType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * 蓝本 `SplitPane.test.tsx`（6 条）逐条平移 + R2 样式守卫 + 明暗双跑。
 *
 * 蓝本 role=separator + aria-value* 在 M3 无对应 Role，按 D-7 改用
 * contentDescription + stateDescription + ProgressBarRangeInfo 组合承载；
 * pointer 的 clientX 换算改为 draggable 的像素增量 ÷ 容器宽度。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 默认 50/50，分隔条提供 aria 值 → [defaultRatioHalfWithSemanticValues]（平移）
 * - defaultRatio 被钳制 → [defaultRatioIsClamped]（平移，必锁契约）
 * - 自定义 separatorLabel → [customSeparatorLabel]（平移）
 * - →/← 步进 2%、Home/End 到边界并回调 → [keyboardAdjustsAndCallsBack]（平移，必锁契约）
 * - 受控 ratio 覆盖内部状态 → [controlledRatioOverridesInnerState]（平移，必锁契约）
 * - pointer 移动按容器宽度换算比例 → [pointerDragUsesContainerWidth]（平移，必锁契约）
 * - （守卫，无蓝本条目）→ [styleTableColorsAreAllTokens] / [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SplitPaneTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun defaultRatioHalfWithSemanticValues() {
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Box(Modifier.height(80.dp)) { Text("左侧") } },
                    right = { Text("右侧") },
                )
            }
        }
        val separator = rule.onNodeWithContentDescription("调整分栏宽度")
        separator.assert(
            hasProgressBarRangeInfo(ProgressBarRangeInfo(50f, 25f..75f, 0)),
        )
        rule.onNode(hasStateDescription("当前 50%")).assertExists()
        // 蓝本左栏 style.width=50% → 分隔条左缘在 200dp 容器的 100dp 处。
        assertEquals(100f, separator.getUnclippedBoundsInRoot().left.value, 1f)
        // 蓝本 inset-y-0：左栏 80dp 时分隔条也满高，不是顶部 24dp 的小竖杠。
        val dividerBounds = separator.getUnclippedBoundsInRoot()
        assertTrue(dividerBounds.bottom - dividerBounds.top > 40.dp, "分隔条应随高栏满高")
        rule.onNodeWithText("左侧").assertExists()
        rule.onNodeWithText("右侧").assertExists()
    }

    @Test
    fun dividerHeightEqualsTallerPane() {
        // 两栏高度不同（30dp / 90dp）时，分隔条与整体高度都应取较高一栏（蓝本 inset-y-0）。
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Box(Modifier.height(30.dp).testTag("pane-left")) { Text("左") } },
                    right = { Box(Modifier.height(90.dp).testTag("pane-right")) { Text("右") } },
                )
            }
        }
        // 分隔条高度 = 较高一栏（蓝本 inset-y-0）。
        val separator = rule.onNodeWithContentDescription("调整分栏宽度")
        val separatorBounds = separator.getUnclippedBoundsInRoot()
        assertEquals(90f, separatorBounds.bottom.value - separatorBounds.top.value, 1f, "分隔条高度应等于较高一栏（90dp）")
        // 两栏实测高度：高栏 90dp 不能被压矮，矮栏 30dp 保持自身高度。
        // （断栏容器而不是栏内 Text：Text 的 bounds 是单行文字高度，与布局无关。）
        val leftBounds = rule.onNode(hasTestTag("pane-left")).getUnclippedBoundsInRoot()
        assertEquals(30f, leftBounds.bottom.value - leftBounds.top.value, 1f, "矮栏保持自身高度")
        val rightBounds = rule.onNode(hasTestTag("pane-right")).getUnclippedBoundsInRoot()
        assertEquals(90f, rightBounds.bottom.value - rightBounds.top.value, 1f, "高栏高度不能被压矮")
    }

    @Test
    fun subcomposeLayoutChildDoesNotCrash() {
        // 旧实现 height(IntrinsicSize.Min) 对 SubcomposeLayout 子内容会直接抛
        // IllegalStateException；LazyColumn（含 DiffView）是最自然的 SplitPane 内容，
        // 这里锁「组合不抱异常 + 满高语义依旧」。
        val rows = (0 until 40).map { DiffLine(DiffLineType.Equal, "row-$it") }
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = {
                        DiffView(rows = rows)
                    },
                    right = {
                        LazyColumn {
                            items((0 until 20).toList()) { index -> Text("right-$index") }
                        }
                    },
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("row-0").assertExists()
        rule.onNodeWithText("right-0").assertExists()
        // 未限高的 LazyColumn 全展开：左右两栏应等高等宽容器中的 max（两栏自然高度接近时更应一致），
        // 分隔条满高——这条在旧实现下根本走不到（测量期已抛 IllegalStateException）。
        val separatorBounds = rule.onNodeWithContentDescription("调整分栏宽度").getUnclippedBoundsInRoot()
        val leftBounds = rule.onNodeWithText("row-0").getUnclippedBoundsInRoot()
        val rightBounds = rule.onNodeWithText("right-0").getUnclippedBoundsInRoot()
        assertEquals(leftBounds.bottom.value, rightBounds.bottom.value, 1f, "SubcomposeLayout 子内容下两栏应等高")
        assertTrue(separatorBounds.bottom - separatorBounds.top > 40.dp, "分隔条应随子内容满高")
    }

    @Test
    fun defaultRatioIsClamped() {
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Text("左侧") },
                    right = { Text("右侧") },
                    defaultRatio = 0.9f,
                    minRatio = 0.2f,
                    maxRatio = 0.75f,
                )
            }
        }
        rule.onNode(hasStateDescription("当前 75%")).assertExists()
        val separator = rule.onNodeWithContentDescription("调整分栏宽度")
        separator.assert(hasProgressBarRangeInfo(ProgressBarRangeInfo(75f, 20f..75f, 0)))
        // 钳制到 75% 后，分隔条应真的落在 200dp 容器的 150dp 处。
        assertEquals(150f, separator.getUnclippedBoundsInRoot().left.value, 1f)
    }

    @Test
    fun valueLabelIsOverridable() {
        setPane {
            SplitPane(
                left = { Text("左侧") },
                right = { Text("右侧") },
                valueLabel = { percent -> "分隔位置 $percent%" },
            )
        }
        rule.onNode(hasStateDescription("分隔位置 50%")).assertExists()
    }

    @Test
    fun invertedRatioBoundsAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            setPane {
                SplitPane(
                    left = { Text("左侧") },
                    right = { Text("右侧") },
                    minRatio = 0.8f,
                    maxRatio = 0.2f,
                )
            }
        }
    }

    @Test
    fun customSeparatorLabel() {
        setPane {
            SplitPane(
                left = { Text("左侧") },
                right = { Text("右侧") },
                separatorLabel = "调整笔记编辑区宽度",
            )
        }
        rule.onNodeWithContentDescription("调整笔记编辑区宽度").assertExists()
    }

    @Test
    fun keyboardAdjustsAndCallsBack() {
        val changes = mutableListOf<Float>()
        val current = mutableStateOf(0.5f)
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Text("左侧") },
                    right = { Text("右侧") },
                    ratio = current.value,
                    onRatioChange = {
                        changes.add(it)
                        current.value = it
                    },
                )
            }
        }
        val separator = rule.onNodeWithContentDescription("调整分栏宽度")
        separator.requestFocus()
        listOf(Key.DirectionRight, Key.DirectionLeft, Key.MoveHome, Key.MoveEnd).forEach { key ->
            separator.performKeyPress(keyDown(key))
            rule.waitForIdle()
        }
        val expected = listOf(0.52f, 0.5f, 0.25f, 0.75f)
        assertEquals(expected.size, changes.size)
        expected.zip(changes).forEach { (want, got) ->
            assertEquals(want, got, 0.001f, "键盘步进回调：$want vs $got")
        }
        rule.onNode(hasStateDescription("当前 75%")).assertExists()
    }

    @Test
    fun controlledRatioOverridesInnerState() {
        val changes = mutableListOf<Float>()
        val controlled = mutableStateOf(0.3f)
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Text("左侧") },
                    right = { Text("右侧") },
                    ratio = controlled.value,
                    onRatioChange = { changes.add(it) },
                )
            }
        }
        rule.onNode(hasStateDescription("当前 30%")).assertExists()
        val separator = rule.onNodeWithContentDescription("调整分栏宽度")
        separator.requestFocus()
        separator.performKeyPress(keyDown(Key.DirectionRight))
        rule.waitForIdle()
        // 受控态只回调 0.32：宿主未回写 ratio，显示仍是 30%。
        assertEquals(1, changes.size)
        assertEquals(0.32f, changes.first(), 0.001f)
        rule.onNode(hasStateDescription("当前 30%")).assertExists()
    }

    @Test
    fun pointerDragUsesContainerWidth() {
        val changes = mutableListOf<Float>()
        setPane {
            Box(Modifier.width(200.dp)) {
                SplitPane(
                    left = { Text("左侧") },
                    right = { Text("右侧") },
                    onRatioChange = { changes.add(it) },
                )
            }
        }
        // 蓝本 getBoundingClientRect().width=1000、clientX 500→700 得 0.7；
        // Compose 用容器宽 200dp 走 draggable 的像素增量换算。第一段 30dp 用来跨过
        // draggable 的 touch slop（Compose 手势门槛，蓝本无此概念），第二段 20dp
        // 完整进入 onDrag：20 / 200 = 10% 比例变化。
        val startDelta = with(rule.density) { 30.dp.toPx() }
        val deltaX = with(rule.density) { 20.dp.toPx() }
        rule.onNodeWithContentDescription("调整分栏宽度").performTouchInput {
            down(center)
            moveBy(Offset(startDelta, 0f))
            moveBy(Offset(deltaX, 0f))
            up()
        }
        rule.waitForIdle()
        assertTrue(changes.size >= 2, "拖拽应产生比例回调")
        assertEquals(0.1f, changes.last() - changes[changes.size - 2], 0.01f)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val allowed = palette.toColorSet()
            val style = SplitPaneStyles.resolve(palette)
            val used = listOf(style.dividerColor, style.activeColor)
            assertTrue(allowed.containsAll(used), "SplitPane 样式出现非令牌颜色：$used")
        }
    }

    @Test
    fun rendersInBothThemes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                Box(Modifier.width(200.dp)) {
                    SplitPane(left = { Text("左侧") }, right = { Text("右侧") })
                }
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            themeMode.value = mode
            rule.waitForIdle()
            val colors = if (mode == NonThemeMode.Light) NonLightColors() else NonDarkColors()
            val style = SplitPaneStyles.resolve(colors)
            assertEquals(colors.border.toComposeColor(), style.dividerColor)
            assertEquals(colors.accent.toComposeColor(), style.activeColor)
            rule.onNode(hasStateDescription("当前 50%")).assertExists()
        }
    }

    private fun setPane(
        mode: NonThemeMode = NonThemeMode.Light,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            NonTheme(mode = mode) { content() }
        }
    }

    private fun keyDown(key: Key): KeyEvent {
        val native = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key.nativeKeyCode)
        return KeyEvent(native)
    }
}

/** R2 守卫共用口径：NonColors 22 个字段桥接成 Compose Color 的集合（各测试文件内联一份）。 */
private fun NonColors.toColorSet(): Set<Color> =
    setOf(
        bg.toComposeColor(),
        sidebar.toComposeColor(),
        surface.toComposeColor(),
        surfaceHover.toComposeColor(),
        border.toComposeColor(),
        borderStrong.toComposeColor(),
        fg.toComposeColor(),
        fgMuted.toComposeColor(),
        fgSubtle.toComposeColor(),
        accent.toComposeColor(),
        accentFg.toComposeColor(),
        accentSoft.toComposeColor(),
        codeBg.toComposeColor(),
        codeFg.toComposeColor(),
        danger.toComposeColor(),
        dangerFg.toComposeColor(),
        dangerSoft.toComposeColor(),
        success.toComposeColor(),
        successSoft.toComposeColor(),
        warning.toComposeColor(),
        warningSoft.toComposeColor(),
        overlay.toComposeColor(),
    )
