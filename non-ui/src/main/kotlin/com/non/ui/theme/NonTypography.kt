package com.non.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 字体令牌：Android 用系统默认字体栈覆盖蓝本 sans，中文回退交给系统。
 * mono 用等宽字体，供代码块 / 行内代码使用。本任务不做 M3 Typography 映射。
 */
data class NonTypography(
    /** 正文与标题字体：Roboto + 系统中文回退。 */
    val sans: TextStyle = TextStyle(fontFamily = FontFamily.Default),
    /** 代码字体：系统等宽字体。 */
    val mono: TextStyle = TextStyle(fontFamily = FontFamily.Monospace),
)
