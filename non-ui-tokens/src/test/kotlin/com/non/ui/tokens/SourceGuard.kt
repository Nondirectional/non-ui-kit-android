package com.non.ui.tokens

import java.io.File

/** 一条源码守卫违规记录：文件、行号与命中文本。 */
internal data class GuardViolation(
    val file: File,
    val line: Int,
    val text: String,
) {
    override fun toString(): String = "${file.name}:$line: ${text.trim()}"
}

/**
 * 三条纯 JVM 守卫共用的源码扫描工具；接受任意根目录，便于「故意违规」自证。
 *
 * 扫描范围是三个含 Compose 代码的模块（non-ui / non-ui-icons / non-ui-markdown），由 [guardedRoots] 给出。
 * 白名单按「相对扫描根的路径」匹配而非文件名，避免 components/ 下同名文件被误放行。
 */
internal object SourceGuard {
    /** 颜色字面量：Compose Color 的 0x 十六进制、Float 分量、命名参数、常量，以及 android.graphics.Color 的构造。 */
    private val colorLiteral =
        Regex(
            "Color\\((0x|[0-9]+(\\.[0-9]+)?f\\b|red\\s*=)|" +
                "Color\\.(Red|Green|Blue|Black|White|Gray|Yellow|Cyan|Magenta|DarkGray|LightGray|Transparent)\\b|" +
                "android\\.graphics\\.Color\\.(parseColor|rgb|argb|RED|GREEN|BLUE|BLACK|WHITE|" +
                "GRAY|DKGRAY|LTGRAY|YELLOW|CYAN|MAGENTA)\\b",
        )

    /** 暗色分支：系统主题解析、显式明暗模式、直接取明暗令牌实例。 */
    private val darkBranch =
        Regex("isSystemInDarkTheme|NonThemeMode\\.(Dark|Light)|NonDarkColors\\(\\)|NonLightColors\\(\\)")

    /** 绕过 LocalNonColors 去读 M3 配色。 */
    private val materialThemeColorScheme = Regex("MaterialTheme\\.colorScheme|LocalColorScheme\\.current")

    /** 三个含 Compose 代码的模块源码根（相对 non-ui-tokens 模块目录）。 */
    val guardedRoots: List<File> =
        listOf(
            "../non-ui/src/main/kotlin",
            "../non-ui-icons/src/main/kotlin",
            "../non-ui-markdown/src/main/kotlin",
        ).map(::File)

    /**
     * 返回存在的模块源码根；任一根缺失时默认 fail（守卫静默跳过等于没有守卫）。
     * 本地调试单个测试文件时可加 -Dnon.ui.guard.skip=true 降级为跳过。
     */
    fun guardedRootsOrSkip(): List<File> {
        val present = guardedRoots.filter { it.exists() }
        if (present.size == guardedRoots.size) return present
        val missing = guardedRoots.filterNot { it.exists() }.joinToString { it.path }
        check(System.getProperty("non.ui.guard.skip") == "true") {
            "守卫找不到模块源码根（$missing）。Gradle 下工作目录应为 non-ui-tokens/；" +
                "从其他目录运行时请加 -Dnon.ui.guard.skip=true（仅限本地调试）。"
        }
        println("跳过源码守卫：找不到 $missing（non.ui.guard.skip=true）")
        return emptyList()
    }

    /** 递归列出根目录下所有 .kt 文件；排序让失败信息稳定可复现。 */
    fun ktFiles(root: File): List<File> =
        root
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
            .sortedBy { it.path }

    /** 扫描颜色字面量；白名单按相对路径匹配，明暗令牌文件是唯一允许写 ULong 字面量的地方。 */
    fun findColorLiterals(
        root: File,
        whitelist: Set<String> = emptySet(),
    ): List<GuardViolation> = scan(root, colorLiteral) { file -> file.relativeTo(root).path in whitelist }

    /** 扫描暗色分支；除 allowedRelativePaths 外不得解析系统主题或显式明暗模式。 */
    fun findDarkBranchViolations(
        root: File,
        allowedRelativePaths: Set<String> = emptySet(),
    ): List<GuardViolation> = scan(root, darkBranch) { file -> file.relativeTo(root).path in allowedRelativePaths }

    /** 扫描读取 M3 配色的写法；主题入口用构造式调用 MaterialTheme(colorScheme = …)，不会被命中。 */
    fun findMaterialThemeReads(root: File): List<GuardViolation> = scan(root, materialThemeColorScheme)

    private fun scan(
        root: File,
        pattern: Regex,
        isWhitelisted: (File) -> Boolean = { false },
    ): List<GuardViolation> {
        val violations = mutableListOf<GuardViolation>()
        ktFiles(root).filterNot(isWhitelisted).forEach { file ->
            file.useLines { lines ->
                lines.forEachIndexed { index, line ->
                    if (pattern.containsMatchIn(line)) {
                        violations.add(GuardViolation(file, index + 1, line))
                    }
                }
            }
        }
        return violations
    }
}
