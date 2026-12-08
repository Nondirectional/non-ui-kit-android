package com.non.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.non.ui.tokens.NonColors

/**
 * 把 22 色令牌一次性、单向、有损地映射成 M3 ColorScheme，只用于喂底层 M3 组件。
 *
 * isDark 由 NonTheme 解析后传入，本函数不判断主题；未列出的槽位保留 M3 明暗默认值。
 * 所有覆盖值都来自 NonColors，不引入任何新字面量；这是主题双轨的「兜底轨」。
 */
fun NonColors.toM3(isDark: Boolean): ColorScheme {
    // 先取 M3 明暗默认配色，再只覆盖设计令牌明确规定的槽位。
    // 这样 primaryFixed* 等未映射字段保持 M3 默认值，映射表也只写一遍。
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent.toComposeColor(),
        onPrimary = accentFg.toComposeColor(),
        primaryContainer = accentSoft.toComposeColor(),
        onPrimaryContainer = accent.toComposeColor(),
        secondary = fgMuted.toComposeColor(),
        onSecondary = bg.toComposeColor(),
        secondaryContainer = surfaceHover.toComposeColor(),
        onSecondaryContainer = fg.toComposeColor(),
        tertiary = warning.toComposeColor(),
        onTertiary = bg.toComposeColor(),
        tertiaryContainer = warningSoft.toComposeColor(),
        onTertiaryContainer = warning.toComposeColor(),
        error = danger.toComposeColor(),
        onError = dangerFg.toComposeColor(),
        errorContainer = dangerSoft.toComposeColor(),
        onErrorContainer = danger.toComposeColor(),
        background = bg.toComposeColor(),
        onBackground = fg.toComposeColor(),
        surface = surface.toComposeColor(),
        onSurface = fg.toComposeColor(),
        surfaceVariant = sidebar.toComposeColor(),
        onSurfaceVariant = fgMuted.toComposeColor(),
        outline = borderStrong.toComposeColor(),
        outlineVariant = border.toComposeColor(),
        inverseSurface = fg.toComposeColor(),
        inverseOnSurface = bg.toComposeColor(),
        inversePrimary = accent.toComposeColor(),
        scrim = overlay.toComposeColor(),
        surfaceTint = accent.toComposeColor(),
        surfaceBright = surface.toComposeColor(),
        surfaceDim = sidebar.toComposeColor(),
        surfaceContainerLowest = surface.toComposeColor(),
        surfaceContainerLow = sidebar.toComposeColor(),
        surfaceContainer = sidebar.toComposeColor(),
        surfaceContainerHigh = sidebar.toComposeColor(),
        surfaceContainerHighest = sidebar.toComposeColor(),
    )
}
