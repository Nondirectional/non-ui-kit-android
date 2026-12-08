# 子任务 5：纯函数三件 DateUtils / DiffLines / ChatStreamReducer

> 父任务：`.trellis/tasks/12-08-non-ui-kit`，design §4.9（工具函数）/ §4.5（ChatStreamReducer 行）/ §5.1（纯 JVM 测试层）。
> 依赖：子任务 1（工程可构建）。与子任务 3/4 **并行**——不要碰 `non-ui-icons` 模块、`non-ui/src/main/kotlin/com/non/ui/internal/`、任何 build.gradle.kts / libs.versions.toml。
> 蓝本源（只读，勿改，**行为与实现的唯一事实**）：
> `/home/non/Projects/non-ui-kit-react/src/utils/date.ts`（150 行，14 导出）
> `/home/non/Projects/non-ui-kit-react/src/utils/diff.ts`
> `/home/non/Projects/non-ui-kit-react/src/chat/streamReducer.ts`
> 对应测试：`date.test.ts`（32 条）/ `diff.test.ts`（6 条）/ `streamReducer.test.ts`（20 条）。
> 调研补充：父任务 `research/high-difficulty-components.md` §1「utils/date.ts 全部导出（Kotlin 平移签名依据）」、§5「DiffView + diffLines」。

## Goal

蓝本三个纯逻辑模块 1:1 平移为 Kotlin：`DateUtils` / `DiffLines` / `ChatStreamReducer`，
58 条测试逐条平移（32 + 6 + 20）。主源码零 Android 依赖（`java.time` + Kotlin 标准库）。

## Requirements

### R1 `non-ui/src/main/kotlin/com/non/ui/utils/DateUtils.kt`

蓝本 `date.ts` 全部 14 个导出 1:1。类型映射：

| 蓝本 | Kotlin |
|---|---|
| `interface YearMonthDay` | `data class YearMonthDay(val y: Int, val m: Int, val d: Int)`（m 保持蓝本 1-based 人类月） |
| `pad2(n)` | `fun pad2(n: Int): String` |
| `toDateInput(y, m, d)` | `fun toDateInput(y: Int, m: Int, d: Int): String`（"yyyy-MM-dd"） |
| `daysInMonth(y, m)` | `fun daysInMonth(y: Int, m: Int): Int`（**宽松契约照蓝本**：越界月回退当月） |
| `parseDateInput(str)` | `fun parseDateInput(str: String): YearMonthDay?`（非法 → null） |
| `todayInput()` | `fun todayInput(): String` |
| `interface MonthCell extends YearMonthDay` | `data class MonthCell(...照蓝本补字段，含 date/toString 衍生)` |
| `buildMonthMatrix(y, m)` | 照蓝本返回 6×7 矩阵结构（含 null 补格就用 `List<List<MonthCell?>>`，**周一起始**） |
| `interface DateTimeParts` | `data class DateTimeParts(...照蓝本字段)` |
| `parseDateTimeInput(str)` | → `DateTimeParts?`（非法 → null） |
| `toMinutePrecision(str)` | → String |
| `addDaysInput(date, days)` | → String |
| `startOfWeekInput(date)` | → String（**周一为一周之始**，蓝本硬契约） |
| `addMinutes(str, minutes)` | → String |
| `presetRange(days)` | `data class DateRange(val from: String, val to: String)` 返回 |

- **平移优先于美化**：蓝本怎么实现就怎么翻（蓝本若是纯字符串算术就照抄算术，`java.time` 只在蓝本取"今天/现在"的地方用 `LocalDate.now()` / `LocalTime.now()` 等价替换并记录）。不要"顺手改用 java.time 重写得更漂亮"——行为逐位一致是硬契约。
- KDoc 中文逐函数，对照蓝本 JSDoc（含宽松入参语义）。
- 命名 camelCase 保持蓝本（`pad2` 这种短名也保持，KDoc 说明）。

### R2 `non-ui/src/main/kotlin/com/non/ui/utils/DiffLines.kt`

蓝本 `diff.ts` 1:1：

