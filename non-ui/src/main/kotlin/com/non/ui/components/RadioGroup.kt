package com.non.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.non.ui.internal.nonFocusRing
import com.non.ui.internal.nonFocusTracking
import com.non.ui.internal.rememberNonFocusState
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本默认 `flex flex-col gap-2`，横排由消费方覆盖。 */
enum class RadioGroupOrientation { Vertical, Horizontal }

/** 一个单选项：value 是回调给调用方的业务值，label 是可见文案与无障碍名。 */
data class RadioOption(
    val value: String,
    val label: String,
    val enabled: Boolean = true,
)

/** 蓝本 disabled:opacity-50（RadioGroup.tsx:33）。 */
private const val DISABLED_ALPHA = 0.5f

/** 蓝本 gap-2 = 8dp；圆圈/圆点尺寸由 M3 1.4.0 内部 token 固定，实测 bounds 24dp（见 D-8）。 */
private val ITEM_GAP = 8.dp

/** 蓝本选中/未选的无障碍文案（data-state → semantics 的 StateDescription）。 */
private const val SELECTED_STATE = "已选中"
private const val UNSELECTED_STATE = "未选中"

/** 选项圆圈节点标签：仅用于测试实测 M3 圆圈尺寸（D-8），无视觉与语义副作用。 */
internal const val RADIO_CIRCLE_TAG = "non-ui:radio-circle"

/** 每个选项圆圈的独立标签（同组多个圆圈，需按 option.value 区分）。 */
internal fun radioCircleTag(value: String): String = "$RADIO_CIRCLE_TAG:$value"

/** 无 aria-label 时的组名，避免读屏只报「单选按钮」。 */
private const val DEFAULT_GROUP_LABEL = "单选组"

/**
 * RadioGroup 的查表样式产物（蓝本 RadioGroup.tsx:31-34）：
 * [selectedColor] = data-[state=checked]:border-accent + Indicator 圆点、
 * [unselectedColor] = border-border-strong；尺寸契约改由实测渲染值断言锁定
 * （M3 平台尺寸 bounds 24dp = IconSize 20dp + 2×2dp padding，替代蓝本 16dp，属平台适配有意偏差，见 D-8）。
 */
internal data class RadioGroupStyle(
    val selectedColor: Color,
    val unselectedColor: Color,
    val disabledAlpha: Float,
    val itemGap: Dp,
)

/** 只有 orientation 布局档位，没有换色变体，样式表 internal。 */
internal object RadioGroupStyles {
    /** 纯函数、非 @Composable，供样式完整性守卫断言颜色 ∈ NonColors。 */
    fun resolve(colors: NonColors): RadioGroupStyle =
        RadioGroupStyle(
            selectedColor = colors.accent.toComposeColor(),
            unselectedColor = colors.borderStrong.toComposeColor(),
            disabledAlpha = DISABLED_ALPHA,
            itemGap = ITEM_GAP,
        )
}

/**
 * RadioGroup 的样式解析 hook（组件内部唯一取色入口）：从 LocalNonColors 读令牌后查表。
 * 测试在自定义调色板下调同一 hook，即可验证组件消费的是 LocalNonColors 而非硬编码颜色（R4）。
 */
@Composable
internal fun rememberRadioGroupStyle(): RadioGroupStyle = RadioGroupStyles.resolve(LocalNonColors.current)

