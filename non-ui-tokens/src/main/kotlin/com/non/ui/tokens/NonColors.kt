package com.non.ui.tokens

/**
 * 22 个语义颜色令牌，字段顺序与蓝本 tokens.css 的 :root / .dark 一一对应。
 * 组件只消费这里的字段，不直接写颜色字面量——这是全库颜色纪律的地基。
 */
data class NonColors(
    /** 页面底色。 */
    val bg: NonColor,
    /** 侧边栏底色。 */
    val sidebar: NonColor,
    /** 卡片、弹层等主要容器底色。 */
    val surface: NonColor,
    /** 容器悬停态底色，通常是低透明度叠加色。 */
    val surfaceHover: NonColor,
    /** 普通分隔线颜色。 */
    val border: NonColor,
    /** 强调分隔线 / 输入框描边颜色。 */
    val borderStrong: NonColor,
    /** 正文前景色。 */
    val fg: NonColor,
    /** 次要说明文字颜色。 */
    val fgMuted: NonColor,
    /** 更弱的帮助文字 / 占位文字颜色。 */
    val fgSubtle: NonColor,
    /** 品牌紫：主按钮、链接、选中态。 */
    val accent: NonColor,
    /** 品牌紫背景上的前景色。 */
    val accentFg: NonColor,
    /** 品牌紫的低透明度底色，用于标签、行内代码等。 */
    val accentSoft: NonColor,
    /** Markdown 代码块固定暗底（github-dark）：亮/暗同值，避免两套 highlight 主题互相覆盖。 */
    val codeBg: NonColor,
    /** Markdown 代码块前景色：亮/暗同值。 */
    val codeFg: NonColor,
    /** 错误 / 危险操作色。 */
    val danger: NonColor,
    /** 错误背景上的前景色：亮/暗同值。 */
    val dangerFg: NonColor,
    /** 错误色低透明度底色，用于 Banner / 输入框错误态。 */
    val dangerSoft: NonColor,
    /** 成功状态色。 */
    val success: NonColor,
    /** 成功色低透明度底色。 */
    val successSoft: NonColor,
    /** 警告状态色。 */
    val warning: NonColor,
    /** 警告色低透明度底色。 */
    val warningSoft: NonColor,
    /** 对话框遮罩：明暗都是黑色半透明，暗色略深以保证面板对比。 */
    val overlay: NonColor,
)
