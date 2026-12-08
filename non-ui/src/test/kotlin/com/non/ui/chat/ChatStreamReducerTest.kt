/*
 * 蓝本：/home/non/Projects/non-ui-kit-react/src/chat/streamReducer.test.ts（20 条 it，逐条平移）。
 * 映射表（蓝本 describe / it → 本文件方法名）：
 *  01 delta / 未知 cid 自动建桶... → deltaCreatesBucketAndKeepsPendingOnly
 *  02 delta / 同 cid 累计 pending... → deltaAccumulatesPendingWithoutMutatingInput
 *  03 delta / 后续 delta 不带 assistantMessageId... → deltaWithoutIdKeepsStoredAssistantMessageId
 *  04 flushDue / 按会话把 text / reasoning 拼接... → flushDueMergesPendingByKind
 *  05 flushDue / 只处理传入的会话... → flushDueOnlyTouchesListedConversations
 *  06 flushDue / pending 为空 / cid 不存在... → flushDueReturnsOriginalMapWhenNothingDue
 *  07 tool / start 追加 running 记录... → toolStartAppendsRunningInvocation
 *  08 tool / end / error 按 toolCallId 命中合并... → toolEndAndErrorMergeByCallId
 *  09 tool / end / error 未命中 start... → toolEndOrErrorAppendsDefensiveTerminalRecord
 *  10 tool / 未知 cid 返回原引用 → toolWithUnknownConversationReturnsOriginalMap
 *  11 tool / 携带 assistantMessageId... → toolStoresAssistantMessageIdWithoutMutatingMap
 *  12 done / finalize：flush → content 权威覆盖... → doneFinalizeFlushesOverridesAndMarksToolsInterrupted
 *  13 done / done 带 reasoning 时覆盖累计值 → doneReasoningOverridesAccumulated
 *  14 done / 空内容且无 tool 的终值... → doneWithEmptyContentAndNoTools
 *  15 done / reduce 删桶，其他会话保持原引用 → doneReduceDeletesBucketOnly
 *  16 done / 未知 cid 返回原引用 → doneWithUnknownConversationReturnsOriginalMap
 *  17 error / finalize：flush 保留已流出 content... → errorFinalizeKeepsFlushedContent
 *  18 error / reduce 删桶，其他会话保持原引用 → errorReduceDeletesBucketOnly
 *  19 error / 未知 cid 返回原引用 → errorWithUnknownConversationReturnsOriginalMap
 *  20 finalize 引用稳定性 / 无 pending 且无 running... → finalizeReturnsOriginalStateWhenUnchanged
 * 纯 JVM：不依赖 Robolectric / Android API；toBe 语义用 assertSame（引用相等）断言。
 */

package com.non.ui.chat

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

private val reducer = createChatStreamReducer<String, String>()

private fun bucket(
    assistantMessageId: String? = null,
    content: String = "",
    reasoning: String = "",
    tools: List<ToolInvocation<String, String>> = emptyList(),
    pending: List<PendingChunk> = emptyList(),
): ChatStreamState<String, String> =
    ChatStreamState(
        assistantMessageId = assistantMessageId,
        content = content,
        reasoning = reasoning,
        tools = tools,
        pending = pending,
    )

class ChatStreamReducerTest {
    @Test
    fun deltaCreatesBucketAndKeepsPendingOnly() {
        val next =
            reducer.reduce(
                emptyMap(),
                ChatStreamEvent.Delta(
                    conversationId = "c1",
                    kind = StreamKind.Text,
                    delta = "你好",
                    assistantMessageId = "a1",
                ),
            )
        assertEquals(
            ChatStreamState(
                assistantMessageId = "a1",
                content = "",
                reasoning = "",
                tools = emptyList(),
                pending = listOf(PendingChunk(StreamKind.Text, "你好")),
            ),
            next["c1"],
        )
    }

    @Test
    fun deltaAccumulatesPendingWithoutMutatingInput() {
        val first =
            reducer.reduce(
                emptyMap(),
                ChatStreamEvent.Delta(conversationId = "c1", kind = StreamKind.Text, delta = "a"),
            )
        val second =
            reducer.reduce(
                first,
                ChatStreamEvent.Delta(conversationId = "c1", kind = StreamKind.Reasoning, delta = "b"),
            )
        assertEquals(
            listOf(
                PendingChunk(StreamKind.Text, "a"),
                PendingChunk(StreamKind.Reasoning, "b"),
            ),
            second["c1"]?.pending,
        )
        assertEquals("", second["c1"]?.content)
        assertEquals(listOf(PendingChunk(StreamKind.Text, "a")), first["c1"]?.pending)
    }

    @Test
    fun deltaWithoutIdKeepsStoredAssistantMessageId() {
        val first =
            reducer.reduce(
                emptyMap(),
                ChatStreamEvent.Delta(
                    conversationId = "c1",
                    kind = StreamKind.Text,
                    delta = "a",
                    assistantMessageId = "a1",
                ),
            )
        val second =
            reducer.reduce(
                first,
                ChatStreamEvent.Delta(conversationId = "c1", kind = StreamKind.Text, delta = "b"),
            )
        assertEquals("a1", second["c1"]?.assistantMessageId)
    }

