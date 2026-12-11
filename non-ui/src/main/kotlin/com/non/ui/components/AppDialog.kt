package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.non.ui.icons.IconX
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/** 蓝本 Dialog.tsx:12 的四档宽度；D-3 决定全部走居中面板，无 bottom sheet 分支。 */
enum class DialogWidth { Sm, Md, Lg, Xl }

/**
 * 对话框样式产物（蓝本 Dialog.tsx:44-48 的 overlay / panel / 标题类串）：
 * [scrim] = bg-overlay、[container] = bg-surface、[content] = text-fg、
 * [shape] = rounded-lg、[titleStyle] = text-base font-semibold、[bodyStyle] = text-sm。
 */
internal data class AppDialogStyle(
    val scrim: Color,
    val container: Color,
    val content: Color,
    val shape: Shape,
    val titleStyle: TextStyle,
    val bodyStyle: TextStyle,
)

/** 无视觉变体（宽度档只是尺寸参数，不进样式表），按 R8 约定 internal；纯函数供 dp 守卫断言。 */
internal object AppDialogStyles {
    fun resolve(
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): AppDialogStyle =
        AppDialogStyle(
            scrim = colors.overlay.toComposeColor(),
            container = colors.surface.toComposeColor(),
            content = colors.fg.toComposeColor(),
            shape = RoundedCornerShape(radius.lg.dp),
            titleStyle = typography.sans.copy(fontSize = TITLE_SIZE, fontWeight = FontWeight.SemiBold),
            bodyStyle = typography.sans.copy(fontSize = BODY_SIZE),
        )
}

/**
 * 四档宽度单一来源（D-3）：sm/md/lg = min(档位上限, 屏宽 − 32dp)，
 * xl = min(0.8 × 屏宽, 1440dp)。宽度由渲染处的 BoxWithConstraints 注入真实屏宽，
 * 因此窄屏钳制与 xl 的 0.8 分支都在这一个函数里，测试可纯 JVM 断言边界值。
 */
internal fun dialogWidthFor(
    width: DialogWidth,
    screenWidth: Dp,
): Dp =
    when (width) {
        DialogWidth.Sm -> minOf(WIDTH_SM, screenWidth - SCREEN_MARGIN)
        DialogWidth.Md -> minOf(WIDTH_MD, screenWidth - SCREEN_MARGIN)
        DialogWidth.Lg -> minOf(WIDTH_LG, screenWidth - SCREEN_MARGIN)
        DialogWidth.Xl -> minOf(screenWidth * XL_RATIO, WIDTH_XL_CAP)
    }.coerceAtLeast(0.dp)

/** 文案可覆盖（R5）：默认中文在组件内，宿主可用自己的 stringResource 结果替换。 */
data class AppDialogLabels(
    val close: String = "关闭",
) {
    companion object {
        val Default = AppDialogLabels()
    }
}

/** 测试通过这两个 tag 实测面板/遮罩的渲染尺寸与层级（与 JsonView/Disclosure 同范式）。 */
internal const val APP_DIALOG_PANEL_TAG = "non-app-dialog-panel"
internal const val APP_DIALOG_SCRIM_TAG = "non-app-dialog-scrim"
internal const val APP_DIALOG_FOOTER_TAG = "non-app-dialog-footer"

private val WIDTH_SM = 384.dp
private val WIDTH_MD = 448.dp
private val WIDTH_LG = 512.dp
private val WIDTH_XL_CAP = 1440.dp
private const val XL_RATIO = 0.8f
private val SCREEN_MARGIN = 32.dp

/** 蓝本 max-h-[calc(100vh-4rem)]：上下各留 2rem。 */
private val HEIGHT_MARGIN = 64.dp

/** 蓝本 p-6 / mt-4 / mt-6 / gap-2。 */
private val PANEL_PADDING = 24.dp
private val BODY_SPACING = 16.dp
private val FOOTER_SPACING = 24.dp
private val FOOTER_GAP = 8.dp
private val TITLE_SIZE = 16.sp
private val BODY_SIZE = 14.sp

