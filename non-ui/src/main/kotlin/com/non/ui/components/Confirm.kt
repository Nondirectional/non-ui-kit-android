package com.non.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.non.ui.internal.LabelsZh
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import kotlinx.coroutines.CompletableDeferred

/**
 * 蓝本 ConfirmProvider.tsx:8-14 的确认请求：文案可逐次覆盖 [ConfirmLabels]，
 * [danger] 时确认按钮切 danger-solid（不可逆 / 删除类操作）。
 */
data class ConfirmRequest(
    val title: String,
    val description: String? = null,
    val confirmText: String? = null,
    val cancelText: String? = null,
    val danger: Boolean = false,
)

/** 默认中文走跨组件 LabelsZh；宿主需换语言时替换整份 labels。 */
data class ConfirmLabels(
    val confirm: String = LabelsZh.CONFIRM,
    val cancel: String = LabelsZh.CANCEL,
) {
    companion object {
        val Default = ConfirmLabels()
    }
}

/**
 * 确认框的说明文字样式（蓝本 `text-sm text-fg-muted`，ConfirmProvider.tsx:70）：
 * [content] = fg-muted、[textStyle] = text-sm。无视觉变体，按 R8 约定为 internal。
 */
internal data class ConfirmStyle(
    val content: Color,
    val textStyle: TextStyle,
)

/** 纯函数单一来源，供样式字段守卫断言；组件从 LocalNonColors 注入调色板。 */
internal object ConfirmStyles {
    fun resolve(
        colors: NonColors,
        typography: NonTypography = NonTypography(),
    ): ConfirmStyle =
        ConfirmStyle(
            content = colors.fgMuted.toComposeColor(),
            textStyle = typography.sans.copy(fontSize = DESCRIPTION_SIZE),
        )
}

/**
 * 测试观测用的语义标记：确认按钮当前是 primary 还是 danger-solid。
 * 自定义 key 不进无障碍播报，只让「danger=true → 红按钮」在 Robolectric 下能真断言
 * （与 NonFocusable.FocusRingApplied 同一范式）。
 */
internal val ConfirmButtonVariant = SemanticsPropertyKey<ButtonVariant>("NonConfirmButtonVariant")

internal const val CONFIRM_OK_TAG = "non-confirm-ok"
internal const val CONFIRM_CANCEL_TAG = "non-confirm-cancel"

/** 蓝本 text-sm = 14sp。 */
private val DESCRIPTION_SIZE = 14.sp

/**
 * 挂应用根部的确认弹窗宿主：把挂起式 confirm 通过 CompositionLocal 注入子树。
 *
 * 用法（宿主在自己的 rememberCoroutineScope 里 launch）：
 * ```
 * NonConfirmHost {
 *     val confirm = rememberConfirm()
 *     Button("删除") {
 *         scope.launch {
 *             if (!confirm.confirm(ConfirmRequest(title = "删除记录？", danger = true))) return@launch
 *             repository.delete(id)
 *         }
 *     }
 * }
 * ```
 *
 * 与蓝本 Context Provider 的差异仅为形态：Compose 无 Context，改用
 * `Host + rememberConfirm()`；Promise 换成 `CompletableDeferred<Boolean>`，
 * `await confirm()` 换成 `suspend fun confirm()`，调用侧「否即 return」结构不变。
 */
@Composable
fun NonConfirmHost(
    modifier: Modifier = Modifier,
    labels: ConfirmLabels = ConfirmLabels.Default,
    content: @Composable () -> Unit,
) {
    val controller = remember { ConfirmController() }
    val request = controller.request
    // 结算后由组合作用域统一清状态：confirm 的调用方与宿主各 await 同一个 deferred，
    // 清状态只发生一次，第二次 confirm 在清理前始终被挡住（不排队、不顶替）。
    LaunchedEffect(request) { controller.clearAfterSettlement() }
    DisposableEffect(controller) {
        onDispose { controller.settle(false) }
    }
    CompositionLocalProvider(LocalConfirmController provides controller) {
        content()
        if (request != null) {
            val style = ConfirmStyles.resolve(LocalNonColors.current, LocalNonTypography.current)
            AppDialog(
                open = true,
                onOpenChange = { open ->
                    if (!open) controller.settle(false)
                },
                title = request.title,
                content = {
                    if (request.description != null) {
                        Text(
                            text = request.description,
                            style = style.textStyle,
                            color = style.content,
                        )
                    }
                },
                modifier = modifier,
                width = DialogWidth.Sm,
                footer = {
                    Button(
                        text = request.cancelText ?: labels.cancel,
                        onClick = { controller.settle(false) },
                        modifier = Modifier.testTag(CONFIRM_CANCEL_TAG),
                    )
                    val variant = if (request.danger) ButtonVariant.DangerSolid else ButtonVariant.Primary
                    Button(
                        text = request.confirmText ?: labels.confirm,
                        onClick = { controller.settle(true) },
                        modifier =
                            Modifier
                                .testTag(CONFIRM_OK_TAG)
                                .semantics { this[ConfirmButtonVariant] = variant },
                        variant = variant,
                    )
                },
            )
        }
    }
}

/** 稳定引用：宿主不变时 repeat 调用返回同一个 API 对象。 */
class ConfirmApi internal constructor(
    private val controller: ConfirmController,
) {
    /**
     * 请求一次确认；已有弹窗未结算时**立刻**返回 false，既不排队也不顶替首个弹窗。
     */
    suspend fun confirm(request: ConfirmRequest): Boolean = controller.confirm(request)
}

/**
 * 在 [NonConfirmHost] 的子树内取得确认 API。宿主外调用直接抛错，避免静默失效。
 */
@Composable
fun rememberConfirm(): ConfirmApi {
    val controller =
        requireNotNull(LocalConfirmController.current) {
            "rememberConfirm() 必须在 NonConfirmHost 内调用"
        }
    return remember(controller) { ConfirmApi(controller) }
}

internal val LocalConfirmController = staticCompositionLocalOf<ConfirmController?> { null }

/**
 * 单个等待中的确认：状态用 MutableState 驱动弹窗渲染，结果用 CompletableDeferred 交给调用方。
 */
@Stable
internal class ConfirmController {
    var request by mutableStateOf<ConfirmRequest?>(null)
        private set

    private var deferred: CompletableDeferred<Boolean>? = null

    suspend fun confirm(request: ConfirmRequest): Boolean {
        // 先占坑再挂起：第二个调用进来时坑已被占，直接 false 返回。
        if (deferred != null) return false
        val pending = CompletableDeferred<Boolean>()
        deferred = pending
        this.request = request
        return pending.await()
    }

    fun settle(value: Boolean) {
        deferred?.complete(value)
    }

    /** 宿主侧等待结算并清状态；与调用方的 await 共享同一个 deferred。 */
    suspend fun clearAfterSettlement() {
        val pending = deferred ?: return
        pending.await()
        deferred = null
        request = null
    }
}
