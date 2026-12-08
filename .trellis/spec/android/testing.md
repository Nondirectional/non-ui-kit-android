# 测试约定（D6）

> 依据：子任务 1 实证；分层策略见父任务 `design.md` §5。

## 两层

| 层 | 模块 | 框架 | 速度 |
|---|---|---|---|
| 纯 JVM | `non-ui-tokens`（及 `non-ui` 的纯函数部分） | kotlin.test / JUnit4 | ms |
| Robolectric | `non-ui` / `non-ui-markdown` | `@RunWith(RobolectricTestRunner)` + `@Config(sdk = [36])` + `createComposeRule()` | 2–5 s/类 |

**不进首版**：instrumented、Paparazzi / Shot 截图（后续独立子任务）。

## 同目录共置

`components/Button.kt`（`src/main`）↔ `components/ButtonTest.kt`（`src/test`）——包路径相同即视为共置（蓝本「同目录」精神）。

## Robolectric

### Convention：SDK 36 的三个前置

1. **JDK 21**：Robolectric 4.16 起「running tests with SDK 36 target requires JDK 21」。本机 Temurin 21。
2. **`@Config(sdk = [36])`** 显式指定，不要让它按 `targetSdk` 推断。
3. **首次运行下载 `android-all-instrumented-36`（~210 MB）到 `~/.m2`**（不在 Gradle cache）。一次 worker 跑测被空闲看门狗误杀就是因为这个静默下载——长任务要后台 + 轮询。

### Gotcha：`ui-test-manifest` 放 `testImplementation` 而非 `debugImplementation`

```kotlin
// ✅ Correct：显式声明，确保 testReleaseUnitTest 的 classpath 有 ComponentActivity
testImplementation(libs.compose.ui.test.manifest)

// ⚠️ 不够：只在 debug 生效，而 ./gradlew build 会跑 testReleaseUnitTest
debugImplementation(libs.compose.ui.test.manifest)
```

说明：`ui-test-junit4` 已把 `ui-test-manifest` 列为 compile 依赖，所以这条其实是**冗余保险**；但写 `debugImplementation` 是语义错误，统一用 `testImplementation`。

### `testOptions.unitTests.isIncludeAndroidResources = true`

Robolectric 需要读资源；每个 Android 库模块都配。

### 冒烟测试（脚手架验证点，后续不要删）

`non-ui/src/test/kotlin/com/non/ui/RobolectricSmokeTest.kt`：`Text("hi")` + `onNodeWithText("hi").assertIsDisplayed()`——Robolectric + SDK 36 + JDK 21 + Compose 组合的最小验证。

## 命令

```bash
./gradlew :non-ui-tokens:test              # 纯 JVM
./gradlew :non-ui:testDebugUnitTest        # Robolectric（debug）
./gradlew build                            # 含 testDebug + testRelease
```

## 守卫测试（子任务 2 落地 3 条，纯 JVM，`non-ui-tokens/src/test/kotlin/com/non/ui/tokens/`）

共用扫描器 `SourceGuard.kt`；扫描根 `guardedRoots` = `../non-ui` / `../non-ui-icons` / `../non-ui-markdown` 三模块的 `src/main/kotlin`。

| 测试 | 守什么 | 白名单（按相对路径） |
|---|---|---|
| `ColorLiteralGuardTest` | Compose `Color(0x…)` / `Color(1f,…)` / `Color(red=…)` / `Color.White` 等常量 / `android.graphics.Color.*` | tokens 模块内只允许 `NonLightColors.kt` / `NonDarkColors.kt` |
| `DarkBranchGuardTest` | `isSystemInDarkTheme` / `NonThemeMode.(Dark\|Light)` / `NonDarkColors()` / `NonLightColors()` | 只允许 `com/non/ui/theme/NonTheme.kt` |
| `MaterialThemeGuardTest` | `MaterialTheme.colorScheme` / `LocalColorScheme.current` | 无（`MaterialTheme(colorScheme = …)` 构造式不命中） |

**规则**：
- 每条守卫**必须**含「故意违规 → 红」自证用例（临时目录写违规 `.kt`，断言扫出来），防守卫空转。
- 找不到扫描根时**默认 fail**（`check(...)` 抛异常），只有 `-Dnon.ui.guard.skip=true` 才降级为跳过——守卫静默跳过等于没有守卫。
- 新增组件后跑 `./gradlew :non-ui-tokens:test`，红了先看是哪个文件哪一行。

剩余两条（llms 双向锁 / 样式表完整性 `XxxStyles.resolve` 全组合 ∈ NonColors）由子任务 6 / 16 落地。

## Compose 测试规则写法

统一用 `androidx.compose.ui.test.junit4.v2.createComposeRule()`（不要混用 `junit4.createComposeRule`）；`@RunWith(RobolectricTestRunner::class)` + `@Config(sdk = [36])`。
读 `LocalNonColors` 缺 Provider 的异常断言用 `org.junit.Assert.assertThrows(IllegalStateException)` 包 `setContent`。
Float 绝对误差断言用 `kotlin.test.assertEquals(expected, actual, 1e-6f, message)`（`non-ui` 已加 `kotlin-test` test 依赖）。

正文其余部分待 00-bootstrap-guidelines 回填。
