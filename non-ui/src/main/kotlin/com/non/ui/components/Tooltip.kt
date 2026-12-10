package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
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

/** 蓝本 Tooltip.tsx:11 的四个弹出方位；默认 top。 */
enum class TooltipSide { Top, Right, Bottom, Left }

/**
 * 反色气泡样式（蓝本 Tooltip.tsx:27 的 `bg-fg text-bg`）：
 * [container] = fg、[content] = bg，令牌互换即双主题自适应，组件内无明暗分支。
 * [maxWidth] 对应 `max-w-64`（256px），[shape] 对应 rounded-md，[textStyle] 对应 text-xs。
 *
 * 有意不设字段：弹出方位由组件入参 [TooltipSide] 决定（不在样式表）；气泡内距是 M3
 * PlainTooltip 的私有常量，Compose 无法覆写（蓝本 px-2 py-1 记为平台适配有意偏差，见 D-8）。
 */
internal data class TooltipStyle(
    val container: Color,
    val content: Color,
    val shape: Shape,
    val maxWidth: Dp,
    val textStyle: TextStyle,
)

/** 样式表无视觉变体（方位不产生样式字段），按 R8 约定为 internal。 */
internal object TooltipStyles {
    /** 纯函数、非 @Composable，供样式完整性守卫直接断言。 */
    fun resolve(
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): TooltipStyle =
        TooltipStyle(
            container = colors.fg.toComposeColor(),
            content = colors.bg.toComposeColor(),
            shape = RoundedCornerShape(radius.md.dp),
            maxWidth = TOOLTIP_MAX_WIDTH,
            textStyle = typography.sans.copy(fontSize = TOOLTIP_TEXT_SIZE),
        )
}

/**
 * Tooltip 的样式解析 hook（组件内部唯一取色入口）：从三个 CompositionLocal 读令牌后
 * 查表。测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors
 * 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberTooltipStyle(): TooltipStyle =
    TooltipStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)

/** 蓝本 max-w-64 = 256px、text-xs = 12px；px-2 py-1 内距由 M3 PlainTooltip 私有常量固定。 */
private val TOOLTIP_MAX_WIDTH = 256.dp
private val TOOLTIP_TEXT_SIZE = 12.sp

/**
 * 全站唯一的提示气泡（蓝本 Tooltip.tsx:23-43）。
 *
 * 用 M3 TooltipBox + PlainTooltip 实现，@OptIn 只标在本函数上，不传染调用方。
 * 反色气泡取 LocalNonColors 的 fg 底 / bg 字，双主题自动互换，与蓝本 token 互换同义。
 *
 * **有意差异（R6）**：蓝本缺 TooltipProvider 会直接抛错，Compose 没有 Context / Provider
 * 前置要求，因此本实现不需要也不存在 TooltipProvider；这不是漏做。
 * 蓝本 `aria-describedby` 在 Compose 无等价 API，气泡文案进入语义树即视作等价（见测试）。
 * `label` 为空时不挂气泡，children 原样渲染；M3 默认 300ms 长按/悬停触发延后。
 *
 * **有意差异**：蓝本 focusin 也会显示气泡；M3 的 `handleGestures` 只监听长按与悬停，
 * 不监听焦点，因此 Compose 侧键盘聚焦不会弹出气泡，只剩长按 / 悬停两条路径。
 *
 * @param label 提示文案；null 或空串时不显示气泡。
 * @param modifier 外部修饰符，作用在锚点容器上（蓝本 children 的 className 透传）；
 *   空 label 分支同样作用在容器上，children 的可点击区域不被丢弃。
 * @param side 弹出方位，默认 [TooltipSide.Top]（决定弹出位置，不产生额外样式字段）。
 * @param content 触发元素（蓝本 children，asChild 的 Compose 等价：不包裹额外视图）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tooltip(
    label: String?,
    modifier: Modifier = Modifier,
    side: TooltipSide = TooltipSide.Top,
    content: @Composable () -> Unit,
) {
    if (label.isNullOrEmpty()) {
        // 空 label 同样套一层锚点容器：modifier（测试常用 testTag）与触发元素都保留。
        Box(modifier = modifier) { content() }
        return
    }
    val style = rememberTooltipStyle()
    val tooltipState = rememberTooltipState(isPersistent = false)
    val positionProvider =
        TooltipDefaults.rememberTooltipPositionProvider(
            positioning =
                when (side) {
                    TooltipSide.Top -> TooltipAnchorPosition.Above
                    TooltipSide.Bottom -> TooltipAnchorPosition.Below
                    TooltipSide.Left -> TooltipAnchorPosition.Left
                    TooltipSide.Right -> TooltipAnchorPosition.Right
                },
        )
    TooltipBox(
        positionProvider = positionProvider,
        tooltip = {
            PlainTooltip(
                containerColor = style.container,
                contentColor = style.content,
                shape = style.shape,
                maxWidth = style.maxWidth,
            ) {
                Text(text = label, style = style.textStyle, color = style.content)
            }
        },
        state = tooltipState,
        modifier = modifier,
        content = content,
    )
}
