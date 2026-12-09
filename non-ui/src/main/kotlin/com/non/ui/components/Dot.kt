package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor

/** 圆点直径：蓝本 size-2 = 8px（Dot.tsx:11）。 */
private val DOT_SIZE = 8.dp

/**
 * 纯视觉小红点（菜单项待办 / 新内容提示）：蓝本 Dot.tsx:7-15 的两段结构
 * ——`aria-hidden` 的 8px danger 圆点 + `sr-only` 文案。
 *
 * Compose 等价写法：[label] 直接作为圆点节点的 `contentDescription`。蓝本的 sr-only
 * 文本节点在无障碍树里与圆点等价（读屏读到的就是这句话），所以不必再造一个
 * 视觉隐藏的 Text 节点；圆点本身没有可交互语义，天然是装饰性的。
 * 「状态不单靠颜色区分」（Dot.tsx:4）由 [label] 承载。
 *
 * 蓝本 `inline-block` 的用意是「尺寸不依赖放置上下文」——Compose 的 `Modifier.size`
 * 本来就是布局尺寸，无对应坑。
 *
 * @param label 无障碍文案（必填），如「有 2 条待办」。
 * @param modifier 外部布局修饰符，内部尺寸/形状在其后 then。
 */
@Composable
fun Dot(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNonColors.current
    Box(
        modifier =
            modifier
                .clearAndSetSemantics { contentDescription = label }
                .size(DOT_SIZE)
                .clip(CircleShape)
                .background(colors.danger.toComposeColor()),
    )
}
