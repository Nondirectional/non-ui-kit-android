package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.LocalNonTypography
import com.non.ui.theme.NonTypography
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors
import com.non.ui.tokens.NonRadius
import java.math.BigDecimal
import java.util.IdentityHashMap

/** 蓝本 JsonView.tsx:8 的默认内容区最大高度：12rem = 192dp。 */
private val DEFAULT_MAX_HEIGHT = 192.dp

/** 蓝本 text-xs（JsonView.tsx:57）。 */
private val CONTENT_TEXT_SIZE = 12.sp

/** 蓝本 gap-1.5 = 6px（JsonView.tsx:35）。 */
private val HEADER_GAP = 6.dp

/**
 * JsonView 的查表样式产物：[labelColor] = text-fg-muted、[tagContainer] = bg-surface-hover、
 * [tagColor] = text-fg-subtle、[containerColor] = bg-surface-hover、[borderColor] =
 * border-border、[contentColor] = text-fg-muted（JsonView.tsx:36-58）。
 */
internal data class JsonViewStyle(
    val labelColor: Color,
    val labelStyle: TextStyle,
    val tagColor: Color,
    val tagContainer: Color,
    val tagShape: Shape,
    val tagStyle: TextStyle,
    val containerColor: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val shape: Shape,
    val contentColor: Color,
    val contentStyle: TextStyle,
    val contentPadding: PaddingValues,
    val tagPadding: PaddingValues,
)

/** JsonView 的样式单一来源：纯函数 resolve，供样式完整性守卫逐字段断言。 */
internal object JsonViewStyles {
    fun resolve(
        colors: NonColors,
        radius: NonRadius = NonRadius(),
        typography: NonTypography = NonTypography(),
    ): JsonViewStyle =
        JsonViewStyle(
            labelColor = colors.fgMuted.toComposeColor(),
            labelStyle = typography.sans.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            tagColor = colors.fgSubtle.toComposeColor(),
            tagContainer = colors.surfaceHover.toComposeColor(),
            tagShape = RoundedCornerShape(radius.sm.dp),
            tagStyle = typography.mono.copy(fontSize = 10.sp),
            containerColor = colors.surfaceHover.toComposeColor(),
            borderColor = colors.border.toComposeColor(),
            borderWidth = 1.dp,
            shape = RoundedCornerShape(radius.md.dp),
            contentColor = colors.fgMuted.toComposeColor(),
            contentStyle = typography.mono.copy(fontSize = CONTENT_TEXT_SIZE),
            contentPadding = PaddingValues(8.dp),
            tagPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        )
}

/** 循环引用信号：顶层捕获后按蓝本退化为 `String(value)`。 */
private class JsonCycleException : RuntimeException()

/**
 * 蓝本 `JSON.stringify(value, null, 2)` 的 JVM 等价：两空格缩进、字符串/数字/null
 * 都能序列化；遇到循环引用抛内部信号，由 [serializeJsonValue] 降级为 value.toString()。
 * **只支持 Map / Iterable / Array（含 primitive 数组）/ 标量**，其余对象降级为不带引号的
 * 裸 `toString()`（与蓝本 `String(value)` 对齐；裸输出表示这是降级值，而非一个 JSON 字符串）。
 * Sequence 等惰性单遍消费类型**不支持**：遍历会破坏消费语义，同样降级为裸 `toString()`。
 */
internal fun serializeJsonValue(value: Any?): String {
    val visited = IdentityHashMap<Any, Unit>()
    return try {
        writeJson(value, 0, visited)
    } catch (_: JsonCycleException) {
        // 蓝本 catch { text = String(value) }：失败时整段降级，不抛错。
        value.toString()
    }
}

/** 外框 testTag：测试用它断言「滚动发生在框内、外框不动」。 */
internal const val JSON_FRAME_TAG = "json-frame"

