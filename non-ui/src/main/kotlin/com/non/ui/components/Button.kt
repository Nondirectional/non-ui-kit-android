package com.non.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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

/**
 * 蓝本 Button.tsx:5 的五个视觉变体（kebab → PascalCase：primary / secondary / ghost /
 * danger-text / danger-solid，对应蓝本 VARIANT_CLASSES，Button.tsx:22-43）。
 */
enum class ButtonVariant { Primary, Secondary, Ghost, DangerText, DangerSolid }

/**
 * 蓝本 Button.tsx:6 的两档尺寸：Sm 是行内紧凑操作，Md 是默认档（移动端带 44dp
 * 触控下限，对应蓝本 `max-md:min-h-11`——Android 宿主恒为移动端，直接落到 md 上）。
 */
enum class ButtonSize { Sm, Md }

/**
 * Button 的查表样式产物：字段全部是 Compose 类型，不暴露 token 名。
 * 各字段与蓝本类串片段的对应关系（Button.tsx:22-43）：
 * [container] = bg-*（null 表示无底色：secondary / ghost / danger-text）、
 * [content] = text-*、[border] = border border-border-strong（1dp 描边）、
 * [shape] = rounded-md、[padding] = px/py-*、[textStyle] = text-xs/text-sm + font-medium、
 * [minHeight] = 移动端触控下限 44dp（md）/ 无下限（sm）、
 * [hoverContainer] / [hoverContent] = hover:bg-* 与 hover:text-*（null 表示 hover 不换色）。
 */
data class ButtonStyle(
    val container: Color?,
    val content: Color,
    val border: BorderStroke?,
    val shape: Shape,
    val padding: PaddingValues,
    val textStyle: TextStyle,
    val minHeight: Dp,
    val hoverContainer: Color?,
    val hoverContent: Color?,
)

/**
 * Button 的样式单一来源：五变体 × 两尺寸的完整查表（对应蓝本 VARIANT_CLASSES，
 * Button.tsx:22-43——每条都是完整类串，一次只取一条，杜绝同类冲突）。
 * [resolve] 是纯函数、非 @Composable，输入只有枚举 + NonColors + 圆角/字体档位，
 * 便于纯 JVM 测试断言「全组合的颜色都 ∈ NonColors」（design §5.3 样式表完整性守卫）。
 */
object ButtonStyles {
    /**
     * 按变体与尺寸查出完整样式。[radius] / [typography] 由组件从 LocalNonRadius /
     * LocalNonTypography 注入（默认值即 NonTheme 提供的 6/8/12dp 与系统字体），
     * 使圆角与字体仍然「走 Local」而 resolve 本身保持纯函数。
     */
    @Suppress("LongParameterList")
    fun resolve(
        variant: ButtonVariant,
        size: ButtonSize,
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): ButtonStyle {
        val palette = buttonPaletteOf(variant, colors)
        return ButtonStyle(
            container = palette.container,
            content = palette.content,
            border = palette.border,
            shape = RoundedCornerShape(radius.md.dp),
            padding = paddingOf(variant, size),
            textStyle = textStyleOf(variant, size, typography),
            minHeight = if (size == ButtonSize.Md) TOUCH_MIN_HEIGHT else NO_MIN_HEIGHT,
            hoverContainer = palette.hoverContainer,
            hoverContent = palette.hoverContent,
        )
    }
}

/** 移动端 md 的触控下限：蓝本 `max-md:min-h-11` = 44px（Button.tsx:64）。 */
private val TOUCH_MIN_HEIGHT = 44.dp

/** sm 是行内紧凑操作，不放大（Button.tsx:64 `size === 'md' &&` 分支的否面）。 */
private val NO_MIN_HEIGHT = 0.dp

/** loading spinner 与文案的间距：蓝本 gap-1.5 = 6px（Button.tsx:63）。 */
private val CONTENT_GAP = 6.dp

/** spinner 内径：蓝本 sm `size-3` = 12px、md `size-3.5` = 14px（Button.tsx:70）。 */
private val SPINNER_SM = 12.dp
private val SPINNER_MD = 14.dp

/** spinner 环宽：蓝本 border-2 = 2px（Button.tsx:70）。 */
private val SPINNER_STROKE = 2.dp

