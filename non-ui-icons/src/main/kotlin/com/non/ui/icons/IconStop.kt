// fill 用 Color.Black 占位，tint 由调用方 Icon(imageVector, tint = …) 覆盖（默认 LocalContentColor）。

package com.non.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 方块：表示停止正在生成的任务。
 *
 * 蓝本是实心圆角方块（rect fill="currentColor" stroke="none"，蓝本注释「实心方块」），
 * 保持实心，不做描边化。
 */
val IconStop: ImageVector by lazy {
    ImageVector
        .Builder(
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            addPath(
                pathData =
                    addPathNodes(
                        "M 5.5 4.5 H 10.5 A 1 1 0 0 1 11.5 5.5 V 10.5 A 1 1 0 0 1 10.5 11.5 H 5.5 A 1 1 0 0 1 4.5 " +
                            "10.5 V 5.5 A 1 1 0 0 1 5.5 4.5 Z",
                    ),
                fill = SolidColor(Color.Black),
                stroke = null,
            )
        }.build()
}
