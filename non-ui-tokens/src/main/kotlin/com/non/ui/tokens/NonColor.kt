package com.non.ui.tokens

/**
 * ARGB 打包的 ULong，与 Compose Color 同格式：(a shl 56) or (r shl 48) or (g shl 40) or (b shl 32)。
 *
 * 令牌模块刻意不依赖 Compose：这里只保存打包后的数值，由 non-ui 模块的 toComposeColor()
 * 在主题边界一次性桥接成 Compose Color。
 */
@JvmInline
value class NonColor(
    val value: ULong,
) {
    /** 工厂集中放这里；令牌文件直接写 PRD 给定的 ULong 取值，避免二次换算。 */
    @Suppress("MagicNumber")
    companion object {
        /**
         * 把 PRD 取值表里的 32 位 ARGB 字面量放进 ULong 高 32 位。
         * Compose Color 的低 6 位表示色域，若直接把 32 位 ARGB 当 ULong 用会被误读成非法色域。
         */
        fun argb(argb: ULong): NonColor = NonColor(argb shl 32)

        /**
         * 从 0..255 的四个分量打包成 NonColor。
         * 令牌文件直接写 ULong 常量；这个工厂主要给调用方构造自定义颜色时使用。
         */
        fun argb(
            alpha: Int,
            red: Int,
            green: Int,
            blue: Int,
        ): NonColor {
            require(alpha in 0..255) { "alpha 必须在 0..255" }
            require(red in 0..255) { "red 必须在 0..255" }
            require(green in 0..255) { "green 必须在 0..255" }
            require(blue in 0..255) { "blue 必须在 0..255" }
            return NonColor(
                (alpha.toULong() shl 56) or
                    (red.toULong() shl 48) or
                    (green.toULong() shl 40) or
                    (blue.toULong() shl 32),
            )
        }

        /** 不透明色快捷工厂：alpha 固定 0xFF，其余分量交给 argb 统一校验。 */
        fun rgb(
            red: Int,
            green: Int,
            blue: Int,
        ): NonColor = argb(0xFF, red, green, blue)
    }
}
