package com.non.ui.internal

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 可搜索列表的 Robolectric 契约：过滤 / 键盘 / 高亮钳制 / 空态 / 搜索行显隐。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchableListTest {
    @get:Rule
    val rule = createComposeRule()

    private val options =
        listOf(
            SearchOption("a", "Alpha"),
            SearchOption("b", "Beta", disabled = true),
            SearchOption("c", "Gamma"),
        )

    @Test
    fun blankQueryShowsAllOptions() {
        setList(query = "   ")
        rule.onNodeWithText("Alpha").assertExists()
        rule.onNodeWithText("Beta").assertExists()
        rule.onNodeWithText("Gamma").assertExists()
    }

    @Test
    fun filterIsCaseInsensitive() {
        setList(query = "AL")
        rule.onNodeWithText("Alpha").assertExists()
        rule.onNodeWithText("Beta").assertDoesNotExist()
        rule.onNodeWithText("Gamma").assertDoesNotExist()
    }

    @Test
    fun arrowDownFromLastWrapsToFirst() {
        val highlights = mutableListOf<Int>()
        setList(highlightIndex = 2, onHighlightChange = { highlights.add(it) })
        focusList()
        highlights.clear()
        rule.onNodeWithText("Gamma").performKeyPress(keyDown(Key.DirectionDown))
        assertEquals(listOf(0), highlights)
    }

    @Test
    fun arrowUpFromFirstWrapsToLastIncludingDisabled() {
        val highlights = mutableListOf<Int>()
        setList(highlightIndex = 0, onHighlightChange = { highlights.add(it) })
        focusList()
        highlights.clear()
        rule.onNodeWithText("Alpha").performKeyPress(keyDown(Key.DirectionUp))
        // 蓝本语义（select-search.tsx:82 count=filtered.length）：↑ 从首项循环到末项，末项就是可见的最后一项，含禁用
        assertEquals(listOf(2), highlights)
    }

    @Test
    fun homeAndEndJumpToVisibleEdges() {
        val highlights = mutableListOf<Int>()
        setList(highlightIndex = 0, onHighlightChange = { highlights.add(it) })
        focusList()
        highlights.clear()
        rule.onNodeWithText("Alpha").performKeyPress(keyDown(Key.MoveEnd))
        rule.onNodeWithText("Alpha").performKeyPress(keyDown(Key.MoveHome))
        assertEquals(listOf(2, 0), highlights)
    }

    @Test
    fun enterPicksHighlightedOption() {
        val picked = mutableListOf<String>()
        setList(highlightIndex = 2, onPick = { picked.add(it) })
        focusList()
        picked.clear()
        rule.onNodeWithText("Gamma").performKeyPress(keyDown(Key.Enter))
        assertEquals(listOf("c"), picked)
    }

    @Test
    fun clickPicksClickedOption() {
        val picked = mutableListOf<String>()
        setList(onPick = { picked.add(it) })
        rule.onNodeWithText("Alpha").performClick()
        assertEquals(listOf("a"), picked)
    }

    @Test
    fun outOfRangeHighlightIsClampedWithoutCrash() {
        setList(highlightIndex = 999)
        rule.onNodeWithText("Alpha").assertExists()
    }

    @Test
    fun emptyQueryResultShowsNoMatchRow() {
        setList(query = "zzz")
        rule.onNodeWithText(LabelsZh.NO_MATCH).assertExists()
    }

    @Test
    fun searchableFalseHidesSearchRow() {
        setList(searchable = false)
        rule.onNodeWithText(LabelsZh.SEARCH_PLACEHOLDER).assertDoesNotExist()
        rule.onNodeWithText("Alpha").assertExists()
    }

    @Test
    fun navigationHelperCyclesOverAllVisibleAndIgnoresNonNavKeys() {
        // count = 全部可见项（含禁用），对齐蓝本 useListNavigation(filtered.length)
        assertEquals(1, calculateNextHighlight(0, 3, Key.DirectionDown))
        assertEquals(2, calculateNextHighlight(0, 3, Key.DirectionUp))
        assertEquals(0, calculateNextHighlight(2, 3, Key.DirectionDown))
        assertEquals(2, calculateNextHighlight(0, 3, Key.MoveEnd))
        assertEquals(0, calculateNextHighlight(2, 3, Key.MoveHome))
        assertEquals(null, calculateNextHighlight(0, 0, Key.DirectionDown))
        assertEquals(null, calculateNextHighlight(0, 3, Key.Enter))
    }

    @Test
    fun enterOnDisabledHighlightedItemStillCallsOnPick() {
        // 蓝本分工：Enter 把高亮项原样交出，disabled 由调用方自查（Select.tsx:241）
        val picks = mutableListOf<String>()
        setList(highlightIndex = 1, onPick = { picks.add(it) })
        focusList()
        rule.onNodeWithText("Beta").performKeyPress(keyDown(Key.Enter))
        assertEquals(listOf("b"), picks)
    }

    @Test
    fun allDisabledListStillRendersRowsInsteadOfNoMatch() {
        // 蓝本空态条件是 filtered.length === 0（Select.tsx:284）：全禁用仍有行，不显示「无匹配选项」
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                SearchableList(
                    options = listOf(SearchOption("x", "Only", disabled = true)),
                    query = "",
                    onQueryChange = {},
                    highlightIndex = 0,
                    onHighlightChange = {},
                    selected = emptySet(),
                    onPick = {},
                )
            }
        }
        rule.onNodeWithText("Only").assertExists()
        rule.onNodeWithText("无匹配选项").assertDoesNotExist()
    }

    @Suppress("LongParameterList")
    private fun setList(
        query: String = "",
        highlightIndex: Int = 0,
        onHighlightChange: (Int) -> Unit = {},
        selected: Set<String> = emptySet(),
        onPick: (String) -> Unit = {},
        searchable: Boolean = true,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                SearchableList(
                    options = options,
                    query = query,
                    onQueryChange = {},
                    highlightIndex = highlightIndex,
                    onHighlightChange = onHighlightChange,
                    selected = selected,
                    onPick = onPick,
                    searchable = searchable,
                )
            }
        }
    }

    /** performKeyPress 走根节点的焦点路由：先点一个可用行让列表获得焦点。 */
    private fun focusList() {
        rule.onNodeWithContentDescription("选项列表").requestFocus()
    }

    private fun keyDown(key: Key): KeyEvent {
        val nativeEvent = android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key.nativeKeyCode)
        return KeyEvent(nativeEvent)
    }
}
