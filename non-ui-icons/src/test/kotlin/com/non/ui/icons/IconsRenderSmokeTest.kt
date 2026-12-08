package com.non.ui.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

/**
 * 测试内最小 ImageVector 渲染器：non-ui-icons 只依赖 compose-ui，不能引入 material3/foundation。
 *
 * Painter 用的是真实 rememberVectorPainter，因此仍然能证明 37 个 vector 的 path 数据可被解析和绘制；
 * contentDescription 为 null 时不写语义属性，和消费方 Icon(..., contentDescription = null) 一致。
 */
@Composable
private fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
) {
    val painter = rememberVectorPainter(imageVector)
    val iconSize = with(LocalDensity.current) { 16.dp.toPx().roundToInt() }
    Layout(
        modifier =
            Modifier
                .drawBehind { with(painter) { draw(size) } }
                .semantics {
                    if (contentDescription != null) {
                        this.contentDescription = contentDescription
                    }
                },
        content = {},
    ) { _, _ ->
        layout(iconSize, iconSize) {}
    }
}

/** Robolectric 冒烟：37 个图标都能进入 Compose 组合与绘制阶段，且装饰性图标不暴露描述。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IconsRenderSmokeTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rendersAllIconsWithoutContentDescription() {
        rule.setContent {
            NonIcons.forEach { Icon(it, contentDescription = null) }
        }

        rule.onAllNodesWithContentDescription("", substring = true).assertCountEquals(0)
    }
}
