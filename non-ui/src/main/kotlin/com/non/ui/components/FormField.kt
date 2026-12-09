package com.non.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/** 蓝本 `space-y-1`：标签 / 控件 / 校验文案之间的纵向间距。 */
private const val GAP_DP = 4

/** 蓝本 `text-xs`。 */
private const val FONT_SIZE_SP = 12f

/** 蓝本必填星号 `ml-0.5`。 */
private const val REQUIRED_MARK_START_PADDING_DP = 2

/** 必填星号文案（蓝本 `<span>*</span>`）。 */
private const val REQUIRED_MARK = "*"

/**
 * 表单字段包裹件的样式表（design §3.2）：标签、必填星号、错误 / 提示三行文案的取色与字号。
 *
 * 颜色字段与 TextStyle 分开（TextStyle 只带字号 / 字重），便于「全组合颜色 ∈ NonColors」断言。
 */
internal data class FormFieldStyle(
    /** 三行之间的纵向间距（蓝本 `space-y-1`）。 */
    val gap: Dp,
    /** 标签文字样式（蓝本 `text-xs font-medium`）。 */
    val labelStyle: TextStyle,
    /** 标签颜色（蓝本 `text-fg-muted`）。 */
    val labelColor: Color,
    /** 必填星号颜色（蓝本 `text-danger`）。 */
    val requiredMarkColor: Color,
    /** 星号与标签的间距（蓝本 `ml-0.5`）。 */
    val requiredMarkStartPadding: Dp,
    /** 错误 / 提示文字样式（蓝本 `text-xs`）。 */
    val messageStyle: TextStyle,
    /** 错误文字颜色（蓝本 `text-danger`）。 */
    val errorColor: Color,
    /** 提示文字颜色（蓝本 `text-fg-subtle`）。 */
    val hintColor: Color,
)

/** [FormFieldStyle] 的唯一查表入口；纯函数、非 @Composable，可脱离 UI 直接断言。 */
internal object FormFieldStyles {
    fun resolve(
        colors: NonColors,
        typography: NonTypography,
    ): FormFieldStyle {
        val labelStyle = typography.sans.copy(fontSize = FONT_SIZE_SP.sp, fontWeight = FontWeight.Medium)
        return FormFieldStyle(
            gap = GAP_DP.dp,
            labelStyle = labelStyle,
            labelColor = colors.fgMuted.toComposeColor(),
            requiredMarkColor = colors.danger.toComposeColor(),
            requiredMarkStartPadding = REQUIRED_MARK_START_PADDING_DP.dp,
            messageStyle = typography.sans.copy(fontSize = FONT_SIZE_SP.sp),
            errorColor = colors.danger.toComposeColor(),
            hintColor = colors.fgSubtle.toComposeColor(),
        )
    }
}

/**
 * 表单字段包裹件：label（可选必填星号）+ 控件槽 + 错误 / 提示三行纵向布局。
 *
 * 对应蓝本 `FormField.tsx:28-53`。把「label + 控件 + 校验文案」的组合模式固化；
 * 与 Checkbox / RadioGroup「label 由消费方组合」的哲学一致，只是更高一层的成品。
 *
 * 两条与蓝本的差异（PRD 已预授权）：
 * 1. **不迁 `htmlFor`**：Compose 没有标签-控件关联机制，无障碍名称由控件自身的
 *    `contentDescription` / `semantics` 承担；本组件只保证不吞掉子控件语义（不 mergeDescendants）。
 * 2. `role="alert"` → `liveRegion = Assertive`：Compose 的 `Role` 枚举没有 Alert，
 *    liveRegion 才是读屏即时播报的等价手段；`error` 存在时**取代** `hint` 展示。
 *
 * @param label 字段标签
 * @param modifier 外部修饰符，追加在内部样式之前（只放布局类，如 `col-span` 的等价 `fillMaxWidth`）
 * @param required 是否追加红色必填星号
 * @param error 校验错误信息；非 null 时取代 [hint] 并触发读屏即时播报
 * @param hint 提示信息；仅在 [error] 为 null 时展示
 * @param content 字段控件槽（Input / Select / DatePicker 等）
 */
@Suppress("LongParameterList")
@Composable
fun FormField(
    label: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    error: String? = null,
    hint: String? = null,
    content: @Composable () -> Unit,
) {
    val style = FormFieldStyles.resolve(LocalNonColors.current, LocalNonTypography.current)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(style.gap)) {
        Row {
            Text(text = label, color = style.labelColor, style = style.labelStyle)
            if (required) {
                Text(
                    text = REQUIRED_MARK,
                    modifier = Modifier.padding(start = style.requiredMarkStartPadding),
                    color = style.requiredMarkColor,
                    style = style.labelStyle,
                )
            }
        }
        content()
        if (error != null) {
            Text(
                text = error,
                color = style.errorColor,
                style = style.messageStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        } else if (hint != null) {
            Text(text = hint, color = style.hintColor, style = style.messageStyle)
        }
    }
}
