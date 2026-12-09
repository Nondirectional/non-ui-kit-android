package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/**
 * 蓝本 StatusDot.tsx:3 的三态（on / off / unknown，对应 STATE_CLASSES
 * StatusDot.tsx:10-14）。
 */
enum class StatusDotState { On, Off, Unknown }

/**
 * StatusDot 的查表样式产物：三态互斥的完整描边/填充组合。
 * [container] 为 null 表示透底（unknown 的空心形态）、[border] 为 null 表示无描边。
 */
data class StatusDotStyle(
    val container: Color?,
    val border: Color?,
    val borderWidth: Dp,
)

/**
 * StatusDot 的样式单一来源：三态实心/空心查表（StatusDot.tsx:10-14）。
 * on 实心 success、off 实心 fgSubtle、unknown 空心（fgSubtle 描边透底）——空心与
 * off 的实心灰在任意主题下都可区分，且不占用 warning 语义色。
 * [resolve] 是纯函数、非 @Composable，供纯 JVM 样式表完整性断言使用。
 */
object StatusDotStyles {
    /** 按状态查样式；颜色全部来自 [colors]，不出现任何颜色字面量。 */
    fun resolve(
        state: StatusDotState,
        colors: NonColors,
    ): StatusDotStyle =
        when (state) {
            StatusDotState.On -> StatusDotStyle(colors.success.toComposeColor(), null, NO_BORDER)
            StatusDotState.Off -> StatusDotStyle(colors.fgSubtle.toComposeColor(), null, NO_BORDER)
            StatusDotState.Unknown ->
                StatusDotStyle(null, colors.fgSubtle.toComposeColor(), HOLLOW_BORDER_WIDTH)
        }
}

/** 圆点直径：蓝本 size-2 = 8px（StatusDot.tsx:25）。 */
private val DOT_SIZE = 8.dp

/** 空心态描边宽度：蓝本 border = 1px（StatusDot.tsx:13）。 */
private val HOLLOW_BORDER_WIDTH = 1.dp

/** 实心态无描边时的占位宽度（组件不会用它画线）。 */
private val NO_BORDER = 0.dp

/**
 * 三态状态指示点（连通性 / 健康度）：蓝本 StatusDot.tsx:22-31，与 [Dot]（危险红点、
 * 待办提示）互补，不替代。
 *
 * 蓝本对照：圆点 `aria-hidden` + `sr-only` 文案 → [label] 作为圆点的
 * `contentDescription`（design §3.4「状态不得只靠颜色/形态区分」）；
 * 视觉悬浮提示在蓝本由调用方外包 Tooltip，本组件同样不内置。
 *
 * @param state 三态状态，决定填充/描边查表结果。
 * @param label 无障碍文案（必填），如「可连通 / 未探测」。
 * @param modifier 外部布局修饰符，内部尺寸/形状在其后 then。
 */
@Composable
fun StatusDot(
    state: StatusDotState,
    label: String,
    modifier: Modifier = Modifier,
) {
    val style = StatusDotStyles.resolve(state, LocalNonColors.current)
    val containerColor = style.container
    val borderColor = style.border
    Box(
        modifier =
            modifier
                .clearAndSetSemantics { contentDescription = label }
                .size(DOT_SIZE)
                .clip(CircleShape)
                .then(if (containerColor != null) Modifier.background(containerColor) else Modifier)
                .then(
                    if (borderColor != null) {
                        Modifier.border(style.borderWidth, borderColor, CircleShape)
                    } else {
                        Modifier
                    },
                ),
    )
}