/** md 描边宽度：蓝本 border = 1px（Button.tsx:27）。 */
private val BORDER_WIDTH = 1.dp

/** 蓝本 disabled:opacity-50（Button.tsx:26 等）。ghost / danger-text 的蓝本类串
 *  无 disabled:opacity-50，Kotlin 侧统一施加（评审注记：无障碍一致性优先于逐字类串）。 */
private const val DISABLED_ALPHA = 0.5f

/** 蓝本 px-4 py-2（md 的 primary / secondary / danger-solid，Button.tsx:27）。 */
private val PADDING_MD = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/** 蓝本 px-2.5 py-1.5（sm 全变体，Button.tsx:28 等）。 */
private val PADDING_SM = PaddingValues(horizontal = 10.dp, vertical = 6.dp)

/** 蓝本 px-3 py-1.5（md 的 ghost / danger-text，Button.tsx:31、36）。 */
private val PADDING_TEXT_MD = PaddingValues(horizontal = 12.dp, vertical = 6.dp)

/** 蓝本 text-sm（md 的实心/描边变体）。 */
private val TEXT_SIZE_MD = 14.sp

/** 蓝本 text-xs（sm 全变体 + md 的 ghost / danger-text）。 */
private val TEXT_SIZE_SM = 12.sp

/** 查表用的「一个变体的颜色四件套」中间结构，仅在 resolve 内部流转。 */
private data class ButtonPalette(
    val container: Color?,
    val content: Color,
    val border: BorderStroke?,
    val hoverContainer: Color?,
    val hoverContent: Color?,
)

/** 变体 → 颜色四件套查表（对照 Button.tsx:23-43 各变体完整类串，一次只取一条）。 */
private fun buttonPaletteOf(
    variant: ButtonVariant,
    colors: NonColors,
): ButtonPalette =
    when (variant) {
        // Button.tsx:26-28：bg-accent 实心主按钮，hover:brightness-110 无令牌等价（偏差见 PRD）。
        ButtonVariant.Primary ->
            ButtonPalette(
                colors.accent.toComposeColor(),
                colors.accentFg.toComposeColor(),
                null,
                null,
                null,
            )
        // Button.tsx:30-32：无底色 + borderStrong 描边，hover 换 surface-hover 底 + fg 字。
        ButtonVariant.Secondary ->
            ButtonPalette(
                null,
                colors.fgMuted.toComposeColor(),
                BorderStroke(BORDER_WIDTH, SolidColor(colors.borderStrong.toComposeColor())),
                colors.surfaceHover.toComposeColor(),
                colors.fg.toComposeColor(),
            )
        // Button.tsx:34-36：无底色无描边，hover 换 surface-hover 底 + fg 字。
        ButtonVariant.Ghost ->
            ButtonPalette(
                null,
                colors.fgMuted.toComposeColor(),
                null,
                colors.surfaceHover.toComposeColor(),
                colors.fg.toComposeColor(),
            )
        // Button.tsx:38-40：红字，hover 才上 dangerSoft 底。
        ButtonVariant.DangerText ->
            ButtonPalette(
                null,
                colors.danger.toComposeColor(),
                null,
                colors.dangerSoft.toComposeColor(),
                colors.danger.toComposeColor(),
            )
        // Button.tsx:41-43：bg-danger 实心危险按钮。
        ButtonVariant.DangerSolid ->
            ButtonPalette(
                colors.danger.toComposeColor(),
                colors.dangerFg.toComposeColor(),
                null,
                null,
                null,
            )
    }

/** 变体 × 尺寸 → 内距查表（px/py 换算 1 Tailwind 单位 = 4px）。 */
private fun paddingOf(
    variant: ButtonVariant,
    size: ButtonSize,
): PaddingValues =
    when (size) {
        ButtonSize.Sm -> PADDING_SM
        ButtonSize.Md ->
            when (variant) {
                ButtonVariant.Ghost, ButtonVariant.DangerText -> PADDING_TEXT_MD
                ButtonVariant.Primary, ButtonVariant.Secondary, ButtonVariant.DangerSolid -> PADDING_MD
            }
    }

