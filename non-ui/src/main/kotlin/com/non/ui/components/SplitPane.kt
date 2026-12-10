package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import kotlin.math.roundToInt

/** 蓝本 SplitPane.tsx:60-65 的默认比例与边界。 */
private const val DEFAULT_RATIO = 0.5f
private const val MIN_RATIO = 0.25f
private const val MAX_RATIO = 0.75f

/** 蓝本 SplitPane.tsx:105 的键盘步进：2%。 */
private const val KEY_STEP = 0.02f

/** 比例 → 百分比的换算。 */
private const val PERCENT = 100f

/** 自建布局的直接子项数：左栏、右栏、分隔条。 */
private const val PANE_COUNT = 3

/** 蓝本分隔条 w-1.5 = 6dp 的点击热区、w-px = 1dp 的可见线。 */
private val HIT_AREA_WIDTH = 6.dp
private val DIVIDER_WIDTH = 1.dp

/**
 * SplitPane 的查表样式产物：[dividerColor] = bg-border、[activeColor] = group-hover
 * / group-focus-visible / 拖拽态的 bg-accent（SplitPane.tsx:148-153）。
 */
internal data class SplitPaneStyle(
    val dividerColor: Color,
    val activeColor: Color,
    val dividerWidth: Dp,
    val hitAreaWidth: Dp,
)

/** SplitPane 样式单一来源：纯函数 resolve，供样式完整性守卫断言取色。 */
internal object SplitPaneStyles {
    fun resolve(colors: NonColors): SplitPaneStyle =
        SplitPaneStyle(
            dividerColor = colors.border.toComposeColor(),
            activeColor = colors.accent.toComposeColor(),
            dividerWidth = DIVIDER_WIDTH,
            hitAreaWidth = HIT_AREA_WIDTH,
        )
}

