package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/**
 * 蓝本 Badge.tsx:5 的五个语义色变体（neutral / accent / success / warning / danger，
 * 对应 VARIANT_CLASSES Badge.tsx:19-25）。
 */
enum class BadgeVariant { Neutral, Accent, Success, Warning, Danger }

/**
 * Badge 的查表样式产物：[container] = bg-*-soft / bg-surface-hover 胶囊底，
 * [content] = text-* 语义字色（同时是前置圆点的 bg-current 取色）。
 */
data class BadgeStyle(
    val container: Color,
    val content: Color,
)

/**
 * Badge 的样式单一来源：五变体的 soft 底 + 同语义字色查表（Badge.tsx:19-25，
 * 明暗两套 token 都有 soft 取值，深浅主题免分支）。
 * [resolve] 是纯函数、非 @Composable，供纯 JVM 样式表完整性断言使用。
 */
object BadgeStyles {
    /** 按变体查样式；颜色全部来自 [colors]，不出现任何颜色字面量。 */
    fun resolve(
        variant: BadgeVariant,
        colors: NonColors,
    ): BadgeStyle =
        when (variant) {
            BadgeVariant.Neutral -> BadgeStyle(colors.surfaceHover.toComposeColor(), colors.fgMuted.toComposeColor())
            BadgeVariant.Accent -> BadgeStyle(colors.accentSoft.toComposeColor(), colors.accent.toComposeColor())
            BadgeVariant.Success -> BadgeStyle(colors.successSoft.toComposeColor(), colors.success.toComposeColor())
            BadgeVariant.Warning -> BadgeStyle(colors.warningSoft.toComposeColor(), colors.warning.toComposeColor())
            BadgeVariant.Danger -> BadgeStyle(colors.dangerSoft.toComposeColor(), colors.danger.toComposeColor())
        }
}

/** 胶囊内距：蓝本 px-2 py-0.5 = 8dp / 2dp（Badge.tsx:42）。 */
private val PADDING_HORIZONTAL = 8.dp
private val PADDING_VERTICAL = 2.dp

/** 圆点与文案的间距：蓝本 gap-1 = 4px（Badge.tsx:42）。 */
private val CONTENT_GAP = 4.dp

/** 前置圆点直径：蓝本 size-1.5 = 6px（Badge.tsx:46）。 */
private val DOT_SIZE = 6.dp

/** 字号：蓝本 text-xs = 12px（Badge.tsx:42）。 */
private val TEXT_SIZE = 12.sp

/**
 * 语义色胶囊徽标：模型名 / 状态标记等中性到危险的五行状态（蓝本 Badge.tsx:32-49，
 * 排行表状态列、面板头部计数等场景）。
 *
 * 蓝本对照：pill 形态 `inline-flex rounded-full px-2 py-0.5 text-xs font-medium`
 * （Badge.tsx:42）→ CircleShape + 内距 + 12sp Medium；
 * [dot]（Badge.tsx:46）是**装饰性**前置圆点：色随字色（蓝本 bg-current），
 * 对辅助技术隐藏（`clearAndSetSemantics {}` 对应 `aria-hidden`），状态语义仍由文案承载。
 *
 * @param text 徽标文案（状态语义由它承载，不单靠颜色）。
 * @param modifier 外部布局修饰符，内部样式在其后 then。
 * @param variant 语义色变体，默认 [BadgeVariant.Neutral]（Badge.tsx:8）。
 * @param dot 是否在文案前加一枚装饰性圆点（LIVE / 运行中等「圆点 + 文字」状态行）。
 */
@Composable
fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    variant: BadgeVariant = BadgeVariant.Neutral,
    dot: Boolean = false,
) {
    val style = BadgeStyles.resolve(variant, LocalNonColors.current)
    val typography = LocalNonTypography.current
    Row(
        modifier =
            modifier
                .clip(CircleShape)
                .background(style.container)
                .padding(horizontal = PADDING_HORIZONTAL, vertical = PADDING_VERTICAL),
        horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) {
            // 装饰性圆点：形状与颜色都随文案（bg-current），语义清空对应蓝本 aria-hidden。
            Box(
                modifier =
                    Modifier
                        .clearAndSetSemantics { }
                        .size(DOT_SIZE)
                        .clip(CircleShape)
                        .background(style.content),
            )
        }
        Text(
            text = text,
            color = style.content,
            style = typography.sans.copy(fontSize = TEXT_SIZE, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}
