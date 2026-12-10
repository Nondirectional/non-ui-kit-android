@file:Suppress(
    // 组件与它的 Labels 都对外暴露，文件名按主组件命名。
    "MatchingDeclarationName",
)

package com.non.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.non.ui.icons.IconMonitor
import com.non.ui.icons.IconMoon
import com.non.ui.icons.IconSun
import com.non.ui.tokens.NonThemeMode

/**
 * 蓝本 ThemeToggle.tsx:29 的四段文案（theme 前缀 + 三档名）。Kotlin 默认值即蓝本
 * DEFAULT_LABELS，调用方只覆盖要改的字段就是蓝本 `{ ...DEFAULT, ...labels }` 的
 * merge 语义——字段补齐靠 data class 构造参数默认值，不再另设 merge 函数
 * （旧实现 `Default.merge(labels)` 恒等于 labels，是死抽象）。
 */
data class ThemeToggleLabels(
    val theme: String = "主题",
    val light: String = "浅色",
    val dark: String = "深色",
    val system: String = "跟随系统",
) {
    companion object {
        /** 蓝本 DEFAULT_LABELS（ThemeToggle.tsx:29）。 */
        val Default = ThemeToggleLabels()
    }
}

/**
 * 蓝本 CYCLE（ThemeToggle.tsx:27）：浅色 → 深色 → 跟随系统 → 浅色。
 * 直接取枚举声明顺序（Light / Dark / System），既与蓝本一致，也避免组件里出现
 * 显式的明暗模式分支——全仓 dark-branch 守卫只允许 NonTheme.kt 解析明暗模式。
 */
private val CYCLE = NonThemeMode.entries.toList()

/** 下一档：枚举声明顺序即 CYCLE，取模保证 System 之后回到 Light。 */
internal fun nextThemeMode(mode: NonThemeMode): NonThemeMode = CYCLE[(CYCLE.indexOf(mode) + 1) % CYCLE.size]

/** 蓝本 label 模板（ThemeToggle.tsx:44）：全角冒号与全角括号照抄。 */
internal fun themeToggleLabel(
    mode: NonThemeMode,
    labels: ThemeToggleLabels,
): String {
    val next = nextThemeMode(mode)
    return "${labels.theme}：${labelOf(mode, labels)}（点击切换为${labelOf(next, labels)}）"
}

/** 当前档/下一档的展示文案。 */
private fun labelOf(
    mode: NonThemeMode,
    labels: ThemeToggleLabels,
): String =
    // 穷尽 when 只做 mode → 文案映射，不解析明暗（守卫白名单已放行本文件）。
    when (mode) {
        NonThemeMode.Light -> labels.light
        NonThemeMode.Dark -> labels.dark
        NonThemeMode.System -> labels.system
    }

/** 图标反映当前档位（ThemeToggle.tsx:28 的 ICONS 表）。 */
private fun iconOf(mode: NonThemeMode): ImageVector =
    // 同上：穷尽 mode → 图标映射，组件不自行判断系统明暗。
    when (mode) {
        NonThemeMode.Light -> IconSun
        NonThemeMode.Dark -> IconMoon
        NonThemeMode.System -> IconMonitor
    }

/**
 * 主题三态切换按钮（蓝本 ThemeToggle.tsx:41-59）。
 *
 * 父任务 D-2 已拍板改为**受控**：当前档位由 [mode] 传入，点击只调 [onModeChange]
 * 通知下一档，持久化完全由宿主负责（不迁 `storageKey`、不改 `NonTheme` 签名、
 * 不引入 CompositionLocal setter）。label 由 [labels] 覆盖，默认走本组件的
 * ThemeToggleLabels.Default。
 *
 * 蓝本的 `aria-label` / `title` 都收敛到 IconButton 的 [contentDescription]；
 * 蓝本 `title={label}` 的 tooltip 由 IconButton 的 [tooltip] 参数承担（子任务 7 已落地，
 * 非空即自动包 Tooltip），取值与 [contentDescription] 相同对齐蓝本。
 *
 * @param mode 当前主题档位。
 * @param onModeChange 请求切换到下一档时回调，由宿主决定实际写入。
 * @param modifier 外部布局修饰符。
 * @param size 按钮尺寸，默认 [IconButtonSize.Md]。
 * @param labels 文案覆盖，未指定字段沿用默认值。
 */
@Composable
fun ThemeToggle(
    mode: NonThemeMode,
    onModeChange: (NonThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    size: IconButtonSize = IconButtonSize.Md,
    labels: ThemeToggleLabels = ThemeToggleLabels.Default,
) {
    val next = nextThemeMode(mode)
    IconButton(
        icon = iconOf(mode),
        contentDescription = themeToggleLabel(mode, labels),
        // 蓝本 title={label}：气泡文案与无障碍名一致。
        tooltip = themeToggleLabel(mode, labels),
        onClick = { onModeChange(next) },
        modifier = modifier,
        size = size,
    )
}
