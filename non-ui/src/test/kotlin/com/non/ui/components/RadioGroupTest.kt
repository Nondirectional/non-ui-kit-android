package com.non.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.non.ui.testutil.NonTestPalette
import com.non.ui.testutil.hasRole
import com.non.ui.testutil.toComposeColorSet
import com.non.ui.theme.LocalNonColors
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
 * 蓝本 `RadioGroup.test.tsx`（6 条）逐条处置 + R7 样式守卫/明暗双跑。
 *
 * 映射表（蓝本 it → 本类方法 / 处置）：
 * - 渲染 radiogroup + 两个 radio，默认全未选 → [rendersGroupAndTwoUnselectedRadios]（改写：role/semantics）
 * - value 命中项 checked 且渲染圆点 → [selectedValueShowsAccentAndDotStyle]（改写：类串 → 颜色/尺寸字段 + 语义）
 * - 点击未选项回传 value → [clickUnselectedDispatchesValue]（平移 + 计数器只派发一次）
 * - 点击已选项不回传（不取消选择）→ [clickSelectedDoesNotDispatch]（平移）
 * - disabled 项不可交互且半透明 → [disabledOptionCannotBeClicked]（平移 + alpha 字段）
 * - 选中项边框 accent + 默认纵堆可被覆盖 → [defaultVerticalCanSwitchToHorizontal]
 *   （不迁/转守卫：堆叠类串丢弃，改为默认 Column / 宿主换 Row 后 bounds 横排 +
 *   边框字段断言）
 *
 * R1 补锁（评审）：选项只有**一个**可聚焦/可点击节点（外层 Row），内层 RadioButton
 * onClick=null 不再加 selectable——① `assertIsSelected` 锁 Selected 语义、② 点 label
 * 文本能选中、③ label 文案在未合并语义树只出现一次（合并树抓不到双读）、④ 点击只派发一次回调。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RadioGroupTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()
    private val options =
        listOf(
            RadioOption(value = "sop", label = "SOP"),
            RadioOption(value = "stp", label = "STP"),
        )

    @Test
    fun rendersGroupAndTwoUnselectedRadios() {
        setGroup(value = null, onValueChange = {}, options = options)
        rule.onNodeWithContentDescription("文件类型").assertIsDisplayed()
        assertEquals(2, rule.onAllNodes(hasRole(Role.RadioButton)).fetchSemanticsNodes().size)
        listOf("SOP", "STP").forEach { label ->
            val node = rule.onNodeWithText(label)
            node.assertHasClickAction()
            assertEquals("未选中", node.fetchSemanticsNode().config[SemanticsProperties.StateDescription])
            node.assertIsNotSelected()
            // 圆圈实测值：M3 1.4.0 RadioButtonTokens.IconSize 20dp + RadioButtonPadding 2×2dp
            // = 24dp bounds（均 private，无法外部覆写），替代蓝本 Web 尺寸 16dp，属平台适配
            // 有意偏差（D-8）。若本断言红：先更新 D-8 再改断言。
            rule
                .onNodeWithTag(radioCircleTag("sop"), useUnmergedTree = true)
                .assertWidthIsEqualTo(24.dp)
                .assertHeightIsEqualTo(24.dp)
        }
    }

    @Test
    fun selectedValueShowsAccentAndDotStyle() {
        val style = RadioGroupStyles.resolve(lightColors)
        assertEquals(lightColors.accent.toComposeColor(), style.selectedColor)
        setGroup(value = "sop", onValueChange = {}, options = options)
        rule
            .onNodeWithText("SOP")
            .assertIsDisplayed()
            .assertIsSelected()
            .assert(hasStateDescription("已选中"))
    }

    @Test
    fun clickUnselectedDispatchesValue() {
        // R1 ④：计数器而非布尔——双 selectable 的旧实现会让一次点击派发两次回调。
        var clicks = 0
        var received: String? = null
        setGroup(
            value = null,
            onValueChange = {
                clicks++
                received = it
            },
            options = options,
        )
        rule.onNodeWithText("STP").performClick()
        assertEquals(1, clicks, "点击应且只应派发一次回调")
        assertEquals("stp", received)
    }

    @Test
    fun clickLabelTextSelects() {
        // R1 ②：点 label 文本（不是圆圈）也能选中——整行共享点击动作。
        var clicks = 0
        var received: String? = null
        setGroup(
            value = null,
            onValueChange = {
                clicks++
                received = it
            },
            options = options,
        )
        rule.onNodeWithText("STP").performClick()
        assertEquals(1, clicks, "点 label 文本应派发一次回调")
        assertEquals("stp", received)
    }

    @Test
    fun labelAppearsOnceInUnmergedTree() {
        // R1 ③：未合并语义树里 label 文案只出现一次（contentDescription + Text 文本
        // 双挂会让旧实现出现两次，合并树抓不到）。RadioButton onClick=null 后圆圈
        // 不再承载 label，整行只读一遍。
        setGroup(value = null, onValueChange = {}, options = options)
        rule.onAllNodesWithText("SOP", useUnmergedTree = true).assertCountEquals(1)
        rule.onAllNodesWithContentDescription("SOP", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun clickSelectedDoesNotDispatch() {
        var clicks = 0
        setGroup(value = "sop", onValueChange = { clicks++ }, options = options)
        val sop = rule.onNodeWithText("SOP")
        sop.performClick()
        assertEquals(0, clicks)
        sop.assert(hasStateDescription("已选中"))
    }

    @Test
    fun disabledOptionCannotBeClicked() {
        var clicks = 0
        val style = RadioGroupStyles.resolve(lightColors)
        assertEquals(0.5f, style.disabledAlpha)
        setGroup(
            value = "sop",
            onValueChange = { clicks++ },
            options =
                listOf(
                    RadioOption(value = "sop", label = "SOP"),
                    RadioOption(value = "stp", label = "STP", enabled = false),
                ),
        )
        val stp = rule.onNodeWithText("STP")
        stp.assertIsNotEnabled()
        stp.performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun defaultVerticalCanSwitchToHorizontal() {
        val style = RadioGroupStyles.resolve(lightColors)
        assertEquals(8.dp, style.itemGap)
        val verticalOptions =
            listOf(RadioOption(value = "v1", label = "纵一"), RadioOption(value = "v2", label = "纵二"))
        val horizontalOptions =
            listOf(RadioOption(value = "h1", label = "横一"), RadioOption(value = "h2", label = "横二"))
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                Column {
                    RadioGroup(
                        value = "v1",
                        onValueChange = {},
                        options = verticalOptions,
                        contentDescription = "纵组",
                    )
                    RadioGroup(
                        value = "h1",
                        onValueChange = {},
                        options = horizontalOptions,
                        contentDescription = "横组",
                        orientation = RadioGroupOrientation.Horizontal,
                    )
                }
            }
        }
        val v1 = rule.onNodeWithText("纵一").getUnclippedBoundsInRoot()
        val v2 = rule.onNodeWithText("纵二").getUnclippedBoundsInRoot()
        assertTrue(v2.top > v1.top, "默认纵向堆叠：纵二 应在 纵一 下方")
        val h1 = rule.onNodeWithText("横一").getUnclippedBoundsInRoot()
        val h2 = rule.onNodeWithText("横二").getUnclippedBoundsInRoot()
        assertTrue(h2.left > h1.left, "横排覆盖后：横二 应在 横一 右侧")
    }

    @Test
    fun renderInThemeKeepsControlledSelection() {
        var lightObserved: NonColors? = null
        var darkObserved: NonColors? = null
        val lightOptions =
            listOf(RadioOption(value = "l1", label = "浅一"), RadioOption(value = "l2", label = "浅二"))
        val darkOptions =
            listOf(RadioOption(value = "d1", label = "暗一"), RadioOption(value = "d2", label = "暗二"))
        rule.setContent {
            Column {
                NonTheme(mode = NonThemeMode.Light) {
                    lightObserved = LocalNonColors.current
                    RadioGroup(value = "l1", onValueChange = {}, options = lightOptions, contentDescription = "浅组")
                }
                NonTheme(mode = NonThemeMode.Dark) {
                    darkObserved = LocalNonColors.current
                    RadioGroup(value = "d1", onValueChange = {}, options = darkOptions, contentDescription = "暗组")
                }
            }
        }
        rule.onNodeWithText("浅一").assert(hasStateDescription("已选中"))
        rule.onNodeWithText("浅二").assert(hasStateDescription("未选中"))
        rule.onNodeWithText("暗一").assert(hasStateDescription("已选中"))
        rule.onNodeWithText("暗二").assert(hasStateDescription("未选中"))
        assertEquals(NonLightColors().accent, lightObserved?.accent)
        assertEquals(NonDarkColors().accent, darkObserved?.accent)
        assertTrue(NonLightColors().accent != NonDarkColors().accent)
    }

    @Test
    fun customPaletteFlowsThroughResolve() {
        // R4：自定义调色板下断言产物字段 = 自定义值（与默认调色板不同，证明断言有区分度）。
        val custom = NonTestPalette()
        val style = RadioGroupStyles.resolve(custom)
        assertEquals(custom.accent.toComposeColor(), style.selectedColor)
        assertEquals(custom.borderStrong.toComposeColor(), style.unselectedColor)
        assertTrue(style.selectedColor != lightColors.accent.toComposeColor())
    }

    @Test
    fun rememberRadioGroupStyleConsumesLocalNonColors() {
        // R4 正面：与组件内部相同的解析入口在自定义调色板下产出自定义值。
        var hooked: RadioGroupStyle? = null
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                CompositionLocalProvider(LocalNonColors provides NonTestPalette()) {
                    RadioGroup(value = null, onValueChange = {}, options = options, contentDescription = "自定组")
                    hooked = rememberRadioGroupStyle()
                }
            }
        }
        rule.waitForIdle()
        val style = checkNotNull(hooked)
        val custom = NonTestPalette()
        assertEquals(custom.accent.toComposeColor(), style.selectedColor)
        assertEquals(custom.borderStrong.toComposeColor(), style.unselectedColor)
    }

    @Test
    fun groupHasSelectableGroupSemanticsAndLabelClickable() {
        setGroup(value = null, onValueChange = {}, options = options)
        val group = rule.onNodeWithContentDescription("文件类型")
        assertTrue(group.fetchSemanticsNode().config.contains(SemanticsProperties.SelectableGroup))
        // label 与圆圈共享整行点击动作，且读屏只读一遍（R1 ①③ 的合并树对照）。
        rule.onAllNodesWithText("SOP").assertCountEquals(1)
        rule.onNodeWithText("SOP").assertHasClickAction()
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val tokens = palette.toComposeColorSet()
            val style = RadioGroupStyles.resolve(palette)
            val used = listOf(style.selectedColor, style.unselectedColor)
            assertTrue(tokens.containsAll(used), "RadioGroup 样式出现非令牌颜色：$used")
        }
    }

    private fun setGroup(
        value: String?,
        onValueChange: (String) -> Unit,
        options: List<RadioOption>,
    ) {
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) {
                RadioGroup(
                    value = value,
                    onValueChange = onValueChange,
                    options = options,
                    contentDescription = "文件类型",
                )
            }
        }
    }
}