```kotlin
enum class DiffLineType { Equal, Added, Removed }          // 蓝本 'equal' | 'added' | 'removed'
data class DiffLine(val type: DiffLineType, val text: String)
data class DiffResult(val lines: List<DiffLine>, val added: Int, val removed: Int)
fun diffLines(a: String, b: String): DiffResult
```

算法契约（逐条对照蓝本实现，不得换算法）：
- LCS DP（蓝本若是行级 DP + 空间优化 IntArray 就照抄结构）；
- 前后缀裁剪（公共头尾直接 equal）；
- **回溯 `>=` 偏向**：相等时保留 a 行 → **del 恒在 add 前**（蓝本核心契约）；
- 行数上限 / early-return 行为照原文（蓝本有上限处理就平移，没有就不加）；
- `added` = b 中新增行数、`removed` = a 中被删行数（照蓝本计数）。

### R3 `non-ui/src/main/kotlin/com/non/ui/chat/ChatStreamReducer.kt`

蓝本 `streamReducer.ts` 1:1：

- `ToolInvocation<TInput, TOutput>`（照蓝本 1-13 行字段）；
- `ChatStreamEvent` → **sealed interface**（蓝本 15-47 行 union 各 case 照抄字段与命名）；
- `ChatStreamState`（照 48-58 行）；
- `ChatStreamMap<TInput, TOutput>` → `typealias ChatStreamMap<TInput, TOutput> = Map<String, ChatStreamState<TInput, TOutput>>`（若蓝本依赖遍历插入序，用 `LinkedHashMap` 构造）；
- 工厂（照蓝本 147 行起的返回对象）：

```kotlin
class ChatStreamReducer<TInput, TOutput> internal constructor() {   // 或 interface + 工厂函数，签名照蓝本返回结构
    fun reduce(state: ChatStreamMap<TInput, TOutput>, event: ChatStreamEvent<TInput, TOutput>): ChatStreamMap<TInput, TOutput>
    fun flushDue(state: ChatStreamMap<TInput, TOutput>, nowMs: Long): ChatStreamMap<TInput, TOutput>
    fun finalize(state: ChatStreamMap<TInput, TOutput>): ChatStreamMap<TInput, TOutput>
}
fun <TInput, TOutput> createChatStreamReducer(): ChatStreamReducer<TInput, TOutput>
```

- **「先 finalize 取终值再删桶」时序写进 KDoc**（照蓝本注释原文意译）；flush 阈值比较逻辑照原文（50ms 调度由宿主持有，不进库）；
- 三函数全部纯函数（同入参同出参，无内部可变状态——照蓝本）。

### R4 测试平移（58 条，断言语义逐字对应）

| Kotlin 测试 | 蓝本来源 | 条数 |
|---|---|---|
| `non-ui/src/test/kotlin/com/non/ui/utils/DateUtilsTest.kt` | `date.test.ts` | 32 |
| `non-ui/src/test/kotlin/com/non/ui/utils/DiffLinesTest.kt` | `diff.test.ts` | 6 |
| `non-ui/src/test/kotlin/com/non/ui/chat/ChatStreamReducerTest.kt` | `streamReducer.test.ts` | 20 |

- 全部**纯 JVM**（无 `@RunWith(RobolectricTestRunner)`，不碰 Android API），跑在 `testDebugUnitTest`。
- 每个测试类文件头注释列「蓝本测试文件 + it 描述 → Kotlin 方法名」映射表；测试名可读化，**断言逐字对应**（含边界值）。
- 蓝本用 `Date.now()` 的地方，测试把 now 作为参数传入（蓝本测试本身怎么处理就怎么跟）。

### R5 守卫纪律

- 主源码零 `import androidx.*`（utils/chat 只 java.time + Kotlin 标准库）；
- 三条守卫必须全绿（新文件天然满足，但必须跑一遍证明）。

## Acceptance Criteria

- [x] **AC1** 三个测试类全绿，条数 32 + 6 + 20 == 58。
- [x] **AC2** `./gradlew build ktlintCheck detekt` 全库绿。
- [x] **AC3** `grep -rn "^import androidx" non-ui/src/main/kotlin/com/non/ui/utils/ non-ui/src/main/kotlin/com/non/ui/chat/` 零输出。
- [x] **AC4** 逐条测试映射表写进回报（Kotlin 方法 ↔ 蓝本 it 描述）。
- [x] **AC5** KDoc 逐函数中文（含宽松入参 / del-before-add / finalize 时序）。
- [x] **AC6** 偏差记录：蓝本 JS 特性（负索引 slice、Date 对象方法、Record 遍历序、TS 类型收窄）如何直译，逐条列出。
- [x] **AC7** worker 回报：三件签名终稿、测试条数核对、与 PRD 的全部偏差。