    @Test
    fun flushDueMergesPendingByKind() {
        val map: ChatStreamMap<String, String> =
            mapOf(
                "c1" to
                    bucket(
                        content = "已",
                        reasoning = "思",
                        pending =
                            listOf(
                                PendingChunk(StreamKind.Text, "流"),
                                PendingChunk(StreamKind.Reasoning, "考"),
                                PendingChunk(StreamKind.Text, "式"),
                            ),
                    ),
                "c2" to bucket(pending = listOf(PendingChunk(StreamKind.Text, "二"))),
            )
        val next = reducer.flushDue(map, listOf("c1", "c2"))
        assertEquals("已流式", next["c1"]?.content)
        assertEquals("思考", next["c1"]?.reasoning)
        assertEquals(emptyList<PendingChunk>(), next["c1"]?.pending)
        assertEquals("二", next["c2"]?.content)
        assertEquals("已", map["c1"]?.content)
        assertEquals(3, map["c1"]?.pending?.size)
    }

    @Test
    fun flushDueOnlyTouchesListedConversations() {
        val map: ChatStreamMap<String, String> =
            mapOf(
                "c1" to bucket(pending = listOf(PendingChunk(StreamKind.Text, "a"))),
                "c2" to bucket(pending = listOf(PendingChunk(StreamKind.Text, "b"))),
            )
        val next = reducer.flushDue(map, listOf("c1"))
        assertEquals("a", next["c1"]?.content)
        assertSame(map["c2"], next["c2"])
        assertEquals(1, next["c2"]?.pending?.size)
    }

