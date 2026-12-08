import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// non-ui-markdown：Markdown 渲染模块，Markwon 依赖隔离于此（子任务 15 引入 Markwon，本任务不引）。
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.non.ui.markdown"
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

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":non-ui-tokens"))
    // PRD R2：依赖 non-ui（Markdown 组件要用 InlineCode 等公共件）
    implementation(project(":non-ui"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)

    // 注意：Markwon 本子任务不引，留子任务 15
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    // ui-test-manifest 注册 Robolectric 需要的 ComponentActivity。ui-test-junit4 已把它列为 compile 依赖，
    // 此处显式声明是冗余保险——确保 testReleaseUnitTest（build 会跑）的 classpath 一定有它
    testImplementation(libs.compose.ui.test.manifest)
}
