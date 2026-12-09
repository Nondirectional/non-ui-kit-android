package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

private const val HEADER_PADDING_DP = 16
private const val HEADER_BOTTOM_PADDING_DP = 12

private const val CONTENT_PADDING_DP = 16

/** 蓝本 `gap-2`：底部操作按钮之间的间距。 */
private const val FOOTER_GAP_DP = 8

/** 蓝本 `text-sm`。 */
private const val TITLE_FONT_SIZE_SP = 14f

/** 蓝本 `text-xs`。 */
private const val DESCRIPTION_FONT_SIZE_SP = 12f

/** 卡片配色变体，字面对应蓝本 `Card.tsx:5-8` 的 `variant` 取值。 */
enum class CardVariant {
    /** 普通描边卡（蓝本 `default`）：border 描边 + surface 底 + 浅投影。 */
    Default,

    /** 焦点 / 汇总卡（蓝本 `highlight`）：在普通描边卡上再加 2dp accent 左边条。 */
    Highlight,
}

/**
 * 卡片容器的样式表（design §3.2）。
 *
 * 字段全部是 Compose 类型（Color / Dp / Shape / PaddingValues），不暴露 token 名。
 * `startBorderColor` 为 null 表示「无左强调条」，不写透明色常量——组件里任何颜色
 * 字面量（含命名常量）都会被「无颜色字面量」守卫拦下，透明底色也用 null 表达。
 */
data class CardStyle(
    /** 容器底色（蓝本 `bg-surface`）。 */
    val container: Color,
    /** 常规描边色（蓝本 `border-border`）。 */
    val borderColor: Color,
    /** 常规描边宽度（蓝本 `border` → 1dp）。 */
    val borderWidth: Dp,
    /** 左强调条颜色：Highlight 变体为 accent，Default 无（null）。 */
    val startBorderColor: Color?,
    /** 左强调条宽度（蓝本 `border-l-2` → 2dp）。 */
    val startBorderWidth: Dp,
    /** 投影高度（蓝本 `shadow-sm`，只取量级）。 */
    val shadowElevation: Dp,
    /** 容器圆角（蓝本 `rounded-md` → 令牌 radius.md）。 */
    val shape: Shape,
    /** 容器内距：基类零内距（蓝本 Card.tsx:19-24「基类不带内距」），内距由子组件各带。 */
    val padding: PaddingValues,
)

/** [CardStyle] 的唯一查表入口；纯函数、非 @Composable，可按变体全组合断言取色。 */
object CardStyles {
    fun resolve(
        variant: CardVariant,
        colors: NonColors,
        radius: NonRadius,
    ): CardStyle =
        when (variant) {
            CardVariant.Default ->
                CardStyle(
                    container = colors.surface.toComposeColor(),
                    borderColor = colors.border.toComposeColor(),
                    borderWidth = 1.dp,
                    startBorderColor = null,
                    startBorderWidth = 0.dp,
                    shadowElevation = 1.dp,
                    shape = RoundedCornerShape(radius.md.dp),
                    padding = PaddingValues(0.dp),
                )
            CardVariant.Highlight ->
                CardStyle(
                    container = colors.surface.toComposeColor(),
                    borderColor = colors.border.toComposeColor(),
                    borderWidth = 1.dp,
                    startBorderColor = colors.accent.toComposeColor(),
                    startBorderWidth = 2.dp,
                    shadowElevation = 1.dp,
                    shape = RoundedCornerShape(radius.md.dp),
                    padding = PaddingValues(0.dp),
                )
        }
}

/**
 * 卡片容器：KPI 卡与面板的统一皮肤（对应蓝本 `Card.tsx:25-32`）。
 *
 * 基类**不带内距**：结构化面板用 [CardHeader] / [CardContent] / [CardFooter] 各自带内距；
 * 无头部的简单 KPI 卡直接在 `modifier` 上追加 `padding(16.dp)`（蓝本 `className="p-4"` 的等价写法）。
 *
 * @param modifier 外部修饰符，追加在内部样式之前（只放布局类，如 `padding` / `fillMaxWidth`）
 * @param variant 配色变体，[CardVariant.Default] / [CardVariant.Highlight]
 * @param content 卡片内容，按纵向排列
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    variant: CardVariant = CardVariant.Default,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = CardStyles.resolve(variant, LocalNonColors.current, LocalNonRadius.current)
    Column(
        modifier =
            modifier
                .shadow(style.shadowElevation, style.shape)
                .clip(style.shape)
                .background(style.container)
                .border(style.borderWidth, style.borderColor, style.shape)
                .leftAccentBar(style)
                .padding(style.padding),
        content = content,
    )
}

/**
 * 蓝本 `border-l-2 border-l-accent`：在已 clip 的形状内侧画一条竖向 accent 条。
 *
 * 必须在 `clip` 之后调用，绘制才会被圆角裁掉；宽度为 0 或颜色为 null 时什么都不画。
 */
