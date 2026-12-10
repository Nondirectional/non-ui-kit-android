package com.non.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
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
import kotlin.test.assertTrue

/**
 * 蓝本 `JsonView.test.tsx`（5 条）逐条平移 + R2 样式守卫 + 明暗双跑。
 *
 * 蓝本断言 DOM 的 `<pre>` 类串；Compose 侧改用 [JsonViewStyles.resolve] 的字段断言
 * 与滚动容器实测高度。JSON.stringify 的 JVM 等价由 [serializeJsonValue] 提供。
 *
 * 映射表（蓝本 it → 本类方法）：
 * - 对象格式化为两空格缩进 JSON → [objectUsesTwoSpaceIndent]（平移）
 * - 字符串/数字/null 均可序列化 → [scalarValuesAreSerializable]（平移，补数字断言）
 * - 循环引用降级 String(value) 不抛错 → [circularValueFallsBackWithoutThrow]（平移）
 * - 渲染 label 与 tag → [labelAndTagRender]（平移）
 * - maxHeight 作用于 pre，className 追加不丢基础类
 *   → [maxHeightAndExternalModifier]（不迁 → ④：Modifier + 滚动容器高度 + 样式字段）
 * - （守卫，无蓝本条目）→ [styleTableColorsAreAllTokens] / [rendersInBothThemes]
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JsonViewTest {
    @get:Rule
    val rule = createComposeRule()

    private val lightColors = NonLightColors()

    @Test
    fun objectUsesTwoSpaceIndent() {
        val value = mapOf("a" to 1, "nested" to mapOf("b" to "x"))
        setJson {
            JsonView(value = value)
        }
        val expected = "{\n  \"a\": 1,\n  \"nested\": {\n    \"b\": \"x\"\n  }\n}"
        assertEquals(expected, serializeJsonValue(value))
        rule.onNodeWithText(expected).assertExists()
        // 蓝本 font-mono text-xs → 等宽 + 12sp。
        val style = JsonViewStyles.resolve(lightColors)
        assertEquals(12.sp, style.contentStyle.fontSize)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.contentColor)
    }

    @Test
    fun scalarValuesAreSerializable() {
        val cases: List<Pair<Any?, String>> =
            listOf("hello" to "\"hello\"", 42 to "42", null to "null", true to "true")
        val current = mutableStateOf<Any?>(cases.first().first)
        rule.setContent {
            NonTheme(mode = NonThemeMode.Light) { JsonView(value = current.value) }
        }
        cases.forEach { (value, expected) ->
            current.value = value
            rule.waitForIdle()
            assertEquals(expected, serializeJsonValue(value))
            rule.onNodeWithText(expected).assertExists()
        }
    }

    @Test
    fun controlCharactersAreEscapedAsValidJson() {
        val json = serializeJsonValue(mapOf("s" to "a\u0001b\u0008\u000C\n\r\t\"\\"))
        // 0x00–0x1F 全部转义（\b / \f / \u00XX），产物里不能留原始控制符。
        val slash = '\\'
        val escaped =
            "a" + slash + "u0001b" + slash + "b" + slash + "f" + slash + "n" + slash +
                "r" + slash + "t" + slash + "\"" + slash + slash
        assertTrue(escaped in json, "控制符转义不完整：$json")
        assertTrue('\u0001' !in json)
        setJson { JsonView(value = mapOf("s" to "a\u0001b")) }
        rule.onNodeWithText("{\n  \"s\": \"a" + '\\' + "u0001b\"\n}").assertExists()
    }

    @Test
    fun allControlCharsEscapeAsLowercaseHexWithZeroPadding() {
        // 全量循环锁 0x00–0x1F：统一走 \u00xx（小写十六进制、补零到 4 位），
        // 命名转义（\n \t 等）之外不能有第二种形态。
        val named = mapOf(0x08 to "\\b", 0x09 to "\\t", 0x0A to "\\n", 0x0C to "\\f", 0x0D to "\\r")
        (0 until 0x20).forEach { code ->
            val json = serializeJsonValue(code.toChar().toString())
            val expected = named[code] ?: "\\u" + code.toString(16).padStart(4, '0')
            assertEquals(
                "\"$expected\"",
                json,
                "0x%02X 应转义为 %s，实际：%s".format(code, expected, json),
            )
        }
        // 三处典型值直接断字符串：旧实现 radix 用错时 0x04 会输出 base-4 的 "0010"。
        assertEquals("\"\\u0004\"", serializeJsonValue("\u0004"))
        assertEquals("\"\\u0007\"", serializeJsonValue("\u0007"))
        assertEquals("\"\\u001b\"", serializeJsonValue("\u001b"))
    }

    @Test
    fun numbersAreNormalizedAndNonFiniteBecomesNull() {
        assertEquals("1", serializeJsonValue(1.0))
        assertEquals("42", serializeJsonValue(42.0f))
        assertEquals("null", serializeJsonValue(Double.NaN))
        assertEquals("null", serializeJsonValue(Double.POSITIVE_INFINITY))
        assertEquals("null", serializeJsonValue(Float.NEGATIVE_INFINITY))
        setJson { JsonView(value = mapOf("n" to 1.0)) }
        rule.onNodeWithText("{\n  \"n\": 1\n}").assertExists()
    }

    @Test
    fun nonContainerValueFallsBackToBareToString() {
        val value =
            object {
                override fun toString(): String = "自定义对象"
            }
        // 非 Map/Iterable/Array 对象走裸 toString()，与「JSON 字符串」可区分。
        assertEquals("自定义对象", serializeJsonValue(value))
        setJson { JsonView(value = value) }
        rule.onNodeWithText("自定义对象").assertExists()
    }

    @Test
    fun oneShotIterableIsTraversedOnlyOnce() {
        var taken = false
        val iterator =
            object : Iterator<String> {
                private var index = 0

                override fun hasNext(): Boolean = index < 2

                override fun next(): String = if (hasNext()) "v${index++}" else throw NoSuchElementException()
            }
        val oneShot =
            Iterable {
                check(!taken) { "iterator() 只能取一次" }
                taken = true
                iterator
            }
        assertEquals("[\n  \"v0\",\n  \"v1\"\n]", serializeJsonValue(oneShot))
    }

    @Test
    fun circularValueFallsBackWithoutThrow() {
        val circular = mutableMapOf<String, Any?>()
        circular["self"] = circular
        // 序列化失败不抛错，整段降级为 value.toString()（蓝本 String(value)）。
        assertEquals(circular.toString(), serializeJsonValue(circular))
        setJson { JsonView(value = circular) }
        rule.onNodeWithText(circular.toString()).assertExists()
    }

    @Test
    fun labelAndTagRender() {
        setJson {
            JsonView(label = "输入", tag = "read_file", value = mapOf("path" to "/tmp"))
        }
        rule.onNodeWithText("输入").assertExists()
        rule.onNodeWithText("read_file").assertExists()
        val style = JsonViewStyles.resolve(lightColors)
        assertEquals(lightColors.fgMuted.toComposeColor(), style.labelColor)
        assertEquals(lightColors.fgSubtle.toComposeColor(), style.tagColor)
        assertEquals(lightColors.surfaceHover.toComposeColor(), style.tagContainer)
        assertEquals(12.sp, rule.onNodeWithText("输入").textStyle().fontSize)
    }

    @Test
    fun maxHeightAndExternalModifier() {
        val text = (0 until 100).joinToString("\n") { "line-$it" }
        setJson {
            Box(Modifier.width(120.dp)) {
                JsonView(
                    value = text,
                    label = "输出",
                    maxHeight = 48.dp,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        // 外部 Modifier 生效（label 左移 8dp），但内部 mono 底色/描边样式不丢。
        assertEquals(
            8f,
            rule
                .onNodeWithText("输出")
                .getUnclippedBoundsInRoot()
                .left
                .value,
            1f,
        )
        val style = JsonViewStyles.resolve(lightColors)
        assertEquals(
            lightColors.surfaceHover.toComposeColor(),
            style.containerColor,
        )
        assertEquals(lightColors.border.toComposeColor(), style.borderColor)

        // maxHeight 落在带滚动的内容容器上，而不是整块 View。
        val bounds = rule.onNode(hasScrollAction()).getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top <= 48.dp, "滚动容器高度 ${bounds.bottom - bounds.top} 应 ≤ 48dp")
    }

    @Test
    fun frameStaysPutWhileContentScrolls() {
        // 用 List 而不是大字符串：序列化会把字符串内的 \n 转义成字面 "\n"（渲染成一行，
        // Robolectric 假字体单行容量极大，内容高度不足），List 渲染为 JSON 数组、每项一个
        // 真实换行，400 项 ≫ 48dp 视口，与字体度量无关。
        val value: List<String> = (0 until 400).map { "line-$it" }
        setJson { Box(Modifier.width(120.dp)) { JsonView(value = value, maxHeight = 48.dp) } }
        // 外框 chrome（clip/border/background/maxHeight）与滚动容器分层：滚动只发生在内层。
        val frame = rule.onNodeWithTag(JSON_FRAME_TAG)
        val frameNode = frame.fetchSemanticsNode()
        val frameBounds = frame.getUnclippedBoundsInRoot()
        // 外框高度 == maxHeight：限高落在不滚动的 chrome 层上（旧 bug 里限高会滑到滚动节点）。
        val frameTop = frameBounds.top.value
        val frameBottom = frameBounds.bottom.value
        val frameHeight = frameBottom - frameTop
        assertEquals(48f, frameHeight, 1f, "外框高度应等于 maxHeight")
        // 结构断言：带 scroll 动作的节点必须是外框的**内层**（id 不同）——旧结构里
        // verticalScroll 与 clip/border 同层，滚动节点就是外框节点，这里必红。
        val scrollInteraction = rule.onNode(hasScrollAction())
        val scrollNode = scrollInteraction.fetchSemanticsNode()
        assertTrue(scrollNode.id != frameNode.id, "滚动节点必须与外框分层，不能同节点")
        val scrollBounds = scrollInteraction.getUnclippedBoundsInRoot()
        assertTrue(
            scrollBounds.top.value >= frameTop - 1f && scrollBounds.bottom.value <= frameBottom + 1f,
            "滚动容器应在外框内部：$scrollBounds vs $frameBounds",
        )
        // 滚动能力真实可用：ScrollBy 挂在内层滚动节点上（config[key] 缺 key 会抛异常，
        // 因此这里必须查滚动节点），被消费且 maxValue > 0（内容远超视口）。
        val scrollBy = checkNotNull(scrollNode.config[SemanticsActions.ScrollBy]).action
        assertTrue(checkNotNull(scrollBy).invoke(0f, 200f), "ScrollBy 语义动作应消费滚动")
        // 分层的另一面：外框节点上不应出现任何滚动语义（旧结构里它就是滚动节点，此断言必红）。
        val frameHasScroll =
            frameNode.config.any { (key, _) -> key == SemanticsActions.ScrollBy }
        assertTrue(!frameHasScroll, "外框节点不应带滚动语义（chrome 层与滚动层必须分开）")
        rule.waitForIdle()
        val afterScroll = scrollNode.config[SemanticsProperties.VerticalScrollAxisRange]
        // 内容远超视口的证明：滚动轴 maxValue（可滚距离）必须足够大——
        // 若外框被内容撑开（旧 bug 的另一形态），视口与内容一样高，maxValue 恒为 0。
        val maxScroll = afterScroll.maxValue()
        assertTrue(maxScroll > 0f, "长内容应可滚动，实际 $maxScroll")
        assertTrue(maxScroll >= 48f, "内容应至少比 48dp 视口多出 48dp 滚动余量，实际 $maxScroll")
        // 滚动后外框 bounds 不动：clip/border/background/maxHeight 都在不滚动的层上。
        val after = frame.getUnclippedBoundsInRoot()
        assertEquals(frameBounds.left.value, after.left.value, 1f, "外框左边不能随内容滚动")
        assertEquals(frameBounds.top.value, after.top.value, 1f, "外框上边不能随内容滚动")
        assertEquals(frameHeight, after.bottom.value - after.top.value, 1f, "外框高度不能随内容变化")
    }

    @Test
    fun styleTableColorsAreAllTokens() {
        listOf(NonLightColors(), NonDarkColors()).forEach { palette ->
            val allowed = palette.toColorSet()
            val style = JsonViewStyles.resolve(palette)
            val used =
                listOf(
                    style.labelColor,
                    style.tagColor,
                    style.tagContainer,
                    style.containerColor,
                    style.borderColor,
                    style.contentColor,
                )
            assertTrue(allowed.containsAll(used), "JsonView 样式出现非令牌颜色：$used")
        }
    }

    @Test
    fun rendersInBothThemes() {
        val themeMode = mutableStateOf(NonThemeMode.Light)
        rule.setContent {
            NonTheme(mode = themeMode.value) {
                JsonView(label = "输出", tag = "json", value = mapOf("ok" to true))
            }
        }
        listOf(NonThemeMode.Light, NonThemeMode.Dark).forEach { mode ->
            themeMode.value = mode
            rule.waitForIdle()
            val colors = if (mode == NonThemeMode.Light) NonLightColors() else NonDarkColors()
            val style = JsonViewStyles.resolve(colors)
            assertEquals(colors.fgMuted.toComposeColor(), style.labelColor)
            assertEquals(colors.fgSubtle.toComposeColor(), style.tagColor)
            rule.onNodeWithText("输出").assertExists()
            rule.onNodeWithText("json").assertExists()
        }
    }

    private fun setJson(
        mode: NonThemeMode = NonThemeMode.Light,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            NonTheme(mode = mode) { content() }
        }
    }
}

/** 从语义树的文字布局结果里取实际生效的 TextStyle（断言字号 / 颜色的唯一途径）。 */
private fun androidx.compose.ui.test.SemanticsNodeInteraction.textStyle(): TextStyle {
    val layouts = mutableListOf<TextLayoutResult>()
    val action = fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
    checkNotNull(action) { "文本节点缺少 GetTextLayoutResult 语义动作" }.invoke(layouts)
    return layouts.first().layoutInput.style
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
