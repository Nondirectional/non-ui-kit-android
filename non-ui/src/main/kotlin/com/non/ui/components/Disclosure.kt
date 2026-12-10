package com.non.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.icons.IconChevronDown
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius

/**
 * 蓝本 Disclosure.tsx:17 的两种外观：plain 无外壳、card 为描边卡片。
 */
enum class DisclosureVariant { Plain, Card }

/**
 * Disclosure 的查表样式产物：字段全部是 Compose 类型，与蓝本类串片段对应
 * （Disclosure.tsx:24-33）：[containerColor] = bg-surface、[borderColor]/[borderWidth]
 * = border border-border、[shape] = rounded-md、[summaryPadding] = py-1 / px-3 py-2、
 * [contentPadding] = pt-2 / border-t + px-3 py-2、[summaryColor] = text-fg、
 * [chevronColor] = text-fg-subtle。
 */
data class DisclosureStyle(
    val containerColor: Color?,
    val borderColor: Color?,
    val borderWidth: Dp,
    val shape: Shape,
    val summaryColor: Color,
    val summaryStyle: TextStyle,
    val summaryPadding: PaddingValues,
    val contentColor: Color,
    val contentStyle: TextStyle,
    val contentPadding: PaddingValues,
    val chevronColor: Color,
    val chevronSize: Dp,
    val gap: Dp,
)

/**
 * Disclosure 的样式单一来源：两变体的完整查表。[resolve] 是纯函数、非 @Composable，
 * 便于纯 JVM 测试断言「所有颜色都来自 NonColors」。
 */
