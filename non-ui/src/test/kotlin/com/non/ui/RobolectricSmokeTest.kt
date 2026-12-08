package com.non.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric 4.18 + SDK 36 + JDK 21 的验证点（PRD R5 / AC3）：
 * 在 JVM 上跑 Compose UI 测试，全仓库首次 Robolectric 运行会下载 android-all-instrumented-36（~100MB+）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RobolectricSmokeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun renders() {
        rule.setContent {
            Text("hi")
        }
        rule.onNodeWithText("hi").assertIsDisplayed()
    }
}
