package com.non.ui.internal

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * `DecimalNormalize` 纯 JVM 单测（不碰 Compose，AC 第 2 条）：蓝本 `sanitize` 与 Decimal
 * `toFixed` 的行为逐条对齐，含父任务拍板的 HALF_UP 进位边界（1.005 → precision 2 → 1.01，
 * 与 decimal.js ROUND_HALF_UP 逐位一致）与 NumberFormatException → null（保留原值）。
 */
class DecimalNormalizeTest {
    // ---------- sanitize ----------

    @Test
    fun sanitizeKeepsDigitsAndDots() {
        assertEquals("12.34", DecimalNormalize.sanitize("1a2.3.4", allowNegative = false))
        assertEquals("12", DecimalNormalize.sanitize("1 2", allowNegative = false))
        assertEquals("05", DecimalNormalize.sanitize(",0*5", allowNegative = false))
        assertEquals("", DecimalNormalize.sanitize("abc", allowNegative = false))
    }

    @Test
    fun sanitizeKeepsOnlyFirstDot() {
        // 蓝本：第一个 '.' 之后的所有 '.' 删掉（"1.2.3.4" → "1.234"）。
        assertEquals("1.234", DecimalNormalize.sanitize("1.2.3.4", allowNegative = false))
        assertEquals(".", DecimalNormalize.sanitize("..", allowNegative = false))
    }

    @Test
    fun sanitizeFiltersMinusByDefault() {
        // 默认禁负：负号整体滤掉（蓝本 replace(/-/g, '')）。
        assertEquals("5", DecimalNormalize.sanitize("-5", allowNegative = false))
        assertEquals("12", DecimalNormalize.sanitize("-1-2", allowNegative = false))
    }

    @Test
    fun sanitizeKeepsLeadingMinusWhenAllowed() {
        assertEquals("-5", DecimalNormalize.sanitize("-5", allowNegative = true))
        // 只保留首个负号，多余负号仍剔除（蓝本靠 Decimal 解析不过兜底，这里收紧为过滤）。
        assertEquals("-12", DecimalNormalize.sanitize("-1-2", allowNegative = true))
        assertEquals("", DecimalNormalize.sanitize("-", allowNegative = false))
    }

    // ---------- normalize ----------

    @Test
    fun normalizePadsToPrecision() {
        assertEquals("12.50", DecimalNormalize.normalize("12.5", 2))
        assertEquals("7.00", DecimalNormalize.normalize("7", 2))
        assertEquals("3.1000", DecimalNormalize.normalize("3.1", 4))
        assertEquals("8.00", DecimalNormalize.normalize("8", 2))
    }

    @Test
    fun normalizeRoundsHalfUpOnCarryBoundary() {
        // 二进制浮点里 1.005 表示为 1.00499…，浮点格式化会得 1.00；BigDecimal 十进制
        // HALF_UP 进位得 1.01，与 decimal.js 默认 ROUND_HALF_UP 一致（必锁契约）。
        assertEquals("1.01", DecimalNormalize.normalize("1.005", 2))
        assertEquals("-1.01", DecimalNormalize.normalize("-1.005", 2))
        assertEquals("2.5", DecimalNormalize.normalize("2.45", 1))
    }

    @Test
    fun normalizeTrimsWhitespaceLikeBlueprint() {
        // 蓝本 commit 先 draft.trim() 判空再解析；"1.5 " 解析为 1.50。
        assertEquals("1.50", DecimalNormalize.normalize("1.5 ", 2))
    }

    @Test
    fun normalizeRejectsNonNumeric() {
        // NumberFormatException → null：调用方按蓝本 catch 分支保留原值不动。
        assertNull(DecimalNormalize.normalize("abc", 2))
        assertNull(DecimalNormalize.normalize(".", 2))
        assertNull(DecimalNormalize.normalize("-", 2))
    }

    @Test
    fun normalizeRejectsOverflowNotation() {
        // BigDecimal 记法上限（蓝本 Decimal 抛 Error("NaN or Infinity") 的等价物）。
        assertNull(DecimalNormalize.normalize("1e999999999", 2))
    }
}
