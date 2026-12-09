package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 蓝本 `Button.test.tsx`（16 条）逐条平移 + R2 样式表完整性守卫（1 条）。
 *
 * 蓝本断言的是 DOM 类串（视觉表现），Compose 侧没有 className，因此把「类串断言」
 * 对应到 [ButtonStyles.resolve] 的样式字段断言（颜色 = token、内距 = dp、字号 = sp），
 * 把「DOM 属性断言」对应到语义树断言。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - primary：bg-accent 实心主按钮 → [primaryVariantUsesAccentContainer]（类串 → 样式字段）
 * - secondary 为默认变体：描边 + hover 换底换字色
 *   → [secondaryIsDefaultWithBorderAndHoverColors]（类串 → 样式字段 + 默认渲染）
 * - ghost：无底色无描边的小操作按钮 → [ghostHasNoContainerOrBorder]（类串 → 样式字段）
 * - danger-text：红字 + soft 底 hover → [dangerTextIsDangerWithSoftHover]（类串 → 样式字段）
 * - danger-solid：bg-danger 实心危险按钮 → [dangerSolidUsesDangerContainer]（类串 → 样式字段）
 * - md 默认：px-4 py-2 text-sm → [mdIsDefaultSizeWithFourAndTwoPadding]（类串 → 内距/字号）
 * - sm：整体换用 px-2.5 py-1.5 text-xs，不残留 md 内距/字号 → [smSwapsPaddingAndFontSize]
 * - click 回调透传 → [clickDispatchesCallback]（语义树：点击）
 * - 原生属性透传（type / aria / className 追加不丢基础类）
 *   → [externalSemanticsSurviveInternalStyle]（改写：Compose 无原生 type/className，
 *   改为「外部 semantics 透传 + 内部点击动作不被覆盖」）
 * - loading 强制 disabled 并渲染 spinner，文案不变 → [loadingForcesDisabledAndShowsSpinner]
 *   （有意偏差：spinner 保留进度语义而非蓝本 aria-hidden——loading 态读屏可感知，评审拍板）
 * - disabled 透传同样生效；loading=false 恢复可点 → [disabledPropagatesAndLoadingFalseRestores]
 * - md 尺寸在移动端（max-md）至少 44px 高 → [mdKeepsTouchMinHeight]（minHeight 字段 + 实测高度）
 * - sm 尺寸是行内紧凑操作，不放大 → [smHasNoTouchMinHeight]（minHeight 字段）
 * - 全部变体 × 尺寸都带 inline-flex 居中 + shrink-0 + whitespace-nowrap
 *   → [allVariantSizeCombosShareShapeAndSingleLine]（改写：Compose 无 flex 类，
 *   改为「10 组合圆角一致 + 文案单行（maxLines=1）+ 全部可点击」）
 * - loading：按钮带 gap-1.5，spinner 不再带 mr-1.5 / align-[-2px]，仍 animate-spin
 *   → [loadingSpinnerIsIndeterminateProgress]（改写：间距由 6dp 常量承担、旋转动画由
 *   CircularProgressIndicator 自带；断言 spinner 是 indeterminate 进度节点且文案仍在；
 *   spinner 保留进度语义是有意偏差，track 透明化对齐蓝本 border-2 单环）
 * - 调用方 className 仍可追加（w-full）且不丢基类
 *   → [externalLayoutModifierKeepsInternalStyle]（改写：className → 外部 Modifier；
 *   断言外部布局生效且内部触控下限保留）
 * - （R2 守卫，非蓝本条目）→ [styleTableColorsAreAllTokens]（design §5.3 第 5 条）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ButtonTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun primaryVariantUsesAccentContainer() {
        val style = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Md, lightColors)
        assertEquals(lightColors.accent.toComposeColor(), style.container)
        assertEquals(lightColors.accentFg.toComposeColor(), style.content)
        assertEquals(RoundedCornerShape(8.dp), style.shape)
        assertEquals(FontWeight.Medium, style.textStyle.fontWeight)
        assertEquals(PaddingValues(horizontal = 16.dp, vertical = 8.dp), style.padding)
        assertNull(style.border)

        setButton { Button(text = "保存", onClick = {}, variant = ButtonVariant.Primary) }
        rule.onNodeWithText("保存").assertIsDisplayed()
    }

    @Test
    fun secondaryIsDefaultWithBorderAndHoverColors() {
        val style = ButtonStyles.resolve(ButtonVariant.Secondary, ButtonSize.Md, lightColors)
        assertNull(style.container)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)
        assertEquals(SolidColor(lightColors.borderStrong.toComposeColor()), style.border?.brush)
        // hover:bg-surface-hover hover:text-fg
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.hoverContainer)
        assertEquals(lightColors.fg.toComposeColor(), style.hoverContent)

        // 不传 variant 时渲染的就是 secondary（默认值）。
        setButton { Button(text = "保存", onClick = {}) }
        rule.onNodeWithText("保存").assertHasClickAction()
    }

    @Test
    fun ghostHasNoContainerOrBorder() {
        val style = ButtonStyles.resolve(ButtonVariant.Ghost, ButtonSize.Md, lightColors)
        assertNull(style.container)
        assertNull(style.border)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.content)
        assertEquals(PaddingValues(horizontal = 12.dp, vertical = 6.dp), style.padding)
        assertEquals(12.sp, style.textStyle.fontSize)
        assertEquals(FontWeight.Normal, style.textStyle.fontWeight)
    }

    @Test
    fun dangerTextIsDangerWithSoftHover() {
        val style = ButtonStyles.resolve(ButtonVariant.DangerText, ButtonSize.Md, lightColors)
        assertEquals(lightColors.danger.toComposeColor(), style.content)
        assertNull(style.container)
        assertNull(style.border)
        // hover:bg-danger-soft（字色保持 danger）
        assertEquals(lightColors.dangerSoft.toComposeColor(), style.hoverContainer)
        assertEquals(lightColors.danger.toComposeColor(), style.hoverContent)
    }

    @Test
    fun dangerSolidUsesDangerContainer() {
        val style = ButtonStyles.resolve(ButtonVariant.DangerSolid, ButtonSize.Md, lightColors)
        assertEquals(lightColors.danger.toComposeColor(), style.container)
        assertEquals(lightColors.dangerFg.toComposeColor(), style.content)
        assertEquals(FontWeight.Medium, style.textStyle.fontWeight)
    }

    @Test
    fun mdIsDefaultSizeWithFourAndTwoPadding() {
        val md = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Md, lightColors)
        assertEquals(PaddingValues(horizontal = 16.dp, vertical = 8.dp), md.padding)
        assertEquals(14.sp, md.textStyle.fontSize)
    }

    @Test
    fun smSwapsPaddingAndFontSize() {
        val md = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Md, lightColors)
        val sm = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Sm, lightColors)
        assertEquals(PaddingValues(horizontal = 10.dp, vertical = 6.dp), sm.padding)
        assertEquals(12.sp, sm.textStyle.fontSize)
        // 不残留 md 的内距与字号（整体换用，非叠加）。
        assertTrue(sm.padding != md.padding)
        assertTrue(sm.textStyle.fontSize != md.textStyle.fontSize)
    }

    @Test
    fun clickDispatchesCallback() {
        var clicks = 0
        setButton { Button(text = "保存", onClick = { clicks++ }) }
        rule.onNodeWithText("保存").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun externalSemanticsSurviveInternalStyle() {
        // 蓝本「aria-label 透传」+「className 追加不丢基础类」的 Compose 等价：
        // 外部 semantics 与内部 clickable 同时存在于同一节点。
        setButton {
            Button(
                text = "保存",
                onClick = {},
                modifier = Modifier.semantics { contentDescription = "提交表单" },
            )
        }
        rule.onNodeWithContentDescription("提交表单").assertHasClickAction()
    }

    @Test
    fun loadingForcesDisabledAndShowsSpinner() {
        setButton { Button(text = "保存", onClick = {}, loading = true) }
        rule.onNodeWithText("保存").assertIsNotEnabled()
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
    }

    @Test
    fun disabledPropagatesAndLoadingFalseRestores() {
        var clicks = 0
        val loading = mutableStateOf(false)
        val disabled = mutableStateOf(true)
        setButton {
            Button(
                text = "保存",
                onClick = { clicks++ },
                enabled = !disabled.value,
                loading = loading.value,
            )
        }
        rule.onNodeWithText("保存").assertIsNotEnabled()
        // loading=true 同样禁用。
        loading.value = true
        rule.waitForIdle()
        rule.onNodeWithText("保存").assertIsNotEnabled()
        // 两个都关掉后恢复可点。
        loading.value = false
        disabled.value = false
        rule.waitForIdle()
        rule.onNodeWithText("保存").performClick().assertHasClickAction()
        assertEquals(1, clicks)
    }

    @Test
    fun mdKeepsTouchMinHeight() {
        val md = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Md, lightColors)
        assertEquals(44.dp, md.minHeight)
        setButton { Button(text = "保存", onClick = {}, variant = ButtonVariant.Primary) }
        rule.onNodeWithText("保存").assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun smHasNoTouchMinHeight() {
        val sm = ButtonStyles.resolve(ButtonVariant.Primary, ButtonSize.Sm, lightColors)
        assertEquals(0.dp, sm.minHeight)
    }

    @Test
    fun allVariantSizeCombosShareShapeAndSingleLine() {
        val shapes = mutableSetOf<Any>()
        ButtonVariant.entries.forEach { variant ->
            ButtonSize.entries.forEach { size ->
                shapes.add(ButtonStyles.resolve(variant, size, lightColors).shape)
            }
        }
        // 全部 10 组合共用同一个 rounded-md 形状（对应蓝本统一基类）。
        assertEquals(1, shapes.size, "10 个变体×尺寸组合应共用同一圆角形状")

        // 每个组合都渲染出具单行文案且可点击的节点（对应 shrink-0 / whitespace-nowrap 意图）；
        // 用首个组合做单行证据（10 个按钮已占满窗口，不再多放）。
        setButton {
            Column {
                ButtonVariant.entries.forEach { variant ->
                    ButtonSize.entries.forEach { size ->
                        Button(text = "${variant.name}-${size.name}", onClick = {}, variant = variant, size = size)
                    }
                }
            }
        }
        ButtonVariant.entries.forEach { variant ->
            ButtonSize.entries.forEach { size ->
                rule.onNodeWithText("${variant.name}-${size.name}").assertHasClickAction()
            }
        }

        // 单行证据：md 档单行实测 51dp（minHeight 44 + 内距 16 + 单行文案）；文案换行
        // 会再加一行行高（≥ 86dp），70dp 上界即锁住 maxLines=1（对应蓝本 whitespace-nowrap 意图）。
        val bounds = rule.onNodeWithText("Primary-Md").getUnclippedBoundsInRoot()
        val singleLineHeight = bounds.bottom - bounds.top
        assertTrue(singleLineHeight <= 70.dp, "单行实测 $singleLineHeight 应 ≤ 70dp（换行会 ≥86dp）")
    }

    @Test
    fun loadingSpinnerIsIndeterminateProgress() {
        setButton { Button(text = "保存", onClick = {}, loading = true) }
        // spinner 是 indeterminate 进度节点（旋转动画由 CircularProgressIndicator 自带）。
        rule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        // 文案不因 loading 改变（蓝本「文案不变」）。
        rule.onNodeWithText("保存").assertIsDisplayed()
    }

    @Test
    fun externalLayoutModifierKeepsInternalStyle() {
        setButton {
            Box(Modifier.width(200.dp)) {
                Button(
                    text = "保存",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // 外部布局 modifier 生效（宽度吃满 200dp 容器，对应蓝本 w-full）且内部
        // 触控下限与点击动作仍在。
        rule
            .onNodeWithText("保存")
            .assertWidthIsEqualTo(200.dp)
            .assertHasClickAction()
            .assertHeightIsAtLeast(44.dp)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        val palettes = listOf(NonLightColors(), NonDarkColors())
        palettes.forEach { palette ->
            val tokenColors = palette.toColorSet()
            ButtonVariant.entries.forEach { variant ->
                ButtonSize.entries.forEach { size ->
                    val style = ButtonStyles.resolve(variant, size, palette)
                    val used =
                        listOfNotNull(
                            style.container,
                            style.content,
                            style.hoverContainer,
                            style.hoverContent,
                            (style.border?.brush as? SolidColor)?.value,
                        )
                    assertTrue(
                        tokenColors.containsAll(used),
                        "Button 样式出现非令牌颜色：$variant/$size → $used",
                    )
                }
            }
        }
    }

    private fun setButton(content: @Composable () -> Unit) {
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
