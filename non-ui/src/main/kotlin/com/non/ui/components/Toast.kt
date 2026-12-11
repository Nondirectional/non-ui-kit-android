package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconAlertTriangle
import com.non.ui.icons.IconCheck
import com.non.ui.icons.IconInfo
import com.non.ui.icons.IconX
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 蓝本 ToastProvider.tsx:5 的四级语义；error/warning=alert，success/info=status。 */
enum class ToastLevel { Error, Success, Info, Warning }

/**
 * 蓝本 KIND_META（ToastProvider.tsx:30-35）的样式产物：
 * [borderColor]/[iconTint]/[icon] 同语义色（info 用中性 fgSubtle），
 * [liveRegion] = alert → Assertive、status → Polite，[container]/[content] 为统一 surface/fg。
 */
data class ToastStyle(
    val borderColor: Color,
    val iconTint: Color,
    val icon: ImageVector,
    val liveRegion: LiveRegionMode,
    val container: Color,
    val content: Color,
    val shape: Shape,
    val textStyle: TextStyle,
)

/** 有四级语义变体，按 R8 约定样式对象对外公开；纯函数供颜色/liveRegion 守卫断言。 */
object ToastStyles {
    fun resolve(
        level: ToastLevel,
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): ToastStyle {
        val meta = toastMetaOf(level, colors)
        return ToastStyle(
            borderColor = meta.border,
            iconTint = meta.iconTint,
            icon = meta.icon,
            liveRegion = meta.liveRegion,
            container = colors.surface.toComposeColor(),
            content = colors.fg.toComposeColor(),
            shape = RoundedCornerShape(radius.md.dp),
            textStyle = typography.sans.copy(fontSize = TEXT_SIZE),
        )
    }
}

/** 四级共用的容器/字色/圆角/字号只写一次，变体只提供语义色、图标与播报档位。 */
private data class ToastMeta(
    val border: Color,
    val iconTint: Color,
    val icon: ImageVector,
    val liveRegion: LiveRegionMode,
)

/** 蓝本 KIND_META 的 Compose 等价：alert → Assertive，status → Polite，info 走中性色。 */
private fun toastMetaOf(
    level: ToastLevel,
    colors: NonColors,
): ToastMeta =
    when (level) {
        ToastLevel.Error ->
            ToastMeta(
                colors.danger.toComposeColor(),
                colors.danger.toComposeColor(),
                IconX,
                LiveRegionMode.Assertive,
            )
        ToastLevel.Success ->
            ToastMeta(
                colors.success.toComposeColor(),
                colors.success.toComposeColor(),
                IconCheck,
                LiveRegionMode.Polite,
            )
        ToastLevel.Info ->
            ToastMeta(
                colors.fgSubtle.toComposeColor(),
                colors.fgSubtle.toComposeColor(),
                IconInfo,
                LiveRegionMode.Polite,
            )
        ToastLevel.Warning ->
            ToastMeta(
                colors.warning.toComposeColor(),
                colors.warning.toComposeColor(),
                IconAlertTriangle,
                LiveRegionMode.Assertive,
            )
    }

/**
 * 文案可覆盖（R5）：api 的四级方法在不传 message 时取这里的默认值，
 * [dismiss] 是点击关闭的无障碍名。默认中文在组件内，宿主可整份替换。
 */
data class ToastLabels(
    val error: String = "操作失败，请稍后重试",
    val success: String = "操作成功",
    val info: String = "提示",
    val warning: String = "请注意",
    val dismiss: String = "关闭提示",
) {
    companion object {
        val Default = ToastLabels()
    }
}

internal const val TOAST_CONTAINER_TAG = "non-toast-container"

internal fun toastTag(id: Int): String = "non-toast-$id"

/** 蓝本 TOAST_MS = 3500（ToastProvider.tsx:20）。 */
private const val TOAST_DELAY_MS = 3_500L

/** 蓝本 px-4 py-2.5 / gap-2 / top-4 / border。 */
private val TOAST_PADDING_H = 16.dp
private val TOAST_PADDING_V = 10.dp
private val CONTENT_GAP = 8.dp
private val TOP_PADDING = 16.dp
private val SIDE_PADDING = 16.dp
private val BORDER_WIDTH = 1.dp
private val TEXT_SIZE = 14.sp

/**
 * 挂应用根部的轻量 Toast 宿主：固定顶部居中堆叠，z 序由宿主保证高于普通内容。
 *
 * 不用 SnackbarHostState：它单条排队且 Short=4000ms，与蓝本「每条独立计时 + 3.5s +
 * 多条堆叠」冲突（父任务已裁决不复议）。每条 push 各起一个 delay(3500) 协程，
 * 点击条目立即取消自己的计时并移除，宿主卸载时统一清理。
 *
 * 用法：
 * ```
 * NonToastHost {
 *     val toast = rememberToast()
 *     Button("保存") { toast.success("草稿已保存") }
 * }
 * ```
 */
