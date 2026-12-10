/*
 * 蓝本：/home/non/Projects/non-ui-kit-react/src/utils/date.test.ts（32 条 it，逐条平移）。
 * 映射表（蓝本 describe / it → 本文件方法名）：
 *  01 toDateInput / 单数月日补零为两位 → toDateInputPadsSingleDigitMonthAndDay
 *  02 toDateInput / 边界：年初与年末 → toDateInputYearBoundary
 *  03 daysInMonth / 平年二月 28 天、闰年二月 29 天 → daysInMonthFebruaryLeapRules
 *  04 daysInMonth / 大小月天数 → daysInMonthCommonMonths
 *  05 parseDateInput / 正常解析为 1 基月份 → parseDateInputValidDates
 *  06 parseDateInput / 非法日期返回 null：日超当月天数 → parseDateInputRejectsOutOfRangeDay
 *  07 parseDateInput / 非法形状与范围返回 null → parseDateInputRejectsInvalidShapeAndRange
 *  08 todayInput / 返回本地今天的 yyyy-MM-dd 形状 → todayInputReturnsLocalDateShape
 *  09 buildMonthMatrix / 2026-08... → buildMonthMatrixAugust2026StartsOnSaturdayColumn
 *  10 buildMonthMatrix / 行数 5~6... → buildMonthMatrixHasFiveOrSixWeeksOfSeven
 *  11 buildMonthMatrix / 跨年补位... → buildMonthMatrixLeadingCellsCrossYear
 *  12 parseDateTimeInput / 正常拆解为日期与 HH:mm → parseDateTimeInputValid
 *  13 parseDateTimeInput / 非法输入返回 null → parseDateTimeInputInvalid
 *  14 toMinutePrecision / 带秒的后端序列化截断到分钟 → toMinutePrecisionTruncatesSeconds
 *  15 toMinutePrecision / 已是分钟精度则原样返回 → toMinutePrecisionKeepsMinutePrecision
 *  16 addDaysInput / 月末进位到下月 → addDaysInputCrossesMonthBoundary
 *  17 addDaysInput / 闰年 2 月边界 → addDaysInputLeapDayBoundary
 *  18 addDaysInput / 跨年 → addDaysInputCrossesYear
 *  19 addDaysInput / 接受带时刻的形状 → addDaysInputAcceptsDateTimeInput
 *  20 addDaysInput / 非法输入原样返回 → addDaysInputReturnsInvalidInputUnchanged
 *  21 startOfWeekInput / 周四回退到本周周一 → startOfWeekFromThursday
 *  22 startOfWeekInput / 周一当天即本周起始 → startOfWeekOnMonday
 *  23 startOfWeekInput / 周日归属上一周 → startOfWeekSundayBelongsToPreviousWeek
 *  24 startOfWeekInput / 接受带时刻的形状 → startOfWeekAcceptsDateTimeInput
 *  25 startOfWeekInput / 非法输入原样返回 → startOfWeekReturnsInvalidInputUnchanged
 *  26 addMinutes / 小时内累加并补零 → addMinutesWithinHour
 *  27 addMinutes / 跨天进位 → addMinutesCrossesDay
 *  28 addMinutes / 跨月进位 → addMinutesCrossesMonth
 *  29 addMinutes / 负数回退 → addMinutesNegativeRollsBack
 *  30 addMinutes / 非法输入原样返回 → addMinutesReturnsInvalidInputUnchanged
 *  31 presetRange / 近 N 天区间含今天 → presetRangeIncludesToday
 *  32 presetRange / from/to 形状为 yyyy-MM-dd → presetRangeEndpointsAreStrictDates
 * 纯 JVM：不依赖 Robolectric / Android API；
 * today 相关用例沿用蓝本"调用当天函数再断言"的做法。
 */

package com.non.ui.utils

