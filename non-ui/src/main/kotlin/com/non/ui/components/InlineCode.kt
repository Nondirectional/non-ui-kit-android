package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/** 蓝本 `px-1` 换算成 4dp 横向内距（只取量级，不做像素强锁）。 */
private const val HORIZONTAL_PADDING_DP = 4

/**
 * 行内代码的样式表（design §3.2）：组件只消费这里返回的值，不自己算颜色。
 *
 * 字段全部是 Compose 类型，不暴露 token 名——调用方拿不到「surfaceHover」这种令牌概念。
 */
internal data class InlineCodeStyle(
    /** chip 底色（蓝本 `bg-surface-hover`）。 */
    val container: Color,
    /** 文字色（蓝本不写文字类，继承 `currentColor`；这里显式取 fg 保证不依赖父级）。 */
    val content: Color,
    /** 圆角（蓝本 `rounded-sm` → 令牌 radius.sm）。 */
    val shape: Shape,
    /** 内距（蓝本 `px-1`）。 */
    val padding: PaddingValues,
    /** 等宽字体（蓝本 `font-mono`）；字号不设，跟随外层文本层级。 */
    val textStyle: TextStyle,
)

/** [InlineCodeStyle] 的唯一查表入口；纯函数、非 @Composable，可脱离 UI 直接断言。 */
internal object InlineCodeStyles {
    fun resolve(
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): InlineCodeStyle =
        InlineCodeStyle(
            container = colors.surfaceHover.toComposeColor(),
            content = colors.fg.toComposeColor(),
            shape = RoundedCornerShape(radius.sm.dp),
            padding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp),
            textStyle = typography.mono,
        )
}

/**
 * 行内代码 chip：用于提示文案里的命令、键名、占位符（如 `/remember`、`/compact`）。
 *
 * 只负责行内视觉（soft 底 + 等宽字体 + 紧凑圆角），代码块的高亮仍由 Markdown 渲染器承担。
 * 对应蓝本 `InlineCode.tsx:12-23`（类串 `rounded-sm bg-surface-hover px-1 font-mono`）。
 * 无内部状态、无变体：样式全部来自 [InlineCodeStyles]。
 *
 * @param text 行内代码文本（原样展示，不做转义）
 * @param modifier 外部修饰符，追加在内部样式之前——只放布局类（如 `padding(start = 4.dp)`），
 *   与蓝本「className 只追加布局类」纪律一致
 */
@Composable
fun InlineCode(
    text: String,
    modifier: Modifier = Modifier,
) {
    val style = InlineCodeStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)
    Text(
        text = text,
        modifier =
            modifier
                .clip(style.shape)
                .background(style.container)
                .padding(style.padding),
        color = style.content,
        style = style.textStyle,
    )
}
