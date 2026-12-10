package com.non.ui.tokens

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 零暗色分支守卫：拆成两条独立规则分别锁——
 * ① 「系统明暗解析」（isSystemInDarkTheme / NonDarkColors / NonLightColors）：全仓零豁免，
 *    只有 theme/NonTheme.kt 这个主题入口可以解析系统明暗或取明暗令牌实例；
 * ② 「枚举字面量」（NonThemeMode.Dark / .Light）：仅 ThemeToggle.kt 的穷尽 `when(mode)`
 *    （mode → 图标/文案映射）豁免。
 *
 * 旧实现把两条规则合一条并用整文件白名单豁免 ThemeToggle，是守卫盲区：若 ThemeToggle
 * 真写了 isSystemInDarkTheme() 也检不出来；现在枚举豁免只覆盖枚举字面量这一种写法。
 */
class DarkBranchGuardTest {
    /** 「系统明暗解析」规则的全仓合法名单：只有主题入口；调用点显式传参，不做默认值。 */
    private val systemAllowed = SourceGuard.systemDarkResolutionAllowed

    /**
     * 「枚举字面量」规则的合法名单：NonTheme.kt（主题入口的 when(mode) 三态解析）
     * 与 ThemeToggle.kt（mode → 图标/文案映射）。两处都是穷尽 when，不解析系统明暗；
     * 除这两个文件外出现 NonThemeMode.Dark/.Light 字面量即违规。
     */
    private val enumAllowed =
        setOf("com/non/ui/theme/NonTheme.kt", "com/non/ui/components/ThemeToggle.kt")

    @Test
    fun `三个 Compose 模块主源码只有 NonTheme 解析系统明暗`() {
        val roots = SourceGuard.guardedRootsOrSkip()
        if (roots.isEmpty()) return
        val violations =
            roots.flatMap { root ->
                val files = SourceGuard.ktFiles(root)
                assertTrue(files.isNotEmpty(), "守卫没有扫到任何源码：${root.path}")
                // 显式传参：ThemeToggle 不在系统解析名单里，写了 isSystemInDarkTheme 必被报。
                SourceGuard.findSystemDarkResolutionViolations(root, systemAllowed)
            }
        assertTrue(violations.isEmpty(), "发现系统明暗解析：${violations.joinToString()}")
    }

    @Test
    fun `枚举字面量只在 ThemeToggle 白名单内合法`() {
        val roots = SourceGuard.guardedRootsOrSkip()
        if (roots.isEmpty()) return
        val violations =
            roots.flatMap { root ->
                SourceGuard.findThemeModeEnumLiteralViolations(root, enumAllowed)
            }
        assertTrue(violations.isEmpty(), "发现越权枚举字面量：${violations.joinToString()}")
    }

    @Test
    fun `故意写系统明暗解析会被守卫抓到`() {
        val dir = createTempDirectory("dark-branch-guard").toFile()
        try {
            val bad = dir.resolve("Component.kt")
            bad.writeText(
                """
                |val dark = isSystemInDarkTheme()
                |val c1 = NonDarkColors()
                |val c2 = NonLightColors()
                |
                """.trimMargin(),
            )
            val violations = SourceGuard.findSystemDarkResolutionViolations(dir)
            assertEquals(3, violations.size, "故意违规没有被全部抓到：${violations.joinToString()}")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `故意写枚举字面量会被守卫抓到`() {
        val dir = createTempDirectory("enum-literal-guard").toFile()
        try {
            val bad = dir.resolve("Component.kt")
            bad.writeText(
                """
                |val mode = NonThemeMode.Dark
                |val other = NonThemeMode.Light
                |
                """.trimMargin(),
            )
            val violations = SourceGuard.findThemeModeEnumLiteralViolations(dir)
            assertEquals(2, violations.size, "故意违规没有被全部抓到：${violations.joinToString()}")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `ThemeToggle 里写系统明暗解析也必须被抓到`() {
        // 针对旧盲区的自证：ThemeToggle 整文件豁免已废除，系统解析规则对它同样生效。
        val dir = createTempDirectory("toggle-dark-guard").toFile()
        try {
            val fakeToggle =
                dir.resolve("components/ThemeToggle.kt").apply { parentFile.mkdirs() }
            fakeToggle.writeText("val dark = isSystemInDarkTheme()")
            val violations = SourceGuard.findSystemDarkResolutionViolations(dir, systemAllowed)
            assertEquals(1, violations.size, "ThemeToggle 的系统明暗解析必须被抓到：${violations.joinToString()}")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `枚举字面量在 ThemeToggle 里不报`() {
        // ThemeToggle 的穷尽 when(mode) 是合法的 mode → 图标/文案映射，枚举字面量不报。
        val dir = createTempDirectory("toggle-enum-guard").toFile()
        try {
            val fakeToggle =
                dir.resolve("components/ThemeToggle.kt").apply { parentFile.mkdirs() }
            fakeToggle.writeText(
                """
                |when (mode) {
                |    NonThemeMode.Light -> IconSun
                |    NonThemeMode.Dark -> IconMoon
                |    NonThemeMode.System -> IconMonitor
                |}
                |
                """.trimMargin(),
            )
            // 临时目录里的相对路径是 components/ThemeToggle.kt，按相对路径显式放行。
            val violations =
                SourceGuard.findThemeModeEnumLiteralViolations(dir, setOf("components/ThemeToggle.kt"))
            assertTrue(violations.isEmpty(), "ThemeToggle 的枚举字面量不应被报：${violations.joinToString()}")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `同名文件不在白名单路径下不会被放行`() {
        val dir = createTempDirectory("dark-branch-path").toFile()
        try {
            val decoy = dir.resolve("components/NonTheme.kt").apply { parentFile.mkdirs() }
            decoy.writeText("val dark = isSystemInDarkTheme()")

            val violations = SourceGuard.findSystemDarkResolutionViolations(dir, systemAllowed)
            assertEquals(1, violations.size, "components/NonTheme.kt 应被当作普通组件抓到")
        } finally {
            dir.deleteRecursively()
        }
    }
}
