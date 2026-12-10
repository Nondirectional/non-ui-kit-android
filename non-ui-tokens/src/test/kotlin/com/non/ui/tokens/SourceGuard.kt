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

    /** 绕过 LocalNonColors 去读 M3 配色。 */
    private val materialThemeColorScheme = Regex("MaterialTheme\\.colorScheme|LocalColorScheme\\.current")

    /**
     * 「系统明暗解析」规则：解析系统主题或直接取明暗令牌实例，**全仓零豁免**——
     * 只有 NonTheme.kt 应该做这种事；ThemeToggle 若真写了 `isSystemInDarkTheme()`
     * 也必须被抓到（旧实现整文件放行是盲区）。
     */
    private val systemDarkResolution = Regex("isSystemInDarkTheme|NonDarkColors\\(\\)|NonLightColors\\(\\)")

    /**
     * 「枚举字面量」规则：组件里出现 `NonThemeMode.Dark / .Light` 字面量就意味着
     * 自行分支明暗；仅 ThemeToggle 的穷尽 `when(mode)`（mode → 图标/文案映射）豁免，
     * 白名单由调用方显式传参，不做默认值（默认值会静默放宽未来调用者的豁免范围）。
     */
    private val themeModeEnumLiteral = Regex("NonThemeMode\\.(Dark|Light)")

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

    /**
     * 颜色字面量白名单：icons 模块整目录。前缀按相对路径对三个扫描根全局生效，
     * 不要在 non-ui / non-ui-markdown 里建 com/non/ui/icons/ 子目录，否则会被静默豁免。
     *
     * ImageVector 构建时必须给 stroke 一个具体 Brush，这里统一用 Color.Black 占位；
     * 渲染层 Icon(tint = …) 会覆盖它，蓝本的 stroke="currentColor" 在 Compose 没有等价写法。
     */
    private val colorLiteralWhitelist = setOf("com/non/ui/icons/")

    /**
     * 扫描颜色字面量；白名单按相对扫描根的路径匹配。
     *
     * 白名单项以 / 结尾时表示整目录豁免，否则按单个相对路径精确匹配；
     * 这样既不会退回文件名匹配，也能让 icons 模块所有 Icon*.kt 共享一条规则。
     */
    fun findColorLiterals(
        root: File,
        whitelist: Set<String> = colorLiteralWhitelist,
    ): List<GuardViolation> =
        scan(root, colorLiteral) { file ->
            val relativePath = file.relativeTo(root).path
            relativePath in whitelist ||
                whitelist.any { entry -> entry.endsWith("/") && relativePath.startsWith(entry) }
        }

    /**
     * 「系统明暗解析」的合法调用点：只有 NonTheme.kt（主题入口的三态解析）。
     * 注意 ThemeToggle.kt **不在**此名单——它只做 mode → 图标/文案映射，
     * 若哪天有人往里写 isSystemInDarkTheme() 守卫必须报错。
     */
    val systemDarkResolutionAllowed: Set<String> = setOf("com/non/ui/theme/NonTheme.kt")

    /** 扫描系统明暗解析；[allowedRelativePaths] 为空即零豁免。 */
    fun findSystemDarkResolutionViolations(
        root: File,
        allowedRelativePaths: Set<String> = emptySet(),
    ): List<GuardViolation> = scan(root, systemDarkResolution, allowedRelativePaths)

    /** 扫描枚举字面量；[allowedRelativePaths] 仅 ThemeToggle 一处，显式传参。 */
    fun findThemeModeEnumLiteralViolations(
        root: File,
        allowedRelativePaths: Set<String> = emptySet(),
    ): List<GuardViolation> = scan(root, themeModeEnumLiteral, allowedRelativePaths)

    /** 扫描读取 M3 配色的写法；主题入口用构造式调用 MaterialTheme(colorScheme = …)，不会被命中。 */
    fun findMaterialThemeReads(root: File): List<GuardViolation> = scan(root, materialThemeColorScheme)

    /** 按相对路径集合豁免的扫描入口：调用点只传集合，豁免规则在此收口。 */
    private fun scan(
        root: File,
        pattern: Regex,
        allowedRelativePaths: Set<String>,
    ): List<GuardViolation> = scan(root, pattern) { file -> file.relativeTo(root).path in allowedRelativePaths }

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
