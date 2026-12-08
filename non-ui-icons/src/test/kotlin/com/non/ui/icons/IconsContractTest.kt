package com.non.ui.icons

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import com.non.ui.icons.IconAlertTriangle
import com.non.ui.icons.IconArrowUp
import com.non.ui.icons.IconBell
import com.non.ui.icons.IconBoard
import com.non.ui.icons.IconBook
import com.non.ui.icons.IconBrain
import com.non.ui.icons.IconCalendar
import com.non.ui.icons.IconChart
import com.non.ui.icons.IconChat
import com.non.ui.icons.IconCheck
import com.non.ui.icons.IconChevronDown
import com.non.ui.icons.IconChevronLeft
import com.non.ui.icons.IconChevronRight
import com.non.ui.icons.IconClock
import com.non.ui.icons.IconDeploy
import com.non.ui.icons.IconDept
import com.non.ui.icons.IconDownload
import com.non.ui.icons.IconFeedback
import com.non.ui.icons.IconFileText
import com.non.ui.icons.IconInbox
import com.non.ui.icons.IconInfo
import com.non.ui.icons.IconKey
import com.non.ui.icons.IconLogout
import com.non.ui.icons.IconMessage
import com.non.ui.icons.IconMonitor
import com.non.ui.icons.IconMoon
import com.non.ui.icons.IconMore
import com.non.ui.icons.IconPipeline
import com.non.ui.icons.IconPlus
import com.non.ui.icons.IconShield
import com.non.ui.icons.IconSliders
import com.non.ui.icons.IconSparkle
import com.non.ui.icons.IconStop
import com.non.ui.icons.IconSun
import com.non.ui.icons.IconUser
import com.non.ui.icons.IconUsers
import com.non.ui.icons.IconX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val TINT_HEADER =
    "// stroke 用 Color.Black 占位，tint 由调用方 Icon(imageVector, tint = …) 覆盖（默认 LocalContentColor）。"

private const val TINT_HEADER_FILL =
    "// fill 用 Color.Black 占位，tint 由调用方 Icon(imageVector, tint = …) 覆盖（默认 LocalContentColor）。"

/** 实心图标清单：蓝本里就是 fill="currentColor" stroke="none" 的两个，不做描边化。 */
private val FILLED_ICONS = setOf("IconMore", "IconStop")

/** 递归收集 vector.root 里的 VectorPath；VectorGroup 只暴露子节点迭代器，没有 paths 属性。 */
private fun ImageVector.allPaths(): List<VectorPath> {
    val result = mutableListOf<VectorPath>()

    fun walk(group: VectorGroup) {
        group.forEach { node ->
            when (node) {
                is VectorPath -> result += node
                is VectorGroup -> walk(node)
            }
        }
    }

    walk(root)
    return result
}

/** 图标契约：数量、名字、Builder 参数与源码注释纪律。 */
class IconsContractTest {
    @Test
    fun `NonIcons 包含 37 个蓝本导出且无重复`() {
        val expected =
            listOf(
                IconBoard,
                IconUsers,
                IconInbox,
                IconFeedback,
                IconMessage,
                IconChart,
                IconDeploy,
                IconPipeline,
                IconChat,
                IconPlus,
                IconX,
                IconSliders,
                IconDept,
                IconUser,
                IconSun,
                IconMoon,
                IconMonitor,
                IconCheck,
                IconChevronLeft,
                IconChevronDown,
                IconCalendar,
                IconChevronRight,
                IconKey,
                IconLogout,
                IconMore,
                IconBell,
                IconDownload,
                IconSparkle,
                IconBook,
                IconClock,
                IconShield,
                IconInfo,
                IconAlertTriangle,
                IconBrain,
                IconArrowUp,
                IconStop,
                IconFileText,
            )

        assertEquals(37, expected.size)
        assertEquals("expected 列表自身有重复", 37, expected.toSet().size)
        assertEquals(37, NonIcons.size)
        assertEquals("NonIcons 有重复图标", 37, NonIcons.toSet().size)
        assertEquals(expected.toSet(), NonIcons.toSet())
    }

    @Test
    fun `每个图标的视口和默认尺寸都是 16`() {
        NonIcons.forEach { vector ->
            assertEquals("viewportWidth 错误", 16f, vector.viewportWidth, 1e-6f)
            assertEquals("viewportHeight 错误", 16f, vector.viewportHeight, 1e-6f)
            assertEquals("defaultWidth 错误", 16.dp, vector.defaultWidth)
            assertEquals("defaultHeight 错误", 16.dp, vector.defaultHeight)
        }
    }

    @Test
    fun `每条路径要么统一描边要么实心占位`() {
        NonIcons.forEach { vector ->
            val paths = vector.allPaths()
            assertTrue("图标没有任何 path", paths.isNotEmpty())
            paths.forEach { path ->
                val stroked = path.fill == null && path.stroke is SolidColor
                val filled = path.fill is SolidColor && path.stroke == null
                assertTrue("路径必须是描边或实心占位之一（${vector.name}）", stroked || filled)
                if (stroked) {
                    assertEquals("strokeLineWidth 错误", 1.4f, path.strokeLineWidth, 1e-6f)
                    assertEquals("strokeLineCap 错误", StrokeCap.Round, path.strokeLineCap)
                    assertEquals("strokeLineJoin 错误", StrokeJoin.Round, path.strokeLineJoin)
                }
            }
        }
    }

    @Test
    fun `37 个图标源码都有中文 KDoc 和 tint 占位注释`() {
        val dir = File("src/main/kotlin/com/non/ui/icons")
        val iconFiles =
            dir.listFiles { file ->
                file.isFile &&
                    file.name.startsWith("Icon") &&
                    file.name != "Icons.kt" &&
                    file.extension == "kt"
            }
        val files = iconFiles.orEmpty().sortedBy { it.name }

        assertEquals("Icon*.kt 文件数量不对", 37, files.size)
        files.forEach { file ->
            val source = file.readText()
            val name = file.nameWithoutExtension
            val header = if (name in FILLED_ICONS) TINT_HEADER_FILL else TINT_HEADER
            assertTrue("$name 缺少文件头 tint 占位注释", source.startsWith(header))
            val beforeVal = source.substringBefore("val $name: ImageVector")
            assertTrue("$name 缺少 KDoc", beforeVal.contains("/**") && beforeVal.contains(" */\n"))
            assertTrue("$name 缺少视口参数", source.contains("viewportWidth = 16f"))
            if (name in FILLED_ICONS) {
                assertTrue("$name 应为实心占位", source.contains("fill = SolidColor") && source.contains("stroke = null"))
            } else {
                assertTrue("$name 缺少 fill=null", source.contains("fill = null"))
                assertTrue("$name 缺少统一描边宽度", source.contains("strokeLineWidth = 1.4f"))
            }
        }
    }
}
