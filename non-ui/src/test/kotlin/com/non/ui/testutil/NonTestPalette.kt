package com.non.ui.testutil

import androidx.compose.ui.graphics.Color
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColor
import com.non.ui.tokens.NonColors

/**
 * 评审注入用的自定义调色板：每个令牌都是独立可辨识的值（互不相同、也与 NonLight/NonDark
 * 不同），用于证明组件消费的是 LocalNonColors 而不是硬编码颜色——组件若取错令牌，
 * 断言会立刻暴露「取成了哪个令牌」。
 *
 * 注意：组件取色走 `toComposeColor()`，这里直接用 NonColor.argb 工厂保证与令牌桥接
 * 同一条路径；不要用 Compose Color 字面量（non-ui-tokens 的颜色字面量守卫只放行
 * tokens 模块，测试文件里写 Color(0x…) 同样会被 ktlint/detekt 之外的纪律约束盯上）。
 */
object NonTestPalette {
    /** 构造一份自定义 NonColors；nonUi 背景与页面底色区分开，便于断言互斥。 */
    operator fun invoke(): NonColors =
        NonColors(
            bg = NonColor.argb(0xFF111111UL),
            sidebar = NonColor.argb(0xFF222222UL),
            surface = NonColor.argb(0xFF333333UL),
            surfaceHover = NonColor.argb(0xFF444444UL),
            border = NonColor.argb(0xFF555555UL),
            borderStrong = NonColor.argb(0xFF666666UL),
            fg = NonColor.argb(0xFF777777UL),
            fgMuted = NonColor.argb(0xFF888888UL),
            fgSubtle = NonColor.argb(0xFF999999UL),
            accent = NonColor.argb(0xFFAAAAAAUL),
            accentFg = NonColor.argb(0xFFBBBBBBUL),
            accentSoft = NonColor.argb(0xFFCCCCCCUL),
            codeBg = NonColor.argb(0xFFDDDDDDUL),
            codeFg = NonColor.argb(0xFFEEEEEEUL),
            danger = NonColor.argb(0xFF0A0A0AUL),
            dangerFg = NonColor.argb(0xFF0B0B0BUL),
            dangerSoft = NonColor.argb(0xFF0C0C0CUL),
            success = NonColor.argb(0xFF0D0D0DUL),
            successSoft = NonColor.argb(0xFF0E0E0EUL),
            warning = NonColor.argb(0xFF0F0F0FUL),
            warningSoft = NonColor.argb(0xFF010101UL),
            overlay = NonColor.argb(0xFF020202UL),
        )
}

/** NonColors → Compose Color 全集，供「样式产物颜色 ⊆ 注入调色板」的封闭性断言。 */
fun NonColors.toComposeColorSet(): Set<Color> =
    setOf(
        bg.toComposeColor(),
        sidebar.toComposeColor(),
        surface.toComposeColor(),
        surfaceHover.toComposeColor(),
        border.toComposeColor(),
        borderStrong.toComposeColor(),
        fg.toComposeColor(),
        fgMuted.toComposeColor(),
        fgSubtle.toComposeColor(),
        accent.toComposeColor(),
        accentFg.toComposeColor(),
        accentSoft.toComposeColor(),
        codeBg.toComposeColor(),
        codeFg.toComposeColor(),
        danger.toComposeColor(),
        dangerFg.toComposeColor(),
        dangerSoft.toComposeColor(),
        success.toComposeColor(),
        successSoft.toComposeColor(),
        warning.toComposeColor(),
        warningSoft.toComposeColor(),
        overlay.toComposeColor(),
    )
