package com.non.ui.tokens

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 颜色字面量禁令：三个 Compose 模块零字面量，tokens 主源码只有明暗两个白名单文件可写。 */
class ColorLiteralGuardTest {
    @Test
    fun `三个 Compose 模块主源码没有颜色字面量`() {
        val roots = SourceGuard.guardedRootsOrSkip()
        if (roots.isEmpty()) return
        val violations =
            roots.flatMap { root ->
                val files = SourceGuard.ktFiles(root)
                assertTrue(files.isNotEmpty(), "守卫没有扫到任何源码：${root.path}")
                SourceGuard.findColorLiterals(root)
            }
        assertTrue(violations.isEmpty(), "发现颜色字面量：${violations.joinToString()}")
    }

    @Test
    fun `tokens 主源码只有明暗两个文件写颜色字面量`() {
        val root = File("src/main/kotlin")
        val files = SourceGuard.ktFiles(root)
        assertTrue(files.isNotEmpty(), "守卫没有扫到令牌源码：${root.path}")
        val violations =
            SourceGuard.findColorLiterals(
                root,
                setOf("com/non/ui/tokens/NonLightColors.kt", "com/non/ui/tokens/NonDarkColors.kt"),
            )
        assertTrue(violations.isEmpty(), "白名单之外出现颜色字面量：${violations.joinToString()}")
    }

    @Test
    fun `故意写颜色字面量会被守卫抓到`() {
        val dir = createTempDirectory("color-literal-guard").toFile()
        try {
            val bad = dir.resolve("Violation.kt")
            bad.writeText(
                """
                |val a = Color(0xFF000000)
                |val b = Color(1f, 0.5f, 0f)
                |val c = Color(red = 1f, green = 1f, blue = 1f)
                |val d = Color.White.copy(alpha = 0.5f)
                |val e = Color(android.graphics.Color.RED)
                |val f = Color(android.graphics.Color.parseColor("#123456"))
                |
                """.trimMargin(),
            )
            val violations = SourceGuard.findColorLiterals(dir)
            assertEquals(6, violations.size, "故意违规没有被全部抓到：${violations.joinToString()}")
        } finally {
            dir.deleteRecursively()
        }
    }
}
