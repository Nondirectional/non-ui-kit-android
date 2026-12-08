import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// sample-app：演示 App（对应蓝本 template/），不发布到 Maven。
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.non.ui.sample"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.non.ui.sample"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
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
}

dependencies {
    implementation(project(":non-ui-tokens"))
    implementation(project(":non-ui-icons"))
    implementation(project(":non-ui"))
    implementation(project(":non-ui-markdown"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    // IDE 预览用（不打进 release 行为，App 模块惯例 debugImplementation）
    debugImplementation(libs.compose.ui.tooling)
}
