package com.non.ui.tokens

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 零暗色分支守卫：系统主题解析和显式明暗模式只允许出现在 theme/NonTheme.kt。 */
class DarkBranchGuardTest {
    @Test
    fun `三个 Compose 模块主源码只有 NonTheme 解析明暗模式`() {
        val roots = SourceGuard.guardedRootsOrSkip()
        if (roots.isEmpty()) return
        val violations =
            roots.flatMap { root ->
                val files = SourceGuard.ktFiles(root)
                assertTrue(files.isNotEmpty(), "守卫没有扫到任何源码：${root.path}")
                SourceGuard.findDarkBranchViolations(root, setOf("com/non/ui/theme/NonTheme.kt"))
            }
        assertTrue(violations.isEmpty(), "发现暗色分支：${violations.joinToString()}")
    }

    @Test
    fun `故意写暗色分支会被守卫抓到`() {
        val dir = createTempDirectory("dark-branch-guard").toFile()
        try {
            val bad = dir.resolve("Component.kt")
            bad.writeText(
                """
                |val dark = isSystemInDarkTheme()
                |val mode = NonThemeMode.Dark
                |val c1 = NonDarkColors()
                |val c2 = NonLightColors()
                |
                """.trimMargin(),
            )
            val violations = SourceGuard.findDarkBranchViolations(dir)
            assertEquals(4, violations.size, "故意违规没有被全部抓到：${violations.joinToString()}")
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

            val violations = SourceGuard.findDarkBranchViolations(dir, setOf("com/non/ui/theme/NonTheme.kt"))
            assertEquals(1, violations.size, "components/NonTheme.kt 应被当作普通组件抓到")
        } finally {
            dir.deleteRecursively()
        }
    }
}
