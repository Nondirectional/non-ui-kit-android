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

## 守卫测试（待子任务 2 落地）

design §5.3 的五条（颜色字面量禁令 / 零暗色分支 / 禁 MaterialTheme.colorScheme / llms 双向锁 / 样式表完整性）由子任务 2 建在 `non-ui-tokens` 与 `non-ui` 的纯 JVM 测试里。本节待回填具体文件名与断言。

正文其余部分待 00-bootstrap-guidelines 回填。
