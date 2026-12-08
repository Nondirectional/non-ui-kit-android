@file:Suppress("MagicNumber") // 圆角档位是设计常量，不是散落的魔法数字。

package com.non.ui.tokens

/**
 * 圆角令牌，单位 dp（tokens.css:109-112）。
 * 保持纯 JVM，用 Float 表达；non-ui 主题层消费时再转成 Compose Dp。
 */
data class NonRadius(
    /** 小圆角：6dp，用于行内代码、小徽标。 */
    val sm: Float = 6f,
    /** 中圆角：8dp，用于按钮、输入框。 */
    val md: Float = 8f,
    /** 大圆角：12dp，用于卡片、弹层。 */
    val lg: Float = 12f,
)
