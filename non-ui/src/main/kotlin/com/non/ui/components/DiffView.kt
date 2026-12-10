package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import com.non.ui.utils.DiffLine
import com.non.ui.utils.DiffLineType

/** 蓝本 DiffView.tsx:3 的默认行数上限。 */
const val MAX_RENDER_LINES = 300

/** 蓝本 ROW_CLASSES / ROW_MARKS（DiffView.tsx:5-14）。 */
private const val MARK_REMOVED = "−"
private const val MARK_ADDED = "+"
private const val MARK_EQUAL = " "

/** 空行占位符：蓝本 `row.text || '\u00A0'`，防止行高塌陷。 */
private const val EMPTY_LINE_PLACEHOLDER = "\u00A0"

/** 蓝本 px-2 py-0.5 = 8dp / 2dp；gap-2 = 8dp；标记宽 w-3 = 12dp。 */
private val ROW_PADDING = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
private val MARK_WIDTH = 12.dp
private val ROW_GAP = 8.dp

/**
 * DiffView 外层容器样式：[containerColor] = bg-surface、[borderColor] = border-border、
 * [shape] = rounded-md（DiffView.tsx:46）。
 */
data class DiffContainerStyle(
    val containerColor: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val shape: Shape,
    val hintColor: Color,
    val hintStyle: TextStyle,
)

/**
 * 单行样式：[background] = del:bg-danger-soft / add:bg-success-soft / ctx:无底色，
 * [contentColor] = del:text-danger / add:text-success / ctx:text-fg-muted。
 */
data class DiffRowStyle(
    val background: Color?,
    val contentColor: Color,
    val mark: String,
    val textStyle: TextStyle,
    val padding: PaddingValues,
)

/**
 * 截断提示的文案覆盖：[truncated] 收到「最多渲染行数」与「被隐藏行数」，默认中文。
 * 调用方只需提供自己的 lambda，整段提示文案即可替换（R5 文案可覆盖）。
 */
data class DiffViewLabels(
    val truncated: (Int, Int) -> String = { max, hidden -> "仅显示前 $max 行，另有 $hidden 行未显示" },
)

/** DiffView 样式单一来源：纯函数 resolve，供三档语义色与完整性守卫断言。 */
object DiffViewStyles {
    fun container(
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): DiffContainerStyle =
        DiffContainerStyle(
            containerColor = colors.surface.toComposeColor(),
            borderColor = colors.border.toComposeColor(),
            borderWidth = 1.dp,
            shape = RoundedCornerShape(radius.md.dp),
            hintColor = colors.fgSubtle.toComposeColor(),
            hintStyle = typography.mono.copy(fontSize = 12.sp),
        )

    /** 三态全部查表产生；del / add / ctx 的底色与字色都彼此不同。 */
    fun row(
        type: DiffLineType,
        colors: NonColors,
        typography: NonTypography = NonTypography(),
    ): DiffRowStyle =
        when (type) {
            DiffLineType.Removed ->
                DiffRowStyle(
                    background = colors.dangerSoft.toComposeColor(),
                    contentColor = colors.danger.toComposeColor(),
                    mark = MARK_REMOVED,
                    textStyle = typography.mono.copy(fontSize = 12.sp),
                    padding = ROW_PADDING,
                )
            DiffLineType.Added ->
                DiffRowStyle(
                    background = colors.successSoft.toComposeColor(),
                    contentColor = colors.success.toComposeColor(),
                    mark = MARK_ADDED,
                    textStyle = typography.mono.copy(fontSize = 12.sp),
                    padding = ROW_PADDING,
                )
            DiffLineType.Equal ->
                DiffRowStyle(
                    background = null,
                    contentColor = colors.fgMuted.toComposeColor(),
                    mark = MARK_EQUAL,
                    textStyle = typography.mono.copy(fontSize = 12.sp),
                    padding = ROW_PADDING,
                )
        }
}

