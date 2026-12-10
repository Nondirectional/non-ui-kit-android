package com.non.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本 disabled:opacity-50（Switch.tsx:12）。 */
private const val DISABLED_ALPHA = 0.5f

/** 未选/已选的无障碍状态文案，承接蓝本 aria-checked / data-state。 */
private const val CHECKED_STATE = "已开启"
private const val UNCHECKED_STATE = "已关闭"

/**
 * Switch 的查表样式产物：颜色全部对应蓝本 Switch.tsx:12 的类串片段。
 *
 * 蓝本 36×20 轨道 / 16px 滑块是 Web 尺寸；M3 1.4.0 的 Switch 由内部 token 固定为
 * 52×32dp（SwitchTokens.TrackWidth × SwitchTokens.TrackHeight，均 private），外部无法覆写。
 * 尺寸契约改由「实测渲染值」断言锁定，见 SwitchTest.trackAndThumbSizesInDp 的平台适配说明
 * （若该断言红：先更新 D-8 再改断言）；样式表只保留真实被渲染消费的字段。
 */
internal data class SwitchStyle(
    val checkedTrack: Color,
    val uncheckedTrack: Color,
    val checkedThumb: Color,
    val uncheckedThumb: Color,
    val checkedBorder: Color,
    val uncheckedBorder: Color,
    val icon: Color,
    val disabledAlpha: Float,
)

/** Switch 无视觉变体（蓝本只有一条 TRACK_CLASS），样式表 internal。 */
internal object SwitchStyles {
    /** 纯函数、非 @Composable：颜色只来自 [colors]，明暗分支交给 NonTheme。 */
    fun resolve(colors: NonColors): SwitchStyle =
        SwitchStyle(
            checkedTrack = colors.accent.toComposeColor(),
            uncheckedTrack = colors.surfaceHover.toComposeColor(),
            checkedThumb = colors.fg.toComposeColor(),
            uncheckedThumb = colors.fg.toComposeColor(),
            checkedBorder = colors.accent.toComposeColor(),
            uncheckedBorder = colors.borderStrong.toComposeColor(),
            icon = colors.accentFg.toComposeColor(),
            disabledAlpha = DISABLED_ALPHA,
        )
}

/**
 * Switch 的样式解析 hook（组件内部唯一取色入口）：从 LocalNonColors 读令牌后查表。
 * 测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberSwitchStyle(): SwitchStyle = SwitchStyles.resolve(LocalNonColors.current)

/**
 * 设置项开关（Radix Switch 薄封装的 Compose 对应，Switch.tsx:7-21）。
 *
 * 受控切换：`checked` 由调用方持有，点击只回调目标值；disabled 不派发且 alpha 0.5。
 * 走 M3 Switch 基座，但 [SwitchDefaults.colors] 的每一个槽位都显式换成 NonColors 令牌，
 * 组件内没有任何明暗分支。焦点环复用 D-1 的 NonFocusable（键盘焦点才显示）。
 * M3 的 `toggleable` 已自带 Role.Switch，这里不再重复声明 role。
 *
 * 有意保留：下方 `stateDescription`（已开启/已关闭）与 M3 `toggleable` 自带的
 * ToggleableState 语义可能被读屏重复播报；业务文案仍保留（既有用例锁定它），
 * 真机播报顺序列已知盲区（勿擅自删）。
 *
 * @param checked 当前是否开启。
 * @param onCheckedChange 点击后希望切换到的目标值（false/true）。
 * @param modifier 外部布局修饰符（蓝本 className 的等价物）。
 * @param enabled 可用性；false 时不可交互且半透明。
 * @param contentDescription 无障碍名称，对应蓝本透传到根 button 的 aria-label。
 */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val style = rememberSwitchStyle()
    val focusState = rememberNonFocusState()
    val label = contentDescription

    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier =
            modifier
                .alpha(if (enabled) 1f else style.disabledAlpha)
                .nonFocusTracking(focusState)
                .nonFocusRing(focusState, CircleShape)
                .semantics {
                    if (label != null) this.contentDescription = label
                    stateDescription = if (checked) CHECKED_STATE else UNCHECKED_STATE
                },
        enabled = enabled,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = style.checkedThumb,
                checkedTrackColor = style.checkedTrack,
                checkedBorderColor = style.checkedBorder,
                checkedIconColor = style.icon,
                uncheckedThumbColor = style.uncheckedThumb,
                uncheckedTrackColor = style.uncheckedTrack,
                uncheckedBorderColor = style.uncheckedBorder,
                uncheckedIconColor = style.icon,
                disabledCheckedThumbColor = style.checkedThumb,
                disabledCheckedTrackColor = style.checkedTrack,
                disabledCheckedBorderColor = style.checkedBorder,
                disabledCheckedIconColor = style.icon,
                disabledUncheckedThumbColor = style.uncheckedThumb,
                disabledUncheckedTrackColor = style.uncheckedTrack,
                disabledUncheckedBorderColor = style.uncheckedBorder,
                disabledUncheckedIconColor = style.icon,
            ),
    )
}