@Composable
fun NonToastHost(
    modifier: Modifier = Modifier,
    labels: ToastLabels = ToastLabels.Default,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(scope, labels) { ToastController(scope) }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    CompositionLocalProvider(
        LocalToastController provides controller,
        LocalToastLabels provides labels,
    ) {
        content()
        Box(
            modifier = modifier.fillMaxSize().padding(top = TOP_PADDING, start = SIDE_PADDING, end = SIDE_PADDING),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(CONTENT_GAP),
                modifier = Modifier.testTag(TOAST_CONTAINER_TAG),
            ) {
                controller.items.forEach { item ->
                    // 直接渲染（初版不做入场/出场动画）：Robolectric 的 mainClock 冻结下
                    // AnimatedVisibility 的可见性状态会让新条目在语义树里不可见，
                    // 与蓝本「点击立即关闭、到点立即消失」的即时性冲突，见测试 autoDismissesAfter3500ms。
                    ToastRow(item, labels.dismiss, controller)
                }
            }
        }
    }
}

/** 单条 Toast：描边/图标色/图标/liveRegion 全部取四级查表产物，不在渲染处另写分支。 */
@Composable
private fun ToastRow(
    item: ToastItem,
    dismissLabel: String,
    controller: ToastController,
) {
    val style =
        ToastStyles.resolve(item.level, LocalNonColors.current, LocalNonRadius.current, LocalNonTypography.current)
    Row(
        modifier =
            Modifier
                .clip(style.shape)
                .border(BORDER_WIDTH, style.borderColor, style.shape)
                .background(style.container)
                .clickable(
                    role = Role.Button,
                    onClickLabel = dismissLabel,
                    onClick = { controller.dismiss(item.id) },
                ).padding(horizontal = TOAST_PADDING_H, vertical = TOAST_PADDING_V)
                .semantics {
                    // 只挂 liveRegion：消息文本由子 Text 承担；contentDescription 写在这里会盖掉
                    // 文本，Assertive 播报就只剩「关闭提示」。关闭提示走 clickable 的 onClickLabel。
                    liveRegion = style.liveRegion
                }.testTag(toastTag(item.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = style.icon, contentDescription = null, tint = style.iconTint)
        Spacer(Modifier.width(CONTENT_GAP))
        Text(text = item.message, style = style.textStyle, color = style.content)
    }
}

/** 稳定引用：四级方法与蓝本 useToast() 一一对应。 */
class ToastApi internal constructor(
    private val controller: ToastController,
    private val labels: ToastLabels,
) {
    fun error(message: String = labels.error) = controller.push(ToastLevel.Error, message)

    fun success(message: String = labels.success) = controller.push(ToastLevel.Success, message)

    fun info(message: String = labels.info) = controller.push(ToastLevel.Info, message)

    fun warning(message: String = labels.warning) = controller.push(ToastLevel.Warning, message)
}

/** 在 [NonToastHost] 的子树内取得 toast API；宿主外调用直接抛错。 */
@Composable
fun rememberToast(): ToastApi {
    val controller =
        requireNotNull(LocalToastController.current) {
            "rememberToast() 必须在 NonToastHost 内调用"
        }
    val labels = LocalToastLabels.current
    return remember(controller, labels) { ToastApi(controller, labels) }
}

internal val LocalToastController = staticCompositionLocalOf<ToastController?> { null }
internal val LocalToastLabels = staticCompositionLocalOf { ToastLabels.Default }

/** 单条 Toast 的状态：id 单调递增，避免同文案两条互相顶替。 */
internal data class ToastItem(
    val id: Int,
    val level: ToastLevel,
    val message: String,
)

/** 每条独立持有一个 delay 协程；点击/卸载只取消自己那一条。 */
internal class ToastController(
    private val scope: CoroutineScope,
) {
    private var nextId = 0
    private val timers = mutableMapOf<Int, Job>()

    var items by mutableStateOf<List<ToastItem>>(emptyList())
        private set

    fun push(
        level: ToastLevel,
        message: String,
    ) {
        val id = nextId++
        items = items + ToastItem(id, level, message)
        timers[id] =
            scope.launch {
                delay(TOAST_DELAY_MS)
                dismiss(id)
            }
    }

    fun dismiss(id: Int) {
        timers.remove(id)?.cancel()
        items = items.filterNot { it.id == id }
    }

    fun dispose() {
        timers.values.forEach { it.cancel() }
        timers.clear()
        items = emptyList()
    }
}