## 实际偏差（2026-12-08 收口）

- **PRD R3 代码块签名草案错误**：`flushDue(state, nowMs)` / `finalize(state)` 与蓝本矛盾；蓝本实际是 `flushDue(map, conversationIds)` / `finalize(state, terminalEvent)`——取蓝本签名（PRD 同时要求照蓝本 147 行起返回结构，代码块是笔误）。
- **PRD「daysInMonth 越界月回退当月」是笔误**：蓝本数组越界得 undefined、传播到 buildMonthMatrix 是空数组；Kotlin 0 天兜底 → 一行全补位格。两侧都是未定义行为且不相等，KDoc 已注明「消费方只传 1~12」。
- MonthCell 补位格**非 null**：蓝本带前后月真实 y/m/d + inMonth=false（PRD 的 `List<List<MonthCell?>>` hint 错，已按蓝本返回非空格）。
- `DiffLineType` 枚举名 Equal/Added/Removed（蓝本字面量是 'ctx'/'del'/'add'，映射写进 KDoc 与测试头注释）。
- 导出实际 **15 个声明**（PRD 标题写 14；父 design §4.9「12 函数」同步勘误）。
- `jsDateTime` 复刻 JS Date 语义：0-99 年映射 1900-1999（**蓝本真实依赖**——parseDateInput 放行 4 位数字年份，路径可达）、月/日/分钟越界自动进位；reviewer 用 Node/jshell 双端实测 5 项复合边界一致。实现刻意从 `LocalDateTime.of(y,1,1)` 出发规避 `plusMonths` 月末夹紧（蓝本无此行为）。
- 蓝本 `toBe` 引用断言 → `assertSame`（data class 结构相等锁不住引用契约）。
- `todayInput` / `presetRange` 测试依赖运行当天（跨午夜理论 flake，蓝本同款，未注入时钟以保平移）。
- 主会话微调（reviewer 建议）：`reduce` KDoc 补「先 finalize 取终值再删桶」时序行；`buildMonthMatrix` KDoc 补越界月未定义行为说明。

## Out of Scope

- `useStickToBottom`（子任务 14，非纯函数）。
- `DiffView` 渲染组件（子任务 13）。
- ChatStreamScheduler（Flow 调度扩展，宿主示例）。
- `llms.txt` 登记（主会话收口统一）。
- 任何构建文件改动：本任务**不需要**新依赖；若认为需要，停下写进回报而不是自己改。

## 已知风险

| 风险 | 应对 |
|---|---|
| 蓝本若用 JS `Date` 对象方法 | 翻译为 `java.time` 等价并逐条记录进 AC6 偏差表 |
| TS union 类型收窄 | Kotlin sealed interface + when；case 命名照蓝本 |
| `Record` 遍历序 | `LinkedHashMap` 保插入序；蓝本测试有覆盖就跟 |
| 并行子任务占用 Gradle 锁 | 轮询耐心放大（见派发纪律） |

## 派发纪律

- **禁止嵌套派发**：不要调用 acp_delegate / trellis_subagent 再派子代理，全部工作由你自己完成。
- **不 git commit**（主会话统一提交）。
- 任何 `./gradlew` 一律 `nohup … > /tmp/st5-*.log 2>&1 &` 后台 + 轮询（`grep -E "BUILD (SUCCESSFUL|FAILED)"`），**轮询上限 15 分钟**再判卡死（并行子任务可能持 Gradle 锁）。
- 不动 `llms.txt` / README / CHANGELOG / journal / 他人目录（`non-ui-icons`、`non-ui/.../internal/`、`non-ui/.../theme/`、`non-ui-tokens`）。本任务只写 `non-ui/src/{main,test}/kotlin/com/non/ui/{utils,chat}/` 下的新文件。
