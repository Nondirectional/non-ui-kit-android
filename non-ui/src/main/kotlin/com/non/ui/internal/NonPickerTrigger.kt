package com.non.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.non.ui.icons.IconChevronDown
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.toComposeColor

private const val BORDER_WIDTH_DP = 1
private const val HORIZONTAL_PADDING_DP = 12
private const val VERTICAL_PADDING_DP = 8
private const val ICON_GAP_DP = 8
private const val DISABLED_ALPHA = 0.5f

/**
 * Select / MultiSelect / DatePicker / DateTimePicker 共用的「Input 外观触发器」。
 *
 * 视觉来自蓝本 TRIGGER_CLASS 家族（Select.tsx:47-49、MultiSelect.tsx:50-53、
 * DatePicker.tsx:29-37）：surface 底、borderStrong 1dp、radius.md、文案 fg、
 * placeholder fgSubtle、右端图标 fgMuted。横向 12dp / 纵向 8dp 对应蓝本 `px-3 py-2`，
 * 只取量级不做像素强锁。
 *
 * disabled 时整体 alpha 0.5 且 `clickable(enabled=false)`，点击不会触发 [onOpen]。
 * focus 边框换 accent，对应蓝本 `focus:border-accent`；用 `focusable + onFocusChanged`
 * 记录焦点态，不依赖 M3 的 indication/ripple 颜色。图标是装饰性的，清除其语义。
 *
 * 默认图标是图标模块的 [IconChevronDown]（对应蓝本触发器右端的 chevron-down）；
 * 传 null 则不渲染图标，供特殊形态使用。
 */
@Suppress("LongParameterList")
@Composable
internal fun NonPickerTrigger(
    text: String?,
    placeholder: String,
    onOpen: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = IconChevronDown,
    ariaLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalNonColors.current
    val radius = LocalNonRadius.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(radius.md.dp)
    val borderColor = if (focused) colors.accent else colors.borderStrong
    val accessibilityLabel = ariaLabel ?: placeholder

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface.toComposeColor(), shape)
                .border(BORDER_WIDTH_DP.dp, borderColor.toComposeColor(), shape)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clickable(enabled = enabled, onClickLabel = accessibilityLabel) { onOpen() }
                .focusable(enabled = enabled)
                .onFocusChanged { focused = it.isFocused }
                .semantics(mergeDescendants = true) { contentDescription = accessibilityLabel }
                .padding(horizontal = HORIZONTAL_PADDING_DP.dp, vertical = VERTICAL_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ICON_GAP_DP.dp),
    ) {
        val isPlaceholder = text == null
        Text(
            text = text ?: placeholder,
            modifier = Modifier.weight(1f),
            color = if (isPlaceholder) colors.fgSubtle.toComposeColor() else colors.fg.toComposeColor(),
            style = LocalNonTypography.current.sans,
            maxLines = 1,
        )
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.clearAndSetSemantics { },
                tint = colors.fgMuted.toComposeColor(),
            )
        }
    }
}
