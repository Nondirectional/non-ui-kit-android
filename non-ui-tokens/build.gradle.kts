// non-ui-tokens：纯 JVM 模块（PRD R2）。
// 刻意不依赖任何 Android / Compose artifact —— Compose 的 ui-graphics 只发布 Android stubs
// variants，JVM 模块解析它只会拿到空桩（编译过、运行崩）。设计依据：父任务 design.md §1.1。
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    // PRD R2：JDK 21 toolchain
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

dependencies {
    // 令牌一致性测试用 kotlin.test（design §5.1 纯 JVM 层）
    testImplementation(libs.kotlin.test)
    // 字段名锁用 NonColors::class.memberProperties；kotlin-reflect 不在 stdlib 里，需测试期显式声明。
    testImplementation(kotlin("reflect"))
}
