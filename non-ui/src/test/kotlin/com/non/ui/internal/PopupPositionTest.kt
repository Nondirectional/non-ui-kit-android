package com.non.ui.internal

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

/** 弹层定位纯函数：不要 Robolectric，直接在 JVM 上锁住四条分支。 */
class PopupPositionTest {
    @Test
    fun belowAnchorAlignsStartWithFourPxGap() {
        val actual =
            calculatePopupPosition(
                anchor = IntRect(left = 10, top = 20, right = 50, bottom = 40),
                windowSize = IntSize(300, 400),
                popupSize = IntSize(80, 60),
            )
        assertEquals(IntOffset(10, 44), actual)
    }

    @Test
    fun flipsAboveWhenNotEnoughRoomBelow() {
        val actual =
            calculatePopupPosition(
                anchor = IntRect(left = 10, top = 370, right = 50, bottom = 390),
                windowSize = IntSize(300, 400),
                popupSize = IntSize(80, 60),
            )
        assertEquals(IntOffset(10, 306), actual)
    }

    @Test
    fun pullsRightEdgeBackToAnchorRightWhenOverflowing() {
        val actual =
            calculatePopupPosition(
                anchor = IntRect(left = 260, top = 20, right = 300, bottom = 40),
                windowSize = IntSize(300, 400),
                popupSize = IntSize(80, 60),
            )
        assertEquals(IntOffset(220, 44), actual)
    }

    @Test
    fun clampsIntoWindowWhenWindowIsSmallerThanPopup() {
        val actual =
            calculatePopupPosition(
                anchor = IntRect(left = 20, top = 10, right = 35, bottom = 25),
                windowSize = IntSize(40, 30),
                popupSize = IntSize(80, 60),
            )
        assertEquals(IntOffset.Zero, actual)
    }
}