/** 变体 × 尺寸 → 字体查表（text-xs/text-sm + font-medium）。 */
private fun textStyleOf(
    variant: ButtonVariant,
    size: ButtonSize,
    typography: NonTypography,
): TextStyle {
    val emphasized =
        variant == ButtonVariant.Primary ||
            variant == ButtonVariant.Secondary ||
            variant == ButtonVariant.DangerSolid
    val fontSize =
        when {
            size == ButtonSize.Md && emphasized -> TEXT_SIZE_MD
            else -> TEXT_SIZE_SM
        }
    val fontWeight = if (emphasized) FontWeight.Medium else FontWeight.Normal
    return typography.sans.copy(fontSize = fontSize, fontWeight = fontWeight)
}

/**
 * 全站统一按钮：五变体 × 两尺寸查表出样式，样式单一来源（蓝本 Button.tsx:46-79，
 * M2 起全仓按钮迁入）。
 *
 * 蓝本对照：`disabled={disabled || loading}`（Button.tsx:53）→ [enabled] 与 [loading]
 * 任一不可用即整颗按钮禁用并透明 0.5；`loading`（Button.tsx:67-72）→ 文案不变，
 * 前置一枚内联 spinner（fgSubtle 色，对应蓝本 border-fg-subtle）。
 *
 * hover 对应：蓝本 transition-colors hover 换底/换字在 Compose 移动端表现为按压态，
 * 桌面（hoverable 设备）表现为 hover 态——两者都取 [ButtonStyle.hoverContainer] /
 * [hoverContent]。蓝本 hover:brightness-110（提亮）无令牌等价，不实现（见回报）。
 * 文案单行不断行：对应蓝本 whitespace-nowrap + shrink-0（12-04-button-nowrap-shrink-0）。
 *
 * @param text 按钮文案（蓝本 children 只支持文字；带图标场景请用 IconButton）。
 * @param onClick 点击回调，即时派发（纯受控，无内部状态）。
 * @param modifier 外部布局类（w-full 等）从外部传入；内部样式在其后 then，不会被覆盖。
 * @param variant 视觉变体，默认 [ButtonVariant.Secondary]（Button.tsx:9）。
 * @param size 尺寸，默认 [ButtonSize.Md]（Button.tsx:11）。
 * @param enabled 可用性；false 时视觉禁用且点击不派发。
 * @param loading 为 true 时强制禁用并显示内联 spinner，文案不变。
 */
@Suppress("LongParameterList")
@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Secondary,
    size: ButtonSize = ButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = LocalNonColors.current
    val style =
        ButtonStyles.resolve(variant, size, colors, LocalNonRadius.current, LocalNonTypography.current)
    // hover 与按压共用同一组 hover 色：蓝本 hover:* 在触屏上的等价交互是按压反馈。
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val highlighted = hovered || pressed
    val containerColor = (if (highlighted) style.hoverContainer else null) ?: style.container
    val contentColor = (if (highlighted) style.hoverContent else null) ?: style.content
    val clickableNow = enabled && !loading

    Box(
        modifier =
            modifier
                .heightIn(min = style.minHeight)
                .clip(style.shape)
                .then(if (containerColor != null) Modifier.background(containerColor, style.shape) else Modifier)
                .then(style.border?.let { Modifier.border(it, style.shape) } ?: Modifier)
                .alpha(if (clickableNow) 1f else DISABLED_ALPHA)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = clickableNow,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(style.padding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                // 对应蓝本 Button.tsx:67-72 的 spinner；色取 fgSubtle。
                // 有意偏差（评审拍板）：蓝本 spinner 带 aria-hidden，Compose 侧保留 indeterminate
                // 进度语义——loading 态对读屏可感知，优于蓝本；track 透明化对齐蓝本的单环视觉
                // （蓝本 border-2 无底环，m3 默认会画 track 第二环）。
                CircularProgressIndicator(
                    modifier = Modifier.size(if (size == ButtonSize.Sm) SPINNER_SM else SPINNER_MD),
                    color = colors.fgSubtle.toComposeColor(),
                    trackColor = colors.fgSubtle.toComposeColor().copy(alpha = 0f),
                    strokeWidth = SPINNER_STROKE,
                )
            }
            Text(
                text = text,
                style = style.textStyle,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