/**
 * 单选组（Radix RadioGroup 的 Compose 对应，RadioGroup.tsx:9-52）。
 *
 * 参数逐一对应蓝本 RadioGroupProps + Compose 必备的布局/无障碍位，保持单一入口不拆分。
 *
 * 签名为 `RadioGroup(value, onValueChange, options)`：受控选中值 + 全部选项一次传入。
 * **点击已选项不触发回调**（radio 语义，不取消选择）；disabled 项不可交互且半透明；
 * 选中项圆圈边框取 accent（蓝本 data-[state=checked]:border-accent）。
 *
 * 走 M3 RadioButton 基座，[RadioButtonDefaults.colors] 的四个槽位全量换成 NonColors；
 * 焦点环复用 D-1 的 NonFocusable（键盘焦点才显示）。
 * 蓝本「默认纵向堆叠可被 className 覆盖」改为 [orientation] 参数：默认 Vertical，宿主可换
 * Horizontal 让子项横排。
 *
 * 无障碍：组挂 `selectableGroup()` 让读屏识别单选集合；每个选项**整行**是唯一可聚焦节点——
 * 内层 RadioButton 传 `onClick = null`（M3 在 null 时不加自身 selectable），选项的点击、
 * 选中语义与焦点环都挂在外层 Row 上：键盘 Tab 只落一次、点 label 与点圆圈等效、焦点环画在
 * 真正持有焦点的行上。可见 Text 不清语义、行上也不挂 contentDescription；无障碍名由 selectable 的 mergeDescendants 合并 label 提供，读屏只读一遍。
 *
 * 有意保留：行上的 `stateDescription`（已选中/未选中）与 `selectable` 自带的 `Selected` 语义
 * 可能被读屏重复播报，业务文案仍保留（既有用例锁定它），真机播报顺序列已知盲区。
 *
 * 尺寸：选项 bounds 24dp 来自 M3 RadioButton 内部 token（RadioButtonTokens.IconSize 20dp +
 * RadioButtonPadding 2×2dp，均 private），替代蓝本 Web 尺寸 16dp，属平台适配有意偏差（D-8）。
 *
 *
 * @param value 当前选中的 value；null 表示全未选。
 * @param onValueChange 点击未选项时回传的 value。
 * @param options 候选项；value 应唯一且非空串（蓝本同约束）。
 * @param modifier 外部布局修饰符。
 * @param contentDescription 组无障碍名，默认 Chinese「单选组」。
 * @param orientation 排列方向，默认纵向（蓝本 flex-col）。
 */
@Suppress("LongParameterList")
@Composable
fun RadioGroup(
    value: String?,
    onValueChange: (String) -> Unit,
    options: List<RadioOption>,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    orientation: RadioGroupOrientation = RadioGroupOrientation.Vertical,
) {
    val style = rememberRadioGroupStyle()
    val groupLabel = contentDescription ?: DEFAULT_GROUP_LABEL
    val arrangement = Arrangement.spacedBy(style.itemGap)
    val groupModifier =
        modifier
            .selectableGroup()
            .semantics { this.contentDescription = groupLabel }
    val container: @Composable (@Composable () -> Unit) -> Unit =
        when (orientation) {
            RadioGroupOrientation.Vertical -> { content ->
                Column(modifier = groupModifier, verticalArrangement = arrangement) { content() }
            }
            RadioGroupOrientation.Horizontal -> { content ->
                Row(modifier = groupModifier, horizontalArrangement = arrangement) { content() }
            }
        }

    container {
        options.forEach { option ->
            RadioRow(option, value, onValueChange, style)
        }
    }
}

/**
 * 单个选项行：唯一可聚焦节点，圆圈与文案共享点击、选中与焦点环（蓝本 label[htmlFor] 的等价）。
 * RadioButton 只画圆圈不接交互（onClick = null），交互全由本行承担。
 */
@Composable
private fun RadioRow(
    option: RadioOption,
    value: String?,
    onValueChange: (String) -> Unit,
    style: RadioGroupStyle,
) {
    val selected = option.value == value
    val focusState = rememberNonFocusState()
    // radio 语义：点已选项不取消选择，因此不回传；圆圈与 label 走同一个处理器。
    val onSelect = { if (!selected) onValueChange(option.value) }
    Row(
        // 整行可点：点击 label 与点击圆圈等效；selectable 自带 focusable，是选项唯一的焦点节点。
        modifier =
            Modifier
                .selectable(
                    selected = selected,
                    enabled = option.enabled,
                    role = Role.RadioButton,
                    onClick = onSelect,
                ).alpha(if (option.enabled) 1f else style.disabledAlpha)
                .nonFocusTracking(focusState)
                .nonFocusRing(focusState, RoundedCornerShape(LocalNonRadius.current.sm.dp))
                .semantics {
                    // 名称由 label 文本合并提供（selectable 自带 mergeDescendants），
                    // 不重复挂 contentDescription，否则读屏会把同一文案念两遍。
                    stateDescription = if (selected) SELECTED_STATE else UNSELECTED_STATE
                },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // onClick = null：M3 不再给圆圈挂 selectable（无第二次 Tab），它只负责画圆圈与圆点。
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.testTag(radioCircleTag(option.value)),
            enabled = option.enabled,
            colors =
                RadioButtonDefaults.colors(
                    selectedColor = style.selectedColor,
                    unselectedColor = style.unselectedColor,
                    disabledSelectedColor = style.selectedColor,
                    disabledUnselectedColor = style.unselectedColor,
                ),
        )
        Text(
            text = option.label,
            style = LocalNonTypography.current.sans,
        )
    }
}
