package com.non.ui.internal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.toComposeColor

private const val POPUP_SIDE_OFFSET_PX = 4
private const val COMPACT_WIDTH_BREAKPOINT_DP = 600
private const val BORDER_WIDTH_DP = 1
private const val POPUP_ELEVATION_DP = 8

private val popupElevation = POPUP_ELEVATION_DP.dp
private val popupPadding = 16.dp

/**
 * 计算弹层相对锚点的位置（纯函数，可 JVM 直测）。
 *
 * 契约对齐蓝本 Radix Popover `side=bottom align=start` + `sideOffset={4}`：
 * ① 默认锚点正下方、左缘对齐；② 下方放不下翻到上方；③ 右缘溢出则右缘对齐锚点右缘；
 * ④ 左侧溢出收拢到窗口内；⑤ 极端小窗口把 x/y 钳制进窗口。
 *
 * 三参版本是 PRD 规定的稳定入口，间距固定 4px（1x 密度下即 4dp）；带 [gapPx] 的重载
 * 供真实 Popup 传入 `4.dp.roundToPx()`，避免高密度屏把 4dp 写成 4px。
 */
internal fun calculatePopupPosition(
    anchor: IntRect,
    windowSize: IntSize,
    popupSize: IntSize,
): IntOffset = calculatePopupPosition(anchor, windowSize, popupSize, POPUP_SIDE_OFFSET_PX)

/** 同上，但间距由调用方按当前密度换算后传入。 */
internal fun calculatePopupPosition(
    anchor: IntRect,
    windowSize: IntSize,
    popupSize: IntSize,
    gapPx: Int,
): IntOffset {
    val maxX = (windowSize.width - popupSize.width).coerceAtLeast(0)
    val maxY = (windowSize.height - popupSize.height).coerceAtLeast(0)

    var x = anchor.left
    var y = anchor.bottom + gapPx
    if (y + popupSize.height > windowSize.height) {
        val above = anchor.top - gapPx - popupSize.height
        y = if (above >= 0) above else windowSize.height - popupSize.height
    }
    y = y.coerceIn(0, maxY)

    if (x + popupSize.width > windowSize.width) x = anchor.right - popupSize.width
    if (x < 0) x = 0
    x = x.coerceIn(0, maxX)

    return IntOffset(x, y)
}

/**
 * 四个弹层组件（AppDialog / Select / MultiSelect / DatePicker 系）唯一的弹层骨架。
 *
 * 视觉（surface 底 + border 描边 + radius.md 圆角 + overlay 阴影）只在本文件读
 * LocalNonColors / LocalNonRadius，改弹层外观只改这里，防止各消费组件漂移；
 * 对应蓝本 `POPOVER_SURFACE_CLASS`（select-search.tsx:20-23）的单一来源动机。
 *
 * 尺寸分支：显式 [useSheet] 优先；为 null 时**按 BoxWithConstraints 的 maxWidth < 600dp 判断**。
 * 选它的原因：material3-window-size-class 1.4.0 只公开 `WindowWidthSizeClass` /
 * `calculateFromSize`，没有 PRD 设想的 `LocalWindowWidthSizeClass` CompositionLocal
 * （已核对该版本 sources.jar）；退而求其次用 BoxWithConstraints 直接读窗口宽度，
 * 不要求宿主 Activity 提供 WindowSizeClass。600dp 就是 M3 Compact/Medium 分界。
 * 蓝本 <768px 用同一分界把弹层强制贴底（tokens.css:134-155）。
 *
 * 外点 / Back 关闭分别交给 Popup 与 ModalBottomSheet 的 `onDismissRequest`，不重复实现。
 * [animate]=false 只跳过 popup 路径的 fadeIn；sheet 自带动画不叠加。
 */
@Composable
internal fun NonPopup(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    useSheet: Boolean? = null,
    animate: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useSheet != null) {
        NonPopupResolved(useSheet, onDismissRequest, modifier, animate, content)
    } else {
        BoxWithConstraints {
            NonPopupResolved(
                maxWidth < COMPACT_WIDTH_BREAKPOINT_DP.dp,
                onDismissRequest,
                modifier,
                animate,
                content,
            )
        }
    }
}

/** 两条路径共享的最终渲染：分支决策只在外层做一次，这里只按布尔值选容器。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NonPopupResolved(
    useSheet: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    animate: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useSheet) {
        NonBottomSheet(onDismissRequest, modifier, content)
    } else {
        NonAnchoredPopup(onDismissRequest, modifier, animate, content)
    }
}

/** 小屏路径：M3 ModalBottomSheet 贴底，scrim 用 overlay token，状态跳过半展开。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NonBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalNonColors.current
    val radius = LocalNonRadius.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(radius.md.dp),
        containerColor = colors.surface.toComposeColor(),
        contentColor = colors.fg.toComposeColor(),
        tonalElevation = 0.dp,
        scrimColor = colors.overlay.toComposeColor(),
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(popupSurfaceModifier()),
        ) {
            Column(modifier = Modifier.padding(popupPadding)) {
                content()
            }
        }
    }
}

/** 宽屏路径：foundation Popup + 自定义定位 Provider + 可选的 fadeIn 进场。 */
@Composable
private fun NonAnchoredPopup(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    animate: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val gapPx = with(LocalDensity.current) { POPUP_SIDE_OFFSET_PX.dp.roundToPx() }
    val positionProvider =
        remember(gapPx) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset = calculatePopupPosition(anchorBounds, windowSize, popupContentSize, gapPx)
            }
        }
    val popupContent: @Composable () -> Unit = {
        Column(
            modifier =
                modifier
                    .wrapContentSize()
                    .then(popupSurfaceModifier())
                    .padding(popupPadding),
        ) {
            content()
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties =
            PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
    ) {
        if (animate) {
            val visibility = remember { MutableTransitionState(false) }
            LaunchedEffect(Unit) { visibility.targetState = true }
            AnimatedVisibility(visibleState = visibility, enter = fadeIn(), exit = fadeOut()) {
                popupContent()
            }
        } else {
            popupContent()
        }
    }
}

/** 弹层表面唯一取色/取形处：surface + border + radius.md + overlay 阴影，零颜色字面量。 */
@Composable
private fun popupSurfaceModifier(): Modifier {
    val colors = LocalNonColors.current
    val shape = RoundedCornerShape(LocalNonRadius.current.md.dp)
    return Modifier
        .shadow(
            elevation = popupElevation,
            shape = shape,
            ambientColor = colors.overlay.toComposeColor(),
            spotColor = colors.overlay.toComposeColor(),
        ).background(colors.surface.toComposeColor(), shape)
        .border(BORDER_WIDTH_DP.dp, colors.border.toComposeColor(), shape)
}
