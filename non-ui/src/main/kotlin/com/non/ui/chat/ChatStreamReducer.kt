@file:Suppress(
    // 蓝本 streamReducer.ts 一个文件里放全部事件/状态/reducer；按文件聚合便于 1:1 对照。
    "MatchingDeclarationName",
)

package com.non.ui.chat

/** 工具调用的状态，对应蓝本 'running' | 'done' | 'error'。 */
enum class ToolStatus { Running, Done, Error }

/** 增量种类，对应蓝本 'text' | 'reasoning'。 */
enum class StreamKind { Text, Reasoning }

/** 工具事件阶段，对应蓝本 'start' | 'end' | 'error'。 */
enum class ToolPhase { Start, End, Error }

/**
 * 一条工具调用记录：start / end / error 靠 toolCallId 合并到同一条记录。
 * 可选字段用 null 表示蓝本的 undefined；input/output/errorText 不参与合并时会原样保留。
 */
data class ToolInvocation<TInput, TOutput>(
    val toolCallId: String,
    val toolName: String,
    val input: TInput? = null,
    val status: ToolStatus,
    val output: TOutput? = null,
    val errorText: String? = null,
)

/**
 * 聊天流事件。delta 只进 pending（消费方按 50ms 调度 flushDue）；
 * tool 按 toolCallId 合并；done / error 终态化并删桶。assistantMessageId 可选，原样存桶。
 */
sealed interface ChatStreamEvent<TInput, TOutput> {
    /** 所有事件都带会话 id；assistantMessageId 只是消费方关联消息用的可选值。 */
    val conversationId: String
    val assistantMessageId: String?

    /** 文本/思考增量：只进 pending，不直接改 content / reasoning。 */
    data class Delta<TInput, TOutput>(
        override val conversationId: String,
        val kind: StreamKind,
        val delta: String,
        override val assistantMessageId: String? = null,
    ) : ChatStreamEvent<TInput, TOutput>

    /** 工具调用事件：phase=start 追加 running，end/error 合并或防御追加终态。 */
    data class Tool<TInput, TOutput>(
        override val conversationId: String,
        val toolCallId: String,
        val toolName: String,
        val phase: ToolPhase,
        val input: TInput? = null,
        val output: TOutput? = null,
        val errorText: String? = null,
        override val assistantMessageId: String? = null,
    ) : ChatStreamEvent<TInput, TOutput>

    /** 正常结束：content 是权威终值，reasoning 缺省时保留累计值。 */
    data class Done<TInput, TOutput>(
        override val conversationId: String,
        val content: String,
        val reasoning: String? = null,
        override val assistantMessageId: String? = null,
    ) : ChatStreamTerminalEvent<TInput, TOutput>

    /** 错误结束：不替换 content，只把 pending 并入后交给消费方展示部分结果。 */
    data class Error<TInput, TOutput>(
        override val conversationId: String,
        val error: String,
        override val assistantMessageId: String? = null,
    ) : ChatStreamTerminalEvent<TInput, TOutput>
}

/** 终态事件的公共父类型，对应蓝本 Extract<Event, { type: 'done' | 'error' }>。 */
sealed interface ChatStreamTerminalEvent<TInput, TOutput> : ChatStreamEvent<TInput, TOutput>

/** 待 flush 的一段增量；kind 决定最终拼进 content 还是 reasoning。 */
data class PendingChunk(
    val kind: StreamKind,
    val delta: String,
)

/**
 * 单会话桶：消费方用 assistantMessageId 关联消息列表，reducer 自己不读它；
 * pending 不参与渲染，等 flushDue 或 finalize 才并入正文。
 */
data class ChatStreamState<TInput, TOutput>(
    val assistantMessageId: String? = null,
    val content: String = "",
    val reasoning: String = "",
    val tools: List<ToolInvocation<TInput, TOutput>> = emptyList(),
    val pending: List<PendingChunk> = emptyList(),
)

/** reducer 持有的全部状态：按 conversationId 分桶（实现用 LinkedHashMap 保插入序）。 */
typealias ChatStreamMap<TInput, TOutput> = Map<String, ChatStreamState<TInput, TOutput>>