/** 递归写一段 JSON；[level] 决定两空格缩进层数，[visited] 检测自引用环。 */
@Suppress("ReturnCount")
private fun writeJson(
    value: Any?,
    level: Int,
    visited: IdentityHashMap<Any, Unit>,
): String {
    if (value == null) return "null"
    if (value is String) return quoted(value)
    if (value is Boolean) return value.toString()
    // Char 按标量字符串输出（例如 charArrayOf 的元素），不能落进裸 toString()。
    if (value is Char) return quoted(value.toString())
    if (value is Number) return numberText(value)
    if (visited.containsKey(value)) throw JsonCycleException()
    visited[value] = Unit
    val result = containerOrBareText(value, level, visited)
    visited.remove(value)
    return result
}

/**
 * 容器分支：Map / Iterable / Array（含 primitive 数组）→ 结构化输出；
 * 其余对象（含 Sequence / StringBuilder）降级为裸 toString()，不加引号（蓝本 String(value)）。
 * primitive 数组没有装箱成 Iterable，必须逐个分支。
 */
private fun containerOrBareText(
    value: Any,
    level: Int,
    visited: IdentityHashMap<Any, Unit>,
): String =
    when {
        value is Map<*, *> -> writeObject(value, level, visited)
        // 只取一次 iterator：一次性 Iterable 的 iterator() 可能只允许调用一回。
        value is Iterable<*> -> writeArray(value.iterator(), level, visited)
        value is IntArray -> writeArray(value.iterator(), level, visited)
        value is LongArray -> writeArray(value.iterator(), level, visited)
        value is ByteArray -> writeArray(value.iterator(), level, visited)
        value is CharArray -> writeArray(value.iterator(), level, visited)
        value is Array<*> -> writeArray(value.iterator(), level, visited)
        else -> value.toString()
    }

/** Map → 两空格缩进的对象字面量。 */
private fun writeObject(
    value: Map<*, *>,
    level: Int,
    visited: IdentityHashMap<Any, Unit>,
): String {
    if (value.isEmpty()) return "{}"
    val childIndent = indentOf(level + 1)
    val body =
        value.entries.joinToString(",\n") { entry ->
            "$childIndent${quoted(entry.key.toString())}: ${writeJson(entry.value, level + 1, visited)}"
        }
    return "{\n$body\n${indentOf(level)}}"
}

/** Iterable / Array → 两空格缩进的数组字面量；单遍消费 iterator，不做 count() 预扫描。 */
private fun writeArray(
    values: Iterator<*>,
    level: Int,
    visited: IdentityHashMap<Any, Unit>,
): String {
    val childIndent = indentOf(level + 1)
    val body =
        buildString {
            var first = true
            while (values.hasNext()) {
                if (!first) append(",\n")
                first = false
                append(childIndent).append(writeJson(values.next(), level + 1, visited))
            }
        }
    return if (body.isEmpty()) "[]" else "[\n$body\n${indentOf(level)}]"
}

/** 数字归一：整数走 toLong，小数去尾零；NaN / Infinity 在 JSON 里没有表示，输出 null。 */
private fun numberText(value: Number): String =
    when (value) {
        is Double -> if (value.isFinite()) plainDecimal(value.toString()) else "null"
        is Float -> if (value.isFinite()) plainDecimal(value.toString()) else "null"
        is BigDecimal -> value.stripTrailingZeros().toPlainString()
        is Byte, is Short, is Int, is Long -> value.toLong().toString()
        else -> value.toString()
    }

/** BigDecimal 抹掉 1.0 → 1 这类多余的尾零，toPlainString 避免科学计数法漏出。 */
private fun plainDecimal(text: String): String = BigDecimal(text).stripTrailingZeros().toPlainString()

/** 每层两个空格，对应 JSON.stringify 的 space 参数 2。 */
private fun indentOf(level: Int): String = "  ".repeat(level)

/** 需转义的 ASCII 控制符上界（不含 0x20）。 */
private const val CONTROL_CHAR_LIMIT = 0x20

