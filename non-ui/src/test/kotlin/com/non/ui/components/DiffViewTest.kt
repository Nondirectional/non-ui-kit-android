package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import com.non.ui.utils.DiffLine
import com.non.ui.utils.DiffLineType
import com.non.ui.utils.diffLines
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 蓝本 `DiffView.test.tsx`（4 条）逐条平移 + 「del 在 add 前」硬断言 + R2 守卫 + 明暗双跑。
 *
 * 蓝本断言 DOM 行节点的 bg-/text- 类串；Compose 侧把颜色落到 [DiffViewStyles.row]
 * 的字段与渲染后的 TextStyle，把截断提示与空行占位落到语义树文案。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 按行渲染 del/add/ctx 并带语义色类 → [rowsRenderWithSemanticColors]（平移，① 颜色 ∈ NonColors）
 * - 「del 在 add 前」（必锁契约，蓝本第 1 条的附加断言，不另计蓝本用例）
 *   → [removedRowPrecedesAddedRow]（把算法顺序锁到渲染顺序）
 * - 超过 maxLines 截断并显示提示行 → [truncatesAndShowsHint]（平移，必锁契约）
 * - 空文本行渲染为不换行占位符 → [emptyLineUsesPlaceholder]（平移）
 * - className 追加不丢基础类 → [externalModifierKeepsContainerStyle]（不迁 → ④：
 *   Modifier + 容器样式字段）
 * - （守卫，无蓝本条目）→ [styleTableColorsAreAllTokens] / [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DiffViewTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun rowsRenderWithSemanticColors() {
        setDiff {
            DiffView(rows = diffLines("a\nold", "a\nnew").lines)
        }
        rule.onNodeWithText("a").assertExists()
        rule.onNodeWithText("old").assertExists()
        rule.onNodeWithText("new").assertExists()
        // 三档语义色的渲染结果：删除 danger、新增 success、上下文 fgMuted。
        assertEquals(lightColors.danger.toComposeColor(), rule.onNodeWithText("old").textStyle().color)
        assertEquals(lightColors.success.toComposeColor(), rule.onNodeWithText("new").textStyle().color)
        assertEquals(lightColors.fgMuted.toComposeColor(), rule.onNodeWithText("a").textStyle().color)

        val removed = DiffViewStyles.row(DiffLineType.Removed, lightColors)
        val added = DiffViewStyles.row(DiffLineType.Added, lightColors)
        val equal = DiffViewStyles.row(DiffLineType.Equal, lightColors)
        assertEquals(lightColors.dangerSoft.toComposeColor(), removed.background)
        assertEquals(lightColors.successSoft.toComposeColor(), added.background)
        assertNull(equal.background)
        assertEquals("−", removed.mark)
        assertEquals("+", added.mark)
        assertEquals(" ", equal.mark)
    }

    @Test
    fun removedRowPrecedesAddedRow() {
        val result = diffLines("a\nold", "a\nnew")
        assertEquals(DiffLineType.Removed, result.lines[1].type)
        assertEquals(DiffLineType.Added, result.lines[2].type)
        setDiff { DiffView(rows = result.lines) }
        // 渲染层顺序也锁定：删除行在新增行上方（DiffLines 的 >= 回溯偏向不被视图打乱）。
        val removedTop = rule.onNodeWithText("old").getUnclippedBoundsInRoot().top
        val addedTop = rule.onNodeWithText("new").getUnclippedBoundsInRoot().top
        assertTrue(removedTop < addedTop, "del 行必须渲染在 add 行之前")
    }

    @Test
    fun truncatesAndShowsHint() {
        val rows = diffLines("", (0 until 10).joinToString("\n") { "line-$it" }).lines
        setDiff { DiffView(rows = rows, maxLines = 3) }
        rule.onNodeWithText("line-0").assertExists()
        rule.onNodeWithText("line-3").assertDoesNotExist()
        rule.onNodeWithText("仅显示前 3 行，另有 7 行未显示").assertExists()
        assertEquals(300, MAX_RENDER_LINES)
    }

    @Test
    fun hintKeepsHeightWhenContentExceedsBoundedContainer() {
        // maxLines=300 + 320 行：走默认截断路径（蓝本 MAX_RENDER_LINES），不是测试专属口径；
        // 有界 Box(120dp) 远小于 320 行内容，LazyColumn 吃掉全部高度、滚到末尾才能看到提示。
        val rows = diffLines("", (0 until 320).joinToString("\n") { "line-$it" }).lines
        setDiff {
            Box(Modifier.height(120.dp)) {
                DiffView(rows = rows)
            }
        }
        // 容器视口底边：取可滚动节点（LazyColumn）的 bottom，而不是首行 bottom。
        val containerBottom =
            rule.onNode(hasScrollAction()).getUnclippedBoundsInRoot().bottom
        val hint = rule.onNodeWithText("仅显示前 300 行，另有 20 行未显示")
        // 提示是 LazyColumn 末项（索引 300），需滚到列表尾部才组合；
        // performScrollTo 对未组合节点无能为力，改用 LazyColumn 的 scrollToIndex 语义动作。
        rule.onNode(hasScrollAction()).performScrollToIndex(300)
        rule.waitForIdle()
        // ScrollBy 动作可用（列表真的可滚）：高度断言不再是 item{} 之后的结构性恒真。
        val list = rule.onNode(hasScrollAction())
        val axis = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(checkNotNull(axis).maxValue() > 0f, "320 行内容在有界视口下必须可滚动")
        val bounds = hint.getUnclippedBoundsInRoot()
        assertTrue(
            bounds.bottom - bounds.top > 0.dp,
            "截断提示行高度 ${bounds.bottom - bounds.top} 必须大于 0",
        )
        // 滚到底后提示行必须落在容器视口内（bottom ≤ 容器底），证明它真实可见而非被裁切。
        assertTrue(
            bounds.bottom <= containerBottom + 1.dp,
            "提示行 bottom ${bounds.bottom} 应在容器视口内（≤ $containerBottom）",
        )
    }

    @Test
    fun hintLabelIsOverridable() {
        val rows = diffLines("", "a\nb\nc").lines
        setDiff {
            DiffView(rows = rows, maxLines = 2, labels = DiffViewLabels { max, hidden -> "只列 $max / 共 $hidden" })
        }
        rule.onNodeWithText("只列 2 / 共 1").assertExists()
    }

    @Test
    fun rowMarkIsHiddenFromSemantics() {
        setDiff { DiffView(rows = listOf(DiffLine(DiffLineType.Added, "new"))) }
        // 标记是装饰（aria-hidden）：语义树里没有单独的「+」按钮/文本节点。
        rule.onNodeWithText("+", substring = false).assertDoesNotExist()
        rule.onNodeWithText("new").assertExists()
    }

    @Test
    fun emptyLineUsesPlaceholder() {
        setDiff { DiffView(rows = listOf(DiffLine(DiffLineType.Equal, ""))) }
        // 蓝本 row.text || '\u00A0'：空行渲染成不换行空格占位，防止行高塌陷。
        rule.onNodeWithText("\u00A0").assertExists()
    }

    @Test
    fun externalModifierKeepsContainerStyle() {
        setDiff {
            Box(Modifier.padding(8.dp)) {
                DiffView(rows = listOf(DiffLine(DiffLineType.Equal, "正文")))
            }
        }
        // 外部 Modifier 生效：容器外 8dp + 行内 px-2 8dp + 标记 12dp + gap 8dp = 36dp。
        assertEquals(
            36f,
            rule
                .onNodeWithText("正文")
                .getUnclippedBoundsInRoot()
                .left
                .value,
            1f,
        )
        val style = DiffViewStyles.container(lightColors)
        assertEquals(1.dp, style.borderWidth)
        assertEquals(lightColors.surface.toComposeColor(), style.containerColor)
        assertEquals(lightColors.border.toComposeColor(), style.borderColor)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val allowed = palette.toColorSet()
            DiffLineType.entries.forEach { type ->
                val row = DiffViewStyles.row(type, palette)
                val container = DiffViewStyles.container(palette)
                val used =
                    listOfNotNull(
                        row.background,
                        row.contentColor,
                        container.containerColor,
                        container.borderColor,
                        container.hintColor,
                    )
                assertTrue(
                    allowed.containsAll(used),
                    "DiffView 样式出现非令牌颜色：$type → $used",
                )
            }
        }
    }

    @Test
    fun rendersInBothThemes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                DiffView(rows = diffLines("a\nold", "a\nnew").lines)
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            themeMode.value = mode
            rule.waitForIdle()
            val colors = if (mode == NonThemeMode.Light) NonLightColors() else NonDarkColors()
            val row = DiffViewStyles.row(DiffLineType.Removed, colors)
            assertEquals(colors.danger.toComposeColor(), row.contentColor)
            assertEquals(colors.dangerSoft.toComposeColor(), row.background)
            rule.onNodeWithText("old").assertExists()
            rule.onNodeWithText("new").assertExists()
        }
    }

    private fun setDiff(
        mode: NonThemeMode = NonThemeMode.Light,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            NonTheme(mode = mode) { content() }
        }
    }
}

/** 从语义树的文字布局结果里取实际生效的 TextStyle（断言颜色的唯一途径）。 */
private fun androidx.compose.ui.test.SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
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
