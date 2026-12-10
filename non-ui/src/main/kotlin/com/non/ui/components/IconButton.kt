package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/**
 * 蓝本 IconButton.tsx:6 的三个视觉变体（ghost / active / danger，对应 VARIANT_CLASSES
 * IconButton.tsx:26-30）。
 */
enum class IconButtonVariant { Ghost, Active, Danger }

/**
 * 蓝本 IconButton.tsx:7 的两档尺寸：md 默认档、Sm 行内紧凑档（SIZE_CLASSES
 * IconButton.tsx:20-23）。
 */
enum class IconButtonSize { Sm, Md }

/**
 * IconButton 的查表样式产物（字段全是 Compose 类型）：
 * [container] = bg-*（null 表示无底色）、[content] = text-* → 图标 tint、
 * [shape] = rounded-md、[size] = size-8 / size-7 的点位边长、
 * [hoverContainer] / [hoverContent] = hover:bg-* 与 hover:text-*。
 */
data class IconButtonStyle(
    val container: Color?,
    val content: Color,
    val shape: Shape,
    val size: Dp,
    val hoverContainer: Color?,
    val hoverContent: Color?,
)

/**
 * IconButton 的样式单一来源：变体 × 尺寸完整查表（IconButton.tsx:20-30），
 * [resolve] 是纯函数、非 @Composable，供纯 JVM 样式表完整性断言使用。
 */
object IconButtonStyles {
    /** 按变体与尺寸查样式；[radius] 由组件从 LocalNonRadius 注入以保持「圆角走 Local」。 */
    fun resolve(
        variant: IconButtonVariant,
        size: IconButtonSize,
        colors: NonColors,
        radius: NonRadius = NonRadius(),
    ): IconButtonStyle {
        val palette = iconButtonPaletteOf(variant, colors)
        return IconButtonStyle(
            container = palette.container,
            content = palette.content,
            shape = RoundedCornerShape(radius.md.dp),
            size = if (size == IconButtonSize.Sm) COMPACT_SIZE else DEFAULT_SIZE,
            hoverContainer = palette.hoverContainer,
            hoverContent = palette.hoverContent,
        )
    }
}

/**
 * md 的边长：蓝本 `size-8 max-md:size-11`（IconButton.tsx:21）。手机视口普遍 <768px，
 * 蓝本在该断点下渲染的正是放大档；取 44dp 同时满足 Android 触控下限。平板 / 桌面
 * 形态如需 32dp 由调用方传 Sm，不为此引窗口尺寸分支。
 */
private val DEFAULT_SIZE = 44.dp

/** sm 的边长：蓝本 `size-7` = 28dp，行内紧凑操作不放大（IconButton.tsx:22）。 */
private val COMPACT_SIZE = 28.dp

/** 图标渲染尺寸：蓝本图标默认 16px（icons.tsx 的 size 默认值）。 */
private val ICON_SIZE = 16.dp

/** 蓝本 disabled:opacity-50（IconButton.tsx:46）。 */
private const val DISABLED_ALPHA = 0.5f

/** 查表用的「一个变体的颜色三件套」中间结构，仅在 resolve 内部流转。 */
private data class IconButtonPalette(
    val container: Color?,
    val content: Color,
    val hoverContainer: Color?,
    val hoverContent: Color?,
)

/** 变体 → 颜色查表（对照 IconButton.tsx:27-29，一次只取一条）。 */
private fun iconButtonPaletteOf(
    variant: IconButtonVariant,
    colors: NonColors,
): IconButtonPalette =
    when (variant) {
        // IconButton.tsx:27：透明底 + fgMuted，hover 换 surface-hover 底 + fg 字。
        IconButtonVariant.Ghost ->
            IconButtonPalette(
                null,
                colors.fgMuted.toComposeColor(),
                colors.surfaceHover.toComposeColor(),
                colors.fg.toComposeColor(),
            )
        // IconButton.tsx:28：accentSoft 底 + accent 字（选中态），hover:brightness-105 无令牌等价。
        IconButtonVariant.Active ->
            IconButtonPalette(
                colors.accentSoft.toComposeColor(),
                colors.accent.toComposeColor(),
                null,
                null,
            )
        // IconButton.tsx:29：常态与 ghost 同色，hover 才转 dangerSoft 底 + danger 字。
        IconButtonVariant.Danger ->
            IconButtonPalette(
                null,
                colors.fgMuted.toComposeColor(),
                colors.dangerSoft.toComposeColor(),
                colors.danger.toComposeColor(),
            )
    }

/**
 * 图标按钮（icon-only）：蓝本 IconButton 明确不承接 icon-only 场景，本组件补上这一
 * 原子缺口——统一尺寸 / active / danger 视觉，并把 [contentDescription] 设为必填
 * （图标本身是装饰性的，没有无障碍名时读屏只剩「按钮」，design §4.1、IconButton.tsx:10）。
 * 点击反馈走按压/悬停换色；焦点环属 D-1 键盘焦点策略，本件不挂（无文本输入语义）。
 *
 * 蓝本对照：`aria-label` 必填（IconButton.tsx:12）→ [contentDescription]；
 * `type="button"`（IconButton.tsx:39）在 Compose 无表单提交概念，不迁移；
 * `tooltip`（IconButton.tsx:16）非空时自动包一层 [Tooltip]，空值则不挂气泡。
 *
 * @param icon 图标向量，取自 `non-ui-icons`（tint 由本组件按变体设定）。
 * @param contentDescription 无障碍名称（必填）。
 * @param onClick 点击回调，即时派发（纯受控）。
 * @param modifier 外部布局修饰符，内部样式在其后 then。
 * @param variant 视觉变体，默认 [IconButtonVariant.Ghost]（IconButton.tsx:13）。
 * @param size 尺寸，默认 [IconButtonSize.Md]（IconButton.tsx:15）。
 * @param enabled 可用性；false 时视觉禁用且点击不派发。
 * @param tooltip 可选提示文案；非空时自动包 [Tooltip]（无 Provider 前置要求，见 R6）。
 *
 * 参数超出 detekt 阈值是原生 icon-only 按钮属性逐项对齐的代价，入口不再拆分。
 */
@Suppress("LongParameterList")
@Composable
fun IconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: IconButtonVariant = IconButtonVariant.Ghost,
    size: IconButtonSize = IconButtonSize.Md,
    enabled: Boolean = true,
    tooltip: String? = null,
) {
    val style = IconButtonStyles.resolve(variant, size, LocalNonColors.current, LocalNonRadius.current)
    // hover 与按压共用同一组 hover 色（蓝本 hover:* 在触屏上的等价交互是按压反馈）。
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val highlighted = hovered || pressed
    val containerColor = (if (highlighted) style.hoverContainer else null) ?: style.container
    val contentColor = (if (highlighted) style.hoverContent else null) ?: style.content

    // 提示文案非空才包 Tooltip：空 label 时蓝本也是原样渲染 children，不产生额外语义节点。
    val button: @Composable () -> Unit = {
        Box(
            modifier =
                modifier
                    .size(style.size)
                    .clip(style.shape)
                    .then(if (containerColor != null) Modifier.background(containerColor, style.shape) else Modifier)
                    .alpha(if (enabled) 1f else DISABLED_ALPHA)
                    .semantics { this.contentDescription = contentDescription }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            // 图标是装饰性的（蓝本 aria-hidden）：无障碍名由按钮节点的 contentDescription 承载。
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
    }
    if (tooltip.isNullOrEmpty()) {
        button()
    } else {
        Tooltip(label = tooltip, content = button)
    }
}
