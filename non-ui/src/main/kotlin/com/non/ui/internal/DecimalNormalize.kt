package com.non.ui.internal

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 蓝本 MoneyInput.tsx / QuantityInput.tsx 的数值处理内 guts，抽成纯 JVM 对象（R2）：
 * [sanitize] 对应蓝本 `sanitize`（输入时的非法字符过滤），[normalize] 对应蓝本 `commit`
 * 里的 Decimal 归一化（提交时的精度回写）。不依赖 Compose / Android，可纯 JVM 单测。
 */
internal object DecimalNormalize {
    /**
     * 过滤非法字符：仅保留数字、一个小数点、可选前置负号（蓝本 sanitize 逐字平移）。
     * [allowNegative] = false 时把负号整体滤掉（蓝本默认）；true 时只保留**第一个**出现的
     * 负号（蓝本 `[^\d.-]` 过滤后 `-` 可落在中间，Decimal 解析不过就按保留原值兜底）。
     */
    internal fun sanitize(
        raw: String,
        allowNegative: Boolean,
    ): String {
        // 蓝本 raw.replace(/[^\d.-]/g, '')：字母、空格、多余符号全部剔除。
        var next = raw.replace(Regex("[^\\d.-]"), "")
        if (!allowNegative) {
            // 蓝本默认分支 next.replace(/-/g, '')。
            next = next.replace("-", "")
        } else {
            // 只保留首个 '-'，避免 "-1-2" 这类多负号串进解析。
            val sign = next.indexOf('-')
            if (sign >= 0) next = next.take(sign + 1) + next.substring(sign + 1).replace("-", "")
        }
        // 蓝本：找到第一个 '.'，把它之后的所有 '.' 删掉（"1.2.3.4" → "1.234"）。
        val firstDot = next.indexOf('.')
        if (firstDot >= 0) {
            next = next.take(firstDot + 1) + next.substring(firstDot + 1).replace(".", "")
        }
        return next
    }

    /**
     * 提交时归一化（蓝本 `new Decimal(draft).toFixed(precision)` 的 BigDecimal 等价物）：
     * `BigDecimal(draft).setScale(precision, HALF_UP).toPlainString()`，与 decimal.js 默认
     * ROUND_HALF_UP 逐位一致（如 1.005 → precision 2 → "1.01"，绕开二进制浮点误差）。
     *
     * 返回 null 表示蓝本 catch 分支的「非法输入保留原值不动」：空串/空白（蓝本 trim 后为空
     * → 回调 "" 由调用方处理）、非数值串（"abc"、"."）、超出 BigDecimal 记法（"1e999999999"）。
     */
    internal fun normalize(
        draft: String,
        precision: Int,
    ): String? =
        try {
            BigDecimal(draft.trim()).setScale(precision, RoundingMode.HALF_UP).toPlainString()
        } catch (_: NumberFormatException) {
            // 蓝本 catch {}：非法输入不回调、不动原值。
            null
        } catch (_: ArithmeticException) {
            // 超出 BigDecimal 记法范围（如 "1e999999999"）等价于十进制 NaN/Infinity，
            // 蓝本 Decimal 抛 Error 后同样走 catch 分支。
            null
        }
}
