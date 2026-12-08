# Kotlin 风格

> 依据：子任务 1 实证 + 蓝本 `cn.ts` / `Button.tsx` 的 JSDoc 风格。

## 格式

- ktlint `kotlin_official`，4 空格，文件末尾换行。CI 由 `./gradlew ktlintCheck` 守卫。
- 包路径与 `namespace` 一致（`com.non.ui` / `com.non.ui.tokens` / `com.non.ui.icons` / `com.non.ui.markdown` / `com.non.ui.sample`）。

## Gradle Kotlin DSL

### Gotcha：KGP 2.4 已移除 `kotlinOptions {}`

```kotlin
// ❌ Wrong（KGP 2.4 报 unresolved）
android {
    kotlinOptions { jvmTarget = "17" }
}

// ✅ Correct
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
android {
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }   // 必须与 compileOptions 一致
    }
}
```

**为什么**：KGP 2.4 起 `kotlinOptions` 扩展被移除；`jvmTarget` 与 `compileOptions` 不一致会直接编译失败。

### `android.useAndroidX=true` 必配

`gradle.properties` 里没有它，`checkDebugAarMetadata` 直接拒绝。

## KDoc 即文档（D-蓝本 JSDoc 纪律）

每个公开 `@Composable` / fun / class / val 带中文 KDoc，结构对照蓝本 JSDoc：一句定位 + 参数语义 + 设计动机 / 坑。
（待子任务 6 首批组件落地后补真实示例。）

正文其余部分待 00-bootstrap-guidelines 回填。
