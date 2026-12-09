package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/** 蓝本 `px-2`。 */
private const val HORIZONTAL_PADDING_DP = 8

/** 蓝本 `py-1.5`。 */
private const val VERTICAL_PADDING_DP = 6

/** 蓝本图标槽 `size-4`。 */
private const val ICON_SIZE_DP = 16

/** 蓝本 `gap-2`。 */
private const val GAP_DP = 8

/** 蓝本 `text-xs`。 */
private const val TEXT_SIZE_SP = 12f

/** 蓝本 `disabled:opacity-50`。 */
private const val DISABLED_ALPHA = 0.5f

/**
 * 导航行的样式表（design §3.2）：只按 `active` 两态查表，hover 色单独给字段。
 *
 * 容器色是 `Color?`：未选中且未 hover 时「无底色」（蓝本不写 bg 类），用 null 表达而不是
 * 写透明色常量——组件里的颜色字面量（含命名常量）会被「无颜色字面量」守卫拦下。
 */
data class NavItemStyle(
    /** 静止态底色：选中为 accentSoft，未选中为 null（无底色）。 */
    val container: Color?,
    /** 静止态文字 / 图标色：选中为 accent，未选中为 fgMuted。 */
    val content: Color,
    /** hover 态底色：选中仍为 accentSoft，未选中为 surfaceHover（蓝本 `hover:bg-surface-hover`）。 */
    val hoverContainer: Color?,
    /** hover 态文字色：未选中升为 fg（蓝本 `hover:text-fg`），选中保持 accent。 */
    val hoverContent: Color,
    /** 行圆角（蓝本 `rounded-md` → 令牌 radius.md）。 */
    val shape: Shape,
    /** 行内距（蓝本 `px-2 py-1.5`）。 */
    val padding: PaddingValues,
    /** 行文字样式（蓝本 `text-xs`）。 */
    val textStyle: TextStyle,
    /** 左侧图标槽尺寸（蓝本 `size-4`）。 */
    val iconSize: Dp,
    /** 图标与文字间距（蓝本 `gap-2`）。 */
    val gap: Dp,
    /** 禁用态整体透明度（蓝本 `disabled:opacity-50`）。 */
    val disabledAlpha: Float,
)

/** [NavItemStyle] 的唯一查表入口；纯函数、非 @Composable，两态取色可脱离 UI 断言。 */
object NavItemStyles {
    fun resolve(
        active: Boolean,
        colors: NonColors,
        radius: NonRadius,
        typography: NonTypography,
    ): NavItemStyle {
        val accent = colors.accent.toComposeColor()
        val accentSoft = colors.accentSoft.toComposeColor()
        return NavItemStyle(
            container = if (active) accentSoft else null,
            content = if (active) accent else colors.fgMuted.toComposeColor(),
            hoverContainer = if (active) accentSoft else colors.surfaceHover.toComposeColor(),
            hoverContent = if (active) accent else colors.fg.toComposeColor(),
            shape = RoundedCornerShape(radius.md.dp),
            padding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp, vertical = VERTICAL_PADDING_DP.dp),
            textStyle = typography.sans.copy(fontSize = TEXT_SIZE_SP.sp),
            iconSize = ICON_SIZE_DP.dp,
            gap = GAP_DP.dp,
            disabledAlpha = DISABLED_ALPHA,
        )
    }
}

/**
 * 导航行（侧栏 / 设置分类 / 菜单）：统一 active 态配色与图标槽，
 * 替代各消费方手写的 `bg-accent-soft text-accent` / `text-fg-muted hover:bg-surface-hover` 类串。
 *
 * 对应蓝本 `NavItem.tsx:17-39`。`active = true` 时向无障碍树输出 `selected = true`，
 * 等价于蓝本的 `aria-current="page"`（Compose 无 aria-current，`selected` 是读屏可播报的等价语义）；
 * 语义角色固定为按钮（蓝本 `type="button"`）。
 *
 * hover 色（`hover:bg-surface-hover` / `hover:text-fg`）由 [NavItemStyles] 的
 * `hoverContainer` / `hoverContent` 给出，指针悬停时切换；触屏无 hover 不影响使用。
 *
 * 未迁项：蓝本 `focus-visible:ring-2 ring-accent-soft` 的键盘焦点环——Compose 没有
 * focus-visible 概念，键盘焦点反馈留给宿主的全局焦点策略，本组件不做分支。
 *
 * @param icon 左侧图标（由调用方从 `non-ui-icons` 传入，装饰性、不参与语义）
 * @param label 行文案；单行，超长省略（蓝本 `truncate`）
 * @param onClick 点击回调，即时派发（纯受控，无内部选中状态）
 * @param modifier 外部修饰符，追加在内部样式之前（只放布局类）
 * @param active 是否为当前页（蓝本 `aria-current="page"`）
 * @param enabled 是否可点击；禁用时整体 0.5 透明且点击不触发
 */
@Suppress("LongParameterList") // 6 参数：icon/label/onClick/modifier/active/enabled，与蓝本 props 对齐（NonPickerTrigger 先例）
@Composable
fun NavItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val style =
        NavItemStyles.resolve(active, LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val background = if (hovered) style.hoverContainer else style.container
    val contentColor = if (hovered) style.hoverContent else style.content
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(style.shape)
                // alpha 在 background 之前：蓝本 disabled:opacity-50 是整元素衰减；
                // 若放 background 之后，graphicsLayer 只影响更内层，底色会满饱和（评审修复）。
                .then(if (enabled) Modifier else Modifier.alpha(style.disabledAlpha))
                .then(if (background != null) Modifier.background(background) else Modifier)
                .clickable(
                    interactionSource = interactionSource,
                    // 蓝本用 transition-colors 换底色，没有 ripple；indication = null 保持同一观感
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(style.padding)
                .semantics { if (active) selected = true },
        horizontalArrangement = Arrangement.spacedBy(style.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(style.iconSize),
            tint = contentColor,
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = contentColor,
            style = style.textStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
