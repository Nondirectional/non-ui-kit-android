// 插件仓库：本工程所有 Gradle 插件（AGP / Kotlin / ktlint / detekt）都从这里解析。
// 新手提示：pluginManagement 必须放在 settings.gradle.kts 最前面，且优先于 dependencyResolutionManagement。
pluginManagement {
    repositories {
        google {
            content {
                // AGP 及 com.android.* / androidx.* 的部分 artifact 只在 Google Maven；
                // includeGroup 过滤可加快解析、避免误从 google() 拉 Maven Central 的包。
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

// 依赖仓库：模块代码的第三方依赖（Compose BOM、Robolectric 等）从这里解析。
// 在 settings 里统一声明后，子项目的 build.gradle.kts 不得再写 repositories {}（PROJECT 策略）。
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "non-ui-kit-android"

// PRD R2：5 模块固定布局，后续子任务不得增删模块
include(":non-ui-tokens")
include(":non-ui-icons")
include(":non-ui")
include(":non-ui-markdown")
include(":sample-app")
