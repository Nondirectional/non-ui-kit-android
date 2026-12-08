package com.non.ui.tokens

import kotlin.test.Test
import kotlin.test.assertEquals

/** 纯 JVM 测试链路冒烟（PRD R5）：验证 kotlin("jvm") 模块的 test 任务可用。 */
class SmokeTest {
    @Test
    fun adds() {
        assertEquals(2, 1 + 1)
    }
}
