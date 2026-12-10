package com.non.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.NonTheme
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonDarkColors
import com.non.ui.tokens.NonLightColors
import com.non.ui.tokens.NonRadius
import com.non.ui.tokens.NonThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 蓝本 `Tooltip.test.tsx`（5 条）逐条处置 + R6 契约说明/样式守卫。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - 未触发时只渲染 children、label 不在文档中 → [labelHiddenUntilTriggered]（平移：语义树无 label）
 * - 悬停后气泡出现且文案即 label → [longPressShowsBubbleText]
 *   （平移：hover → M3 长按/焦点触发）
 * - 气泡经 aria-describedby 与触发器关联 → [bubbleTextEntersSemanticsTree]
 *   （改写：Compose 无 aria-describedby，改为「气泡文案进语义树 + 触发器无障碍名保留」；
 *   R6 有意差异）
 * - children 原有属性保留（aria-label / className / onClick）→ [childrenKeepModifierAndClick]
 *   （不迁/转守卫：className 视觉断言丢弃，外部 Modifier 生效 + onClick 断言 + 反色样式字段守卫接管）
 * - label 空时不挂 tooltip、无 aria-describedby → [emptyLabelRendersChildrenOnly]（改写：
 *   指针悬停改为长按触发路径；空 label 原样渲染 children）
 *
 * R2 补锁：TooltipStyle 无 side / horizontalPadding / verticalPadding 字段（方位由组件
 * 入参决定、内距是 M3 PlainTooltip 私有常量）；R5：空 label 分支保留外部 modifier。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TooltipTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun labelHiddenUntilTriggered() {
        setTooltip(label = "重命名") { Button(onClick = {}) { Text("触发器") } }
        rule.onNodeWithText("触发器").assertIsDisplayed().assertHasClickAction()
        assertEquals(0, rule.onAllNodes(hasText("重命名")).fetchSemanticsNodes().size)
    }

    @Test
    fun longPressShowsBubbleText() {
        setTooltip(label = "上移") {
            Button(onClick = {}, modifier = Modifier.semantics { contentDescription = "上移" }) { Text("↑") }
        }
        rule.onNodeWithContentDescription("上移").performTouchInput { longClick() }
        rule.onNodeWithText("上移").assertIsDisplayed()
    }

    @Test
    fun bubbleTextEntersSemanticsTree() {
        // R6：Compose 没有 aria-describedby 等价；气泡文案出现在语义树即视作等价。
        setTooltip(label = "删除") {
            Button(onClick = {}, modifier = Modifier.semantics { contentDescription = "删除" }) { Text("×") }
        }
        val trigger = rule.onNodeWithContentDescription("删除")
        trigger.assertIsDisplayed()
        trigger.performTouchInput { longClick() }
        rule.onNodeWithText("删除").assertIsDisplayed()
        trigger.assertIsDisplayed()
    }

    @Test
    fun childrenKeepModifierAndClick() {
        var clicks = 0
        val style = TooltipStyles.resolve(lightColors, NonRadius(), NonTypography())
        assertEquals(lightColors.fg.toComposeColor(), style.container)
        assertEquals(lightColors.bg.toComposeColor(), style.content)
        assertEquals(256.dp, style.maxWidth)
        assertEquals(12.sp, style.textStyle.fontSize)

        setTooltip(label = "切换为已完成") {
            Button(
                onClick = { clicks++ },
                modifier = Modifier.semantics { contentDescription = "切换为已完成" },
            ) { Text("○") }
        }
        rule.onNodeWithContentDescription("切换为已完成").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun nonEmptyLabelShowsPopup() {
        // 正反两例的正面：非空 label 长按后确实产生气泡节点。
        setTooltip(label = "条件提示") { Button(onClick = {}) { Text("提示触发器") } }
        assertEquals(0, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
        rule.onNodeWithText("提示触发器").performTouchInput { longClick() }
        assertEquals(1, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
    }

    @Test
    fun emptyLabelRendersChildrenOnly() {
        // R5：空 label 分支同样把外部 modifier 挂在锚点容器上（testTag 可达），
        // children 的可点击动作保留；与 nonEmptyLabelShowsPopup 对照，长按后没有气泡。
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    Tooltip(label = null, modifier = Modifier.testTag("空值锚点")) {
                        Button(onClick = {}) { Text("空值触发器") }
                    }
                    Tooltip(label = "", modifier = Modifier.testTag("空串锚点")) {
                        Button(onClick = {}) { Text("空串触发器") }
                    }
                }
            }
        }
        listOf("空值触发器", "空串触发器").forEach { label ->
            val trigger = rule.onNodeWithText(label)
            trigger.assertIsDisplayed().assertHasClickAction()
            trigger.performTouchInput { longClick() }
        }
        // 外部 modifier 生效：空 label 分支的锚点容器可被 testTag 找到。
        rule.onNodeWithTag("空值锚点").assertIsDisplayed()
        rule.onNodeWithTag("空串锚点").assertIsDisplayed()
        // 真实判据：与 nonEmptyLabelShowsPopup 对照，空 label 长按后始终没有气泡节点。
        assertEquals(0, rule.onAllNodes(isPopup()).fetchSemanticsNodes().size)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toComposeColorSet()
            val style = TooltipStyles.resolve(palette, NonRadius(), NonTypography())
            assertTrue(
                tokens.containsAll(listOf(style.container, style.content)),
                "Tooltip 样式出现非令牌颜色：$palette",
            )
        }
    }

    @Test
    fun customPaletteFlowsThroughResolve() {
        // R4：自定义调色板下断言产物字段 = 自定义值（与默认调色板不同，证明断言有区分度）。
        val custom = NonTestPalette()
        val style = TooltipStyles.resolve(custom, NonRadius(), NonTypography())
        assertEquals(custom.fg.toComposeColor(), style.container)
        assertEquals(custom.bg.toComposeColor(), style.content)
        assertTrue(style.container != lightColors.fg.toComposeColor())
    }

    @Test
    fun rememberTooltipStyleConsumesLocalNonColors() {
        // R4 正面：与组件内部相同的解析入口（rememberTooltipStyle）在自定义调色板下
        // 产出自定义值，证明组件消费 LocalNonColors 而非硬编码颜色。
        var hooked: TooltipStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides NonTestPalette()) {
                    Tooltip(label = "自定提示") { Button(onClick = {}) { Text("自定锚点") } }
                    hooked = rememberTooltipStyle()
                }
            }
        }
        rule.waitForIdle()
        val custom = NonTestPalette()
        assertEquals(custom.fg.toComposeColor(), checkNotNull(hooked).container)
    }

    @Test
    fun renderInThemeKeepsInverseColors() {
        var lightObserved: NonColors? = null
        var darkObserved: NonColors? = null
        rule.setContent {
            Column {
                NonTheme(mode = NonThemeMode.Light) {
                    lightObserved = LocalNonColors.current
                    Tooltip(label = "浅色提示") { Button(onClick = {}) { Text("浅色锚点") } }
                }
                NonTheme(mode = NonThemeMode.Dark) {
                    darkObserved = LocalNonColors.current
                    Tooltip(label = "暗色提示") { Button(onClick = {}) { Text("暗色锚点") } }
                }
            }
        }
        rule.onNodeWithText("浅色锚点").assertIsDisplayed()
        rule.onNodeWithText("暗色锚点").assertIsDisplayed()
        assertEquals(NonLightColors().fg, lightObserved?.fg)
        assertEquals(NonDarkColors().fg, darkObserved?.fg)
        assertTrue(NonLightColors().fg != NonDarkColors().fg)
    }

    private fun setTooltip(
        label: String?,
        content: @Composable () -> Unit,
    ) {
        rule.setContent { NonTheme(mode = NonThemeMode.Light) { Tooltip(label = label, content = content) } }
    }
}
