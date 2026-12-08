package com.non.ui.theme

import androidx.compose.ui.graphics.Color
import com.non.ui.tokens.NonColor

/**
 * 全仓库唯一把令牌 ULong 桥接成 Compose Color 的地方。
 * 这里只做格式转换，不写任何颜色字面量；组件一律从 LocalNonColors 取色。
 */
fun NonColor.toComposeColor(): Color = Color(value)
