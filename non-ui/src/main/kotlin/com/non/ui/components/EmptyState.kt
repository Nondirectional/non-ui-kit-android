package com.non.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconInbox
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本 `px-6`。 */
private const val HORIZONTAL_PADDING_DP = 24

/** 蓝本 `py-12`。 */
private const val VERTICAL_PADDING_DP = 48

/** 蓝本 `gap-2`。 */
private const val GAP_DP = 8

/** 蓝本 `<IconInbox size={28} />`。 */
private const val ICON_SIZE_DP = 28

/** 蓝本 `text-sm`。 */
private const val TITLE_FONT_SIZE_SP = 14f

/** 蓝本 `text-xs`。 */
private const val DESCRIPTION_FONT_SIZE_SP = 12f

/** 蓝本 `max-w-sm`（24rem = 384dp），让长描述换行而不是拉满整行。 */
private const val DESCRIPTION_MAX_WIDTH_DP = 384

/** 蓝本动作槽 `mt-2`。 */
private const val ACTION_TOP_PADDING_DP = 8

/**
 * 空态的样式表（design §3.2）：居中纵向版式的间距、图标槽与两级文字样式。
 *
 * 颜色字段与 TextStyle 分开（TextStyle 只带字号 / 字重），这样「全组合颜色 ∈ NonColors」
 * 断言可以直接收集 `Color` 字段，不用钻进 TextStyle 里取。
 */
internal data class EmptyStateStyle(
    /** 外层内距（蓝本 `px-6 py-12`）。 */
    val containerPadding: PaddingValues,
    /** 图标 / 标题 / 描述 / 动作之间的纵向间距（蓝本 `gap-2`）。 */
    val gap: Dp,
    /** 图标槽边长（蓝本默认图标 28dp）。 */
    val iconSize: Dp,
    /** 图标着色（蓝本 `text-fg-subtle`）。 */
    val iconTint: Color,
    /** 标题文字样式（蓝本 `text-sm font-medium`）。 */
    val titleStyle: TextStyle,
    /** 标题颜色（蓝本 `text-fg`）。 */
    val titleColor: Color,
    /** 描述文字样式（蓝本 `text-xs`）。 */
    val descriptionStyle: TextStyle,
    /** 描述颜色（蓝本 `text-fg-muted`）。 */
    val descriptionColor: Color,
    /** 描述最大宽度（蓝本 `max-w-sm`）。 */
    val descriptionMaxWidth: Dp,
    /** 动作槽上间距（蓝本 `mt-2`）。 */
    val actionTopPadding: Dp,
)

/** [EmptyStateStyle] 的唯一查表入口；纯函数、非 @Composable，可脱离 UI 直接断言。 */
internal object EmptyStateStyles {
    fun resolve(
        colors: NonColors,
        typography: NonTypography,
    ): EmptyStateStyle =
        EmptyStateStyle(
            containerPadding =
                PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp, vertical = VERTICAL_PADDING_DP.dp),
            gap = GAP_DP.dp,
            iconSize = ICON_SIZE_DP.dp,
            iconTint = colors.fgSubtle.toComposeColor(),
            titleStyle = typography.sans.copy(fontSize = TITLE_FONT_SIZE_SP.sp, fontWeight = FontWeight.Medium),
            titleColor = colors.fg.toComposeColor(),
            descriptionStyle = typography.sans.copy(fontSize = DESCRIPTION_FONT_SIZE_SP.sp),
            descriptionColor = colors.fgMuted.toComposeColor(),
            descriptionMaxWidth = DESCRIPTION_MAX_WIDTH_DP.dp,
            actionTopPadding = ACTION_TOP_PADDING_DP.dp,
        )
}

/**
 * 空态占位（列表 / 表格无数据时）：图标 + 标题 + 描述 + 动作槽的居中纵向布局。
 *
 * 对应蓝本 `EmptyState.tsx:21-36`。纯展示件、无状态；颜色全走语义令牌
 * （图标 fgSubtle / 标题 fg / 描述 fgMuted），明暗免分支。常用于 DataTable 空表兜底，
 * 也可独立置于任意空白区块。
 *
 * 图标是装饰性的（蓝本 `aria-hidden` 的 `<span>` 语义），不输出 contentDescription——
 * 空态的信息由标题 / 描述承担，读屏不会重复播报图形。
 *
 * @param title 主标题（如「暂无商品」）
 * @param modifier 外部修饰符，追加在内部样式之前（只放布局类）
 * @param description 副说明（弱化色，限宽 384dp 换行）；null 不渲染
 * @param icon 自定义图标；null 时用图标模块的 [IconInbox]（蓝本默认值）
 * @param action 底部动作槽（如「新建」按钮）；null 不渲染
 */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val style = EmptyStateStyles.resolve(LocalNonColors.current, LocalNonTypography.current)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(style.containerPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(style.gap),
    ) {
        Icon(
            imageVector = icon ?: IconInbox,
            contentDescription = null,
            modifier = Modifier.size(style.iconSize),
            tint = style.iconTint,
        )
        Text(
            text = title,
            color = style.titleColor,
            style = style.titleStyle,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Text(
                text = description,
                modifier = Modifier.widthIn(max = style.descriptionMaxWidth),
                color = style.descriptionColor,
                style = style.descriptionStyle,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Box(modifier = Modifier.padding(top = style.actionTopPadding)) {
                action()
            }
        }
    }
}
