import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// non-ui：主组件库（38 组件 + NonTheme + 工具函数），Android 库模块。
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.non.ui"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        // PRD R2：不启用 core library desugaring（minSdk 26 无需）
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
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

    // Robolectric Compose 测试（PRD R5 的 AC3 验证点在本模块）
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    api(project(":non-ui-tokens"))
    api(project(":non-ui-icons"))

    implementation(platform(libs.compose.bom))
    api(libs.compose.material3)
    api(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)

    // PRD R2 测试依赖清单：JUnit4（Robolectric runner）+ Robolectric + Compose 测试 + androidx.test
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test) // kotlin.test.assertEquals 支持 Float 绝对误差 + message
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    // ui-test-manifest 注册 Robolectric 需要的 ComponentActivity。ui-test-junit4 已把它列为 compile 依赖，
    // 此处显式声明是冗余保险——确保 testReleaseUnitTest（build 会跑）的 classpath 一定有它
    testImplementation(libs.compose.ui.test.manifest)
}
