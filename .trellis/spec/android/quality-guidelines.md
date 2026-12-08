# 质量守则

> 依据：子任务 1（12-08-01-scaffold）实证。每条都附「为什么」与可执行命令。

## 版本基线（`gradle/libs.versions.toml`，不要自行升降）

| 项 | 值 | 备注 |
|---|---|---|
| Kotlin | 2.4.10 | `org.jetbrains.kotlin.plugin.compose` 同版 |
| AGP | 8.13.0 | compileSdk 36 需 AGP ≥ 8.10 |
| Gradle | 8.14.3 | AGP 8.13 最低 ≥ 8.13 |
| Compose BOM | **2026.06.01**（ui 1.11.4 / material3 1.4.0） | 见下方 Gotcha |
| Robolectric | 4.18.1 | |
| ktlint-gradle / detekt | 15.0.0 / 1.23.8 | |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 | **不配** core library desugaring（minSdk 26 的 `java.time` 原生可用） |
| JDK（跑 Gradle） | 21 | Robolectric SDK 36 要求 |
| jvmTarget / compileOptions | 17 / 17 | 二者**必须一致**，否则编译报错 |

### Gotcha：Compose BOM 与 AGP 版本硬耦合（aar-metadata 检查）

> **Compose 新线的 AAR 内含 `aar-metadata.properties`，`minAndroidGradlePluginVersion` 由 `checkDebugAarMetadata` 强制校验，不满足直接 BUILD FAILED。**
>
> 实测：BOM `2026.12.00`（m3 1.5.0 / ui 1.13.1 / core 1.19.0）全部要求 **AGP ≥ 9.1.0**；AGP 8.13 下报
> `Dependency 'androidx.compose.material3:material3-android:1.5.0' requires Android Gradle plugin 9.1.0 or higher`。
> BOM `2026.06.01` 要求 AGP ≥ 8.6 / compileSdk ≥ 35，与 AGP 8.13 + compileSdk 36 兼容。
>
> **升 BOM 前必查**：`./gradlew :non-ui:checkDebugAarMetadata`。升到 2026.12.00+ 要连 AGP 9.x 一起迁（内置 Kotlin、`kotlin-android` 插件消失），是独立的大任务。
> research 报告 `compose-builtin-capabilities.md` §A 已加勘误；该报告 §B 的 API 状态按 1.5.0 写，1.4.0 的实际状态见父任务 `design.md` §7「Compose BOM 版本」行。

## ktlint

- 插件 `org.jlleitschuh.gradle.ktlint` 15.0.0，`.editorconfig` 设 `ktlint_code_style = ktlint_official`、4 空格。
- 每个模块自动应用（根 `build.gradle.kts` `subprojects {}`），不要在模块里重复 apply。
- 验证：`./gradlew ktlintCheck`（报告在各模块 `build/reports/ktlint/`）。

## detekt

- 插件 `io.gitlab.arturbosch.detekt` 1.23.8，`buildUponDefaultConfig = true`，`config/detekt/detekt.yml` **只写覆盖项**（当前为空）。
- 验证：`./gradlew detekt`（报告 `build/reports/detekt/detekt.xml`）。

## maven-publish（D4）

- 根 `subprojects {}` 对**所有**子项目 apply `maven-publish`，但只对两类插件注册 publication：
  - `plugins.withId("com.android.library")` → `android { publishing { singleVariant("release") { withSourcesJar() } } }` + `afterEvaluate { from(components["release"]) }`
  - `plugins.withId("org.jetbrains.kotlin.jvm")` → `java { withSourcesJar() }` + `from(components["java"])`
- `sample-app`（application）不匹配任一守卫 → 零 publication → `publishToMavenLocal` NO-SOURCE 跳过，**不报错**。
- `components["release"]` **必须在 `afterEvaluate` 内**（AGP 配置阶段结束才存在）。
- `group = "com.non.ui"` / `version = "0.1.0"` 在 `subprojects {}` 统一设；`artifactId = project.name`。
- 验证：`./gradlew publishToMavenLocal && ls ~/.m2/repository/com/non/ui/*/0.1.0/`——4 模块各应有 `.pom` + `.aar`/`.jar` + `.module` + `-sources.jar`。

### Convention：库模块对下游用 `api`，不是 `implementation`

```kotlin
// non-ui/build.gradle.kts
api(project(":non-ui-tokens"))          // NonColors 出现在公开签名里
api(project(":non-ui-icons"))           // ImageVector 出现在公开签名里
api(platform(libs.compose.bom))
api(libs.compose.material3)             // Modifier / Color 出现在公开签名里
implementation(libs.compose.ui.tooling.preview)   // 只在 preview 用，不暴露
```

**为什么**：公开 `@Composable` 签名含 `NonColors` / `ImageVector` / `Color` / `Modifier`，用 `implementation` 消费方编译失败。
**规则**：出现在公开 API 签名里的类型 → `api`；只在实现内部用的 → `implementation`。

### Gotcha：版本目录 alias 不能含保留字

`libs.versions.toml` 的 alias 含 `class`（如 `compose-material3-window-size-class`）时，Gradle 8.x 生成 type-safe accessor 直接编译失败。别名去掉保留字（`compose-material3-window-size`），artifact 坐标在条目里写全（`name = "material3-window-size-class"`）。

### 已知问题：ktlint 15.0.0 对 AGP 模块测试源集 NO-SOURCE

`:non-ui:ktlintTestDebugSourceSetCheck` 报 `NO-SOURCE`——AGP 模块的**测试源实际未被 ktlint 扫描**（空真覆盖；主源集正常，`non-ui-tokens` 纯 JVM 模块也正常）。含义：不要相信「ktlintCheck 绿 = 测试文件干净」；测试文件风格靠评审把关。升级 ktlint 插件时复查此问题是否修复。

## 本机环境

- Android SDK：`~/Android/Sdk`（`ANDROID_HOME` 已入 `~/.bashrc`）；项目根 `local.properties`（gitignore）写 `sdk.dir`。
- 装了：`platforms;android-36`、`build-tools;36.0.0`、`platform-tools`、`cmdline-tools;latest`。

正文其余部分待 00-bootstrap-guidelines 用真实组件代码回填。
