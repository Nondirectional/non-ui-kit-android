/*
 * 蓝本：/home/non/Projects/non-ui-kit-react/src/utils/diff.test.ts（6 条 it，逐条平移）。
 * 映射表（蓝本 it → 本文件方法名；蓝本 ctx/del/add 分别映射 Equal/Removed/Added）：
 *  01 完全相同：全部 ctx，无增删 → identicalTextsAreAllEqualLines
 *  02 纯新增：公共前缀后追加 → pureAdditionAppendsAfterCommonPrefix
 *  03 纯删除：删除行在前、无新增 → pureDeletionMarksRemovedLine
 *  04 替换：del 排在 add 之前 → replacementKeepsRemovedBeforeAdded
 *  05 公共前后缀裁剪：中段变化只标记一次 → commonPrefixAndSuffixAreTrimmed
 *  06 空串与内容：空串视为 0 行 → emptyStringMeansZeroLines
 * 纯 JVM：算法无 Android 依赖。
 */

package com.non.ui.utils

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiffLinesTest {
    @Test
    fun identicalTextsAreAllEqualLines() {
        val result = diffLines("a\nb\nc", "a\nb\nc")
        assertTrue(result.lines.all { it.type == DiffLineType.Equal })
        assertEquals(0, result.added)
        assertEquals(0, result.removed)
    }

    @Test
    fun pureAdditionAppendsAfterCommonPrefix() {
        val result = diffLines("a", "a\nb")
        assertEquals(
            listOf(
                DiffLine(DiffLineType.Equal, "a"),
                DiffLine(DiffLineType.Added, "b"),
            ),
            result.lines,
        )
        assertEquals(1, result.added)
        assertEquals(0, result.removed)
    }

    @Test
    fun pureDeletionMarksRemovedLine() {
        val result = diffLines("a\nb", "a")
        assertEquals(
            listOf(
                DiffLine(DiffLineType.Equal, "a"),
                DiffLine(DiffLineType.Removed, "b"),
            ),
            result.lines,
        )
        assertEquals(1, result.removed)
    }

    @Test
    fun replacementKeepsRemovedBeforeAdded() {
        val result = diffLines("a\nold", "a\nnew")
        assertEquals(
            listOf(
                DiffLine(DiffLineType.Equal, "a"),
                DiffLine(DiffLineType.Removed, "old"),
                DiffLine(DiffLineType.Added, "new"),
            ),
            result.lines,
        )
        assertEquals(1, result.added)
        assertEquals(1, result.removed)
    }

    @Test
    fun commonPrefixAndSuffixAreTrimmed() {
        val result = diffLines("head\nx\nmid\ntail", "head\ny\nmid\ntail")
        assertEquals(
            listOf(
                DiffLineType.Equal,
                DiffLineType.Removed,
                DiffLineType.Added,
                DiffLineType.Equal,
                DiffLineType.Equal,
            ),
            result.lines.map { it.type },
        )
    }

    @Test
    fun emptyStringMeansZeroLines() {
        val added = diffLines("", "a\nb")
        assertEquals(
            listOf(
                DiffLine(DiffLineType.Added, "a"),
                DiffLine(DiffLineType.Added, "b"),
            ),
            added.lines,
        )
        assertEquals(2, added.added)

        val removed = diffLines("a\nb", "")
        assertEquals(2, removed.removed)

        assertEquals(emptyList<DiffLine>(), diffLines("", "").lines)
    }
}