import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DateUtilsTest {
    @Test
    fun toDateInputPadsSingleDigitMonthAndDay() {
        assertEquals("2026-08-09", toDateInput(2026, 8, 9))
    }

    @Test
    fun toDateInputYearBoundary() {
        assertEquals("2026-01-01", toDateInput(2026, 1, 1))
        assertEquals("2026-12-31", toDateInput(2026, 12, 31))
    }

    @Test
    fun daysInMonthFebruaryLeapRules() {
        assertEquals(28, daysInMonth(2025, 2))
        assertEquals(29, daysInMonth(2024, 2))
        assertEquals(29, daysInMonth(2000, 2)) // 整百年需被 400 整除
        assertEquals(28, daysInMonth(1900, 2)) // 被 100 整除但不被 400 整除
    }

    @Test
    fun daysInMonthCommonMonths() {
        assertEquals(31, daysInMonth(2026, 1))
        assertEquals(30, daysInMonth(2026, 4))
        assertEquals(31, daysInMonth(2026, 7))
    }

    @Test
    fun parseDateInputValidDates() {
        assertEquals(YearMonthDay(2026, 8, 19), parseDateInput("2026-08-19"))
        assertEquals(YearMonthDay(2024, 2, 29), parseDateInput("2024-02-29"))
    }

    @Test
    fun parseDateInputRejectsOutOfRangeDay() {
        assertEquals(null, parseDateInput("2026-02-30"))
        assertEquals(null, parseDateInput("2025-02-29")) // 平年
        assertEquals(null, parseDateInput("2026-04-31"))
    }

    @Test
    fun parseDateInputRejectsInvalidShapeAndRange() {
        assertEquals(null, parseDateInput("abc"))
        assertEquals(null, parseDateInput(""))
        assertEquals(null, parseDateInput("2026-8-19")) // 未补零
        assertEquals(null, parseDateInput("2026-13-01")) // 月超界
        assertEquals(null, parseDateInput("2026-00-10"))
        assertEquals(null, parseDateInput("2026-08-32"))
        assertEquals(null, parseDateInput("2026-08-00"))
        assertEquals(null, parseDateInput("2026-08-19T00:00")) // 带时间不是纯日期
    }

    @Test
    fun todayInputReturnsLocalDateShape() {
        val today = todayInput()
        assertTrue(Regex("""^\d{4}-\d{2}-\d{2}$""").matches(today))
        val now = LocalDate.now()
        assertEquals(toDateInput(now.year, now.monthValue, now.dayOfMonth), today)
    }

    @Test
    fun buildMonthMatrixAugust2026StartsOnSaturdayColumn() {
        val weeks = buildMonthMatrix(2026, 8)
        assertEquals(6, weeks.size) // 偏移 5 + 31 天 = 36 格 → 6 行
        assertEquals(MonthCell(2026, 7, 27, false), weeks[0][0]) // 周一
        assertEquals(MonthCell(2026, 8, 1, true), weeks[0][5]) // 周六
        assertEquals(MonthCell(2026, 8, 2, true), weeks[0][6]) // 周日
    }

    @Test
    fun buildMonthMatrixHasFiveOrSixWeeksOfSeven() {
        for ((y, m) in listOf(2026 to 1, 2026 to 2, 2024 to 2, 2026 to 12)) {
            val weeks = buildMonthMatrix(y, m)
            assertTrue(weeks.size >= 5)
            assertTrue(weeks.size <= 6)
            val inMonth = weeks.flatten().filter { it.inMonth }
            assertEquals(daysInMonth(y, m), inMonth.size)
            inMonth.forEachIndexed { index, cell ->
                assertEquals(index + 1, cell.d)
                assertEquals(m, cell.m)
            }
            weeks.forEach { assertEquals(7, it.size) }
        }
    }

    @Test
    fun buildMonthMatrixLeadingCellsCrossYear() {
        val weeks = buildMonthMatrix(2026, 1)
        val leading = weeks[0].filter { !it.inMonth }
        assertTrue(leading.isNotEmpty())
        leading.forEach {
            assertEquals(2025, it.y)
            assertEquals(12, it.m)
        }
    }

    @Test
    fun parseDateTimeInputValid() {
        assertEquals(DateTimeParts("2026-08-19", "14:30"), parseDateTimeInput("2026-08-19T14:30"))
        assertEquals(DateTimeParts("2026-01-01", "00:00"), parseDateTimeInput("2026-01-01T00:00"))
        assertEquals(DateTimeParts("2026-12-31", "23:59"), parseDateTimeInput("2026-12-31T23:59"))
    }

    @Test
    fun parseDateTimeInputInvalid() {
        assertEquals(null, parseDateTimeInput(""))
        assertEquals(null, parseDateTimeInput("2026-08-19")) // 缺时间
        assertEquals(null, parseDateTimeInput("2026-08-19T24:00")) // 时超界
        assertEquals(null, parseDateTimeInput("2026-08-19T14:60")) // 分超界
        assertEquals(null, parseDateTimeInput("2026-02-30T10:00")) // 日期部分非法
        assertEquals(null, parseDateTimeInput("abcT10:00"))
    }

    @Test
    fun toMinutePrecisionTruncatesSeconds() {
        assertEquals("2026-08-20T10:00", toMinutePrecision("2026-08-20T10:00:00"))
    }

    @Test
    fun toMinutePrecisionKeepsMinutePrecision() {
        assertEquals("2026-08-20T10:30", toMinutePrecision("2026-08-20T10:30"))
    }

    @Test
    fun addDaysInputCrossesMonthBoundary() {
        assertEquals("2026-09-01", addDaysInput("2026-08-31", 1))
        assertEquals("2026-08-31", addDaysInput("2026-09-01", -1))
    }

    @Test
    fun addDaysInputLeapDayBoundary() {
        assertEquals("2028-02-29", addDaysInput("2028-02-28", 1))
        assertEquals("2026-03-01", addDaysInput("2026-02-28", 1))
    }

    @Test
    fun addDaysInputCrossesYear() {
        assertEquals("2027-01-01", addDaysInput("2026-12-31", 1))
    }

    @Test
    fun addDaysInputAcceptsDateTimeInput() {
        assertEquals("2026-08-21", addDaysInput("2026-08-20T23:00", 1))
    }

    @Test
    fun addDaysInputReturnsInvalidInputUnchanged() {
        assertEquals("abc", addDaysInput("abc", 1))
        assertEquals("", addDaysInput("", 3))
    }

    @Test
    fun startOfWeekFromThursday() {
        assertEquals("2026-08-17", startOfWeekInput("2026-08-20"))
    }

    @Test
    fun startOfWeekOnMonday() {
        assertEquals("2026-08-17", startOfWeekInput("2026-08-17"))
    }

    @Test
    fun startOfWeekSundayBelongsToPreviousWeek() {
        assertEquals("2026-08-17", startOfWeekInput("2026-08-23"))
    }

    @Test
    fun startOfWeekAcceptsDateTimeInput() {
        assertEquals("2026-08-17", startOfWeekInput("2026-08-20T15:30"))
    }

    @Test
    fun startOfWeekReturnsInvalidInputUnchanged() {
        assertEquals("2026-8-20", startOfWeekInput("2026-8-20"))
    }

    @Test
    fun addMinutesWithinHour() {
        assertEquals("2026-08-20T09:45", addMinutes("2026-08-20T09:30", 15))
    }

    @Test
    fun addMinutesCrossesDay() {
        assertEquals("2026-08-21T00:30", addMinutes("2026-08-20T23:30", 60))
    }

    @Test
    fun addMinutesCrossesMonth() {
        assertEquals("2026-09-01T01:00", addMinutes("2026-08-31T23:00", 120))
    }

    @Test
    fun addMinutesNegativeRollsBack() {
        assertEquals("2026-08-19T23:45", addMinutes("2026-08-20T00:15", -30))
    }

    @Test
    fun addMinutesReturnsInvalidInputUnchanged() {
        assertEquals("2026-08-20", addMinutes("2026-08-20", 10))
    }

    @Test
    fun addMonthsRollsBackAcrossYearStart() {
        assertEquals(YearMonthDay(2025, 12, 1), addMonths(2026, 1, -1))
        assertEquals(YearMonthDay(2026, 1, 1), addMonths(2026, 8, -7))
    }

    @Test
    fun addMonthsCarriesIntoNextYear() {
        assertEquals(YearMonthDay(2027, 1, 1), addMonths(2026, 12, 1))
        assertEquals(YearMonthDay(2027, 3, 1), addMonths(2026, 8, 7))
    }

    @Test
    fun addMonthsSpansMultipleYearsBothWays() {
        assertEquals(YearMonthDay(2028, 3, 1), addMonths(2026, 3, 24))
        assertEquals(YearMonthDay(2023, 12, 1), addMonths(2026, 4, -28))
    }

    @Test
    fun presetRangeIncludesToday() {
        val today = todayInput()
        assertEquals(DateRange(today, today), presetRange(1))
        assertEquals(DateRange(addDaysInput(today, -6), today), presetRange(7))
        assertEquals(DateRange(addDaysInput(today, -29), today), presetRange(30))
    }

    @Test
    fun presetRangeEndpointsAreStrictDates() {
        val range = presetRange(30)
        assertNotNull(parseDateInput(range.from))
        assertNotNull(parseDateInput(range.to))
    }
}
