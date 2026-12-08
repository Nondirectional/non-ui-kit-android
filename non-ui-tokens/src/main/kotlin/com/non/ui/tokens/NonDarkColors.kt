@file:Suppress("MagicNumber") // 颜色字面量就是令牌取值本身，detekt 的 MagicNumber 在这里没有意义。

package com.non.ui.tokens

/** 蓝本 tokens.css:53-75 的 .dark 取值：全库唯一允许写颜色字面量的文件之一。 */
object NonDarkColors {
    /** 构造暗色令牌；每次返回新实例，便于与亮色实例做相等性断言。 */
    operator fun invoke(): NonColors =
        NonColors(
            bg = NonColor.argb(0xFF0A0B0DUL),
            sidebar = NonColor.argb(0xFF0D0E11UL),
            surface = NonColor.argb(0xFF101114UL),
            surfaceHover = NonColor.argb(0x0BFFFFFFUL),
            border = NonColor.argb(0x12FFFFFFUL),
            borderStrong = NonColor.argb(0x1FFFFFFFUL),
            fg = NonColor.argb(0xFFE8EAECUL),
            fgMuted = NonColor.argb(0xFF9DA1A8UL),
            fgSubtle = NonColor.argb(0xFF62666EUL),
            accent = NonColor.argb(0xFFA06FFFUL),
            accentFg = NonColor.argb(0xFF1A1030UL),
            accentSoft = NonColor.argb(0x29A06FFFUL),
            codeBg = NonColor.argb(0xFF0D1117UL),
            codeFg = NonColor.argb(0xFFC9D1D9UL),
            danger = NonColor.argb(0xFFE5655EUL),
            dangerFg = NonColor.argb(0xFFFFFFFFUL),
            dangerSoft = NonColor.argb(0x24E5655EUL),
            success = NonColor.argb(0xFF4CC38AUL),
            successSoft = NonColor.argb(0x244CC38AUL),
            warning = NonColor.argb(0xFFE0A83EUL),
            warningSoft = NonColor.argb(0x24E0A83EUL),
            overlay = NonColor.argb(0x99000000UL),
        )
}
