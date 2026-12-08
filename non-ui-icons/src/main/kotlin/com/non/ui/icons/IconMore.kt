// fill 用 Color.Black 占位，tint 由调用方 Icon(imageVector, tint = …) 覆盖（默认 LocalContentColor）。

package com.non.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 更多：表示附加操作入口。
 *
 * 蓝本是三个实心圆点（fill="currentColor" stroke="none"），保持实心，不做描边化。
 */
val IconMore: ImageVector by lazy {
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
                        "M 2.2 8 A 0.9 0.9 0 1 0 4 8 A 0.9 0.9 0 1 0 2.2 8 Z",
                    ),
                fill = SolidColor(Color.Black),
                stroke = null,
            )
            addPath(
                pathData =
                    addPathNodes(
                        "M 7.1 8 A 0.9 0.9 0 1 0 8.9 8 A 0.9 0.9 0 1 0 7.1 8 Z",
                    ),
                fill = SolidColor(Color.Black),
                stroke = null,
            )
            addPath(
                pathData =
                    addPathNodes(
                        "M 12 8 A 0.9 0.9 0 1 0 13.8 8 A 0.9 0.9 0 1 0 12 8 Z",
                    ),
                fill = SolidColor(Color.Black),
                stroke = null,
            )
        }.build()
}
