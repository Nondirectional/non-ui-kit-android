# 子任务 1：工程脚手架 + Android SDK 安装 + spec 骨架

> 父任务：`.trellis/tasks/12-08-non-ui-kit`（design.md / implement.md 在那里，本 PRD 用 § 引用）。
> 这是 16 个子任务的第一个，产出是**所有后续子任务的地基**：工程能构建、能测试、能发布，spec 目录就位。

## Goal

在 `/home/non/Projects/non-ui-kit-android` 建立可构建、可测试、可 `publishToMavenLocal` 的 5 模块 Gradle 工程，
并把 `.trellis/spec/` 从 fullstack Web 模板重组为 Android 组件库的模块化规范骨架。

## 前置条件（必须先做）

本机 **无 Android SDK**（PRD 父任务「本机环境」）。需安装：
- Android cmdline-tools → `sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"`
- 设 `ANDROID_HOME`（建议 `$HOME/Android/Sdk`），写 `local.properties`（gitignore）
- 若下载慢，可用镜像（如 `mirrors.cloud.tencent.com/AndroidSDK`，`sdkmanager --no_https --proxy=http --proxy_host=...`）

**授权**：用户已批准在本机安装 Android SDK（约 1–2 GB）。

## Requirements

### R1 Git 与仓库
- `git init`，默认分支 `main`；`.gitignore` 含：`local.properties`、`.gradle/`、`build/`、`*/build/`、`.idea/`、`*.iml`、`.DS_Store`、`.kotlin/`。
- 首次 commit 在所有产出完成后由主会话执行（worker 不 commit）。

### R2 Gradle 多模块工程（design §1.1 / §1.2）
- `settings.gradle.kts`：5 模块 `non-ui-tokens` / `non-ui-icons` / `non-ui` / `non-ui-markdown` / `sample-app`；`dependencyResolutionManagement { repositories { google(); mavenCentral() } }`。
- `gradle/libs.versions.toml` 版本基线（**严格按此表，不要自行升降**）：

  | 项 | 值 |
  |---|---|
  | Kotlin | `2.4.10`（design A2 示例版本） |
  | Compose Compiler 插件 | `org.jetbrains.kotlin.plugin.compose` = Kotlin 同版 |
  | AGP | `8.13.0`（≥ 8.10 支持 compileSdk 36；8.13 内置 R8 支持 Kotlin 2.x） |
  | Gradle wrapper | `8.14.3`（AGP 8.13 最低要求 ≥ 8.13；选 8.14 稳定线） |
  | Compose BOM | `2026.12.00` |
  | material3 | 随 BOM（1.5.0） |
  | Robolectric | `4.18.1` |
  | JUnit | `4.13.2`（Robolectric 用 JUnit4 runner）+ kotlin.test |
  | ktlint-gradle 插件 | `org.jlleitschuh.gradle.ktlint` `15.0.0` |
  | detekt 插件 | `io.gitlab.arturbosch.detekt` `1.23.8` |
  | `compileSdk` / `targetSdk` / `minSdk` | 36 / 36 / 26 |
  | JDK toolchain | 21 |

  > 若 AGP 8.13.0 + Gradle 8.14.3 组合在构建时报版本不兼容，**只允许**在 AGP ≥ 8.10 且 Gradle 满足 AGP 最低要求的前提下调整，并在回报里写明实际用的版本。

- `non-ui-tokens/build.gradle.kts`：`kotlin("jvm")`，**无任何 Android / Compose 依赖**；`java { toolchain.languageVersion = 21 }`。
- `non-ui-icons` / `non-ui` / `non-ui-markdown` 的 `build.gradle.kts`：`com.android.library` + `org.jetbrains.kotlin.android` + compose 插件；`compileSdk=36`、`minSdk=26`、**不配 `isCoreLibraryDesugaringEnabled`**；`buildFeatures { compose = true }`；`compileOptions { sourceCompatibility = targetCompatibility = JavaVersion.VERSION_17 }`（AGP 要求 17+ 即可，JDK 21 跑 Gradle）；`kotlin { jvmToolchain(21) }` 或显式 `kotlinOptions.jvmTarget`；`testOptions { unitTests { isIncludeAndroidResources = true } }`。
  - 依赖：`non-ui-icons` → `api(project(":non-ui-tokens"))`；`non-ui` → `api`(tokens + icons + `compose BOM` + `material3` + `ui`) + `implementation`(`ui-tooling-preview`)；`non-ui-markdown` → `api`(tokens + `non-ui`)（Markwon 本子任务**不引**，留子任务 15）。**口径说明（reviewer 修正）**：公开 API 签名会暴露 `NonColors` / `ImageVector` / `Color` / `Modifier`，库模块对下游必须用 `api` 而非 `implementation`，否则消费方编译失败；后续子任务**不要**改回 `implementation`。
  - 测试依赖：`testImplementation("junit:junit")` + `org.robolectric:robolectric` + `androidx.compose.ui:ui-test-junit4` + `androidx.test:core` + `debugImplementation("androidx.compose.ui:ui-test-manifest")`。
