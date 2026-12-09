package com.non.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.non.ui.icons.IconAlertTriangle
import com.non.ui.icons.IconInfo
import com.non.ui.icons.IconX
import com.non.ui.theme.NonTheme
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `Banner.test.tsx`（4 条）逐条平移 + R2 tone 表完整性守卫（1 条）。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - warning：soft 底语义色 + role=alert + 前置三角图标
 *   → [warningUsesWarningSoftAndAssertive]（类串 → 样式字段；role=alert → `liveRegion = Assertive`）
 * - danger：role=alert，danger soft 底
 *   → [dangerUsesDangerSoftAndAssertive]（同上；图标按蓝本 Banner.tsx:17 用 IconX）
 * - info（默认）：中性呈现 + role=status
 *   → [infoUsesNeutralAndPolite]（role=status 在 ARIA 里等价 aria-live=polite → `liveRegion = Polite`）
 * - 图标列 aria-hidden，正文 children 在提示条内完整呈现
 *   → [iconIsDecorativeAndContentRendersFully]（图标无 contentDescription；多段正文全部出现）
 * - （R2 守卫，非蓝本条目）→ [toneTableColorsAreAllTokens]（design §5.3 第 5 条）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BannerTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun warningUsesWarningSoftAndAssertive() {
        val style = BannerStyles.resolve(BannerTone.Warning, lightColors)
        assertEquals(lightColors.warningSoft.toComposeColor(), style.container)
        assertEquals(lightColors.warning.toComposeColor(), style.content)
        assertEquals(IconAlertTriangle, style.icon)
        assertEquals(LiveRegionMode.Assertive, style.liveRegion)

        setBanner {
            Banner(tone = BannerTone.Warning) { Text("端口 16380 已被占用") }
        }
        rule.onNodeWithText("端口 16380 已被占用").assertExists()
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
            .assertExists()
    }

    @Test
    fun dangerUsesDangerSoftAndAssertive() {
        val style = BannerStyles.resolve(BannerTone.Danger, lightColors)
        assertEquals(lightColors.dangerSoft.toComposeColor(), style.container)
        assertEquals(lightColors.danger.toComposeColor(), style.content)
        // 蓝本 Banner.tsx:17 的 danger 图标是 IconX（不是三角）。
        assertEquals(IconX, style.icon)

        setBanner {
            Banner(tone = BannerTone.Danger) { Text("agent 连接失败") }
        }
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
            .assertExists()
    }

    @Test
    fun infoUsesNeutralAndPolite() {
        val style = BannerStyles.resolve(BannerTone.Info, lightColors)
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.container)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)
        assertEquals(IconInfo, style.icon)
        assertEquals(LiveRegionMode.Polite, style.liveRegion)

        setBanner { Banner { Text("提示内容") } }
        rule.onNodeWithText("提示内容").assertExists()
        rule
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            .assertExists()
    }

    @Test
    fun iconIsDecorativeAndContentRendersFully() {
        setBanner {
            Banner(tone = BannerTone.Warning) {
                Text("第一行")
                Text("第二行")
            }
        }
        rule.onNodeWithText("第一行").assertExists()
        rule.onNodeWithText("第二行").assertExists()
        // 图标是装饰性的（蓝本 aria-hidden）：整棵子树里没有任何 contentDescription。
        val withDescription =
            rule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
                .fetchSemanticsNodes()
        assertTrue(withDescription.isEmpty(), "Banner 前置图标不应有 contentDescription")
    }

    @Test
    fun toneTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokenColors = palette.toColorSet()
            BannerTone.entries.forEach { tone ->
                val style = BannerStyles.resolve(tone, palette)
                val used = listOf(style.container, style.content, style.iconTint)
                assertTrue(tokenColors.containsAll(used), "Banner tone 表出现非令牌颜色：$tone → $used")
            }
        }
    }

    private fun setBanner(content: @Composable () -> Unit) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) { content() }
        }
    }
}

/** R2 守卫共用口径：NonColors 22 个字段桥接成 Compose Color 的集合（各测试文件内联一份）。 */
private fun NonColors.toColorSet(): Set<Color> =
    setOf(
        bg.toComposeColor(),
        sidebar.toComposeColor(),
        surface.toComposeColor(),
        surfaceHover.toComposeColor(),
        border.toComposeColor(),
        borderStrong.toComposeColor(),
        fg.toComposeColor(),
        fgMuted.toComposeColor(),
        fgSubtle.toComposeColor(),
        accent.toComposeColor(),
        accentFg.toComposeColor(),
        accentSoft.toComposeColor(),
        codeBg.toComposeColor(),
        codeFg.toComposeColor(),
        danger.toComposeColor(),
        dangerFg.toComposeColor(),
        dangerSoft.toComposeColor(),
        success.toComposeColor(),
        successSoft.toComposeColor(),
        warning.toComposeColor(),
        warningSoft.toComposeColor(),
        overlay.toComposeColor(),
    )
