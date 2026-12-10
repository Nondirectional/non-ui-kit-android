package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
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
 * 蓝本 `ThemeToggle.test.tsx`（3 条）逐条处置 + 复用组件的样式守卫 + 明暗双跑。
 *
 * 父任务 D-2 已把内部 useTheme + localStorage 改成受控 `mode/onModeChange`，
 * 蓝本「写 localStorage」断言改为宿主的回调断言；`className` 类串断言改为
 * 「外部 Modifier 生效 + IconButton 现有触控下限保持」。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 默认 system，点击 light → dark → system 循环并写 localStorage
 *   → [cycleCallsBackNextModeWithoutStoring]（改写：localStorage → 回调）
 * - labels 覆盖（i18n） → [labelsOverrideFallsBackToDefaults]（平移）
 * - className 透传且不丢基础类 → [externalModifierKeepsIconButtonTouchTarget]（不迁 →
 *   ④：Modifier + 44dp 触控下限）
 * - （守卫，无蓝本条目）→ [iconButtonStylesWithinTokens] / [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeToggleTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun cycleCallsBackNextModeWithoutStoring() {
        val recorded = mutableListOf<NonThemeMode>()
        val current = mutableStateOf(NonThemeMode.System)
        setToggle {
            ThemeToggle(
                mode = current.value,
                onModeChange = {
                    recorded.add(it)
                    current.value = it
                },
            )
        }
        // 蓝本默认 system（useTheme 的默认档）；受控改造后由调用方传入 System。
        rule
            .onNodeWithContentDescription("主题：跟随系统（点击切换为浅色）")
            .assertIsDisplayed()
            .performClick()
        rule.waitForIdle()
        assertEquals(listOf(NonThemeMode.Light), recorded)
        rule
            .onNodeWithContentDescription("主题：浅色（点击切换为深色）")
            .performClick()
        rule.waitForIdle()
        assertEquals(
            listOf(NonThemeMode.Light, NonThemeMode.Dark),
            recorded,
        )
        rule
            .onNodeWithContentDescription("主题：深色（点击切换为跟随系统）")
            .performClick()
        rule.waitForIdle()
        assertEquals(
            listOf(NonThemeMode.Light, NonThemeMode.Dark, NonThemeMode.System),
            recorded,
        )
        // 循环闭合，且组件自身不持有任何持久化状态。
        rule
            .onNodeWithContentDescription("主题：跟随系统（点击切换为浅色）")
            .assertExists()
    }

    @Test
    fun labelsOverrideFallsBackToDefaults() {
        val labels =
            ThemeToggleLabels(
                theme = "Theme",
                light = "Light",
                dark = "Dark",
                system = "System",
            )
        val currentLabels = mutableStateOf(labels)
        val recorded = mutableListOf<NonThemeMode>()
        setToggle {
            ThemeToggle(
                mode = NonThemeMode.System,
                onModeChange = { recorded.add(it) },
                labels = currentLabels.value,
            )
        }
        rule
            .onNodeWithContentDescription("Theme：System（点击切换为Light）")
            .performClick()
        assertEquals(listOf(NonThemeMode.Light), recorded)
        // 部分覆盖沿用默认档：字段补齐靠 data class 默认值（merge 函数已删），
        // 断言渲染出的 contentDescription 而非 data class 自身（组件行为才是契约）。
        currentLabels.value = ThemeToggleLabels(theme = "模式")
        rule.waitForIdle()
        rule
            .onNodeWithContentDescription("模式：跟随系统（点击切换为浅色）")
            .assertExists()
    }

    @Test
    fun tooltipShowsBubbleOnLongPress() {
        // 蓝本 title={label}：子任务 7 的 IconButton.tooltip 落地后，ThemeToggle 把同一段
        // 文案同时给无障碍名与气泡（IconButtonTest 同款判据：长按触发，popup 内文案一致）。
        setToggle {
            ThemeToggle(mode = NonThemeMode.Light, onModeChange = {})
        }
        rule
            .onNodeWithContentDescription("主题：浅色（点击切换为深色）")
            .performTouchInput { longClick() }
        rule.waitForIdle()
        rule
            .onNodeWithText("主题：浅色（点击切换为深色）")
            .assertExists()
    }

    @Test
    fun externalModifierKeepsIconButtonTouchTarget() {
        setToggle {
            Box(Modifier.width(200.dp)) {
                // 蓝本 className="mb-2" → Compose 外部 Modifier（这里用 start padding 可实测）。
                ThemeToggle(
                    mode = NonThemeMode.Light,
                    onModeChange = {},
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        val button = rule.onNodeWithContentDescription("主题：浅色（点击切换为深色）")
        // 外部 8dp padding 生效（按钮整体右移 8dp），内部 44dp 触控下限不丢。
        assertEquals(8f, button.getUnclippedBoundsInRoot().left.value, 1f)
        button.assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun iconButtonStylesWithinTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val allowed = palette.toColorSet()
            IconButtonSize.entries.forEach { size ->
                // ThemeToggle 固定复用 IconButton 的 Ghost 变体；两尺寸 × 明暗 = 全组合。
                val style = IconButtonStyles.resolve(IconButtonVariant.Ghost, size, palette)
                val used =
                    listOfNotNull(
                        style.container,
                        style.content,
                        style.hoverContainer,
                        style.hoverContent,
                    )
                assertTrue(
                    allowed.containsAll(used),
                    "ThemeToggle 复用样式出现非令牌颜色：$size → $used",
                )
            }
        }
    }

    @Test
    fun rendersInBothThemes() {
        val recorded = mutableListOf<NonThemeMode>()
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                ThemeToggle(
                    mode = NonThemeMode.Light,
                    onModeChange = { recorded.add(it) },
                )
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            themeMode.value = mode
            rule.waitForIdle()
            val before = recorded.size
            // 组件不读暗色分支：两主题下文案、图标按钮与回调一致。
            rule
                .onNodeWithContentDescription("主题：浅色（点击切换为深色）")
                .assertIsDisplayed()
                .performClick()
            assertEquals(before + 1, recorded.size)
            assertEquals(NonThemeMode.Dark, recorded.last())
        }
    }

    private fun setToggle(
        mode: NonThemeMode = NonThemeMode.Light,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            NonTheme(mode = mode) { content() }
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