object DisclosureStyles {
    /** [radius] / [typography] 由组件从 Local 注入，resolve 自身保持纯函数。 */
    fun resolve(
        variant: DisclosureVariant,
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): DisclosureStyle {
        // 两变体共用的标题样式：蓝本 text-xs font-medium（Disclosure.tsx:26-27）。
        val summaryTextStyle = typography.sans.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
        return when (variant) {
            DisclosureVariant.Plain ->
                DisclosureStyle(
                    containerColor = null,
                    borderColor = null,
                    borderWidth = 0.dp,
                    shape = RoundedCornerShape(radius.md.dp),
                    summaryColor = colors.fg.toComposeColor(),
                    summaryStyle = summaryTextStyle,
                    summaryPadding = PaddingValues(vertical = 4.dp),
                    contentColor = colors.fgMuted.toComposeColor(),
                    contentStyle = typography.sans.copy(fontSize = 12.sp),
                    contentPadding = PaddingValues(top = 8.dp),
                    chevronColor = colors.fgSubtle.toComposeColor(),
                    chevronSize = CHEVRON_SIZE,
                    gap = 8.dp,
                )
            DisclosureVariant.Card ->
                DisclosureStyle(
                    containerColor = colors.surface.toComposeColor(),
                    borderColor = colors.border.toComposeColor(),
                    borderWidth = 1.dp,
                    shape = RoundedCornerShape(radius.md.dp),
                    summaryColor = colors.fg.toComposeColor(),
                    summaryStyle = summaryTextStyle,
                    summaryPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    contentColor = colors.fgMuted.toComposeColor(),
                    contentStyle = typography.sans.copy(fontSize = 12.sp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    chevronColor = colors.fgSubtle.toComposeColor(),
                    chevronSize = CHEVRON_SIZE,
                    gap = 8.dp,
                )
        }
    }
}

/** 蓝本 IconChevronDown size=14（Disclosure.tsx:63）。 */
private val CHEVRON_SIZE = 14.dp

/** Card 内容分割线的 testTag：测试用它断言收起态不存在、展开态存在。 */
internal const val DISCLOSURE_DIVIDER_TAG = "disclosure-divider"

/** 展开时箭头旋转半圈，呼应蓝本 group-open:rotate-180。 */
private const val CHEVRON_EXPANDED_DEGREES = 180f

/** 展开/收起状态读屏文案（R5 可覆盖），默认与蓝本中文文案一致。 */
data class DisclosureLabels(
    val expanded: String = "已展开",
    val collapsed: String = "已收起",
)

/**
 * 折叠面板（蓝本 Disclosure.tsx:46-73）。
 *
 * 蓝本的 `<details open>` + `onToggle` 双模式用 [open] 是否为 null 表达：传值即受控，
 * 此时点击只回调 [onOpenChange]，不修改内部状态；不传则用 [defaultOpen] 作初值的
 * 内部状态。内容始终留在组合树里（对应蓝本「DOM 内仍有内容」），收起时用零高度
 * 容器隐藏；展开/收起由 `animateContentSize` 过渡，替代原生 details 的展开动画。
 *
 * 蓝本 summary 整行可点且 actions 点击不冒泡：这里由 summary 标题区承担点击，
 * chevron 只是装饰（对辅助技术隐藏），actions 是兄弟节点，不会被标题的点击处理器吞掉。
 * 展开态语义挂在可点击的 summary 节点上——挂在没有 click 的外层 Column 上会被读屏跳过。
 * 另外补上 [SemanticsActions.Expand] / [Collapse]：蓝本 `<details>` 自带独立的展开/收起
 * 动作，读屏（TalkBack 快捷键）能直接开合，不必先定位到再模拟点击。
 * Card 变体内容顶部补一条 border-t 分割线，与蓝本 CONTENT_CLASSES.card 一致；
 * 分割线放在折叠容器内部——蓝本里它在 details 内部，收起时整块不可见，且参与展开动画。
 *
 * @param summary 标题行内容槽。
 * @param content 展开后的内容槽（收起时仍在组合树内）。
 * @param modifier 外部布局修饰符。
 * @param open 受控展开态；null 表示非受控。
 * @param defaultOpen 非受控初值，默认 false。
 * @param onOpenChange 展开态变化回调（受控时由宿主回写 [open]）。
 * @param actions 标题右侧操作槽，点击不触发折叠。
 * @param variant 外观，默认 [DisclosureVariant.Plain]。
 * @param labels 展开/收起读屏文案覆盖，默认中文。
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun Disclosure(
    summary: @Composable () -> Unit,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean) -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    variant: DisclosureVariant = DisclosureVariant.Plain,
    labels: DisclosureLabels = DisclosureLabels(),
) {
    val style =
        DisclosureStyles.resolve(
            variant,
            LocalNonColors.current,
            LocalNonRadius.current,
            LocalNonTypography.current,
        )
    var innerOpen by remember { mutableStateOf(defaultOpen) }
    val expanded = open ?: innerOpen

    fun toggle() {
        val next = !expanded
        if (open == null) {
            innerOpen = next
        }
        onOpenChange?.invoke(next)
    }

    Column(
        modifier =
            modifier
                .then(
                    if (style.containerColor != null) {
                        Modifier.background(style.containerColor, style.shape)
                    } else {
                        Modifier
                    },
                ).then(
                    if (style.borderColor != null) {
                        Modifier.border(style.borderWidth, SolidColor(style.borderColor), style.shape)
                    } else {
                        Modifier
                    },
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(style.summaryPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(style.gap),
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        // stateDescription / expand / collapse 必须在真正可点的 summary 节点上，
                        // 读屏才会读出展开态并提供独立的展开/收起动作。
                        .semantics(mergeDescendants = true) {
                            stateDescription = if (expanded) labels.expanded else labels.collapsed
                            // 与 <details> 一致：只暴露当前适用的那一个动作，避免读屏同时念出互斥动作。
                            if (expanded) {
                                collapse {
                                    toggle()
                                    true
                                }
                            } else {
                                expand {
                                    toggle()
                                    true
                                }
                            }
                            // 蓝本 <details> 原生展开/收起动作：动作要求返回 Boolean（是否已处理），
                            // toggle() 返回 Unit，必须包一层多语句 lambda。
                            expand(action = {
                                toggle()
                                true
                            })
                            collapse(action = {
                                toggle()
                                true
                            })
                        }.clickable(role = Role.Button, onClick = { toggle() }),
            ) {
                // 标题槽的默认字色/字号走样式表（蓝本 text-xs font-medium text-fg）。
                CompositionLocalProvider(LocalContentColor provides style.summaryColor) {
                    ProvideTextStyle(style.summaryStyle) { summary() }
                }
            }
            if (actions != null) {
                Box { actions() }
            }
            Icon(
                imageVector = IconChevronDown,
                contentDescription = null,
                tint = style.chevronColor,
                modifier =
                    Modifier
                        .size(style.chevronSize)
                        .rotate(if (expanded) CHEVRON_EXPANDED_DEGREES else 0f)
                        // 蓝本 aria-hidden：箭头不进 a11y 树，点击仍由 summary 承担。
                        .clearAndSetSemantics { },
            )
        }
        // 收起时用零高度裁切而非移除内容：对应蓝本 details 关闭后内容仍在 DOM 内。
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .then(if (expanded) Modifier else Modifier.height(0.dp).clipToBounds()),
        ) {
            if (variant == DisclosureVariant.Card && style.borderColor != null) {
                // 蓝本 CONTENT_CLASSES.card = border-t border-border：内容分割线放在折叠容器内部，
                // 收起时随容器一起隐藏、展开时随 animateContentSize 一起出现；放在外面则收起态
                // 仍会画一条游离横线，且不参与展开动画。testTag 供测试断言存在性。
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(style.borderWidth)
                            .background(style.borderColor)
                            .testTag(DISCLOSURE_DIVIDER_TAG),
                )
            }
            // 内容槽由调用方提供，基础字色通过 LocalContentColor 传给里面的 Text。
            CompositionLocalProvider(LocalContentColor provides style.contentColor) {
                ProvideTextStyle(style.contentStyle) {
                    Column(modifier = Modifier.padding(style.contentPadding)) {
                        content()
                    }
                }
            }
        }
    }
}
