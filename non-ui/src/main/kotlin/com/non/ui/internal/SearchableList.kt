package com.non.ui.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.toComposeColor

private const val SEARCH_LIST_MAX_HEIGHT_DP = 288
private const val BORDER_WIDTH_DP = 1
private const val ROW_HORIZONTAL_PADDING_DP = 8
private const val ROW_VERTICAL_PADDING_DP = 8
private const val SEARCH_HORIZONTAL_PADDING_DP = 8
private const val SEARCH_VERTICAL_PADDING_DP = 6
private const val DISABLED_ALPHA = 0.5f
private const val SEARCH_BOX_PADDING_DP = 8
private const val TEXT_SIZE_SP = 14
private const val NEXT_OFFSET = 1
private const val BEFORE_OFFSET = 1

private val searchListMaxHeight = SEARCH_LIST_MAX_HEIGHT_DP.dp
private const val LIST_ACCESSIBILITY_LABEL = "选项列表"
private const val HIGHLIGHT_STATE = "已高亮"

/** 一条可搜索选项。value 是回调给调用方的业务值，label 才是用户可见文本。 */
internal data class SearchOption(
    val value: String,
    val label: String,
    val disabled: Boolean = false,
)

/**
 * 大小写不敏感子串过滤；query trim 后为空返回全量（清空即恢复）。
 *
 * 逐字平移蓝本 `filterByQuery`（select-search.tsx:61-65）。蓝本还有
 * `searchText === null`（非纯文本项不参与过滤、始终显示）的兜底（同文件 :64），
 * 本期 Select / MultiSelect 全是文本项，故 TODO 留待非文本 option 的真实需求出现再补。
 */
internal fun filterByQuery(
    options: List<SearchOption>,
    query: String,
): List<SearchOption> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return options
    return options.filter { it.label.lowercase().contains(q) }
}

/**
 * 导航目标计算（纯函数，便于键盘逻辑独立验证）。
 *
 * count 是**全部可见项数（含禁用项）**，对齐蓝本 `useListNavigation(filtered.length)`
 * （select-search.tsx:82 → Select.tsx:210）：↑/↓ 在可见项间循环，高亮可以停在禁用项上；
 * Home/End 跳首尾。返回 null 表示这个键不属于导航键。
 *
 * 禁用项的拦截不在导航层：蓝本在 Enter 时由 Select 自查 `!item.disabled`
 * （Select.tsx:241）；本件同样把高亮项原样交给 `onPick`，**调用方必须自查 disabled**
 * （单选：不回调不关闭，对应 Select.test.tsx:225；多选：蓝本 MultiSelect.tsx:227 未查 disabled
 * 疑似自身 bug，Kotlin 侧建议自查，见子任务 9 PRD）。
 *
 * Home/End 用 Compose 的 `MoveHome` / `MoveEnd`（`Key.Home` 是系统 Home 键，
 * 1.11.4 起编译期禁用）。
 */
internal fun calculateNextHighlight(
    current: Int,
    count: Int,
    key: Key,
): Int? {
    if (count <= 0) return null
    return when (key) {
        Key.DirectionDown -> (current + NEXT_OFFSET) % count
        Key.DirectionUp -> (current - BEFORE_OFFSET + count) % count
        Key.MoveHome -> 0
        Key.MoveEnd -> count - NEXT_OFFSET
        else -> null
    }
}

/**
 * Select / MultiSelect searchable 分支共享的可过滤列表核心（蓝本 select-search.tsx 1:1）。
 *
 * 本件只负责过滤、键盘导航、高亮视觉与 Enter/Click 的选中回调注入；弹层开关、搜索词清空、
 * 「单选选中即关 / 多选勾选不关」、**禁用项的拦截**全部由调用方按纯受控纪律 D8a 决定。
 *
 * 高亮索引是**可见项（含禁用项）**在过滤结果里的序号（0 起），渲染时钳制到 [0, visible.lastIndex]
 * 且不回写调用方状态，对应蓝本 `useListNavigation` 的列表变短钳制（select-search.tsx:75-77）。
 * 禁用项仍渲染、可被高亮，但不响应点击（`clickable(enabled = false)`），对应蓝本
 * `aria-disabled` + `data-highlighted` 照挂（Select.tsx:296-300）。
 *
 * 键事件选型：容器同时挂 `onPreviewKeyEvent` 与 `onKeyEvent`（同一处理器，消费后不重复）。
 * preview 负责父链拦截，onKeyEvent 兜底焦点落在容器自身时 preview 不触发的情况；Home/End
 * 对应 Compose 的 `Key.MoveHome` / `Key.MoveEnd`（`Key.Home` 是系统键，1.11.4 编译期禁用）。
 *
 * 无障碍取舍：Compose 1.11.4 的 `Role` 没有 listbox/option/activedescendant 等价物，
 * 容器用 `Role.DropdownList`，行用 `selected` + `stateDescription("已高亮")` 表达
 * aria-selected / aria-activedescendant；这是 research §11「待确认」记录的取舍，不是 1:1 映射。
 *
 * 限高固定 288dp + `verticalScroll`（蓝本 `max-h-72`）；不做 popper available-height
 * 变量分支——Compose Popup 没有 DOM popper 的可用高度计算问题（research §11.4 红利 2）。
 */
