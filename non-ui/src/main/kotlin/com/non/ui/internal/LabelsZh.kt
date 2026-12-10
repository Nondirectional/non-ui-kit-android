package com.non.ui.internal

/**
 * 跨组件共享的默认简体中文文案。
 *
 * 只收「多个组件都会用」的文案；Pagination / FilterBar / ChatComposer / ThemeToggle 等组件
 * 的专属文案仍由各自的 `XxxLabels` data class 持有（design §3.5）。
 *
 * 文案覆盖统一走 merge 模式，例如：
 * `fun XxxLabels.merge(overrides: XxxLabels?): XxxLabels = overrides ?: this`
 * 对应蓝本 `DEFAULT_LABELS + { ...DEFAULT, ...labels }`（ChatComposer.tsx:38-44、137）。
 * 不接 `stringResource`：库不含 Android 资源，宿主可把 `stringResource` 的结果传进来。
 */
internal object LabelsZh {
    /** 确认按钮默认文案。蓝本 ConfirmProvider.tsx:66：`options?.confirmText ?? '确认'`。 */
    const val CONFIRM = "确认"

    /** 取消按钮默认文案。蓝本 ConfirmProvider.tsx:61：`options?.cancelText ?? '取消'`。 */
    const val CANCEL = "取消"

    /** 搜索无结果时的空态文案。蓝本 select-search.tsx:142：`NoMatchRow({ label = '无匹配选项' })`。 */
    const val NO_MATCH = "无匹配选项"

    /** 搜索框占位文案。蓝本 select-search.tsx:129：`placeholder="搜索"`（原文无省略号）。 */
    const val SEARCH_PLACEHOLDER = "搜索"

    /** 清除按钮文案。DatePicker 面板与后续输入件共用，默认中文在此单一来源。 */
    const val CLEAR = "清除"

    /** "今天"快捷按钮文案。日历面板与筛选预设共用。 */
    const val TODAY = "今天"
}