/**
 * 工具记录列表的短别名：仅为让辅助函数签名留在 detekt 的 120 列以内，
 * 不改变公开类型。
 */
private typealias ToolList<TInput, TOutput> = List<ToolInvocation<TInput, TOutput>>

/** 蓝本 emptyState()：所有桶都从这里出发，避免调用方漏字段。 */
private fun <TInput, TOutput> emptyState(): ChatStreamState<TInput, TOutput> =
    ChatStreamState(content = "", reasoning = "", tools = emptyList(), pending = emptyList())

/** 事件携带 assistantMessageId 时原样存桶；缺省或同值时保持原引用。 */
private fun <TInput, TOutput> storeAssistantMessageId(
    state: ChatStreamState<TInput, TOutput>,
    assistantMessageId: String?,
): ChatStreamState<TInput, TOutput> =
    if (assistantMessageId == null || state.assistantMessageId == assistantMessageId) {
        state
    } else {
        state.copy(assistantMessageId = assistantMessageId)
    }

/** 把 pending 按 kind 拼进 content / reasoning 并清空；无 pending 时返回原引用。 */
private fun <TInput, TOutput> flushPending(state: ChatStreamState<TInput, TOutput>): ChatStreamState<TInput, TOutput> {
    if (state.pending.isEmpty()) return state
    var text = ""
    var reasoning = ""
    for (chunk in state.pending) {
        if (chunk.kind == StreamKind.Text) {
            text += chunk.delta
        } else {
            reasoning += chunk.delta
        }
    }
    return state.copy(
        content = state.content + text,
        reasoning = state.reasoning + reasoning,
        pending = emptyList(),
    )
}

/** running 工具标 error「已中断」；无 running 时返回原数组引用。 */
private fun <TInput, TOutput> finalizeRunningTools(tools: ToolList<TInput, TOutput>): ToolList<TInput, TOutput> =
    if (tools.none { it.status == ToolStatus.Running }) {
        tools
    } else {
        tools.map {
            if (it.status == ToolStatus.Running) {
                it.copy(status = ToolStatus.Error, errorText = "已中断")
            } else {
                it
            }
        }
    }

/** tool 事件按 toolCallId 合并：start 追加 running，end/error 命中更新、未命中防御追加终态。 */
private fun <TInput, TOutput> mergeInvocation(
    tools: List<ToolInvocation<TInput, TOutput>>,
    event: ChatStreamEvent.Tool<TInput, TOutput>,
): List<ToolInvocation<TInput, TOutput>> =
    if (event.phase == ToolPhase.Start) {
        tools +
            ToolInvocation(
                toolCallId = event.toolCallId,
                toolName = event.toolName,
                input = event.input,
                status = ToolStatus.Running,
            )
    } else {
        val index = tools.indexOfFirst { it.toolCallId == event.toolCallId }
        if (index == -1) {
            // end/error 没找到 start 也要留下终态记录，避免工具结果凭空丢失。
            tools +
                ToolInvocation(
                    toolCallId = event.toolCallId,
                    toolName = event.toolName,
                    status = if (event.phase == ToolPhase.End) ToolStatus.Done else ToolStatus.Error,
                    output = event.output,
                    errorText = event.errorText,
                )
        } else {
            val current = tools[index]
            val next = tools.toMutableList()
            next[index] =
                if (event.phase == ToolPhase.End) {
                    current.copy(status = ToolStatus.Done, output = event.output)
                } else {
                    current.copy(status = ToolStatus.Error, errorText = event.errorText)
                }
            next
        }
    }

/**
 * 聊天流式状态机（纯 reducer，零 Android 依赖、零订阅）。消费方自接状态容器，
 * 并持有 50ms 批量 flush 的调度（定时器回调里调 flushDue）；库里不放定时器。
 * 所有函数不可变，无变化时返回原引用——这也是蓝本测试用 toBe 锁定的契约。
 */