private fun Modifier.leftAccentBar(style: CardStyle): Modifier {
    val color = style.startBorderColor
    val width = style.startBorderWidth
    if (color == null || width <= 0.dp) return this
    return drawBehind {
        drawRect(color = color, topLeft = Offset.Zero, size = Size(width.toPx(), size.height))
    }
}

/**
 * 面板头：标题块与右侧动作区两端对齐（对应蓝本 `Card.tsx:42-52`，类串
 * `flex items-start justify-between gap-3 p-4 pb-3`）。
 *
 * 标题 + 描述双行时由调用方自行包一层 [Column]（蓝本用 `flex flex-col gap-0.5`）；
 * 右侧可挂 Tabs / 筛选控件。不加固定 gap 的真实原因：content 是统一 RowScope 槽，
 * 组件无法定位「右块」单独加保底间距（spacedBy 与 SpaceBetween 互斥）；双块占满
 * 宽度时 `gap-3` 退化为紧贴，需要保底间距时调用方在右块上加 `padding(start = 12.dp)`。
 *
 * @param modifier 外部修饰符，只放布局类
 * @param content 头部内容；常见形态是「左侧标题块 + 右侧动作」，两端对齐由容器负责
 */
@Composable
fun CardHeader(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = HEADER_PADDING_DP.dp,
                    end = HEADER_PADDING_DP.dp,
                    top = HEADER_PADDING_DP.dp,
                    bottom = HEADER_BOTTOM_PADDING_DP.dp,
                ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

/**
 * 卡片标题（对应蓝本 `Card.tsx:55-59` 的 `h3`，类串 `text-sm font-semibold text-fg`）。
 *
 * Compose 没有 h1–h6 的语义层级，标题层级由字号 / 字重表达；需要读屏层级时
 * 由调用方自行加 `semantics { heading() }`。
 *
 * @param text 标题文案
 * @param modifier 外部修饰符，只放布局类
 */
@Composable
fun CardTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        color = LocalNonColors.current.fg.toComposeColor(),
        style = cardTextStyle(fontSizeSp = TITLE_FONT_SIZE_SP, weight = FontWeight.SemiBold),
    )
}

/**
 * 标题下方的辅助说明（对应蓝本 `Card.tsx:62-67`，类串 `text-xs text-fg-muted`）。
 *
 * @param text 说明文案（时间范围、口径备注等）
 * @param modifier 外部修饰符，只放布局类
 */
@Composable
fun CardDescription(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        color = LocalNonColors.current.fgMuted.toComposeColor(),
        style = cardTextStyle(fontSizeSp = DESCRIPTION_FONT_SIZE_SP, weight = FontWeight.Normal),
    )
}

/**
 * 面板主体（对应蓝本 `Card.tsx:70-74`，类串 `p-4 pt-0`：与头部共用上间距）。
 *
 * @param modifier 外部修饰符，只放布局类
 * @param content 主体内容，按纵向排列
 */
@Composable
fun CardContent(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = CONTENT_PADDING_DP.dp, end = CONTENT_PADDING_DP.dp, bottom = CONTENT_PADDING_DP.dp),
        content = content,
    )
}

/**
 * 面板底部操作行（对应蓝本 `Card.tsx:77-86`，类串 `flex items-center gap-2 p-4 pt-0`）。
 *
 * @param modifier 外部修饰符，只放布局类
 * @param content 底部内容，横向居中排列（按钮组等）
 */
@Composable
fun CardFooter(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = CONTENT_PADDING_DP.dp, end = CONTENT_PADDING_DP.dp, bottom = CONTENT_PADDING_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(FOOTER_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * 卡片内的文字样式：只带字号 / 字重，颜色由各组件单独从令牌取（避免把颜色塞进 TextStyle 里难断言）。
 * 读 [LocalNonTypography]，所以只能在组合内调用。
 */
@Composable
private fun cardTextStyle(
    fontSizeSp: Float,
    weight: FontWeight,
): TextStyle = LocalNonTypography.current.sans.copy(fontSize = fontSizeSp.sp, fontWeight = weight)