- `sample-app/build.gradle.kts`：`com.android.application` + compose；`applicationId = "com.non.ui.sample"`；`minSdk 26 / targetSdk 36`；依赖 4 个库模块；一个 `MainActivity : ComponentActivity` + `setContent { Text("non-ui") }`。

### R3 maven-publish（design §8，D4）
- 4 个库模块各配：`plugins { id("maven-publish") }`；Android 模块 `android { publishing { singleVariant("release") { withSourcesJar() } } }`；`afterEvaluate { publishing { publications { create<MavenPublication>("release") { from(components["release"]); groupId = "com.non.ui"; artifactId = <模块名>; version = "0.1.0" } } } }`。
- `non-ui-tokens`（JVM）用 `java { withSourcesJar() }` + `from(components["java"])`。
- 根 `build.gradle.kts` 的 `subprojects { }` 里统一配 `group`/`version`，避免 5 处重复。
- **不配** JitPack `jitpack.yml`（D4：首版不搭 JitPack）。

### R4 静态检查
- 根 `build.gradle.kts`：`plugins { id("org.jlleitschuh.gradle.ktlint") version "15.0.0" apply false; id("io.gitlab.arturbosch.detekt") version "1.23.8" apply false }`；`subprojects { apply<...>(); configure<DetektExtension> { ... } }`。
- `detekt` 配置：`config.setFrom(files("$rootDir/config/detekt/detekt.yml"))` 用默认配置，`buildUponDefaultConfig = true`。
- `ktlint`：用默认 `.editorconfig`；在根加 `.editorconfig`（`ktlint_code_style = kotlin_official`，4 空格缩进）。

### R5 测试基建（design §5，D6）
- `non-ui-tokens/src/test/kotlin/.../SmokeTest.kt`：一个纯 JVM `1 + 1 == 2` 测试，验证 `kotlin("jvm")` 模块测试链路。
- `non-ui/src/test/kotlin/com/non/ui/RobolectricSmokeTest.kt`：`@RunWith(RobolectricTestRunner::class)` `@Config(sdk = [36])` + `createComposeRule()` + `setContent { Text("hi") }` + `onNodeWithText("hi").assertIsDisplayed()`。**这是 Robolectric 4.18 + SDK 36 + JDK 21 的验证点，必须跑通。**
- `sample-app` 不写测试。
- `non-ui-icons` / `non-ui-markdown` 本子任务不写测试（无代码），但 `build.gradle.kts` 必须能 `assembleDebug`。

### R6 `.trellis/spec/` 重组（design D9）
- 删除 `.trellis/spec/backend/` 与 `.trellis/spec/frontend/`。
- 新建：
  ```
  .trellis/spec/android/index.md           ← 跨模块通用规范入口（Pre-Development Checklist + Quality Check 两节骨架）
  .trellis/spec/android/kotlin-style.md
  .trellis/spec/android/compose-conventions.md   ← 章节标题按 design §3（纯受控 / 样式对象 / modifier / 无障碍 / 文案）
  .trellis/spec/android/testing.md                ← 章节标题按 design §5（两层 / 同目录共置 / 守卫测试 / 盲区）
  .trellis/spec/android/quality-guidelines.md     ← ktlint / detekt / 守卫测试 / publishToMavenLocal
  .trellis/spec/tokens/index.md
  .trellis/spec/tokens/token-naming.md            ← 22 色命名 / 明暗成对 / NonColor ULong 打包 / 颜色字面量禁令
  .trellis/spec/components/index.md
  .trellis/spec/components/style-objects.md       ← XxxStyle / XxxStyles.resolve 范式
  .trellis/spec/components/popups.md              ← NonPopup / NonPickerTrigger / SearchableList
  .trellis/spec/markdown/index.md
  .trellis/spec/markdown/markwon-bridge.md         ← MarkwonTheme / streaming
  ```
  每个 `index.md` 只写：模块职责一句话 + Pre-Development Checklist（列本目录文件）+ Quality Check（列验证命令）+ 「正文待 00-bootstrap-guidelines 回填」。各 `*.md` 只写章节标题（## 开头）+ 一行「待回填」。**不写规范正文**（那是 `00-bootstrap-guidelines` 的工作，子任务 16 收口）。
