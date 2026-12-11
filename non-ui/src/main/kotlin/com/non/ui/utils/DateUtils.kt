@file:Suppress(
    // 蓝本 date.ts 把 15 个声明放在一个文件里；按文件聚合便于逐导出对照。
    // PRD 标题写 14，实际数为 15（含 DateRange）。
    "MatchingDeclarationName",
    // 4 / 7 / 12 / 16 / 100 / 400 / 1900 等是蓝本日历算法里的字面常量，
    // 照抄比抽常量更不容易改坏行为。
    "MagicNumber",
    // 12 个公开函数同属蓝本 date.ts 的一份导出清单，不拆成多个文件。
    "TooManyFunctions",
)

package com.non.ui.utils

import java.time.LocalDate
import java.time.LocalDateTime

private val DATE_INPUT_REGEX = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
private val DATE_TIME_INPUT_REGEX = Regex("""^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})$""")
private val MONTH_DAYS = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

/** 年月日三元组；m 保持蓝本的 1 基人类月（1~12），不是 JS Date 的 0 基月。 */
data class YearMonthDay(
    val y: Int,
    val m: Int,
    val d: Int,
)

/** 两位补零（4 位年份由 toDateInput 的模板串保证）。 */
fun pad2(n: Int): String = n.toString().padStart(2, '0')

/** y / m（1 基）/ d → 'yyyy-MM-dd'；补零规则与蓝本模板串完全一致。 */
fun toDateInput(
    y: Int,
    m: Int,
    d: Int,
): String = "${y.toString().padStart(4, '0')}-${pad2(m)}-${pad2(d)}"

/**
 * 某月天数，m 为 1 基月份，含闰年规则（整百年须被 400 整除）。
 * 宽松入参：m 越界时蓝本数组索引得到 undefined；Kotlin 用 0 天兜底。
 * 调用方 parseDateInput 会先校验 1~12，月历/加减路径由 JS 日期等价函数做进位。
 */
fun daysInMonth(
    y: Int,
    m: Int,
): Int =
    if (m == 2) {
        val leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
        if (leap) 29 else 28
    } else {
        MONTH_DAYS.getOrElse(m - 1) { 0 }
    }

/**
 * 严格解析 'yyyy-MM-dd'：形状必须 4-2-2 位数字，月 1~12、日 1~当月真实天数。
 * '2026-02-30' / '2025-02-29' / '2026-8-19' / 'abc' / '' 均返回 null。
 */
fun parseDateInput(str: String): YearMonthDay? =
    DATE_INPUT_REGEX.matchEntire(str)?.let { match ->
        val (yearText, monthText, dayText) = match.destructured
        val y = yearText.toInt()
        val m = monthText.toInt()
        val d = dayText.toInt()
        if (m !in 1..12 || d !in 1..daysInMonth(y, m)) null else YearMonthDay(y, m, d)
    }

/** 本地时区今天的 'yyyy-MM-dd'（对应蓝本 new Date() + getFullYear/getMonth/getDate，不是 UTC）。 */
fun todayInput(): String {
    val now = LocalDate.now()
    return toDateInput(now.year, now.monthValue, now.dayOfMonth)
}

/**
 * 月历格：y/m/d 与 [YearMonthDay] 同形；inMonth=false 表示前后月的补位格。
 * date / toString 是从年月日派生的便利值：蓝本把 JS Date 存在局部变量里再读年月日，
 * Kotlin 这里直接暴露等价的 LocalDate，便于渲染层按需取用而不改变等值语义。
 */
data class MonthCell(
    val y: Int,
    val m: Int,
    val d: Int,
    val inMonth: Boolean,
) {
    /** 该格对应的本地日历日；由 1 基月换回 0 基月偏移，避免自己手写进位。 */
    val date: LocalDate
        get() = LocalDate.of(y, 1, 1).plusMonths(m - 1L).plusDays(d - 1L)

    /** 'yyyy-MM-dd' 形状，和蓝本模板串输出一致。 */
    override fun toString(): String = toDateInput(y, m, d)
}

/**
 * m 越界是未定义行为：蓝本 NaN 传播得空数组，Kotlin 得一行全补位格
 * （daysInMonth 兜底 0 天）；月历消费方只传 1~12。
 * 周一起始的月历矩阵：返回 5~6 行、每行 7 格。补位格保留前后月真实 y/m/d，
 * 由渲染层决定怎么显示。首列 = (JS getDay() + 6) % 7；java.time 的 DayOfWeek 是周一=1，
 * 所以等价写成为 (dayOfWeek.value + 6) % 7。
 */
fun buildMonthMatrix(
    y: Int,
    m: Int,
): List<List<MonthCell>> {
    val firstCol = (jsDateTime(y, m - 1, 1).dayOfWeek.value + 6) % 7
    val dim = daysInMonth(y, m)
    val total = firstCol + dim
    val rows = mutableListOf<List<MonthCell>>()
    var i = 0
    while (i < total) {
        val week = mutableListOf<MonthCell>()
        for (col in 0 until 7) {
            // 相对本月 1 日的偏移：负数落在前月，超过 dim 落在下月，
            // 与蓝本 new Date 自动进退位一致。
            val dayOffset = i + col - firstCol
            val date = jsDateTime(y, m - 1, 1 + dayOffset)
            week.add(
                MonthCell(
                    y = date.year,
                    m = date.monthValue,
                    d = date.dayOfMonth,
                    inMonth = dayOffset >= 0 && dayOffset < dim,
                ),
            )
        }
        rows.add(week)
        i += 7
    }
    return rows
}

