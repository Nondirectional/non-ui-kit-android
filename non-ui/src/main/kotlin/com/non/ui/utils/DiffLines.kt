@file:Suppress(
    // 蓝本 diff.ts 把类型与算法放在一个文件里；文件名按导出函数命名，
    // 故屏蔽"首个声明必须同名"规则。
    "MatchingDeclarationName",
)

package com.non.ui.utils

/**
 * 单行 diff 的三态类型。蓝本字面量是 'ctx' | 'del' | 'add'：
 * Equal=ctx（未变）、Removed=del（只在 a 中）、Added=add（只在 b 中）。
 */
enum class DiffLineType { Equal, Added, Removed }

/** 一行 diff 记录；text 是原始行内容（空行就是空串）。 */
data class DiffLine(
    val type: DiffLineType,
    val text: String,
)

/** 行序列 + 增删计数；added/removed 只统计中段标记的行，前后缀 ctx 不计。 */
data class DiffResult(
    val lines: List<DiffLine>,
    val added: Int,
    val removed: Int,
)

/**
 * 行级 diff（纯函数、零依赖）：手写 LCS——先裁公共前后缀，
 * 再对中段做 IntArray DP 回溯。
 * 回溯在相等时保留 a 行（`>=` 偏向删除），保证删除行排在新增行之前，
 * 与代码审查视图一致。
 * 输入按 '\n' 切分；空串视为 0 行（不是 1 行空行）。蓝本没有行数上限，这里也不加。
 * 算法步骤刻意与蓝本逐行对应，不能为了缩短函数/降低圈复杂度而拆分或改写法。
 */
@Suppress("LongMethod", "CyclomaticComplexMethod")
fun diffLines(
    a: String,
    b: String,
): DiffResult {
    val aLines = if (a.isEmpty()) emptyList() else a.split('\n')
    val bLines = if (b.isEmpty()) emptyList() else b.split('\n')

    // 公共头尾直接标 ctx，中段才进 DP：既减少表大小，也锁住"中段只标记一次"的契约。
    var prefix = 0
    while (
        prefix < aLines.size &&
        prefix < bLines.size &&
        aLines[prefix] == bLines[prefix]
    ) {
        prefix++
    }
    var suffix = 0
    while (
        suffix < aLines.size - prefix &&
        suffix < bLines.size - prefix &&
        aLines[aLines.size - 1 - suffix] == bLines[bLines.size - 1 - suffix]
    ) {
        suffix++
    }

    val lines = mutableListOf<DiffLine>()
    var added = 0
    var removed = 0

    for (i in 0 until prefix) {
        lines.add(DiffLine(DiffLineType.Equal, aLines[i]))
    }

    val startA = prefix
    val endA = aLines.size - suffix
    val startB = prefix
    val endB = bLines.size - suffix
    val rows = endA - startA
    val cols = endB - startB
    val width = cols + 1

    // 一维 IntArray 按 (rows+1) × (cols+1) 展开；倒序填表使 dp[i][j] 只依赖右下/下/右格。
    val dp = IntArray((rows + 1) * width)
    for (i in rows - 1 downTo 0) {
        for (j in cols - 1 downTo 0) {
            val index = i * width + j
            dp[index] =
                if (aLines[startA + i] == bLines[startB + j]) {
                    dp[(i + 1) * width + j + 1] + 1
                } else {
                    maxOf(dp[(i + 1) * width + j], dp[i * width + j + 1])
                }
        }
    }

    var i = 0
    var j = 0
    while (i < rows && j < cols) {
        if (aLines[startA + i] == bLines[startB + j]) {
            lines.add(DiffLine(DiffLineType.Equal, aLines[startA + i]))
            i++
            j++
        } else if (dp[(i + 1) * width + j] >= dp[i * width + j + 1]) {
            // 核心偏向：相等时先走删除，所以替换块里 del 恒在 add 前；不能改成 '>'。
            lines.add(DiffLine(DiffLineType.Removed, aLines[startA + i]))
            removed++
            i++
        } else {
            lines.add(DiffLine(DiffLineType.Added, bLines[startB + j]))
            added++
            j++
        }
    }
    while (i < rows) {
        lines.add(DiffLine(DiffLineType.Removed, aLines[startA + i]))
        removed++
        i++
    }
    while (j < cols) {
        lines.add(DiffLine(DiffLineType.Added, bLines[startB + j]))
        added++
        j++
    }

    // 后缀按原顺序补回：蓝本用 k 从 suffix 递减到 1，索引 aLines.length - k。
    for (k in suffix downTo 1) {
        lines.add(DiffLine(DiffLineType.Equal, aLines[aLines.size - k]))
    }

    return DiffResult(lines = lines, added = added, removed = removed)
}
