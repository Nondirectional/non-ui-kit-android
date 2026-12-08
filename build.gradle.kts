import com.android.build.gradle.LibraryExtension
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.plugins.JavaPluginExtension

/*
 * 根构建脚本只做三件「跨模块统一」的事（细节都在各模块自己的 build.gradle.kts）：
 *  1. 声明全部插件版本（apply false，子模块用 alias 引用）；
 *  2. subprojects {} 里统一 group / version / ktlint / detekt / maven-publish（PRD R3 / R4）；
 *  3. 不写任何依赖仓库（仓库统一在 settings.gradle.kts 管理）。
 */

plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    // Kotlin 2.x 的 Compose 编译器插件：版本与 Kotlin 一致（见 libs.versions.toml）
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}

// 插件 id 抽成常量：subprojects 块里不能用类型安全的 libs.plugins 访问器
val pluginKotlinJvm = "org.jetbrains.kotlin.jvm"
val pluginAndroidLibrary = "com.android.library"

subprojects {
    // PRD R3：全仓库统一坐标，5 个模块不用各写一遍
    group = "com.non.ui"
    version = "0.1.0"

    // ---- PRD R4：静态检查，5 个模块统一应用 ----
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")
    extensions.configure<DetektExtension> {
        // 默认规则全开，只在本仓库 detekt.yml 里写覆盖项
        buildUponDefaultConfig = true
        config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    }

    // ---- PRD R3：maven-publish，按插件类型守卫 ----
    // 注意：non-ui-tokens 是纯 JVM（kotlin("jvm")），绝不能碰 AGP 的任何 API，
    // 所以 Android / JVM 两条路径分别用 plugins.withId 守卫，互不干扰。
    apply(plugin = "org.gradle.maven-publish")

    // Android 库模块：发布 release variant 的 AAR（research §D2 模板）
    plugins.withId(pluginAndroidLibrary) {
        extensions.configure<LibraryExtension>("android") {
            publishing {
                singleVariant("release") {
                    withSourcesJar()
                }
            }
        }
        // components["release"] 要等 AGP 配置阶段结束才存在，必须放 afterEvaluate
        afterEvaluate {
            extensions.configure<PublishingExtension>("publishing") {
                publications {
                    register<MavenPublication>("release") {
                        from(components["release"])
                        // groupId / version 继承上面统一设置的 group / version
                        artifactId = project.name
                    }
                }
            }
        }
    }

    // 纯 JVM 模块（non-ui-tokens）：发布 java component 的 JAR
    plugins.withId(pluginKotlinJvm) {
        extensions.configure<JavaPluginExtension>("java") {
            withSourcesJar()
        }
        extensions.configure<PublishingExtension>("publishing") {
            publications {
                register<MavenPublication>("release") {
                    from(components["java"])
                    artifactId = project.name
                }
            }
        }
    }
}
