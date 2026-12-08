package com.non.ui.internal

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.non.ui.theme.NonTheme
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 弹层骨架的 Robolectric 冒烟：sheet 路径验内容显示，popup 路径只验不崩。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NonPopupTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun sheetPathRendersContent() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NonPopup(onDismissRequest = {}, useSheet = true, animate = false) {
                    Text("sheet content")
                }
            }
        }
        rule.onNodeWithText("sheet content").assertIsDisplayed()
    }

    @Test
    fun popupPathRendersWithoutCrash() {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                NonPopup(onDismissRequest = {}, useSheet = false, animate = false) {
                    Text("popup content")
                }
            }
        }
        rule.onNodeWithText("popup content").assertExists()
    }
}
