import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// non-ui-icons：Android 库，后续放 37 个 ImageVector 图标（子任务 3）。
// 这里的 android {} 块是 3 个 Android 库模块的统一模板，各模块只差依赖。
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    // AGP 8 起用 namespace 替代 Manifest 里的 package 属性
    namespace = "com.non.ui.icons"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        // PRD R2：不启用 core library desugaring（minSdk 26 无需）
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // JVM target 用 toolchain 统一到 21（Gradle 跑在 JDK 21 上）
    kotlin {
        // jvmTarget 必须与 compileOptions 的 17 一致，否则 Java/Kotlin 编译任务 JVM target 不一致直接报错；
        // Kotlin/Gradle 编译器进程本身仍运行在 JDK 21 上
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    // PRD R5：Robolectric 要读资源，unitTests 必须包含 Android 资源
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":non-ui-tokens"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)

    // PRD R2 测试依赖清单（本模块暂无测试，依赖先备齐）
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    // ui-test-manifest 注册 Robolectric 需要的 ComponentActivity。ui-test-junit4 已把它列为 compile 依赖，
    // 此处显式声明是冗余保险——确保 testReleaseUnitTest（build 会跑）的 classpath 一定有它
    testImplementation(libs.compose.ui.test.manifest)
}
