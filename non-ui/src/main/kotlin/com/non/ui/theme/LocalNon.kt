package com.non.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/**
 * 组件唯一取色源：所有颜色都从这里读，禁止绕过它去读 M3 的全局配色。
 * 默认值直接 error()：忘记包 NonTheme 时在读取处立刻崩溃而不是静默用错色。
 * 用 staticCompositionLocalOf 是因为 NonTheme 内 colors 在整个组合树里不变，static 比动态少一层失效追踪。
 */
val LocalNonColors =
    staticCompositionLocalOf<NonColors> {
        error("NonTheme 未提供：请在根部包裹 NonTheme(mode) { }")
    }

/** 圆角令牌的 CompositionLocal；默认 6 / 8 / 12dp，无需 NonTheme 也能读。 */
val LocalNonRadius = staticCompositionLocalOf { NonRadius() }

/** 字体令牌的 CompositionLocal；默认系统 sans / mono 字体。 */
val LocalNonTypography = staticCompositionLocalOf { NonTypography() }