/**
 * 行级 diff 渲染（蓝本 DiffView.tsx:45-67）：diff 计算由 `DiffLines.kt` 的
 * `diffLines(a, b)` 完成，本组件只按行渲染。del 红底红字 / add 绿底绿字 /
 * ctx 弱化字，空行渲染为不换行空格占位，防止行高塌陷。
 *
 * [maxLines] 默认 300（蓝本 MAX_RENDER_LINES），超出部分不渲染，改为一行提示；
 * 行用 LazyColumn 承载，避免大 diff 一次性组合全部行。提示行是 LazyColumn 的**末项**，
 * 与蓝本一样跟着行一起滚动：若把它放在 Column 里紧跟 LazyColumn，内容超视口时会被压成
 * 0 高（LazyColumn 吃掉全部高度），契约中的提示就永远不可见。
 * 外层 SelectionContainer 让 Android 侧能整段复制 diff 文本（蓝本 div 可直接选中）；
 * 注意 Compose 限制：跨滚动边界的选择会丢，只能复制当前已组合的行，无法像 DOM 那样
 * 选中未组合的内容（PRD 盲区）。
 *
 * @param rows diffLines() 的输出行。
 * @param modifier 外部布局修饰符。
 * @param maxLines 最多渲染行数，超出折叠为提示行。
 * @param labels 截断提示文案覆盖，默认中文。
 */
@Composable
fun DiffView(
    rows: List<DiffLine>,
    modifier: Modifier = Modifier,
    maxLines: Int = MAX_RENDER_LINES,
    labels: DiffViewLabels = DiffViewLabels(),
) {
    val containerStyle =
        DiffViewStyles.container(
            LocalNonColors.current,
            LocalNonRadius.current,
            LocalNonTypography.current,
        )
    val shown = rows.take(maxLines)
    val hidden = rows.size - shown.size

    SelectionContainer {
        Column(
            modifier =
                modifier
                    .clip(containerStyle.shape)
                    .border(
                        containerStyle.borderWidth,
                        SolidColor(containerStyle.borderColor),
                        containerStyle.shape,
                    ).background(containerStyle.containerColor, containerStyle.shape),
        ) {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                // 不要用行文本做 items 的 key：diff 里重复行极其常见，重复 key 会让组合错乱。
                items(shown) { row ->
                    DiffRow(line = row)
                }
                if (hidden > 0) {
                    item { DiffHintRow(maxLines, hidden, containerStyle, labels) }
                }
            }
        }
    }
}

/** 截断提示行：与蓝本一样带一条顶部分割线，作为 LazyColumn 的末项参与滚动。 */
@Composable
private fun DiffHintRow(
    maxLines: Int,
    hidden: Int,
    style: DiffContainerStyle,
    labels: DiffViewLabels,
) {
    Column {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(style.borderWidth)
                    .background(style.borderColor),
        )
        Text(
            text = labels.truncated(maxLines, hidden),
            style = style.hintStyle,
            color = style.hintColor,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** 单行「标记 + 内容」：等宽排布，长行由 Text 自动换行。 */
@Composable
private fun DiffRow(line: DiffLine) {
    val style = DiffViewStyles.row(line.type, LocalNonColors.current, LocalNonTypography.current)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (style.background != null) {
                        Modifier.background(style.background)
                    } else {
                        Modifier
                    },
                ).padding(style.padding),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        // 标记是装饰（蓝本 aria-hidden）：读屏不应逐行念「减号/加号」，点击语义仍由整行承担。
        Text(
            text = style.mark,
            style = style.textStyle,
            color = style.contentColor,
            modifier = Modifier.width(MARK_WIDTH).clearAndSetSemantics { },
            maxLines = 1,
        )
        Text(
            text = line.text.ifEmpty { EMPTY_LINE_PLACEHOLDER },
            style = style.textStyle,
            color = style.contentColor,
            modifier = Modifier.weight(1f),
        )
    }
}