/** 控制符 `\uXXXX` 转义的小写十六进制位数（注意：是补零位数，不是进制）。 */
private const val UNICODE_ESCAPE_HEX_DIGITS = 4

/** `Int.toString(radix)` 的十六进制进制参数——别与上面的补零位数混淆（旧 bug 就在这里）。 */
private const val HEX_RADIX = 16

/** 字符串转义：JSON 规定的全部控制符（0x00–0x1F）都必须转义，否则产物不是合法 JSON。 */
private fun quoted(text: String): String =
    buildString {
        append('"')
        text.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else ->
                    if (char.code < CONTROL_CHAR_LIMIT) {
                        append("\\u")
                        // toString(HEX_RADIX) 出小写十六进制，再补零；旧实现把 4 传成进制
                        // （Int.toString(radix)），0x04 被写成 base-4 的 "0010" 而非 "0004"。
                        append(char.code.toString(HEX_RADIX).padStart(UNICODE_ESCAPE_HEX_DIGITS, '0'))
                    } else {
                        append(char)
                    }
            }
        }
        append('"')
    }

/**
 * 只读 JSON 查看块（蓝本 JsonView.tsx:61-83）：label + tag + 等宽 pre。
 * 内容放在 `SelectionContainer` 内以便长按复制；[maxHeight] 作用于可滚动容器，
 * 超出内部滚动。外框（clip / border / background / maxHeight）在 verticalScroll 之外，
 * 长内容滚动时外框不会跟着滚走（testTag 见 [JSON_FRAME_TAG]）。
 * 序列化失败（如循环引用）降级为 value.toString()，不抛错。
 *
 * 性能提示：本组件**不做** remember 缓存——每次重组都重新序列化，宿主原地改 Map 也能刷新；
 * 大 payload（万级行）高频重组时建议宿主侧用稳定 value 引用减少重组，或自行缓存序列化产物。
 *
 * @param value 任意可序列化的值。
 * @param modifier 外部布局修饰符。
 * @param label 左上角标签。
 * @param tag 标签旁的等宽小标记。
 * @param maxHeight 内容区最大高度，默认 192dp（蓝本 12rem）。
 */
@Composable
fun JsonView(
    value: Any?,
    modifier: Modifier = Modifier,
    label: String? = null,
    tag: String? = null,
    maxHeight: Dp = DEFAULT_MAX_HEIGHT,
) {
    val style =
        JsonViewStyles.resolve(
            LocalNonColors.current,
            LocalNonRadius.current,
            LocalNonTypography.current,
        )
    val text = serializeJsonValue(value)

    Column(modifier = modifier) {
        if (!label.isNullOrEmpty() || !tag.isNullOrEmpty()) {
            Row(
                modifier = Modifier.padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HEADER_GAP),
            ) {
                if (!label.isNullOrEmpty()) {
                    Text(text = label, style = style.labelStyle, color = style.labelColor)
                }
                if (!tag.isNullOrEmpty()) {
                    Box(
                        modifier =
                            Modifier
                                .background(style.tagContainer, style.tagShape)
                                .padding(style.tagPadding),
                    ) {
                        Text(text = tag, style = style.tagStyle, color = style.tagColor)
                    }
                }
            }
        }
        // 外框 chrome（clip / border / background / maxHeight）必须在滚动容器之外：
        // 旧结构把 verticalScroll 挂在同一层，滚动轴会落到外框上，长内容滚动时边框跟着内容跑。
        // 内层单独一层承担滚动，testTag 挂外框供测试断言「滚动在内层、外框不动」。
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(style.shape)
                    .border(style.borderWidth, SolidColor(style.borderColor), style.shape)
                    .background(style.containerColor, style.shape)
                    .testTag(JSON_FRAME_TAG),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(style.contentPadding),
            ) {
                SelectionContainer {
                    CompositionLocalProvider(LocalContentColor provides style.contentColor) {
                        Text(text = text, style = style.contentStyle, color = style.contentColor)
                    }
                }
            }
        }
    }
}