/**
 * 全站统一对话框壳（蓝本 Dialog.tsx:46-86）：自绘 scrim + 居中面板 + 标题行右上关闭钮。
 *
 * D-3 已拍板不做 `ModalBottomSheet` 分支：Android 宿主恒为手机，蓝本的 `max-md:` 贴底
 * sheet 是桌面优先下的兜底，迁过来会让全站对话框都变成 sheet。四档宽度全部生效，
 * 高度上限之外的正文在面板内部滚动，不随面板长出屏幕。
 *
 * 关闭路径有三条：右上关闭钮、系统返回键（BasicAlertDialog 的 onDismissRequest）、
 * Esc / 硬件 Back 键（面板 onPreviewKeyEvent 先消费，避免与 DialogWrapper 重复回调）。
 * 三条都只通知宿主 `onOpenChange(false)`，开合状态始终由调用方持有。
 *
 * @param open false 时整棵子树不进入组合，不渲染任何内容。
 * @param title 对话框标题（Text 语义节点，读屏可直接聚焦）。
 * @param content 主体内容，可长可短；超出高度上限时在面板内滚动。
 * @param footer 底部按钮区；null 时整块不渲染（表单提交语义由调用方自带）。
 * @param width 面板宽度档，默认 [DialogWidth.Md]（蓝本 width='md'）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList") // 蓝本 props 全量对齐（含 modifier/labels），入口不拆分
@Composable
fun AppDialog(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    title: String,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
    width: DialogWidth = DialogWidth.Md,
    labels: AppDialogLabels = AppDialogLabels.Default,
) {
    if (!open) return
    val style = AppDialogStyles.resolve(LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)
    AppDialogPanel(
        onDismiss = { onOpenChange(false) },
        style = style,
        width = width,
        modifier = modifier,
    ) {
        DialogHeader(title = title, style = style, labels = labels, onClose = { onOpenChange(false) })
        Column(modifier = Modifier.padding(top = BODY_SPACING)) {
            content()
        }
        if (footer != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = FOOTER_SPACING).testTag(APP_DIALOG_FOOTER_TAG),
                horizontalArrangement = Arrangement.spacedBy(FOOTER_GAP, Alignment.End),
            ) {
                footer()
            }
        }
    }
}

/** Esc / 硬件 Back 的 key 处理器：命中即回调关闭（AppDialog 的第三条关闭路径）。 */
private fun handleDismissKeys(onDismiss: () -> Unit): (androidx.compose.ui.input.key.KeyEvent) -> Boolean =
    { event ->
        if (event.type == KeyEventType.KeyDown && (event.key == Key.Escape || event.key == Key.Back)) {
            onDismiss()
            true
        } else {
            false
        }
    }

/** 面板骨架：scrim 满屏 + 居中宽度/高度受控的容器，把 AppDialog 的主体压到阈值内。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDialogPanel(
    onDismiss: () -> Unit,
    style: AppDialogStyle,
    width: DialogWidth,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(style.scrim).testTag(APP_DIALOG_SCRIM_TAG),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    modifier
                        .width(dialogWidthFor(width, maxWidth))
                        .heightIn(max = (maxHeight - HEIGHT_MARGIN).coerceAtLeast(0.dp))
                        .clip(style.shape)
                        .background(style.container)
                        // tag 挂在 padding 之前：getUnclippedBoundsInRoot 读到的是内容边界，
                        // 挂在 padding 之后会少算左右各 24dp，宽度断言会假红。
                        .testTag(APP_DIALOG_PANEL_TAG)
                        .padding(PANEL_PADDING)
                        .focusable()
                        .onPreviewKeyEvent(handleDismissKeys(onDismiss)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                ) {
                    content()
                }
            }
        }
    }
}

/** 标题行：左标题 + 右上关闭钮（蓝本 Dialog.tsx:59-72）。 */
@Composable
private fun DialogHeader(
    title: String,
    style: AppDialogStyle,
    labels: AppDialogLabels,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = style.titleStyle,
            color = style.content,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            icon = IconX,
            contentDescription = labels.close,
            onClick = onClose,
            size = IconButtonSize.Sm,
        )
    }
}
