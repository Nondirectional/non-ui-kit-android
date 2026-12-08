package com.non.ui.theme

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** NonTheme 的 Robolectric 契约：Light / Dark 取色正确、桥接可渲染、缺 Provider 早崩。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NonThemeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun lightModeProvidesLightTokens() {
        var captured: NonColors? = null
        composeTestRule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                captured = LocalNonColors.current
            }
        }
        assertEquals(NonLightColors(), captured)
    }

    @Test
    fun darkModeProvidesDarkTokens() {
        var captured: NonColors? = null
        composeTestRule.setContent {
            NonTheme(mode = NonThemeMode.Dark) {
                captured = LocalNonColors.current
            }
        }
        assertEquals(NonDarkColors(), captured)
    }

    @Test
    fun tokenBridgeRendersTextWithExactColor() {
        var captured: androidx.compose.ui.graphics.Color? = null
        composeTestRule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                val accent = LocalNonColors.current.accent.toComposeColor()
                captured = accent
                Text("x", color = accent)
            }
        }
        composeTestRule.onNodeWithText("x").assertIsDisplayed()
        // 锁住桥接结果的位布局：亮色 accent #863BFF → alpha=1, r=0x86, g=0x3B, b=0xFF
        val c = checkNotNull(captured)
        assertEquals(1f, c.alpha, "alpha 应为 1（shl 32 错位会让它变 0）")
        assertEquals(0x86 / 255f, c.red, 1e-6f, "red")
        assertEquals(0x3B / 255f, c.green, 1e-6f, "green")
        assertEquals(0xFF / 255f, c.blue, 1e-6f, "blue")
    }

    @Test
    fun softTokenKeepsAlpha() {
        var captured: androidx.compose.ui.graphics.Color? = null
        composeTestRule.setContent {
            NonTheme(mode = NonThemeMode.Light) { captured = LocalNonColors.current.accentSoft.toComposeColor() }
        }
        // --accent-soft: rgba(134,59,255,0.1) → alpha 字节 0x1A = 26/255
        assertEquals(26 / 255f, checkNotNull(captured).alpha, 1e-6f, "soft 令牌的 alpha 必须保留")
    }

    @Test
    fun missingProviderFailsFast() {
        val error =
            assertThrows(IllegalStateException::class.java) {
                composeTestRule.setContent {
                    val colors = LocalNonColors.current
                    Text("x", color = colors.accent.toComposeColor())
                }
            }
        assertTrue(error.message.orEmpty().contains("NonTheme"))
    }
}
