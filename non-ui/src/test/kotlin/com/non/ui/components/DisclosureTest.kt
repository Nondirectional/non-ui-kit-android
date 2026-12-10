package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 蓝本 `Disclosure.test.tsx`（8 条）逐条平移 + R2 样式表守卫 + 明暗双跑。
 *
 * 蓝本断言 `details[open]` / DOM 类串；Compose 侧把展开态映射到语义树
 * `stateDescription`（与 `hasClickAction()` 合取，防止语义挂错节点仍全绿），
 * 把外壳类串映射到 [DisclosureStyles.resolve] 的样式字段；蓝本 `<details>` 原生的
 * 独立展开/收起动作锁到 [SemanticsActions.Expand] / [Collapse]。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 默认收起且内容仍在 DOM → [defaultCollapsedButContentStaysInTree]（改写：
 *   `details` 无 open 属性 → 语义态「已收起」+ 内容仍在组合树）
 * - defaultOpen 非受控初始展开 → [defaultOpenStartsExpanded]（平移）
 * - 非受控 toggle 切内部态并回调 → [uncontrolledToggleChangesStateAndCallsBack]（平移）
 * - 受控 open=false 只回调不改自身状态 → [controlledFalseOnlyCallsBack]（平移，必锁契约）
 * - 受控 open=true 渲染展开 → [controlledTrueRendersExpanded]（平移）
 * - summary 与 actions 槽，actions 点击不折叠 → [summaryAndActionsSlotsRender]（平移）
 * - card 带描边外壳、plain 无外壳 → [cardHasShellPlainHasNone]（平移，样式字段）
 * - className / contentClassName 追加不丢基础类 → [externalModifierKeepsStyle]（不迁 →
 *   ④：外部 Modifier 生效 + 样式字段不丢）
 * - （守卫，无蓝本条目）→ [styleTableColorsAreAllTokens] / [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DisclosureTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun defaultCollapsedButContentStaysInTree() {
        setDisclosure {
            Disclosure(summary = { Text("工具调用详情") }, content = { Text("内容正文") })
        }
        // 蓝本 details 无 open 属性 → Compose 语义态「已收起」；与 hasClickAction 合取，
        // 防止语义挂到无点击的祖先节点时断言仍全绿。
        rule.onNode(hasStateDescription("已收起") and hasClickAction()).assertExists()
        // 蓝本内容仍在 DOM → Compose 内容仍在组合树（收起时零高度隐藏）。
        rule.onNodeWithText("内容正文").assertExists()
    }

    @Test
    fun defaultOpenStartsExpanded() {
        setDisclosure {
            Disclosure(
                summary = { Text("工具调用详情") },
                content = { Text("内容正文") },
                defaultOpen = true,
            )
        }
        // 语义挂在可点的 summary 节点上（不是无 click 的外层 Column）。
        val summary = rule.onNode(hasStateDescription("已展开") and hasClickAction())
        summary.assertExists()
        val bounds = summary.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top > 0.dp, "展开态 summary 应有非零高度")
        val content = rule.onNodeWithText("内容正文").getUnclippedBoundsInRoot()
        assertTrue(content.bottom - content.top > 0.dp, "展开态内容应有非零高度")
    }

    @Test
    fun uncontrolledToggleChangesStateAndCallsBack() {
        val changes = mutableListOf<Boolean>()
        setDisclosure {
            Disclosure(
                summary = { Text("工具调用详情") },
                content = { Text("内容正文") },
                onOpenChange = { changes.add(it) },
            )
        }
        rule.onNodeWithText("工具调用详情").performClick()
        rule.waitForIdle()
        assertEquals(listOf(true), changes)
        // 断言搬到 summary：既锁语义位置，也锁住展开态真的渲染出了内容。
        val summary = rule.onNode(hasStateDescription("已展开") and hasClickAction())
        summary.assertExists()
        val bounds = summary.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top > 0.dp, "展开态 summary 应有非零高度")
    }

    @Test
    fun controlledFalseOnlyCallsBack() {
        val changes = mutableListOf<Boolean>()
        val controlled = mutableStateOf(false)
        setDisclosure {
            Disclosure(
                summary = { Text("工具调用详情") },
                content = { Text("内容正文") },
                open = controlled.value,
                onOpenChange = { changes.add(it) },
            )
        }
        rule.onNodeWithText("工具调用详情").performClick()
        rule.waitForIdle()
        // 受控：只回调 true；宿主未回写 open，自身状态仍是收起。
        assertEquals(listOf(true), changes)
        assertEquals(false, controlled.value)
        rule.onNode(hasStateDescription("已收起") and hasClickAction()).assertExists()
    }

    @Test
    fun controlledTrueRendersExpanded() {
        setDisclosure {
            Disclosure(
                summary = { Text("工具调用详情") },
                content = { Text("内容正文") },
                open = true,
            )
        }
        rule.onNode(hasStateDescription("已展开") and hasClickAction()).assertExists()
    }

    @Test
    fun summaryAndActionsSlotsRender() {
        val changes = mutableListOf<Boolean>()
        var copies = 0
        setDisclosure {
            Disclosure(
                summary = { Text("详情") },
                content = { Text("内容") },
                actions = { Button(text = "复制", onClick = { copies++ }) },
                onOpenChange = { changes.add(it) },
            )
        }
        rule.onNodeWithText("详情").assertExists()
        rule.onNodeWithText("复制").assertExists()
        // actions 是 summary 的兄弟节点，点击不冒泡到折叠处理器。
        rule.onNodeWithText("复制").performClick()
        assertEquals(1, copies)
        assertTrue(changes.isEmpty())
        rule.onNode(hasStateDescription("已收起") and hasClickAction()).assertExists()
        // 标题本身仍可折叠。
        rule.onNodeWithText("详情").performClick()
        assertEquals(listOf(true), changes)
    }

    @Test
    fun cardHasShellPlainHasNone() {
        val card = DisclosureStyles.resolve(DisclosureVariant.Card, lightColors)
        val plain = DisclosureStyles.resolve(DisclosureVariant.Plain, lightColors)
        assertEquals(lightColors.surface.toComposeColor(), card.containerColor)
        assertEquals(lightColors.border.toComposeColor(), card.borderColor)
        assertEquals(1.dp, card.borderWidth)
        assertNull(plain.containerColor)
        assertNull(plain.borderColor)
        assertEquals(0.dp, plain.borderWidth)

        setDisclosure {
            Box {
                Disclosure(
                    summary = { Text("卡片") },
                    content = { Text("内容") },
                    variant = DisclosureVariant.Card,
                )
                Disclosure(
                    summary = { Text("裸面板") },
                    content = { Text("内容") },
                    variant = DisclosureVariant.Plain,
                )
            }
        }
        rule.onNodeWithText("卡片").assertExists()
        rule.onNodeWithText("裸面板").assertExists()
    }

    @Test
    fun cardDividerHiddenWhenCollapsedAndShownWhenExpanded() {
        // 蓝本 CONTENT_CLASSES.card 的 border-t 在 details 内部：收起时整块不可见，
        // 展开时才出现（旧实现放在折叠容器外，收起态仍画一条游离横线）。
        setDisclosure {
            Disclosure(
                summary = { Text("卡片") },
                content = { Text("内容") },
                variant = DisclosureVariant.Card,
            )
        }
        // 收起态：分割线仍在组合树内（内容不删，蓝本 details 内容仍在 DOM），
        // 但被零高度裁切容器压成 0 高——旧实现在容器外，收起态仍有 1dp 高的游离横线。
        val collapsed = rule.onNode(hasTestTag(DISCLOSURE_DIVIDER_TAG)).fetchSemanticsNode()
        assertEquals(0f, collapsed.boundsInRoot.height, "收起态分割线应被零高容器压成 0 高")
        rule.onNodeWithText("卡片").performClick()
        rule.waitForIdle()
        val divider = rule.onNode(hasTestTag(DISCLOSURE_DIVIDER_TAG))
        divider.assertExists()
        // 分割线在折叠容器内：展开后随内容一起有高度，且横跨内容区。
        val bounds = divider.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top > 0.dp, "展开态分割线应有非零高度")
        // 分割线必须落在 summary 下方（蓝本 border-t 在内容区顶部，不在标题行上方）。
        val summaryBottom =
            rule
                .onNode(hasStateDescription("已展开") and hasClickAction())
                .getUnclippedBoundsInRoot()
                .bottom
        assertTrue(bounds.top >= summaryBottom - 1.dp, "分割线应在 summary 内容区顶部，不在其上方")
    }

    @Test
    fun labelsOverrideReadScreenState() {
        setDisclosure {
            Disclosure(
                summary = { Text("详情") },
                content = { Text("内容") },
                labels = DisclosureLabels(expanded = "展开啦", collapsed = "收起啦"),
            )
        }
        rule.onNode(hasStateDescription("收起啦") and hasClickAction()).assertExists()
        rule.onNodeWithText("详情").performClick()
        rule.waitForIdle()
        rule.onNode(hasStateDescription("展开啦") and hasClickAction()).assertExists()
    }

    @Test
    fun expandCollapseSemanticsActions() {
        // 蓝本 <details> 自带独立展开/收起动作：读屏能直接开合，不必模拟点击。
        // 动作与状态描述在同一节点（summary），Expand/Collapse 都真的切换展开态。
        setDisclosure {
            Disclosure(summary = { Text("工具调用详情") }, content = { Text("内容正文") })
        }
        val summary = rule.onNode(hasStateDescription("已收起") and hasClickAction())
        summary.assertExists()
        val node = summary.fetchSemanticsNode()
        // Expand 动作存在且可执行。
        val expand = checkNotNull(node.config[SemanticsActions.Expand]) { "收起态应提供 Expand 动作" }
        assertTrue(checkNotNull(expand.action).invoke(), "Expand 动作应返回 true")
        rule.waitForIdle()
        rule.onNode(hasStateDescription("已展开") and hasClickAction()).assertExists()
        // Collapse 动作存在且可执行；用 test-api 的 performSemanticsAction 走同一入口，
        // 覆盖「读屏直接调动作」这条真实路径。
        rule
            .onNode(hasStateDescription("已展开") and hasClickAction())
            .performSemanticsAction(SemanticsActions.Collapse)
        rule.waitForIdle()
        rule.onNode(hasStateDescription("已收起") and hasClickAction()).assertExists()
    }

    @Test
    fun externalModifierKeepsStyle() {
        setDisclosure {
            Box(Modifier.width(200.dp)) {
                Disclosure(
                    summary = { Text("详情") },
                    content = { Text("内容") },
                    modifier = Modifier.padding(8.dp),
                    variant = DisclosureVariant.Card,
                )
            }
        }
        // 外部 8dp 内距生效，card 的 summary 自身 px-3 (12dp) 仍在：8 + 12 = 20dp。
        assertEquals(
            20f,
            rule
                .onNodeWithText("详情")
                .getUnclippedBoundsInRoot()
                .left
                .value,
            1f,
        )
        val style = DisclosureStyles.resolve(DisclosureVariant.Card, lightColors)
        assertEquals(1.dp, style.borderWidth)
        assertEquals(lightColors.surface.toComposeColor(), style.containerColor)
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val allowed = palette.toColorSet()
            DisclosureVariant.entries.forEach { variant ->
                val style = DisclosureStyles.resolve(variant, palette)
                val used =
                    listOfNotNull(
                        style.containerColor,
                        style.borderColor,
                        style.summaryColor,
                        style.contentColor,
                        style.chevronColor,
                    )
                assertTrue(
                    allowed.containsAll(used),
                    "Disclosure 样式出现非令牌颜色：$variant → $used",
                )
            }
        }
    }

    @Test
    fun rendersInBothThemes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                Disclosure(
                    summary = { Text("工具调用详情") },
                    content = { Text("内容正文") },
                    variant = DisclosureVariant.Card,
                    defaultOpen = true,
                )
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            themeMode.value = mode
            rule.waitForIdle()
            val colors = if (mode == NonThemeMode.Light) NonLightColors() else NonDarkColors()
            val style = DisclosureStyles.resolve(DisclosureVariant.Card, colors)
            assertEquals(colors.surface.toComposeColor(), style.containerColor)
            rule.onNodeWithText("工具调用详情").assertExists()
            rule.onNodeWithText("内容正文").assertExists()
        }
    }

    private fun setDisclosure(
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
