package com.non.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonRadius
import com.non.ui.tokens.NonThemeMode

/**
 * 全库主题入口：三态解析只发生在这里，组件内部永远不写暗色分支。
 *
 * System 态通过 isSystemInDarkTheme() 解析；持久化不进库，由宿主用 DataStore 等自行保存。
 * 同时提供 LocalNonColors / LocalNonRadius / LocalNonTypography / LocalContentColor，
 * 并用 colors.toM3(dark) 给底层 M3 组件兜底。
 */
@Composable
fun NonTheme(
    mode: NonThemeMode = NonThemeMode.System,
    content: @Composable () -> Unit,
) {
    val dark =
        when (mode) {
            NonThemeMode.Light -> false
            NonThemeMode.Dark -> true
            NonThemeMode.System -> isSystemInDarkTheme()
        }
    val colors = if (dark) NonDarkColors() else NonLightColors()
    CompositionLocalProvider(
        LocalNonColors provides colors,
        LocalNonRadius provides NonRadius(),
        LocalNonTypography provides NonTypography(),
        LocalContentColor provides colors.fg.toComposeColor(),
    ) {
        val m3ColorScheme = colors.toM3(dark)
        MaterialTheme(
            colorScheme = m3ColorScheme,
            content = content,
        )
    }
}
