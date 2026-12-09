package com.non.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本 `gap-3`：标题块与动作区之间的最小间距。 */
private const val GAP_DP = 12

/** 蓝本 `text-lg`。 */
private const val TITLE_FONT_SIZE_SP = 18f

/** 蓝本 `text-xs`。 */
private const val DESCRIPTION_FONT_SIZE_SP = 12f

/** 蓝本 `mt-0.5`。 */
private const val DESCRIPTION_TOP_PADDING_DP = 2

/** 蓝本动作区内 `gap-2`。 */
private const val ACTIONS_GAP_DP = 8

/**
 * 页面头的样式表（design §3.2）：两级文字样式 + 两处间距，颜色与 TextStyle 分开便于断言。
 */
internal data class PageHeaderStyle(
    /** 标题块与动作区的最小间距（蓝本 `gap-3`）。 */
    val gap: Dp,
    /** 标题文字样式（蓝本 `text-lg font-semibold`）。 */
    val titleStyle: TextStyle,
    /** 标题颜色（蓝本 `text-fg`）。 */
    val titleColor: Color,
    /** 说明文字样式（蓝本 `text-xs`）。 */
    val descriptionStyle: TextStyle,
    /** 说明颜色（蓝本 `text-fg-muted`）。 */
    val descriptionColor: Color,
    /** 说明与标题的间距（蓝本 `mt-0.5`）。 */
    val descriptionTopPadding: Dp,
    /** 动作区内各控件之间的间距（蓝本 `gap-2`）。 */
    val actionsGap: Dp,
)

/** [PageHeaderStyle] 的唯一查表入口；纯函数、非 @Composable，可脱离 UI 直接断言。 */
internal object PageHeaderStyles {
    fun resolve(
        colors: NonColors,
        typography: NonTypography,
    ): PageHeaderStyle =
        PageHeaderStyle(
            gap = GAP_DP.dp,
            titleStyle = typography.sans.copy(fontSize = TITLE_FONT_SIZE_SP.sp, fontWeight = FontWeight.SemiBold),
            titleColor = colors.fg.toComposeColor(),
            descriptionStyle = typography.sans.copy(fontSize = DESCRIPTION_FONT_SIZE_SP.sp),
            descriptionColor = colors.fgMuted.toComposeColor(),
            descriptionTopPadding = DESCRIPTION_TOP_PADDING_DP.dp,
            actionsGap = ACTIONS_GAP_DP.dp,
        )
}

/**
 * 页面头：左侧标题 + 说明，右侧动作槽两端对齐（对应蓝本 `PageHeader.tsx:20-30`）。
 *
 * 版式级组件（非交互控件），颜色全走语义令牌（标题 fg / 说明 fgMuted），明暗免分支；
 * 用于每个业务页顶部的统一骨架。Compose 没有 h1 语义层级，标题层级由字号 / 字重表达，
 * 需要读屏层级时调用方可加 `semantics { heading() }`。
 *
 * 未迁项：蓝本 `flex flex-wrap` 的窄屏自动换行——[Row] 不换行，窄屏下标题列会收窄、
 * 动作区仍在右侧；确需换行的页面由调用方自行用 [Column] 包一层。
 *
 * @param title 页面标题
 * @param modifier 外部修饰符，追加在内部样式之前（只放布局类）
 * @param description 副标题 / 说明（弱化色）；null 不渲染
 * @param actions 右侧动作区（按钮等），横向排列；null 不渲染
 */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val style = PageHeaderStyles.resolve(LocalNonColors.current, LocalNonTypography.current)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = style.titleColor, style = style.titleStyle)
            if (description != null) {
                Text(
                    text = description,
                    modifier = Modifier.padding(top = style.descriptionTopPadding),
                    color = style.descriptionColor,
                    style = style.descriptionStyle,
                )
            }
        }
        if (actions != null) {
            Row(
                modifier = Modifier.padding(start = style.gap),
                horizontalArrangement = Arrangement.spacedBy(style.actionsGap),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}
