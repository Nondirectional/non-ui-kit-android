package com.non.ui.internal

import org.junit.Assert.assertEquals
import org.junit.Test

/** 默认中文文案硬断言：防手抄漂移（AC6）。 */
class LabelsTest {
    @Test
    fun sharedLabelsMatchBlueprintVerbatim() {
        assertEquals("确认", LabelsZh.CONFIRM)
        assertEquals("取消", LabelsZh.CANCEL)
        assertEquals("无匹配选项", LabelsZh.NO_MATCH)
        assertEquals("搜索", LabelsZh.SEARCH_PLACEHOLDER)
    }
}
