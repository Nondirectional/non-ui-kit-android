package com.non.ui.tokens

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 禁止绕过 LocalNonColors 去读 M3 配色：组件只许从 LocalNonColors.current 取色。 */
class MaterialThemeGuardTest {
    @Test
    fun `三个 Compose 模块主源码不读 MaterialTheme 配色`() {
        val roots = SourceGuard.guardedRootsOrSkip()
        if (roots.isEmpty()) return
        val violations =
            roots.flatMap { root ->
                val files = SourceGuard.ktFiles(root)
                assertTrue(files.isNotEmpty(), "守卫没有扫到任何源码：${root.path}")
                SourceGuard.findMaterialThemeReads(root)
            }
        assertTrue(violations.isEmpty(), "发现读取 M3 配色：${violations.joinToString()}")
    }

    @Test
    fun `故意读 MaterialTheme 配色会被守卫抓到`() {
        val dir = createTempDirectory("material-theme-guard").toFile()
        try {
            val bad = dir.resolve("Component.kt")
            val source =
                """
                |val a = MaterialTheme.colorScheme.primary
                |val b = LocalColorScheme.current.surface
                |MaterialTheme(colorScheme = cs, content = { })
                |
                """.trimMargin()
            bad.writeText(source)
            val violations = SourceGuard.findMaterialThemeReads(dir)
            assertEquals(
                2,
                violations.size,
                "构造式 MaterialTheme(colorScheme = …) 不应命中，读取应命中：${violations.joinToString()}",
            )
        } finally {
            dir.deleteRecursively()
        }
    }
}