/**
 * 年月（1 基）加减 N 月：日固定 1 日，月越界由 java.time 进位到年（蓝本 goPrev/goNext 的
 * `m === 1 ? {y: y-1, m: 12}` 分支收口于此，组件层不再自写进位）。
 * 例：addMonths(2026, 1, -1) → 2025 年 12 月；addMonths(2026, 12, 1) → 2027 年 1 月。
 */
fun addMonths(
    year: Int,
    month: Int,
    delta: Int,
): YearMonthDay {
    val moved = LocalDate.of(year, 1, 1).plusMonths(month - 1L).plusMonths(delta.toLong())
    return YearMonthDay(moved.year, moved.monthValue, 1)
}

/**
 * 日期 + 'HH:mm'：datetime-local 的 value 形状拆出来的两部分。
 */
data class DateTimeParts(
    val date: String,
    val time: String,
)

/**
 * 严格解析 'yyyy-MM-ddTHH:mm'：日期部分走 [parseDateInput]，时 0~23、分 0~59。
 * 任何不合法（含空串、缺时间、带秒）都返回 null。
 */
fun parseDateTimeInput(str: String): DateTimeParts? =
    DATE_TIME_INPUT_REGEX.matchEntire(str)?.let { match ->
        val (dateText, hourText, minuteText) = match.destructured
        if (parseDateInput(dateText) == null) {
            null
        } else {
            val h = hourText.toInt()
            val min = minuteText.toInt()
            if (h !in 0..23 || min !in 0..59) null else DateTimeParts(dateText, "$hourText:$minuteText")
        }
    }

/**
 * 'yyyy-MM-ddTHH:mm[:ss]' → 'yyyy-MM-ddTHH:mm'（后端 LocalDateTime 带秒，前端统一到分钟精度）。
 * 宽松入参：蓝本只做 slice(0, 16)，起点固定 0，短串原样返回；Kotlin take(16) 等价。
 */
fun toMinutePrecision(str: String): String = str.take(16)

/**
 * 日期加 N 天（负数回退；月/年自动进位）；入参也接受带时刻的形状，
 * 只取前 10 位日期部分。
 * 宽松入参：解析失败时原样返回，调用方不需要额外防御。
 */
fun addDaysInput(
    date: String,
    days: Int,
): String =
    parseDateInput(date.take(10))?.let { parsed ->
        val d = jsDateTime(parsed.y, parsed.m - 1, parsed.d + days)
        toDateInput(d.year, d.monthValue, d.dayOfMonth)
    } ?: date

/**
 * 某日所在周的周一（周一起始，与月历矩阵/周视图列序一致）。
 * 宽松入参：接受带时刻的形状；非法输入原样返回。
 */
fun startOfWeekInput(date: String): String =
    parseDateInput(date.take(10))?.let { parsed ->
        val dow = (jsDateTime(parsed.y, parsed.m - 1, parsed.d).dayOfWeek.value + 6) % 7
        addDaysInput(toDateInput(parsed.y, parsed.m, parsed.d), -dow)
    } ?: date

/**
 * 'yyyy-MM-ddTHH:mm' 加 N 分钟（跨天/跨月自动进位；负数回退）。
 * 宽松入参：不是严格的分钟形状就原样返回；解析已保证 date 合法，
 * 蓝本此处用非空断言。
 */
fun addMinutes(
    str: String,
    minutes: Int,
): String =
    parseDateTimeInput(str)?.let { parsed ->
        val date = checkNotNull(parseDateInput(parsed.date))
        val parts = parsed.time.split(':').map { it.toInt() }
        val d = jsDateTime(date.y, date.m - 1, date.d, parts[0], parts[1] + minutes)
        "${toDateInput(d.year, d.monthValue, d.dayOfMonth)}T${pad2(d.hour)}:${pad2(d.minute)}"
    } ?: str

/** 近 N 天筛选区间（含今天共 N 天）：from = today-(N-1)d、to = today。 */
data class DateRange(
    val from: String,
    val to: String,
)

/** 历史筛选时间快捷预设：先取本地今天，再用宽松的 [addDaysInput] 回退得到 from。 */
fun presetRange(days: Int): DateRange {
    val to = todayInput()
    return DateRange(from = addDaysInput(to, -(days - 1)), to = to)
}

/**
 * 蓝本 new Date(y, monthIndex, day, hour, minute) 的 java.time 等价物。
 * 为什么不用 LocalDate 直接构造：JS 的 0~99 年会被解释成 1900~1999，
 * 且月/日/分钟越界会自动进位；
 * 这里用 plusMonths / plusDays / plusMinutes 复刻同一套进位，避免"顺手改写"导致边界行为漂移。
 */
private fun jsDateTime(
    y: Int,
    monthIndex: Int,
    day: Int,
    hour: Int = 0,
    minute: Int = 0,
): LocalDateTime {
    val actualYear = if (y in 0..99) y + 1900 else y
    return LocalDateTime
        .of(actualYear, 1, 1, 0, 0)
        .plusHours(hour.toLong())
        .plusMinutes(minute.toLong())
        .plusMonths(monthIndex.toLong())
        .plusDays(day - 1L)
}