    @Test
    fun flushDueReturnsOriginalMapWhenNothingDue() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        assertSame(map, reducer.flushDue(map, listOf("c1")))
        assertSame(map, reducer.flushDue(map, listOf("nope")))
    }

    @Test
    fun toolStartAppendsRunningInvocation() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket(assistantMessageId = "a1"))
        val next =
            reducer.reduce(
                map,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t1",
                    toolName = "search",
                    phase = ToolPhase.Start,
                    input = "q",
                ),
            )
        assertEquals(
            listOf(ToolInvocation("t1", "search", input = "q", status = ToolStatus.Running)),
            next["c1"]?.tools,
        )
        assertEquals(emptyList<ToolInvocation<String, String>>(), map["c1"]?.tools)
    }

    @Test
    fun toolEndAndErrorMergeByCallId() {
        var map: ChatStreamMap<String, String> =
            mapOf(
                "c1" to
                    bucket(
                        tools =
                            listOf(
                                ToolInvocation("t1", "a", input = "in", status = ToolStatus.Running),
                                ToolInvocation("t2", "b", status = ToolStatus.Running),
                            ),
                    ),
            )
        map =
            reducer.reduce(
                map,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t2",
                    toolName = "b",
                    phase = ToolPhase.End,
                    output = "ok",
                ),
            )
        assertEquals(
            listOf(
                ToolInvocation("t1", "a", input = "in", status = ToolStatus.Running),
                ToolInvocation("t2", "b", status = ToolStatus.Done, output = "ok"),
            ),
            map["c1"]?.tools,
        )

        map =
            reducer.reduce(
                map,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t1",
                    toolName = "a",
                    phase = ToolPhase.Error,
                    errorText = "boom",
                ),
            )
        assertEquals(
            ToolInvocation(
                "t1",
                "a",
                input = "in",
                status = ToolStatus.Error,
                errorText = "boom",
            ),
            map["c1"]?.tools?.get(0),
        )
    }

    @Test
    fun toolEndOrErrorAppendsDefensiveTerminalRecord() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        val next =
            reducer.reduce(
                map,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t9",
                    toolName = "x",
                    phase = ToolPhase.End,
                    output = "out",
                ),
            )
        assertEquals(
            listOf(ToolInvocation("t9", "x", status = ToolStatus.Done, output = "out")),
            next["c1"]?.tools,
        )

        val errored =
            reducer.reduce(
                next,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t10",
                    toolName = "y",
                    phase = ToolPhase.Error,
                    errorText = "bad",
                ),
            )
        assertEquals(
            ToolInvocation("t10", "y", status = ToolStatus.Error, errorText = "bad"),
            errored["c1"]?.tools?.get(1),
        )
    }

    @Test
    fun toolWithUnknownConversationReturnsOriginalMap() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        val event =
            ChatStreamEvent.Tool<String, String>(
                conversationId = "nope",
                toolCallId = "t1",
                toolName = "x",
                phase = ToolPhase.Start,
            )
        assertSame(map, reducer.reduce(map, event))
    }

    @Test
    fun toolStoresAssistantMessageIdWithoutMutatingMap() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        val next =
            reducer.reduce(
                map,
                ChatStreamEvent.Tool(
                    conversationId = "c1",
                    toolCallId = "t1",
                    toolName = "x",
                    phase = ToolPhase.Start,
                    assistantMessageId = "a1",
                ),
            )
        assertEquals("a1", next["c1"]?.assistantMessageId)
        assertNull(map["c1"]?.assistantMessageId)
    }

    @Test
    fun doneFinalizeFlushesOverridesAndMarksToolsInterrupted() {
        val state =
            bucket(
                content = "已",
                reasoning = "思",
                pending =
                    listOf(
                        PendingChunk(StreamKind.Text, "流"),
                        PendingChunk(StreamKind.Reasoning, "考"),
                    ),
                tools =
                    listOf(
                        ToolInvocation("t1", "a", status = ToolStatus.Running),
                        ToolInvocation("t2", "b", status = ToolStatus.Done, output = "ok"),
                    ),
            )
        val final =
            reducer.finalize(
                state,
                ChatStreamEvent.Done(
                    conversationId = "c1",
                    content = "最终",
                    assistantMessageId = "a1",
                ),
            )
        assertEquals(
            ChatStreamState(
                content = "最终",
                reasoning = "思考",
                tools =
                    listOf(
                        ToolInvocation("t1", "a", status = ToolStatus.Error, errorText = "已中断"),
                        ToolInvocation("t2", "b", status = ToolStatus.Done, output = "ok"),
                    ),
                pending = emptyList(),
            ),
            final,
        )
        assertEquals("已", state.content)
        assertEquals(2, state.pending.size)
        assertEquals(ToolStatus.Running, state.tools[0].status)
    }

    @Test
    fun doneReasoningOverridesAccumulated() {
        val state =
            bucket(
                reasoning = "旧",
                pending = listOf(PendingChunk(StreamKind.Reasoning, "增")),
            )
        val final =
            reducer.finalize(
                state,
                ChatStreamEvent.Done(conversationId = "c1", content = "", reasoning = "新"),
            )
        assertEquals("", final.content)
        assertEquals("新", final.reasoning)
        assertEquals(emptyList<ToolInvocation<String, String>>(), final.tools)
    }

    @Test
    fun doneWithEmptyContentAndNoTools() {
        val final =
            reducer.finalize(
                bucket(),
                ChatStreamEvent.Done(conversationId = "c1", content = ""),
            )
        assertEquals(ChatStreamState(content = "", reasoning = "", tools = emptyList()), final)
    }

    @Test
    fun doneReduceDeletesBucketOnly() {
        val map: ChatStreamMap<String, String> =
            mapOf(
                "c1" to bucket(content = "x"),
                "c2" to bucket(content = "y"),
            )
        val next =
            reducer.reduce(
                map,
                ChatStreamEvent.Done(conversationId = "c1", content = "终"),
            )
        assertFalse(next.containsKey("c1"))
        assertSame(map["c2"], next["c2"])
        assertNotNull(map["c1"])
    }

    @Test
    fun doneWithUnknownConversationReturnsOriginalMap() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        assertSame(
            map,
            reducer.reduce(
                map,
                ChatStreamEvent.Done(conversationId = "nope", content = ""),
            ),
        )
    }

    @Test
    fun errorFinalizeKeepsFlushedContent() {
        val state =
            bucket(
                content = "部分",
                reasoning = "思",
                pending = listOf(PendingChunk(StreamKind.Text, "增量")),
                tools = listOf(ToolInvocation("t1", "a", status = ToolStatus.Running)),
            )
        val final =
            reducer.finalize(
                state,
                ChatStreamEvent.Error(conversationId = "c1", error = "boom"),
            )
        assertEquals(
            ChatStreamState(
                content = "部分增量",
                reasoning = "思",
                tools =
                    listOf(
                        ToolInvocation("t1", "a", status = ToolStatus.Error, errorText = "已中断"),
                    ),
                pending = emptyList(),
            ),
            final,
        )
        assertEquals("部分", state.content)
        assertEquals(1, state.pending.size)
    }

    @Test
    fun errorReduceDeletesBucketOnly() {
        val map: ChatStreamMap<String, String> =
            mapOf(
                "c1" to bucket(content = "x"),
                "c2" to bucket(),
            )
        val next =
            reducer.reduce(
                map,
                ChatStreamEvent.Error(conversationId = "c1", error = "boom"),
            )
        assertFalse(next.containsKey("c1"))
        assertSame(map["c2"], next["c2"])
        assertNotNull(map["c1"])
    }

    @Test
    fun errorWithUnknownConversationReturnsOriginalMap() {
        val map: ChatStreamMap<String, String> = mapOf("c1" to bucket())
        assertSame(
            map,
            reducer.reduce(
                map,
                ChatStreamEvent.Error(conversationId = "nope", error = "boom"),
            ),
        )
    }

    @Test
    fun finalizeReturnsOriginalStateWhenUnchanged() {
        val state = bucket(content = "x")
        assertSame(
            state,
            reducer.finalize(
                state,
                ChatStreamEvent.Error(conversationId = "c1", error = "e"),
            ),
        )
    }
}