/**
 * 可拖拽左右分栏（蓝本 SplitPane.tsx:68-165）。
 *
 * 键盘四键：**← / → 步进 2%，Home / End 到边界**，每次都回调 [onRatioChange]。
 * M3 没有 separator Role，按 D-7 用 [contentDescription] + [stateDescription] +
 * [ProgressBarRangeInfo] 组合承载蓝本的 `role=separator` / `aria-value*` 语义，
 * 节点可聚焦并响应 onKeyEvent。
 *
 * 蓝本同时支持受控与 `defaultRatio` 非受控；PRD R4 强调「受控优先」，所以 [ratio]
 * 传值时完全压过内部状态（点击只回调，不自行改变显示比例），不传才用
 * [defaultRatio] 维护内部状态。两条路径的比例都钳制在 [[minRatio, maxRatio]]；
 * [minRatio] > [maxRatio] 时直接 `require` 失败（蓝本 clamp 静默返回 max，Kotlin 侧
 * 用显式契约避免静默错值）。
 * 拖拽用 draggable 的像素增量除以容器宽度换算，等价于蓝本按 pointer 的 clientX
 * 与 getBoundingClientRect().width 计算。
 *
 * 布局用自建两趟 [Layout]：先按「比例 × 总宽 / 剩余宽度」分别测量两栏（高度约束原样传入），
 * 取 max(左栏高， 右栏高)，再用 `Constraints.fixed(分隔条宽, maxH)` 二次测量分隔条 —— 分隔线随
 * 较高一栏满高（蓝本 inset-y-0），且**不对子内容做 intrinsic 查询**：旧实现
 * `height(IntrinsicSize.Min)` 对 LazyColumn / DiffView 这类 SubcomposeLayout 子组合会直接抛
 * `Asking for intrinsic measurements of SubcomposeLayout layouts is not supported`，
 * `SplitPane(left = { DiffView(...) })` 这个最自然的用法会崩，这里刻意避开。
 * 两栏都 `clipToBounds()`，对应蓝本 overflow-hidden。分隔条可聚焦并接 D-1 的
 * [nonFocusRing]（键盘态才画环，点击不画）。
 *
 * @param left 左侧内容槽。
 * @param right 右侧内容槽。
 * @param modifier 外部布局修饰符。
 * @param ratio 受控比例；null 表示非受控。
 * @param defaultRatio 非受控初值，默认 0.5，会被钳制。
 * @param minRatio 最小比例，默认 0.25。
 * @param maxRatio 最大比例，默认 0.75。
 * @param onRatioChange 拖拽/键盘调整后的比例回调（已钳制）。
 * @param separatorLabel 分隔条无障碍名，默认「调整分栏宽度」。
 * @param valueLabel 当前比例的无障碍读法，入参为百分比整数，默认「当前 N%」。
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun SplitPane(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    ratio: Float? = null,
    defaultRatio: Float = DEFAULT_RATIO,
    minRatio: Float = MIN_RATIO,
    maxRatio: Float = MAX_RATIO,
    onRatioChange: ((Float) -> Unit)? = null,
    separatorLabel: String = "调整分栏宽度",
    valueLabel: (Int) -> String = { percent -> "当前 $percent%" },
) {
    require(minRatio <= maxRatio) { "minRatio 不能大于 maxRatio：$minRatio > $maxRatio" }
    val style = SplitPaneStyles.resolve(LocalNonColors.current)
    val focusState = rememberNonFocusState()
    var innerRatio by remember { mutableFloatStateOf(defaultRatio.coerceIn(minRatio, maxRatio)) }
    var dragRatio by remember { mutableFloatStateOf(DEFAULT_RATIO) }
    var dragging by remember { mutableStateOf(false) }
    var containerWidth by remember { mutableFloatStateOf(0f) }
    val current = (ratio ?: innerRatio).coerceIn(minRatio, maxRatio)

    fun commit(next: Float) {
        val clamped = next.coerceIn(minRatio, maxRatio)
        if (ratio == null) {
            innerRatio = clamped
        }
        onRatioChange?.invoke(clamped)
    }

    val dragState =
        rememberDraggableState { delta ->
            // 容器宽度为 0 时无从换算（蓝本 rect.width <= 0 直接返回）。
            if (containerWidth > 0f) {
                dragRatio += delta / containerWidth
                commit(dragRatio)
            }
        }

    // 两栏 + 分隔条三个直接子项交给自建 Layout；子项内部不再写宽度 fraction，
    // 左栏视觉宽度由下面的测量趟按「比例 × 总宽」给出。
    Layout(
        content = {
            Box(modifier = Modifier.clipToBounds()) { left() }
            Box(modifier = Modifier.clipToBounds()) { right() }
            Box(
                modifier =
                    Modifier
                        .draggable(
                            state = dragState,
                            orientation = Orientation.Horizontal,
                            onDragStarted = {
                                dragRatio = current
                                dragging = true
                            },
                            onDragStopped = { dragging = false },
                        ).onKeyEvent { event -> handleSplitPaneKey(event, current, minRatio, maxRatio, ::commit) }
                        .focusable()
                        .nonFocusTracking(focusState)
                        .nonFocusRing(focusState, RectangleShape)
                        .semantics(mergeDescendants = true) {
                            contentDescription = separatorLabel
                            val percent = (current * PERCENT).roundToInt()
                            stateDescription = valueLabel(percent)
                            // 蓝本 aria-valuemin / aria-valuemax 取 minRatio / maxRatio，不是 0..100。
                            progressBarRangeInfo =
                                ProgressBarRangeInfo(
                                    percent.toFloat(),
                                    (minRatio * PERCENT)..(maxRatio * PERCENT),
                                    0,
                                )
                        },
                contentAlignment = Alignment.Center,
            ) {
                // 蓝本 inset-y-0：竖线由测量趟的 Constraints.fixed 撑到较高一栏的满高。
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .width(style.dividerWidth)
                            .background(if (dragging) style.activeColor else style.dividerColor),
                )
            }
        },
        modifier =
            modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidth = it.width.toFloat() },
    ) { measurables, constraints ->
        check(measurables.size == PANE_COUNT) { "SplitPane 布局应恰好包含左栏、右栏、分隔条三个直接子项" }
        val (leftMeasurable, rightMeasurable, separatorMeasurable) = measurables
        val totalWidth = constraints.maxWidth
        check(totalWidth != Constraints.Infinity) {
            "SplitPane 需要有界宽度才能按比例分栏（蓝本 flex w-full 同样依赖确定宽度），请在限宽容器内使用"
        }
        val dividerWidthPx = style.hitAreaWidth.roundToPx()
        // 左栏视觉宽度 = 比例 × 总宽（蓝本 style.width = current*100%），右栏吃剩余宽度。
        val leftWidth =
            (totalWidth * current).roundToInt().coerceAtMost(totalWidth - dividerWidthPx).coerceAtLeast(0)
        val rightWidth = (totalWidth - leftWidth - dividerWidthPx).coerceAtLeast(0)
        // 第一趟：两栏各按最终视觉宽度测量（宽度为有界 max，内容可自适应更小），高度约束原样传；
        // 这一趟不查 intrinsic，因此 LazyColumn / DiffView 等 SubcomposeLayout 子内容也能安全参与。
        val leftPlaceable =
            leftMeasurable.measure(Constraints(maxWidth = leftWidth, maxHeight = constraints.maxHeight))
        val rightPlaceable =
            rightMeasurable.measure(Constraints(maxWidth = rightWidth, maxHeight = constraints.maxHeight))
        // 第二趟：分隔条高度 = 较高一栏（蓝本 inset-y-0），宽度固定为热区宽。
        val paneHeight = maxOf(leftPlaceable.height, rightPlaceable.height)
        val separatorPlaceable = separatorMeasurable.measure(Constraints.fixed(dividerWidthPx, paneHeight))
        layout(totalWidth, paneHeight) {
            leftPlaceable.placeRelative(0, 0)
            separatorPlaceable.placeRelative(leftWidth, 0)
            rightPlaceable.placeRelative(leftWidth + dividerWidthPx, 0)
        }
    }
}

/** 键盘处理：只消费方向键与 Home/End，其余交还焦点链。 */
@Suppress("ReturnCount")
private fun handleSplitPaneKey(
    event: KeyEvent,
    current: Float,
    minRatio: Float,
    maxRatio: Float,
    commit: (Float) -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    when (event.key) {
        Key.DirectionLeft -> commit(current - KEY_STEP)
        Key.DirectionRight -> commit(current + KEY_STEP)
        Key.MoveHome -> commit(minRatio)
        Key.MoveEnd -> commit(maxRatio)
        else -> return false
    }
    return true
}
