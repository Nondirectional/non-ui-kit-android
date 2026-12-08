package com.non.ui.tokens

/** 主题三态。持久化由宿主负责；库只在 NonTheme 内解析 System 分支。 */
enum class NonThemeMode {
    /** 强制亮色。 */
    Light,

    /** 强制暗色。 */
    Dark,

    /** 跟随系统：由 NonTheme 调用 isSystemInDarkTheme() 解析。 */
    System,
}
