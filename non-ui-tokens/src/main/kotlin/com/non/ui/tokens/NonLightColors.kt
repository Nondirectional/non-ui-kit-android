@file:Suppress("MagicNumber") // 颜色字面量就是令牌取值本身，detekt 的 MagicNumber 在这里没有意义。

package com.non.ui.tokens

/** 蓝本 tokens.css:26-51 的 :root 取值：全库唯一允许写颜色字面量的文件之一。 */
object NonLightColors {
    /** 构造亮色令牌；每次返回新实例，便于与暗色实例做相等性断言。 */
    operator fun invoke(): NonColors =
        NonColors(
            bg = NonColor.argb(0xFFF9FAFBUL),
            sidebar = NonColor.argb(0xFFF3F4F6UL),
            surface = NonColor.argb(0xFFFFFFFFUL),
            surfaceHover = NonColor.argb(0x0A000000UL),
            border = NonColor.argb(0xFFE5E7EBUL),
            borderStrong = NonColor.argb(0xFFD1D5DCUL),
            fg = NonColor.argb(0xFF101828UL),
            fgMuted = NonColor.argb(0xFF4A5565UL),
            fgSubtle = NonColor.argb(0xFF99A1AFUL),
            accent = NonColor.argb(0xFF863BFFUL),
            accentFg = NonColor.argb(0xFFFFFFFFUL),
            accentSoft = NonColor.argb(0x1A863BFFUL),
            codeBg = NonColor.argb(0xFF0D1117UL),
            codeFg = NonColor.argb(0xFFC9D1D9UL),
            danger = NonColor.argb(0xFFE7000BUL),
            dangerFg = NonColor.argb(0xFFFFFFFFUL),
            dangerSoft = NonColor.argb(0x1AE7000BUL),
            success = NonColor.argb(0xFF009966UL),
            successSoft = NonColor.argb(0x1A009966UL),
            warning = NonColor.argb(0xFFE17100UL),
            warningSoft = NonColor.argb(0x1AE17100UL),
            overlay = NonColor.argb(0x4D000000UL),
        )
}