@Suppress("LongParameterList")
@Composable
internal fun SearchableList(
    options: List<SearchOption>,
    query: String,
    onQueryChange: (String) -> Unit,
    highlightIndex: Int,
    onHighlightChange: (Int) -> Unit,
    selected: Set<String>,
    onPick: (String) -> Unit,
    searchable: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val visible = filterByQuery(options, query)
    val clampedHighlight =
        if (visible.isEmpty()) -1 else highlightIndex.coerceIn(0, visible.lastIndex)

    val requesters = remember { mutableMapOf<Int, BringIntoViewRequester>() }
    val keyHandler: (KeyEvent) -> Boolean = { event ->
        handleListKey(event, clampedHighlight, visible, onHighlightChange, onPick)
    }
    LaunchedEffect(clampedHighlight) {
        requesters[clampedHighlight]?.bringIntoView()
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(max = searchListMaxHeight)
                .verticalScroll(rememberScrollState())
                // 键事件处理器放在 focusable 之前，确保作为焦点节点的父链被 preview 命中；
                // onKeyEvent 兜底焦点落在容器自身时 preview 不触发的情况，消费后不会重复。
                .onPreviewKeyEvent(keyHandler)
                .onKeyEvent(keyHandler)
                .focusable()
                .semantics(mergeDescendants = false) {
                    role = Role.DropdownList
                    contentDescription = LIST_ACCESSIBILITY_LABEL
                },
    ) {
        if (searchable) {
            SearchRow(query, onQueryChange)
        }
        if (visible.isEmpty()) {
            NoMatchRow()
        } else {
            visible.forEachIndexed { index, option ->
                OptionRow(
                    option = option,
                    isHighlighted = index == clampedHighlight,
                    isSelected = option.value in selected,
                    requester = requesters.getOrPut(index) { BringIntoViewRequester() },
                    onPick = onPick,
                )
            }
        }
    }
}

/** 列表键事件：导航键改高亮，Enter 选中当前高亮项（含禁用，由调用方自查），其余键交给调用方。 */
private fun handleListKey(
    event: KeyEvent,
    clampedHighlight: Int,
    visible: List<SearchOption>,
    onHighlightChange: (Int) -> Unit,
    onPick: (String) -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    val target = calculateNextHighlight(clampedHighlight, visible.size, event.key)
    return when {
        target != null -> {
            onHighlightChange(target)
            true
        }
        event.key == Key.Enter || event.key == Key.NumPadEnter -> {
            val option = visible.getOrNull(clampedHighlight)
            if (option == null) {
                false
            } else {
                onPick(option.value)
                true
            }
        }
        else -> false
    }
}

/** 搜索行：BasicTextField + token 化外观，placeholder 与光标色都走 LocalNonColors；无障碍名「搜索」对应蓝本 select-search.tsx:130 aria-label。 */
@Composable
private fun SearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val colors = LocalNonColors.current
    val radius = LocalNonRadius.current
    val shape = RoundedCornerShape(radius.sm.dp)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(SEARCH_BOX_PADDING_DP.dp)
                .background(colors.surface.toComposeColor(), shape)
                .border(BORDER_WIDTH_DP.dp, colors.borderStrong.toComposeColor(), shape)
                .padding(horizontal = SEARCH_HORIZONTAL_PADDING_DP.dp, vertical = SEARCH_VERTICAL_PADDING_DP.dp),
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
                LocalNonTypography.current.sans.copy(
                    color = colors.fg.toComposeColor(),
                    fontSize = TEXT_SIZE_SP.sp,
                ),
            cursorBrush = SolidColor(colors.accent.toComposeColor()),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = LabelsZh.SEARCH_PLACEHOLDER },
        )
        if (query.isEmpty()) {
            Text(
                text = LabelsZh.SEARCH_PLACEHOLDER,
                color = colors.fgSubtle.toComposeColor(),
                fontSize = TEXT_SIZE_SP.sp,
            )
        }
    }
}

/** 空态行：不可点、无选中语义，避免干扰「选项」查询（蓝本 NoMatchRow :142-144）。 */
@Composable
private fun NoMatchRow() {
    val colors = LocalNonColors.current
    Text(
        text = LabelsZh.NO_MATCH,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ROW_HORIZONTAL_PADDING_DP.dp,
                    vertical = ROW_VERTICAL_PADDING_DP.dp,
                ),
        color = colors.fgSubtle.toComposeColor(),
        fontSize = TEXT_SIZE_SP.sp,
    )
}

/** 选项行：高亮 surfaceHover、选中 Medium、禁用 alpha 0.5 且不可点。 */
@Composable
private fun OptionRow(
    option: SearchOption,
    isHighlighted: Boolean,
    isSelected: Boolean,
    requester: BringIntoViewRequester,
    onPick: (String) -> Unit,
) {
    val colors = LocalNonColors.current
    val radius = LocalNonRadius.current
    val shape = RoundedCornerShape(radius.sm.dp)
    Text(
        text = option.label,
        modifier =
            Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(requester)
                .background(
                    if (isHighlighted) colors.surfaceHover.toComposeColor() else colors.surface.toComposeColor(),
                    shape,
                ).alpha(if (option.disabled) DISABLED_ALPHA else 1f)
                .clickable(enabled = !option.disabled, onClickLabel = option.label) { onPick(option.value) }
                .padding(
                    horizontal = ROW_HORIZONTAL_PADDING_DP.dp,
                    vertical = ROW_VERTICAL_PADDING_DP.dp,
                ).semantics {
                    selected = isSelected
                    if (isHighlighted) stateDescription = HIGHLIGHT_STATE
                },
        color = colors.fg.toComposeColor(),
        fontSize = TEXT_SIZE_SP.sp,
        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
        maxLines = 1,
    )
}
