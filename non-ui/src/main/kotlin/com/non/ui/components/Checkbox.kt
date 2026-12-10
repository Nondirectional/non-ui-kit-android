package com.non.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本 `checked: boolean | 'indeterminate'` 的三态表达；null 按 PRD 必锁契约等同半选。 */
enum class TriState { Checked, Unchecked, Indeterminate }

/** 蓝本 disabled:opacity-50（Checkbox.tsx:13）。 */
private const val DISABLED_ALPHA = 0.5f

/** 蓝本 rounded-[4px]：焦点环的圆角，是样式表里唯一真实消费的尺寸字段。 */
private val CHECKBOX_RADIUS = 4.dp

/** 三态文案，承接蓝本 aria-checked="mixed" / data-state。 */
private const val CHECKED_STATE = "已选"
private const val UNCHECKED_STATE = "未选"
private const val INDETERMINATE_STATE = "半选"

/**
 * Checkbox 的查表样式产物（蓝本 Checkbox.tsx:14-15）：
 * [checkedBox] = data-[state=checked]:bg-accent、[border] = border-border-strong、
 * [checkmark] = text-accent-fg；[cornerRadius] 只用于焦点环。
 *
 * 蓝本 16dp 方块 / 1dp 边框 / 8×2dp 半选横线由 M3 1.4.0 内部 token 固定
 * （实测 bounds 24dp = CheckboxKt.CheckboxSize 20dp + CheckboxDefaultPadding 2×2dp），
 * 外部无法覆写；尺寸契约改由 CheckboxTest.boxSizeAndRadiusInDp 的实测渲染值锁定。
 * 蓝本 `bg-surface` 未选底色在 M3 CheckboxDefaults.colors 里没有对应槽位，故不设死字段。
 */
internal data class CheckboxStyle(
    val checkedBox: Color,
    val border: Color,
    val checkmark: Color,
    val disabledAlpha: Float,
    val cornerRadius: Dp,
)

/** Checkbox 无视觉变体（三态是状态不是变体），样式表 internal。 */
internal object CheckboxStyles {
    /** 纯函数、非 @Composable，供样式完整性守卫断言「全组合颜色 ∈ NonColors」。 */
    fun resolve(colors: NonColors): CheckboxStyle =
        CheckboxStyle(
            checkedBox = colors.accent.toComposeColor(),
            border = colors.borderStrong.toComposeColor(),
            checkmark = colors.accentFg.toComposeColor(),
            disabledAlpha = DISABLED_ALPHA,
            cornerRadius = CHECKBOX_RADIUS,
        )
}

/**
 * Checkbox 的样式解析 hook（组件内部唯一取色入口）：从 LocalNonColors 读令牌后查表。
 * 测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberCheckboxStyle(): CheckboxStyle = CheckboxStyles.resolve(LocalNonColors.current)

/**
 * 表单复选框（Radix Checkbox 的 Compose 对应，Checkbox.tsx:18-39）。
 *
 * 语义是「填完表单统一提交的是/否选择」，与立即生效的 [Switch] 区分；label 由消费方
 * 用 Row/Text 组合（本件只画方块，同蓝本）。checked=null 与 [TriState.Indeterminate]
 * 都渲染半选横线；点击未选/半选回传 true，已选回传 false（翻转语义）。
 *
 * 走 M3 TriStateCheckbox 基座，[CheckboxDefaults.colors] 的六个槽位全量换成 NonColors；
 * 焦点环复用 D-1 的 NonFocusable。
 *
 * 有意保留：下方 `stateDescription`（已选/未选/半选）与 M3 自带的 ToggleableState 语义
 * 可能被读屏重复播报；业务文案仍保留（既有用例锁定它），真机播报顺序列已知盲区（勿擅自删）。
 *
 * @param checked 三态；传 null 表示半选。
 * @param onCheckedChange 点击后希望回写的布尔值。
 * @param modifier 外部布局修饰符（蓝本 className 的等价物）。
 * @param enabled 可用性；false 时不派发且半透明。
 * @param contentDescription 无障碍名称，对应蓝本透传的 aria-label。
 */
@Composable
fun Checkbox(
    checked: TriState? = TriState.Unchecked,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val style = rememberCheckboxStyle()
    val focusState = rememberNonFocusState()
    val label = contentDescription
    val state =
        when (checked) {
            TriState.Checked -> ToggleableState.On
            TriState.Unchecked -> ToggleableState.Off
            TriState.Indeterminate, null -> ToggleableState.Indeterminate
        }
    val target = if (checked == TriState.Checked) false else true
    val stateText =
        when (state) {
            ToggleableState.On -> CHECKED_STATE
            ToggleableState.Off -> UNCHECKED_STATE
            ToggleableState.Indeterminate -> INDETERMINATE_STATE
        }

    TriStateCheckbox(
        state = state,
        onClick = { onCheckedChange(target) },
        modifier =
            modifier
                .alpha(if (enabled) 1f else style.disabledAlpha)
                .nonFocusTracking(focusState)
                .nonFocusRing(focusState, RoundedCornerShape(style.cornerRadius))
                .semantics {
                    if (label != null) this.contentDescription = label
                    stateDescription = stateText
                },
        enabled = enabled,
        colors =
            CheckboxDefaults.colors(
                checkedColor = style.checkedBox,
                uncheckedColor = style.border,
                checkmarkColor = style.checkmark,
                disabledCheckedColor = style.checkedBox,
                disabledUncheckedColor = style.border,
                disabledIndeterminateColor = style.checkedBox,
            ),
    )
}