- 保留 `.trellis/spec/guides/` 不动。
- 修改 `.trellis/tasks/00-bootstrap-guidelines/prd.md`：把「Spec files to populate」表的 `backend/*` / `frontend/*` 行替换为上述新文件列表；Status 复选框同步。

### R7 `local.properties` 与环境
- `local.properties` 写 `sdk.dir=<ANDROID_HOME>`（gitignore）；同时在 `~/.bashrc` 或 `~/.profile` 追加 `export ANDROID_HOME=...`（若用户 shell 配置存在）。

## Acceptance Criteria

- [x] **AC1** `./gradlew build` 全绿（含 5 模块 `assemble` + `non-ui-tokens:test` + `non-ui:testDebugUnitTest`）。
- [x] **AC2** `./gradlew ktlintCheck detekt` 零告警。
- [x] **AC3** `./gradlew :non-ui:testDebugUnitTest` 中 `RobolectricSmokeTest` 通过（SDK 36 + JDK 21 验证点）。
- [x] **AC4** `./gradlew publishToMavenLocal` 成功；`~/.m2/repository/com/non/ui/{non-ui-tokens,non-ui-icons,non-ui,non-ui-markdown}/0.1.0/` 各有 `.pom` + `.jar`/`.aar` + `-sources.jar`。
- [x] **AC5** `./gradlew :sample-app:assembleDebug` 成功，产出 `sample-app/build/outputs/apk/debug/sample-app-debug.apk`。
- [x] **AC6** `grep -r "isCoreLibraryDesugaringEnabled" --include=*.kts .` 为空；`grep -r "minSdk" --include=*.kts .` 全部为 26。
- [x] **AC7** `.trellis/spec/{backend,frontend}/` 不存在；`.trellis/spec/{android,tokens,components,markdown}/index.md` 存在且含 Pre-Development Checklist + Quality Check 两节；`00-bootstrap-guidelines/prd.md` 指向新结构。
- [x] **AC8** `git status` 干净（已 init + 首次 commit 由主会话完成）；`.gitignore` 含 `local.properties`。
- [x] **AC9** worker 回报里列出：实际使用的 AGP / Gradle / Kotlin / Robolectric 版本、Android SDK 安装路径、`publishToMavenLocal` 产物清单、构建耗时。

## Out of Scope

- 任何组件代码、令牌、图标（子任务 2–15）。
- Markwon 依赖（子任务 15）。
- JitPack 配置。
- spec 规范正文（`00-bootstrap-guidelines` / 子任务 16）。
- Git commit（主会话做）。

## 已知风险

| 风险 | 应对 |
|---|---|
| SDK 下载慢 / 被墙 | 镜像 + `--no_https`；回报实际路径 |
| Robolectric 首次下载 `android-all-instrumented-36` ~100 MB+ | 一次性；若 Maven Central 慢可配 `robolectric.dependency.repo.url` |
| AGP 8.13 ↔ Gradle 版本匹配 | 按 R2 表，若冲突在 ≥ 8.10 约束内调整并回报 |
| ktlint 15.0.0 / detekt 1.23.8 与 Kotlin 2.4 的兼容 | 若报错，降 ktlint 到 13.x 系列并回报 |
| `non-ui-tokens` 是 `kotlin("jvm")` 但根 `subprojects {}` 可能误 apply AGP | 根配置用 `plugins.withId("com.android.library") { ... }` 守卫 |