class ChatStreamReducer<TInput, TOutput> internal constructor() {
    /** 应用一条事件；不可变，无变化时返回原引用。
     * done / error 分支的时序固定：先 finalize 取终值，再删桶——消费方必须在删桶前
     * 调 finalize 拿到最终 content/reasoning/tools，删桶提前会让终值取不到。 */
    fun reduce(
        state: ChatStreamMap<TInput, TOutput>,
        event: ChatStreamEvent<TInput, TOutput>,
    ): ChatStreamMap<TInput, TOutput> =
        when (event) {
            is ChatStreamEvent.Delta -> {
                val base =
                    storeAssistantMessageId(
                        state[event.conversationId] ?: emptyState(),
                        event.assistantMessageId,
                    )
                LinkedHashMap(state).apply {
                    put(
                        event.conversationId,
                        base.copy(pending = base.pending + PendingChunk(event.kind, event.delta)),
                    )
                }
            }

            is ChatStreamEvent.Tool -> {
                val bucket = state[event.conversationId] ?: return state
                val withId = storeAssistantMessageId(bucket, event.assistantMessageId)
                LinkedHashMap(state).apply {
                    put(event.conversationId, withId.copy(tools = mergeInvocation(withId.tools, event)))
                }
            }

            is ChatStreamEvent.Done, is ChatStreamEvent.Error -> {
                val bucket = state[event.conversationId] ?: return state
                // 蓝本时序：先 finalize 取终值，再删桶。
                // 终值由消费方在删桶前调用 finalize 获得，这里照原样调用一次，
                // 返回值丢弃；
                // 不能把删桶提前，否则消费方取不到最终结果。
                finalize(bucket, event)
                LinkedHashMap(state).apply { remove(event.conversationId) }
            }
        }

    /**
     * 把指定会话到期的 pending 并入 content / reasoning；消费方在定时器回调里按会话 id 调。
     * 只处理传入的会话；pending 为空或会话不存在时返回原 map 引用。
     */
    fun flushDue(
        state: ChatStreamMap<TInput, TOutput>,
        conversationIds: Collection<String>,
    ): ChatStreamMap<TInput, TOutput> {
        var next: LinkedHashMap<String, ChatStreamState<TInput, TOutput>>? = null
        for (conversationId in conversationIds) {
            val bucket = state[conversationId]
            if (bucket != null && bucket.pending.isNotEmpty()) {
                // 惰性拷贝：没有任何会话需要 flush 时，连 map 的引用都保持不变。
                val target = next ?: LinkedHashMap(state).also { next = it }
                target[conversationId] = flushPending(bucket)
            }
        }
        return next ?: state
    }

    /**
     * 终态：done / error 后取回该会话的最终 content / reasoning / tools
     * （running 已标「已中断」）。
     * 顺序固定为 flush pending → 工具标错 → done 的 content 权威覆盖（error 保留已流出内容）
     * → reasoning 缺省保留累计值；无变化时返回原 state 引用。
     * 引用比较刻意列出四个条件，和蓝本 if 逐项对应，不合并成辅助函数。
     */
    @Suppress("ComplexCondition")
    fun finalize(
        state: ChatStreamState<TInput, TOutput>,
        event: ChatStreamTerminalEvent<TInput, TOutput>,
    ): ChatStreamState<TInput, TOutput> {
        val flushed = flushPending(state)
        val tools = finalizeRunningTools(flushed.tools)
        val content = if (event is ChatStreamEvent.Done) event.content else flushed.content
        val reasoning =
            if (event is ChatStreamEvent.Done) {
                event.reasoning ?: flushed.reasoning
            } else {
                flushed.reasoning
            }
        return if (
            flushed === state &&
            tools === state.tools &&
            content === state.content &&
            reasoning === state.reasoning
        ) {
            state
        } else {
            flushed.copy(content = content, reasoning = reasoning, tools = tools)
        }
    }
}

/** 工厂：对应蓝本 createChatStreamReducer()，返回无内部可变状态的三函数 reducer。 */
fun <TInput, TOutput> createChatStreamReducer(): ChatStreamReducer<TInput, TOutput> = ChatStreamReducer()
