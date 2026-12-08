# 高难度件精读：行为契约 + Compose 重建要点（non-ui-kit-react → non-ui-kit-android）

> 调研对象：`/home/non/Projects/non-ui-kit-react`（只读，未做任何修改）。
> 每个组件都精读了 `.tsx` 源码 + 同目录 `.test.tsx`；**行为契约以测试为权威来源**。
> 路径约定：`file:line` 相对蓝本仓库根（如 `src/components/ui/DatePicker.tsx:29`）；行号来自本次逐文件精读 + grep 校准。
> 测试计数口径：`grep -c "  it(" <test 文件>`。
> 配套阅读：`react-blueprint-inventory.md` §2（难度分布）与 §3（跨组件约定）。

## 0. 结论摘要

1. 9 件中「算法/逻辑可直接平移」占大头：`utils/date.ts`（12 函数）、`utils/diff.ts`（LCS）、`chat/streamReducer.ts`（纯 reducer）、MoneyInput 的 Decimal 归一化——这 4 块的行为契约由 **72 条**纯函数/组件测试锁定，Kotlin 平移后可 1:1 回放（date.test 32 条 + diff.test 6 条 + Money/Quantity.test 8 条 + streamReducer.test 20 条 + 日期组件测试 25 条）。
2. 真正依赖浏览器/DOM 特性、需要在 Compose 换思路的只有 3 处：ChatComposer 的 `field-sizing: content` 自适应高度与 `isComposing` 判断（ChatComposer.tsx:81,145）、SplitPane 的 pointer capture 拖拽（SplitPane.tsx:75-90）、useStickToBottom 的 scroll 几何判定（useStickToBottom.ts:31-40）。
3. Select/MultiSelect 的双路径（默认 Radix 原生 / `searchable` 自研）在 Compose 应合并为单一路径：searchable 分支的自研 listbox（`select-search.tsx` 全文 145 行）就是完整行为规格；M3 弹层组件与 Radix 同病——不支持弹层内嵌输入框，必须自建 Popup 弹层。
4. 「跨组件共享」在蓝本里已显式化为共享模块与同串常量：`select-search.tsx`（Select.tsx:8-15 与 MultiSelect.tsx:8-17 共用）、弹层限高三分支同构（Select.tsx:119 / MultiSelect.tsx:133 / select-search.tsx:39）、三处几乎同串的触发器类（DatePicker.tsx:29 / Select.tsx:47 / MultiSelect.tsx:50）——Compose 侧应抽成公共弹层脚手架 + 共用 Trigger 样式件。
5. 无障碍契约集中且可平移：日期格 `aria-label`+`aria-pressed`（DatePicker.tsx:127）、combobox/listbox/`aria-activedescendant`（select-search.tsx:131-132）、separator + `aria-valuenow`（SplitPane.tsx:118-123）——对应 Compose semantics 的 contentDescription / selected / stateDescription / progressBarRangeInfo。
6. 9 件全部明暗主题走语义 token、零 `dark:` 分支；Compose 重建保持「组件只收语义色」即可。唯一需要逐行翻译的样式文件是 `markdown.css`（§7）。

---

## 1. DatePicker / CalendarPanel（+ utils/date.ts）

### 公开 API（逐参数）

DatePicker（src/components/ui/DatePicker.tsx:7-27）：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string | 必填 | 纯受控 | `'yyyy-MM-dd'` 或 `''`（未选） |
| `onChange` | (v: string) => void | 必填 | — | 选定/清除时回传（DatePicker.tsx:216,222） |
| `placeholder` | string | `'选择日期'` | — | 空值时触发器文案（:11） |
| `disabled` | boolean | false | — | 触发器禁用、不可开弹层（:12） |
| `id` | string | — | — | 落触发器 button（label htmlFor / E2E 依赖，:13） |
| `className` | string | — | — | 只追加布局类（:17） |
| `clearable` | boolean | true | — | 面板内「清除」按钮开关（:19） |
| `max` | string | — | — | `'yyyy-MM-dd'`，之后日期格禁用（:21） |
| `min` | string | — | — | `'yyyy-MM-dd'`，之前日期格禁用（:23） |
| `'aria-label'` | string | — | — | 触发器可访问名（:25） |

CalendarPanel（DatePicker.tsx:41-56，导出件，DateTimePicker 复用）：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string | 必填 | 受控 | 当前选中 `'yyyy-MM-dd'` 或 `''` |
| `onPick` | (v: string) => void | 必填 | — | 点选某日；是否关弹层由外层决定（:48） |
| `onClear` | () => void | — | — | 提供则渲染「清除」按钮（:51） |
| `showToday` | boolean | true | — | 「今天」快捷按钮（:53） |
| `initialMonth` | {y, m} | — | 非受控初始值 | 弹层打开时初始展示月；缺省=选中值所在月，无值=当月（:55） |
| `max` / `min` | string | — | — | 同 DatePicker |

导出常量：`PICKER_TRIGGER_CLASS`（DatePicker.tsx:29，与 Input/Select 同款类串）、`WEEKDAY_LABELS = ['一','二','三','四','五','六','日']`（:39，周一起始）。

### 行为契约（DatePicker.test.tsx，17 条）

- 回显：value 显示在触发器，空值显示 placeholder — DatePicker.test.tsx:13
- 点选日期回调 `'yyyy-MM-dd'` 并收起弹层；初始展示月=选中值所在月（2026-08-19 → 表头「2026年8月」，8/1 周六落首行第 6 列）— :20
- 翻月：「上个月」切换表头，且可选中上月日期 — :32
- 跨年翻月：12 月「下个月」→ 次年 1 月 — :42
- 「今天」快捷按钮回调本地时区今天 `todayInput()` — :52
- 有值且 clearable：清除回调 `''` 并收起 — :60
- clearable=false：不渲染清除按钮 — :69
- 边界：max 之后禁用、max 当日可选（ISO 串字典序）— :75
- 「今天」同样受 max 约束（max 早于今天禁用 / 晚于今天可用）— :83
- 边界：min 之前禁用、min 当日可选 — :93
- min+max 并存：仅区间内可选 — :102
- 「今天」同样受 min 约束 — :113
- min 早于展示月：**可翻到 min 之前的月份但日期格仍禁用**（翻月导航不受 min/max 限制）— :123
- 禁用态：disabled 触发器不可打开弹层 — :131
- 无障碍：id 落触发器 — :139；aria-label 透传 — :144
- className 追加且不丢基础类 — :149

无障碍细节（源码）：日期格 `aria-label="${y}年${m}月${d}日"` + `aria-pressed={selected}`（DatePicker.tsx:127）；星期表头 `aria-hidden`（:107）；弹层 `aria-label="选择日期"`（:206）；禁用格 `disabled:opacity-40`（:125）。明暗主题全语义 token（触发器/面板/选中/今日描边）。

### 关键实现细节

- **月历矩阵** `buildMonthMatrix(y, m)`：首格列号 `(new Date(y, m-1, 1).getDay() + 6) % 7`（周一=0）；`new Date(y, m-1, 1+dayOffset)` 让 JS Date 自动进退位补前后月；`inMonth = dayOffset ∈ [0, dim)`；输出 5~6 行 × 7 格 — date.ts:65-85。
- **视图月内部状态**：`useState(() => initialMonth ?? defaultViewMonth(value))`（DatePicker.tsx:77）——React 弹层每次打开是重新挂载所以无需重置；Compose 弹层若常驻需 keyed remember / rememberSaveable。
- **min/max 是 ISO 字符串字典序比较**（DatePicker.tsx:120-121）——依赖 `'yyyy-MM-dd'` 定宽形状，Kotlin 可原样保留。
- 选中即收起、清除即收起由 DatePicker 包装层实现（DatePicker.tsx:216-224）；CalendarPanel 本身不管弹层开关。
- 今天/上下月边界计算全部复用 date.ts 纯函数（DatePicker.tsx:82-86）。

### utils/date.ts 全部导出（Kotlin 平移签名依据）

| 导出 | 签名 | 语义 | 测试数（锚点） |
|---|---|---|---|
| `YearMonthDay` | interface { y, m, d }（m 1 基） | 日期三元组 | — |
| `pad2` | (n: number) => string | 两位补零 | — |
| `toDateInput` | (y, m, d) => string | → `'yyyy-MM-dd'` | 2 — date.test.ts:13,17 |
| `daysInMonth` | (y, m) => number | 某月天数，含闰年（整百年须被 400 整除） | 2 — :22,26 |
| `parseDateInput` | (str) => YearMonthDay \| null | 严格解析 4-2-2 定宽，日超当月天数→null | 3 — :32,37,42 |
| `todayInput` | () => string | 本地时区今天（区别于 toISOString） | 1 — :50 |
| `MonthCell` | interface extends YearMonthDay + inMonth | 月历格；false=前后月补位 | — |
| `buildMonthMatrix` | (y, m) => MonthCell[][] | 周一起始月历矩阵 | 3 — :59,69,79 |
| `DateTimeParts` | interface { date, time } | 日期 + `'HH:mm'` | — |
| `parseDateTimeInput` | (str) => DateTimeParts \| null | 严格解析 `'yyyy-MM-ddTHH:mm'`，时 0-23 分 0-59 | 2 — :76,82 |
| `toMinutePrecision` | (str) => string | 截前 16 位（后端带秒→分钟精度） | 2 — :87,90 |
| `addDaysInput` | (date, days) => string | 加 N 天（负回退、月/年进位；也接受带时刻形状，只动日期部分） | 5 — :97,101,106,109,113 |
| `startOfWeekInput` | (date) => string | 所在周周一（周一起始） | 5 — :119,122,125,128,131 |
| `addMinutes` | (str, minutes) => string | 加 N 分钟（跨天/跨月进位、负回退） | 5 — :138,141,144,147,150 |
| `presetRange` | (days) => { from, to } | 近 N 天含今天的筛选区间 | 2 — :160,165 |

合计 32 条 it（date.test.ts）。注意：后 5 个函数（toMinutePrecision 起）入参**宽松**——非法输入原样返回（date.ts:112-115 注释），这是契约不是 bug。

### Compose 重建要点

- 基座：**不建议** Material3 DatePickerDialog（交互模型不同：M3 走年月轮盘+日期选择器语义，蓝本是 6×7 定制月历+今天/清除快捷行）。建议自建：`CalendarPanel` = 纯 Composable（7 列网格），`DatePicker` = Trigger 按钮 + Popup 弹层（置信度：高）。
- 状态：`value` 纯受控（Compose 天然）；展示月是唯一内部状态 → 弹层内容 `key(value 打开次数)` 或 `rememberSaveable`，打开时初始化为选中值所在月（置信度：高）。
- 难点：无 DOM 特性依赖。纯函数平移到 Kotlin（date.ts → `LocalDate` 或手写同形函数；建议手写同形保持「非法输入原样返回」契约，`java.time.LocalDate.parse` 的异常语义与蓝本 null 语义需适配层）。
- 测试：32 条 date 纯函数测试 + 17 条组件契约几乎全部可在 Robolectric 语义树断言（`onNodeWithText("2026年8月20日").performClick()`、`onNode(hasClickAction())`+禁用断言）；今天相关用例需注入时钟或按当天日期动态断言（蓝本测试同做法，DatePicker.test.tsx:52 用 todayInput()）。无 instrumented 需求（置信度：高）。

---

## 2. DateTimePicker

### 公开 API（逐参数）

src/components/ui/DateTimePicker.tsx:8-22：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string | 必填 | 纯受控 | `'yyyy-MM-ddTHH:mm'` 或 `''`（未选） |
| `onChange` | (v: string) => void | 必填 | — | 汇总后回传 |
| `placeholder` | string | `'选择日期时间'` | — | 空值触发器文案 |
| `disabled` | boolean | false | — | 触发器禁用 |
| `id` | string | — | — | 落触发器（label htmlFor 依赖） |
| `className` | string | — | — | 只追加布局类 |
| `'aria-label'` | string | — | — | 触发器可访问名 |

注意：**没有 min/max/clearable**（与 DatePicker 不同）。内部件 `TimeField`（DateTimePicker.tsx:30-87）不导出。

### 行为契约（DateTimePicker.test.tsx，8 条）

- 回显：`T` 渲染为空格（`2026-08-19T14:30` → 「2026-08-19 14:30」），空值显示 placeholder — DateTimePicker.test.tsx:28
- **选日期保留已有时段**（14:30 → 2026-08-20 14:30），且弹层**不自动收起**（还需校对时间）— :37
- 空值起步：时间行显示 `09:00` 占位（placeholder '09'/'00'，实值为空），选日期默认 09:00 并转实值 — :48
- 键盘/边界：只改时间失焦提交，含补零与 clamp（'9'→09、'99'→23 时、'5'→05 分）— :64
- 清空时间=放弃编辑：还原原值不触发 onChange — :83
- 边界：尚无日期时改时间**不触发 onChange**（先记草稿），选日期后带草稿时段汇总（`{today}T08:00`）— :93
- 禁用态：disabled 触发器不可打开弹层 — :106
- id 落触发器 — :114

### 关键实现细节

- 缺省时段常量 `DEFAULT_TIME = '09:00'`（DateTimePicker.tsx:24）。
- **TimeField 两态机**：受控回显 `value`（两位串），`onChange` 只留数字且最多 2 位（`replace(/\D/g,'').slice(0,2)`，:68）；`commit`（失焦/Enter）时：空→还原放弃；否则 `clamp(round(Number(text)), 0, max)` 补零提交（:50-59）；Enter preventDefault 防面板在 form 内触发隐式提交（:71-75）。
- **汇总规则**：`shownTime = timeDraft ?? parsed?.time ?? DEFAULT_TIME`（:108）——timeDraft 是「时间行已被用户提交」的标记（null=未触碰）；`commitTime` 仅在已有日期时 onChange(`${datePart}T${t}`)（:111-113）；父级清值时撤销草稿（`value==='' → setTimeDraft(null)`，:102-104）。
- 汇总顺序敏感：时间草稿先于日期选择提交 → 组合值以「已选日期+最新草稿时段」为准。

### Compose 重建要点

- 基座：CalendarPanel 复用（§1）+ 底部时间行；Trigger 样式与 DatePicker 共用（蓝本即如此，DateTimePicker.tsx:5 引 PICKER_TRIGGER_CLASS）。（置信度：高）
- 状态：`value` 纯受控；`timeDraft: String?` 是内部状态，需 `rememberSaveable`；TimeField 的回显文本用 `value` 直接驱动（Compose 无需 useEffect 同步技巧）。
- 难点：失焦提交 → `Modifier.onFocusChanged { if (!it.isFocused) commit() }`；Enter 提交 → `KeyboardActions { onDone = { commit() } }` 或 onKeyEvent；数字过滤在 `onValueChange` 里做（保留数字、截 2 位）。**IME 陷阱**：过滤必须跳过 composing 区间（`TextFieldValue.composition != null` 时不改写），否则中文输入法/联想会把输入打断（置信度：中——需实测输入法行为）。
- 测试：clamp/补零/汇总规则可 Robolectric 断言（onNodeWithContentDescription("小时") + performTextReplacement + performClick 触发失焦）；IME composing 行为 Robolectric 模拟不可靠 → instrumented（置信度：高）。

---

## 3. MoneyInput / QuantityInput

### 公开 API（逐参数）

MoneyInput（src/components/ui/MoneyInput.tsx:5-20）：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string | 必填 | 纯受控 | 格式化后的字符串（如 `'12.50'`） |
| `onChange` | (v: string) => void | 必填 | — | **归一化后**的值回调（失焦/回车触发） |
| `precision` | number | 2 | — | 小数位（金额 2 / 计量 4） |
| `disabled` | boolean | false | — | — |
| `id` | string | — | — | 落 input |
| `placeholder` | string | `'0.00'` | — | — |
| `allowNegative` | boolean | false | — | false 时输入中负号被过滤 |
| `className` | string | — | — | 只追加布局类 |
| ref | forwardRef<HTMLInputElement> | — | — | DOM 句柄（Compose 无对应物） |

QuantityInput（QuantityInput.tsx:4-17）：MoneyInput 的**预设包装**（无新逻辑）：`precision=4`（:24）、`placeholder='0.0000'`（:27）、`allowNegative=false`（:38 硬编码）。

### 行为契约（MoneyInput.test.tsx 6 条 + QuantityInput.test.tsx 2 条）

- 失焦按 precision 归一化：`'12.5'` → `'12.50'`（Decimal 非浮点）— MoneyInput.test.tsx:6
- precision=4：`'3.1'` → `'3.1000'` — :16
- 键盘：回车提交同样触发归一化 `'7'` → `'7.00'` — :26
- 输入中过滤非法字符：`'1a2.3.4'` → `'12.34'`（字母剔除、多余小数点剔除）— :36
- 默认过滤负号 `'-5'`→`'5'`；allowNegative 放行 `'-5'` — :44
- 边界：空输入失焦回写空串（不是 '0.00'）— :57
- QuantityInput 预设：默认 4 位小数、占位 `0.0000`、禁负数（'-2.5'→'2.5'→'2.5000'）— QuantityInput.test.tsx:6；precision 覆盖生效 — :18

明暗主题：样式全走 Input 语义 token（MoneyInput.tsx:36 注释）。无障碍：inputMode="decimal"（:75）。

### 关键实现细节

- **sanitize**（MoneyInput.tsx:22-33）：先剔除非 `[\d.-]`；`allowNegative=false` 时剔负号；只保留第一个 `.`（后续点删除）。
- **聚焦草稿两态**：`editing` + `draft` 内部状态（:51-52）；`onFocus` 把 value 拷进 draft（:79-82）；`onChange` 对 draft 做 sanitize（:83）；显示 `editing ? draft : value`（:76）。
- **commit**（:54-69）：draft.trim()==='' → onChange('')；否则 `new Decimal(draft).toFixed(precision)`；Decimal 异常（非法输入）→ **保留原值不动**（catch 不回调）。`.toFixed` 舍入方向 = decimal.js 默认 ROUND_HALF_UP。
- 归一化只在失焦/回车发生——输入过程中 value 不变、onChange 不触发。

### Compose 重建要点

- 基座：`BasicTextField`（或套 Input 样式壳）；Decimal → `java.math.BigDecimal`（置信度：高）。
- 状态：`value` 纯受控；`editing`/`draft` 内部状态需 `remember`（不必 saveable——聚焦态不会跨进程存活，且 value 是 source of truth）。
- 难点：①过滤时机同 §2 IME 陷阱（composing 跳过）；②`Decimal.toFixed` → `BigDecimal.setScale(precision, RoundingMode.HALF_UP).toPlainString()`；③非法输入「保留原值」= commit 时 try/catch NumberFormatException 不回调；④受控 TextField 的「显示 value / 编辑 draft」两态直接用 `if (isFocused) draft else value`。
- 测试：6+2 条契约全部可 Robolectric 断言（performTextReplacement + performClick 切焦点）；舍入方向（0.005 类用例）蓝本未测，Kotlin 平移时补一条锁定 HALF_UP（置信度：高）。

---

## 4. SplitPane

### 公开 API（逐参数）

src/components/ui/SplitPane.tsx:9-29：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `left` / `right` | ReactNode | 必填 | — | 左/右内容 |
| `defaultRatio` | number | 0.5 | 非受控初始 | 初始比例（0–1，写入时即钳制，:56） |
| `ratio` | number | — | 受控（传了即受控，:58） | 当前比例（0–1） |
| `minRatio` | number | 0.25 | — | 最小比例（:46） |
| `maxRatio` | number | 0.75 | — | 最大比例（:47） |
| `onRatioChange` | (ratio: number) => void | — | — | 拖拽/键盘调整都回调（:61-65） |
| `separatorLabel` | string | `'调整分栏宽度'` | — | 分隔条 aria-label |
| `leftClassName` / `rightClassName` | string | — | — | 左右面板布局类 |
| `className` + `...rest` | HTMLAttributes | — | — | 容器类与透传属性（onChange 被剔除，:9） |

**受控/非受控并存**（蓝本 §3.3 模式）：`controlled = ratio !== undefined`（SplitPane.tsx:58）；非受控走 `innerRatio`；`commit` 先钳制再分发（:61-65）。

### 行为契约（SplitPane.test.tsx，6 条）

- 默认 50/50；分隔条 `aria-orientation="vertical"`、`aria-valuenow="50"`；左面板 `width: 50%` — SplitPane.test.tsx:10
- 边界：defaultRatio 越界被钳制（0.9 → aria-valuenow 75，maxRatio=0.75）— :18
- 自定义 separatorLabel 生效 — :23
- 键盘：`→`/`←` 步进 2%（0.5→0.52→0.5）、`Home`→minRatio、`End`→maxRatio，均回调 — :30
- 受控 ratio 覆盖内部状态（ratio=0.3 → aria-valuenow 30）— :49
- 指针拖拽：pointerdown 捕获后 pointermove 按容器宽换算（clientX 700 / 宽 1000 → 0.7），pointerup 释放 — :56

无障碍细节：分隔条 `role="separator"` + tabIndex=0（SplitPane.tsx:118-124）、`aria-valuemin/max/now` 取整数百分比（:121-123）、`touch-none` 防移动端滚动劫持（:131）；拖拽中 `select-none` 防选中文本（:132）。

### 关键实现细节

- **ratio 钳制**：`clamp(value, min, max)`（SplitPane.tsx:31-33）；入口钳制两处——初始值（:56）与每次 commit（:62）。
- **指针换算**：`ratio = (clientX - rect.left) / rect.width`（:67-73），rect.width≤0 防除零（:71）。
- **pointer capture**：pointerdown 时 `setPointerCapture(pointerId)` + setDragging(true)（:75-80）；move 只在 dragging 时更新（:81-84）；up/cancel 释放并置 false（:86-90）。capture 保证移出分隔条仍持续收 move 事件。
- 键盘常量 `step = 0.02`（:93）。
- 布局：flex，左面板 `width: ${ratio*100}%` + 右面板 flex-1（:136-147），分隔条 6px 宽。

### Compose 重建要点

- 基座：**自建**（M3 无分栏拖拽件）。Row + 左面板 `Modifier.weight(ratio)`（weight 参数动态可变）或固定宽度；分隔条 Composable 处理拖拽（置信度：高）。
- 状态：建议**纯受控** `ratio: Float` + `onRatioChange`（蓝本双模式在 Compose 简化，蓝本内部也只多一层 innerRatio——`rememberSaveable` 可兜非受控需求）。
- 难点：① pointer capture → Compose `awaitEachGesture` / `detectDragGestures` 自带「按下即接管后续事件」语义，等价 capture（需注意 `Modifier.pointerInput` 里的坐标换算用 `size.width` 与蓝本 rect.width 同义）；② 键盘调整 → 分隔条 `focusable()` + `onKeyEvent`（ArrowLeft/Right/Home/End，步进 0.02 钳制逻辑原样平移）；③ `touch-none` → Compose 拖拽手势天然消费触摸事件，无需显式处理；④ aria-valuemin/max/now → `semantics { stateDescription / progressBarRangeInfo }` 或自定义 `semanticsProperties`（置信度：中——separator 的语义角色 Compose 无内建，用 `Role.` 无对应值，需 contentDescription + stateDescription 组合）。
- 测试：键盘契约 4 条（步进/边界/受控覆盖）可 Robolectric 语义树断言（onNode(isFocused) + performKeyEvent）；**拖拽换算契约需要注入坐标**——Compose 测试的 performTouchInput 可模拟 down/moveTo/up，Robolectric 下可跑但坐标换算依赖布局实测尺寸，建议 instrumented 验证（置信度：中）。

---

## 5. DiffView + diffLines（utils/diff.ts）

### utils/diff.ts 全部导出

| 导出 | 签名 | 语义 | 测试数（锚点） |
|---|---|---|---|
| `DiffLine` | interface { type: 'ctx'\|'del'\|'add'; text: string } | 单行 diff 记录 | — |
| `DiffResult` | interface { lines: DiffLine[]; added: number; removed: number } | 行序列 + 增删计数 | — |
| `diffLines` | (a: string, b: string) => DiffResult | 行级 LCS diff：先裁公共前后缀，再对中段 Int32Array DP 回溯；del 排 add 前；按 `\n` 切分、空串=0 行 | 6 — diff.test.ts:5,12,22,31,42,47 |

### 行为契约（diff.test.ts 6 条 + DiffView.test.tsx 4 条）

算法（diff.test.ts）：
- 完全相同：全部 ctx、added=removed=0 — diff.test.ts:5
- 纯新增：公共前缀后追加 add 行 — :12
- 纯删除：del 行在前 — :22
- **替换：del 排在 add 之前**（`a\nold` → `a\nnew` 输出 ctx/del/add 顺序）— :31
- 公共前后缀裁剪：中段单次变化只标记一对 del/add（`head\nx\nmid\ntail` vs `head\ny\nmid\ntail` → type 序列 [ctx,del,add,ctx,ctx]）— :42
- 空串视为 0 行（''→'a\nb' 全 add；'a\nb'→'' 全 del；''→'' 空）— :47

渲染（DiffView.test.tsx）：
- 按行渲染并带语义色类（del=`bg-danger-soft text-danger`、add=`bg-success-soft text-success`、ctx=`text-fg-muted`）— DiffView.test.tsx:7
- 边界：超 maxLines 截断 + 提示行「仅显示前 3 行，另有 7 行未显示」— :17
- 空文本行渲染为 `\u00A0` 占位（保持行高）— :25
- className 追加不丢基础类 — :30

### 关键实现细节

- **前后缀裁剪**（diff.ts:20-34）：prefix/suffix 双指针逐行比对；suffix 上限 `min(aLen-prefix, bLen-prefix)` 防重叠。
- **LCS DP**（diff.ts:50-62）：`(rows+1) × (cols+1)` Int32Array（width=cols+1），**倒序填表**（i from rows-1, j from cols-1）——dp[i][j] = 相等 ? dp[i+1][j+1]+1 : max(dp[i+1][j], dp[i][j+1])。
- **回溯**（diff.ts:63-77）：相等→ctx；`dp[i+1][j] >= dp[i][j+1]` → del（i++）；否则 add（j++）——这个 `>=` 偏向是 **del 在 add 前**的来源；尾部残余分别补 del/add。
- **渲染**（DiffView.tsx:32-50）：`shown = rows.slice(0, maxLines)`（MAX_RENDER_LINES=300，:4）；标记列 `−`/`+`/空格（ROW_MARKS :12-16）等宽排布、`whitespace-pre-wrap break-all` 长行换行；hidden>0 时提示行（:46-49）。
- 算法复杂度 O(n×m) 内存同阶——超大 diff 靠 maxLines 折叠渲染兜底，算法本身无分块。

### Compose 重建要点

- 基座：diffLines **纯算法 1:1 平移 Kotlin**（Int32Array → IntArray，回溯偏向 `>=` 必须原样保留才能锁死 del-before-add 契约）；渲染 = Column/LazyColumn + 语义色行（ROW_CLASSES 三态查表 → Kotlin map，置信度：高）。
- 状态：纯展示（rows 外部算好传入）；maxLines 截断逻辑 3 行。
- 难点：无 DOM 特性；`\u00A0` 占位 → Compose 空行给 `minHeight` 或单空格。长行 `break-all` → Compose 默认按任意字符断行（CJK 与西文都可断），`softWrap = true` 即可。
- 测试：diff 6 条纯算法测试直接回放 Kotlin 单元测试（无需 Robolectric）；渲染 4 条中色类契约 → 语义色参数断言、截断提示 → onNodeWithText("仅显示前 3 行…")，全部 Robolectric 可断言（置信度：高）。

---

## 6. ChatComposer

### 公开 API（逐参数）

src/components/ui/ChatComposer.tsx:14-35：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string | 必填 | 纯受控 | 文本（组件不持有文本，ChatComposer.tsx:117 注释） |
| `onValueChange` | (v: string) => void | 必填 | — | 输入变化回调（:161→166） |
| `onSubmit` | (text: string) => void | 必填 | — | Enter/点击发送；收到 trim 后文本，空串不触发（:24） |
| `busy` | boolean | false | — | 显示「停止」替代「发送」；**不拦截 Enter**（:25） |
| `onStop` | () => void | — | — | busy 时点击停止（:27） |
| `disabled` | boolean | false | — | 整体禁用；Enter 不触发（:28） |
| `placeholder` | string | — | — | — |
| `minRows` | number | 2 | — | 最少显示行数（也是 textarea rows，:31） |
| `maxRows` | number | 5 | — | 最多显示行数，超出内部滚动（:33） |
| `hint` | ReactNode | — | — | 输入框下方提示行（:35） |
| `textareaProps` | TextareaHTMLAttributes | — | — | 透传原生 textarea（aria-label/id/autoFocus）；value/onChange/onKeyDown 由组件接管（:37） |
| `labels` | Partial<{send, stop}> | — | — | 按钮文案覆盖，默认「发送/停止」（:38-44, DEFAULT_LABELS :38） |

### 行为契约（ChatComposer.test.tsx，19 条）

- 键盘：Enter 提交 trim 后文本（'  hello  ' → onSubmit('hello')）— ChatComposer.test.tsx:23
- 点击发送同样提交 trim 后文本 — :30
- Shift+Enter 换行不提交 — :36
- **IME：isComposing 时 Enter 不提交** — :42
- 边界：空白串不提交且发送按钮禁用 — :48
- busy：Enter **仍触发提交**（排队/命令语义归消费方），按钮变「停止」且可点 — :55
- busy 时点击「停止」调 onStop — :63
- 无障碍/文案：labels 覆盖（'Send'/'Stop'）；按钮 icon-only，aria-label 提供名称、无文字节点 — :71
- hint 渲染在输入框下方 — :83
- 禁用态：disabled 透传 textarea 与按钮，Enter 不触发 — :88
- textareaProps 透传 aria-label/id/autoFocus（autoFocus 真实生效）— :96
- textareaProps.className 与内置布局类合并 — :103
- 默认 rows=2（minRows 默认）— :110
- 换档：minRows=3/maxRows=7 → rows=3 且 min-h-[110px]/max-h-[190px] — :115
- 边界：越界行数走内联 style（minRows=20 → minHeight 450px，类名表只到 12 档）— :123
- 结构契约：发送按钮与 textarea 同容器；按钮 absolute 右下（bottom-2 right-2 rounded-full）、内含 aria-hidden 图标 — :130
- busy 停止按钮：icon-only、内含实心方块（rect）、无文字 — :142
- 组件不设默认 aria-label（由消费方经 textareaProps 提供）— :151
- 受控：输入变化调用 onValueChange('next') — :156

### 关键实现细节

- **行高公式**：`px = 20n + 50`（ROW_PX=20 + CHROME_PX=50，ChatComposer.tsx:44-45；chrome = pt 8 + pb 40 + border 2）。minRows/maxRows ∈ [1,12] 查 MIN_H/MAX_H 类串表（:48-77，字面量供 Tailwind 扫描）；越界（如 20 行）走内联 style `450px`（:168-169）。minRows/maxRows 各自独立判表（:151-152）。
- **自适应高度**：CSS `field-sizing: content`（TEXTAREA_LAYOUT，:81）——Chromium 123+ 特性，textarea 随内容伸缩；rows 属性给初始高度，min/max-h 钳制，超出滚动（resize-none）。
- **提交守卫**：`key !== 'Enter' || shiftKey || nativeEvent.isComposing` 直接 return（:144-147）；Enter preventDefault 后 `if (disabled) return` 再 submit（:148-149）；submit = `value.trim()` 非空才 onSubmit（:139-141）。
- **按钮状态机**：`aria-label = busy ? stop : send`（:107）；`disabled = busy ? false : (disabled || value.trim()==='')`（:108）——busy 时停止按钮永不因 disabled/value 禁用。busy 时不拦截 Enter（:143-147 无 busy 分支）。
- 布局：relative 容器内 absolute 右下圆钮（size-8，bottom-2 right-2，:88-99）+ textarea `pb-10 pr-12` 给按钮留位（:81）。

### Compose 重建要点

- 基座：**自建**——`BasicTextField` + Box 右下角圆形 IconButton；M3 无聊天 composer 件（置信度：高）。
- 状态：value/onValueChange 纯受控；**无内部文本状态**（蓝本就是零内部状态组件）；按钮图标按 busy 派生。
- 难点（DOM → Compose 对应）：
  - `field-sizing: content` → Compose TextField 高度天然随内容增长；`minRows/maxRows` 钳制 → 用 `lineHeight × n + padding` 计算 `heightIn(min=…, max=…)`，公式直接平移（Compose 里建议按 sp 换算：fontSize 13sp(lineHeight 20px≈2.5sp 行距视主题) 或干脆用 `TextField` 自测行高；**需实测校准 CHROME 等效值**——蓝本 chrome=50px 含按钮区 padding，Compose 用 Box 内边距表达后公式变为 `行高×n + 垂直 padding + 边框`）（置信度：中，公式思路确定、常量需实测）。
  - IME composition → `TextFieldValue` 的 `composition != null` 区间：Enter 提交守卫改为 `onKeyEvent { if (it.key == Key.Enter && it.type == KeyUp && !isComposing) … }`；**关键**：中文输入法下 Enter 是「确认候选」不是「提交」，`isComposing` 判断在 Compose 的对应物是检查 composition 范围非空。另外建议同时监听 IME action（`ImeAction.Send`）双保险（置信度：中——IME 行为因输入法而异，需 instrumented 实测）。
  - `rows`/autoFocus → Compose `FocusRequester` + `LaunchedEffect { requestFocus() }`。
  - `textareaProps` 透传 → Compose 无 props 透传惯用法，改为提取常用参数（contentDescription/id 用 testTag）。
- 测试：19 条中键盘/按钮/busy/labels/hint/disabled/受控契约可 Robolectric 语义树断言（onNodeWithText + performImeAction / performKeyEvent）；**IME composing 不提交与自适应高度两处需 instrumented**（Robolectric 不模拟真实输入法）（置信度：高）。

---

## 7. Markdown

> 渲染栈已定 Markwon，本节只提炼「排版用了哪些 token / 哪些 GFM 元素」与组件级契约；不展开 Markwon 方案对比（那是 design 阶段的事）。

### 公开 API（逐参数）

src/components/ui/Markdown.tsx:7-14：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `content` | string | 必填 | — | Markdown 源文本（GFM 子集：表格/任务列表/删除线/自动链接，:8） |
| `streaming` | boolean | false | — | 末尾渲染闪烁光标（aria-hidden，:11） |
| `className` | string | — | — | 只追加布局类 |

### 行为契约（Markdown.test.tsx，8 条）

- GFM 表格渲染（2 列 th/td 各 2）— Markdown.test.tsx:16
- GFM 任务列表：checkbox 渲染且 disabled（勾选态 [x] → checked、[ ] → 未勾选）——**展示件不可交互** — :24
- 代码块高亮：`pre code` 带 `hljs` + `language-js` 类、内有 `.hljs-keyword` span — :33
- 边界：无语言标注的代码块不高亮（rehype-highlight detect=false）— :40
- streaming=true：末尾渲染 `.streaming-cursor`（aria-hidden，是容器最后一个子节点）— :45
- streaming 缺省：无光标 — :52
- className 只追加布局类 — :57
- 性能：memo——同 props 重渲染不重解析（rehype-highlight 只在 content 变化时调用）— :62

### 排版 token 提炼（markdown.css 全文精读）

**引用的语义 token（7 个）**：`--border`（blockquote 左边条 :66、表格边框 :82、hr :127、滚动条 track 透明 :186）、`--fg-muted`（blockquote 文色 :67）、`--surface-hover`（blockquote 底 :68）、`--sidebar`（表头底 :88）、`--accent-soft`（行内 code 底 :100）、`--accent`（行内 code 字色 :101、链接 :120、任务列表 checkbox accent :146、流式光标 :157）、`--code-bg`/`--code-fg`（代码块固定暗底/字色 :108-109，明暗同值）、`--border-strong`（滚动条 thumb :178）、`--fg-subtle`（thumb hover :183）。

**GFM 元素覆盖**：表格（block 化 + 横滚 :76-95）、任务列表（`.contains-task-list` 去符号 + `.task-list-item` flex 对齐 + checkbox `accent-color` :133-148）、行内 code（accent-soft 底 + accent 字，圆角 0.375rem :97-102）、代码块（code-bg 暗底 + 横滚 :104-113）、引用（左边条 3px + surface-hover 底 + 圆角 :63-70）、链接（accent 下划线 underline-offset 2px :117-121）、hr（:125-128）。

**排版基线**：正文 `0.875rem / line-height 1.7`（:12-13）；标题 h1-h4 `font-weight 600`、字号 1.25/1.125/1rem（:22-39）；首尾元素去 margin（:16-21）；流式光标 0.45rem×1rem 圆角块 + `cursor-blink 1s steps(2,start)` 闪烁（:151-175）。

**代码高亮依赖**：highlight.js 类名体系（`.hljs-keyword` 等），主题 CSS 由消费方自引（Markdown.tsx:19 注释）；Markwon 侧对应物是语法高亮主题配置。

### Compose 重建要点

- 基座：Markwon（已定）。组件层只做三件事：content→Spannable 渲染接入 `AndroidView`/`Text(AnnotatedString)`；streaming 光标 Compose 自绘（`rememberInfiniteTransition` alpha 闪烁）；memo 语义 → Compose 重组天然跳过同参数，无需显式对应物（置信度：高）。
- 状态：零内部状态（纯展示）。
- 难点：① streaming 场景 content 高频变化——蓝本靠 memo 跳过历史消息重解析，Compose 侧同样要求「历史消息 item 的 content 参数引用稳定」，列表层用 `key` + 不可变 content；② 任务列表 checkbox 的 disabled 只读形态 Markwon 需自定义渲染；③ hljs 类名 → Markwon HighlightTheme（Prism4/highlight.js port）映射，无语言标注不高亮的契约保留（置信度：中）。
- 测试：GFM 元素「是否渲染」可在 Robolectric 断言（对 Markwon 输出的 Spannable/节点树断言）；「无语言不高亮」依赖具体高亮库行为，建议 Robolectric 单测 + instrumented 抽查各一（置信度：中）。

---


## 8. Select / MultiSelect（含 searchable）

### 公开 API（逐参数）

**Select**（src/components/ui/Select.tsx:19-37）：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `value` | string \| undefined | — | 纯受控 | `''`/undefined = 未选 → placeholder；Radix 不接受空串故内部映射 undefined（Select.tsx:88） |
| `onValueChange` | (v: string) => void | — | — | 选中回调；**`''` 一律吞掉不回调**（:93，防 Radix BubbleInput 回灌噪音，08-21 实测教训） |
| `placeholder` | string | — | — | 未选态文案（data-placeholder 切 fg-subtle） |
| `disabled` | boolean | false | — | 触发器禁用不可开弹层 |
| `width` | 'full' \| 'auto' | 'full' | — | 宽度变体查表 WIDTH_CLASS（:40-43）；禁用 className 覆盖宽度 |
| `id` | string | — | — | 落触发器（label htmlFor / E2E 依赖） |
| `'aria-label'` | string | — | — | 触发器可访问名 |
| `className` | string | — | — | 只追加布局类 |
| `children` | ReactNode | 必填 | — | SelectItem 列表 |
| `searchable` | boolean | false | — | true 切换 Popover + 自研可过滤 listbox（Radix Select 弹层不支持内嵌输入框，:70） |

SelectItem（Select.tsx:322-327）：`value: string`、`disabled?: boolean`、`children: ReactNode`、`className?: string`。

**MultiSelect**（src/components/ui/MultiSelect.tsx:24-47）：

| 参数 | 类型 | 默认值 | 受控/非受控 | 语义 |
|---|---|---|---|---|
| `options` | MultiSelectOption[]（{value, label}） | 必填 | — | 选项数据（Select 用 children，MultiSelect 用数组——API 形状不同） |
| `value` | string[] | 必填 | 纯受控 | 选中 value 列表 |
| `onValueChange` | (values: string[]) => void | 必填 | — | 勾选/取消回调（toggleValue 产新数组，:54-57） |
| `placeholder` | string | '请选择' | — | 0 选中时触发器文案 |
| `maxPreview` | number | 2 | — | 触发器最多展示名字数 |
| `overflowUnit` | string | '项' | — | 「等 N」单位（参与人场景传「人」） |
| `emptyLabel` | string | '暂无选项' | — | options 为空时弹层文案（disabled 项不可点） |
| `disabled` | boolean | false | — | 触发器禁用 |
| `id` / `'aria-label'` / `className` | — | — | — | 同 Select（className 禁 w-*：宽度固定 w-full） |
| `searchable` | boolean | false | — | true 切换 Popover + 自研可过滤 listbox（DropdownMenu 弹层不支持内嵌输入框） |

### 行为契约（Select.test.tsx 26 条 + MultiSelect.test.tsx 18 条）

**Select 默认路径（Radix Select）**：
- 触发器 role=combobox（aria-expanded），选项以 role=option 渲染于 listbox 弹层 — Select.test.tsx:23
- 受控回显：value 命中 → 触发器显示选项文案 — :36
- 未选态：value='' 显示 placeholder — :45
- 点击选项触发 onValueChange — :54
- 禁用态：触发器 disabled 不可交互 — :66
- SelectItem disabled → aria-disabled='true' — :77
- id / aria-label 落触发器 — :87,96
- 宽度变体：默认 w-full，width='auto' 换 w-auto（互斥，非叠加）— :105
- className 追加不丢基础类 — :122
- 默认不开搜索框（Radix 路径渲染不变）— :133
- Viewport 限高类串防漂移（桌面 min(288px, 可用高度) / 移动固定 288px）— :145

**Select searchable 分支**：
- 打开即出现搜索框且自动聚焦；键入即过滤（大小写不敏感子串），清空恢复全量 — :184
- 过滤无匹配：显示「无匹配选项」空态行，且**不占用 option role**（E2E getByRole('option') 契约）— :199
- 键盘：↑↓ 移动高亮（aria-activedescendant 跟随、循环），Enter 选中高亮项并关闭弹层 — :210
- ArrowUp 自末项循环、Home/End 跳首尾；高亮停在 disabled 项时 Enter 不回调不关闭 — :225
- 点击 option 触发回调并关闭；选中项 aria-selected='true' — :242
- 受控 value 切换：触发器按 value→label 查表回显，未选走 data-placeholder — :256
- 哨兵 SelectItem（'__none__' 等非空 value）按普通选项参与 — :274
- Esc 关闭后重开：搜索词已清空、选项恢复全量 — :286
- **选中关闭（程序性）后重开：搜索词同样已清空**（design D4：关闭即清空，两种关闭路径一致）— :302
- SelectItem children 非纯文本：不参与过滤、始终显示，dev 下 console.warn — :318
- 触发器契约同形：id / aria-label / width 变体 / aria-haspopup='listbox' — :335
- 禁用态：disabled 不可打开 — :357
- 弹层打开期间 body 滚动被锁（RemoveScroll），关闭恢复 — :372
- listbox 限高类串防漂移 — :385

**MultiSelect 默认路径（Radix DropdownMenu）**：
- 0 选中触发器显示「请选择」，aria-haspopup='menu' — MultiSelect.test.tsx:43
- placeholder / id / aria-label 透传 — :50
- 勾选/取消回调值数组正确；**勾选后菜单不关闭可连点**（onSelect preventDefault）— :66
- preview：0 选中 placeholder / ≤maxPreview 顿号连接（**按 options 顺序**，与 value 写入顺序无关）/ 超出「等 N 项」/ overflowUnit 自定义 — :86
- options 为空：emptyLabel disabled 项不可点 — :112
- 禁用态：无法打开菜单 — :126
- className 追加不丢基础类 — :134
- 默认无搜索框 — :140
- DropdownMenu Content 限高类串防漂移 — :264

**MultiSelect searchable 分支**：
- 搜索过滤后连续勾选：**勾选不关闭菜单、不清搜索词**（与单选相反；关闭弹层才清空）— :155
- Enter 勾选高亮项且菜单不关闭；再 Enter 取消勾选 — :172
- **Space 勾选高亮项**且不向搜索框落入空格（子串匹配无分词，Space 让给勾选）— :185
- 过滤无匹配 / options 为空空态 — :194,202
- Esc 关闭重开：搜索词清空 — :209
- 触发器契约同形 + aria-haspopup='listbox' + data-placeholder — :221
- body 滚动锁 — :243；listbox 限高防漂移 — :253

### 关键实现细节

- **共享件 select-search.tsx**（全文 145 行）：`POPOVER_SURFACE_CLASS`（:20-23，三处弹层表面单一来源）、`SEARCH_POPOVER_CLASS`（:25-28，+触发器最小宽+overflow-hidden）、`SEARCH_LISTBOX_CLASS`（:39-44，限高 min(18rem, 可用高度)+18rem fallback——变量未定义帧退回 288px 而非失效）、`SELECT_ITEM_CLASS`（:47-49，自研行手动挂 data-highlighted / data-state=checked / data-disabled 复用同一类串）、`filterByQuery`（:61-65，trim+toLowerCase 子串；searchText null=不过滤始终显示）、`useListNavigation(count)`（:72-107，↑↓ 循环/Home/End/列表变短钳制防 activedescendant 悬空/highlightRef callback ref scrollIntoView({block:'nearest'})）、`SearchRow`（:122-137，autoFocus+aria-controls+aria-activedescendant）、`NoMatchRow`（:142-144）。
- **'' 吞掉语义**（Select.tsx:92-94 与 :218-220）：两条路径一致——空串一律是回灌噪音，防御性吞掉。
- **searchable 数据提取**（Select.tsx:149-182）：`extractItemData` 用 Children.forEach 读 SelectItem props；**Fragment 不被自动展开，必须手动递归下钻**（React 19 实测，:146-147 注释）；非纯文本 children → searchText=null 兜底（始终显示 + dev warn 不 throw）；空 value 忽略。
- **单选 vs 多选 searchable 差异**：单选 Enter 选中即收起且 query 清空（Select.tsx:217-224）；多选 Enter/Space 勾选不关闭、不清 query（MultiSelect.tsx:221-227，Space 让给勾选的理由 :223-225）；多选勾选顺序=数组追加顺序，但 preview 按 options 顺序显示（MultiSelect.tsx:84-88）。
- **toggleValue**（MultiSelect.tsx:54-57）：取消=原位移除、勾选=追加保序。
- **限高三分支同构**（08-25-select-scroll-lock）：Select.tsx:119（Radix Select Viewport）、MultiSelect.tsx:133（DropdownMenu Content）、select-search.tsx:39（searchable listbox）——同一语义三个 CSS 变量名，改限高语义三处同步。
- **RemoveScroll 滚动锁**（Select.tsx:269 / MultiSelect.tsx:258）：Popover 非 modal 无内建锁，滚轮落弹层外会把 popper 顶出视口；随 Portal 挂载即锁、卸载即解。
- **移动端 sheet 形态**：所有弹层 Content 带 `data-mobile-sheet` 属性（Select.tsx:109 / MultiSelect.tsx:128 / DatePicker.tsx:205），<768px 由 tokens.css 强制贴底全宽（见 inventory §1.5）。

### Compose 重建要点

- 基座：**自建统一弹层**，两条路径合并为一条（置信度：高）。理由：M3 的 `ExposedDropdownMenuBox` / `DropdownMenu` 同样不支持弹层内嵌输入框（与 Radix 同病），searchable 分支的自研 listbox 已经是完整行为规格；非 searchable 路径的唯一差别（无搜索框、menuitemcheckbox role）在自建实现里只是「搜索行显隐 + semantics role」开关。建议单组件 `NonSelect(searchable: Boolean)` 或两个 Composable 共享一个 `NonSelectDropdown` 内部件。
- 状态：value/onValueChange（单选 string?、多选 List<String>）纯受控；内部状态 = open、query、highlightIndex——**open 需 rememberSaveable 吗？不需要**（进程重建弹层应闭合），query/index 用 remember 即可；多选 preview 计算（maxPreview/overflowUnit/按 options 顺序）是纯函数直接平移。
- 难点：
  - aria-activedescendant → Compose 无等价物；语义树用「高亮项上挂 `semantics { focused = true }` 或 selected 状态 + `focusProperties`」模拟；Robolectric 断言改为断高亮项的 stateDescription/背景色（置信度：中）。
  - highlightRef scrollIntoView({block:'nearest'}) → 高亮 index 变化时 `LazyListState.animateScrollToItem` / `bringIntoView`；注意「nearest」语义=不滚动时不动，用 `listState.layoutInfo` 判可见性再决定滚（置信度：中）。
  - RemoveScroll → Popup/Dialog 天然模态遮挡外部输入，Compose 无 body 滚动锁问题（迁移红利，置信度：高）。
  - data-mobile-sheet 小屏贴底 → Compose 按窗口宽度分支：`WindowWidthSizeClass.Compact` 时弹层用 ModalBottomSheet 形态（置信度：中，属 design 决策）。
  - keyboard：↑↓Home/End 循环导航 → 弹层获得焦点后 `onKeyEvent`；Esc 关闭 → `onPreviewKeyEvent` 拦截；Enter/Space 勾选差异按蓝本契约平移。
- 测试：26+18 条中绝大部分可 Robolectric 语义树断言（combobox/listbox/option role、aria-selected→Selected 语义、过滤后 option 数量、Esc 关闭重开清空）；「打开即聚焦搜索框」可用 onNode(hasFocus()) 断言；body 滚动锁与真实弹层定位类契约无对应物（Compose 弹层机制不同，不需要）；限高类串防漂移测试转为「maxHeight 参数断言」（置信度：高）。

---

## 9. useStickToBottom（+ isNearBottom）

### 公开 API（逐参数）

src/hooks/useStickToBottom.ts:7-25：

| 参数/API | 类型 | 默认值 | 语义 |
|---|---|---|---|
| `options.threshold` | number | 24 | 距底距离小于该值视为「在底部」（:57） |
| `options.deps` | readonly unknown[] | [] | 重新跟随的触发依赖（消息列表引用/首条 id 等；长度须恒定） |
| `api.containerRef` | RefObject&lt;TContainer\|null&gt; | — | 绑定滚动容器（泛型默认 div） |
| `api.onScroll` | (event) => void | — | 绑到容器 onScroll |
| `api.stick()` | () => void | — | 立即贴底并恢复跟随（发消息/切会话时调） |
| `api.isStuck()` | () => boolean | — | 当前是否跟随态（供「回到底部」按钮） |
| `isNearBottom`（独立导出） | (distanceToBottom: number, threshold: number) => boolean | — | 纯函数：**严格小于** threshold 才贴底（:27-29） |

### 行为契约（useStickToBottom.test.tsx，10 条）

- isNearBottom 纯函数：23<24 跟随 / 24、25 不跟随（严格小于）；自定义阈值同理 — useStickToBottom.test.tsx:32,38
- 初始处于跟随态；挂载时贴底一次（scrollTo {top:0, behavior:'smooth'}——jsdom 几何全 0）— :45
- 未传 deps：只在挂载时贴底一次，重渲染不重复 — :53
- 距底 40px 时 onScroll 暂停跟随（isStuck=false）；滚回近底恢复（=true）— :60
- 滚离后 deps 变化**不触发** scrollTo（跟随已暂停）— :72
- 跟随态下 deps 变化贴底：滚到容器自身 scrollHeight（{top:800}）— :82
- stick()：立即贴底并恢复跟随（isStuck=true + scrollTo {top:500}）— :91
- 自定义 threshold=50 参与判定（距底 30 跟随 / 60 不跟随）— :104
- 默认阈值 24 边界（23/24）经 hook 全链路验证 — :116

### 关键实现细节

- **距底公式**：`scrollHeight - scrollTop - clientHeight`（useStickToBottom.ts:31-33）；容器 null 时 0。
- **贴底方式**：`el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' })`（:39-41）——刻意不用 scrollIntoView（它只滚祖先露出元素，不改容器自身 scrollTop，:36-38 注释）。
- **状态全放 ref**：`stuckRef` 不触发重渲染（:56）；onScroll 只更新 stuckRef（:60-62）；stick 置 true + scrollTo（:64-67）。
- **deps 副作用**：`useLayoutEffect(deps)`——DOM 更新后、绘制前贴底防闪帧（:71-75）；deps 数组长度渲染间恒定是 React hook 规则（:12-14）。
- 判定时机：只在 onScroll 与 deps 变化时更新；无 ResizeObserver——容器高度变化但无滚动事件时不会自动跟随（蓝本未处理此场景）。

### Compose 重建要点

- 基座：**自建**，思路换载体：`LazyListState`（消息列表）+ 协程。没有「容器 scrollHeight/scrollTop」，改为派生几何 `layoutInfo.totalItemsCount / visibleItemsInfo`（距底 = 最后一项 bottom 与 viewport bottom 的差，或简化为「最后一个可见项 index == total-1 且 offset 贴底」）（置信度：中——「距底 px 数」在 Compose 没有一等公民 API，需从 layoutInfo 算）。
- 状态：isStuck 用 `derivedStateOf { … }` 从 scrollState 派生（Compose 推荐派生而非 ref+回调，重组自动精准）；stick() = `scope.launch { listState.animateScrollToItem(lastIndex) }`（对应 smooth scrollTo，置信度：高）。
- 难点：①「deps 变化贴底」→ 对应「items 数量变化且 isStuck 时自动滚」：用 `LaunchedEffect(items.size, isStuck)` 或监听 `listState.canScrollForward`；② layout effect 防闪帧 → Compose 重组后滚动天然在绘制前（`withFrameNanos` 时序），一般不需要特判；③ threshold 语义（严格小于）直接平移 isNearBottom 纯函数。
- 测试：isNearBottom 2 条纯函数测试直接 Kotlin 单测；hook 契约（暂停/恢复/stick/deps 变化）在 Robolectric + compose-ui-test 下可用 `performScrollToIndex` + 断言 `layoutInfo` 验证，但「距底 px」断言依赖布局实测，建议 Robolectric 打底 + instrumented 验证滚动动画（置信度：中）。

---

## 10. createChatStreamReducer（难度低，纯函数，Kotlin 平移直接依据）

### 公开 API（逐参数）

src/chat/streamReducer.ts:147-155（工厂 `createChatStreamReducer<TInput, TOutput>()` 返回三方法）：

| API | 签名 | 语义 |
|---|---|---|
| `ToolInvocation` | interface { toolCallId, toolName, input?, status: 'running'\|'done'\|'error', output?, errorText? }（:1-13） | 工具调用记录；start/end/error 靠 toolCallId 合并 |
| `ChatStreamEvent` | 判别联合 4 类（:15-46）：`delta`（conversationId/kind: 'text'\|'reasoning'/delta/assistantMessageId?）、`tool`（conversationId/toolCallId/toolName/phase: start\|end\|error/input?/output?/errorText?/assistantMessageId?）、`done`（conversationId/content/reasoning?/assistantMessageId?）、`error`（conversationId/error/assistantMessageId?） | 聊天流事件 |
| `ChatStreamState` | interface { assistantMessageId?, content, reasoning, tools, pending: {kind, delta}[] }（:48-56） | 单会话桶；pending 不参与渲染 |
| `ChatStreamMap` | Record<conversationId, ChatStreamState>（:59） | 按会话分桶 |
| `reduce(map, event)` | => 新 map | 应用一条事件；不可变，无变化返回原引用 |
| `flushDue(map, conversationIds)` | => 新 map | 把指定会话的 pending 并入 content/reasoning 并清空；消费方在 50ms 定时器里调 |
| `finalize(state, terminalEvent)` | => 新 state | done/error 终态化（取回最终 content/reasoning/tools） |

### 行为契约（streamReducer.test.ts，20 条）

**delta**：
- 未知 cid 自动建桶；增量只进 pending（content 不变）；assistantMessageId 原样存桶 — streamReducer.test.ts:24
- 同 cid 累计 pending（text/reasoning 混合保序）；原 map 与原桶不被修改（不可变）— :38
- 后续 delta 不带 assistantMessageId 时不清空已存值 — :55

**flushDue**：
- 按会话把 pending 按 kind 拼进 content/reasoning 并清空 pending — :71
- 只处理传入的会话，未列入的桶保持原引用 — :93
- pending 为空 / cid 不存在：返回**原 map 引用** — :104

**tool**：
- start 追加 running 记录，原数组不被修改 — :112
- end/error 按 toolCallId 命中合并，保留 input 等其他字段 — :128
- end/error 未命中 start：**防御追加**终态记录 — :167
- 未知 cid 返回原引用 — :195
- 携带 assistantMessageId 原样存桶，原 map 不被修改 — :207

**done**：
- finalize 顺序：flush → content 权威覆盖（done.content 替换累计值）→ reasoning 缺省保留累计 → running 工具标 error「已中断」— :223
- done 带 reasoning 时覆盖累计值 — :256
- 边界：空内容且无 tool 的终值 content=''/tools=[]（消费方据此删占位消息）— :269
- reduce 收到 done：删桶，其他会话保持原引用 — :274；未知 cid 返回原引用 — :282

**error**：
- finalize：flush 保留已流出 content（**不替换**，与 done 相反）；running 标「已中断」— :289
- reduce 删桶 — :311；未知 cid 原引用 — :319

**引用稳定性**：
- 无 pending 且无 running 时 finalize 返回原引用（error 不改内容）— :326

### 关键实现细节

- **不可变更新 + 原引用优化**：每个辅助函数「无变化返回原引用」（storeAssistantMessageId :72-78、flushPending :81-97、finalizeRunningTools :100-108）；flushDue 用 `next ??= { ...map }` 惰性拷贝（:212-219）。
- **mergeInvocation**（:110-138）：start 追加；end/error 未命中防御追加（缺 input 的终态记录）；命中则替换该下标。
- **finalize 语义差**：done 的 content 是权威值直接覆盖（streamReducer.ts:158-160）；error 保留 flushed.content（:161-162）；reasoning 两态都是「事件缺省时保留累计」。
- **reduce 的 done/error 路径**：先 finalize（供消费方取终值）再删桶（:197-200）——终值要消费方在删桶前从返回 map 拿不到（已删），**必须由消费方在 reduce 前或 reduce 内部先 finalize 取值**（蓝本消费方模式：监听 done 事件时自行 finalize；这是平移 Kotlin 时要注意的调用时序）。
- 50ms flush 调度在消费方（:143-145 注释）——reducer 不含定时器。

### Compose 重建要点

- 基座：零 UI 依赖纯函数 → Kotlin 平移，**不进 Compose 层**（置信度：高）。
- 映射：ChatStreamEvent → sealed interface（data class 每子类）；ChatStreamMap → `Map<String, ChatStreamState>`（蓝本 Record 的直接对应）；kind 'text'|'reasoning' → enum class；pending → data class PendingChunk(kind, delta)。
- 不可变契约：data class + 手写 copy 语义天然满足；「无变化返回原引用」需显式实现（Kotlin 无引用可比对收益，但测试会断言 `assertSame`——建议保留该优化，配合 `assertEquals` 语义测试，置信度：高）。
- flush 调度：协程 `Flow` + `sample(50)` 或 `Channel` + 定时 flush；「消费方持有调度」的架构约定保留。
- done/error 的「先 finalize 再删桶」时序：Kotlin 侧建议封装成 `reduce()` 返回 `(newMap, FinalizedResult?)` 或让消费方显式调 `finalize` —— 平移时写明调用时序，防丢终值（置信度：高）。
- 测试：20 条契约全部是纯 JVM 单元测试（无需 Robolectric），可直接 1:1 回放（含 assertSame 引用稳定性断言）（置信度：高）。

---

## 11. 跨组件发现：9 件共享的工具 / 约定 → Compose 公共件抽取清单

### 11.1 蓝本中已显式共享的（有直接 import 证据）

| 共享物 | 定义处 | 消费方 | 内容 |
|---|---|---|---|
| `select-search.tsx` | src/components/ui/select-search.tsx:1-145 | Select.tsx:8-15、MultiSelect.tsx:8-17 | filterByQuery、useListNavigation、SearchRow、NoMatchRow、4 个类串常量——两个 searchable 弹层的完整共享实现，防两套漂移（模块头注释 :5-9） |
| `PICKER_TRIGGER_CLASS` | DatePicker.tsx:29-37 | DatePicker、DateTimePicker（DateTimePicker.tsx:5） | 触发器视觉（与 Input/Select 同款类串） |
| `CalendarPanel` | DatePicker.tsx:69-171 | DatePicker、DateTimePicker | 月历面板本体（DateTimePicker.tsx:5 复用） |
| `WEEKDAY_LABELS` | DatePicker.tsx:39 | 月历表头（schedule 周视图复用惯例，注释明示） | 周一起始 7 标签 |
| `TRIGGER_CLASS` 同串 | Select.tsx:47-49 与 MultiSelect.tsx:50-53 | 两组件各持一份（几乎逐字相同，MultiSelect 多 disabled:cursor-not-allowed 与 w-full） | 「Input 外观 + chevron」触发器 |
| `POPOVER_SURFACE_CLASS` | select-search.tsx:20-23 | Select.tsx:110（Radix 路径）、MultiSelect.tsx:132、SEARCH_POPOVER_CLASS:26 | 弹层表面单一来源 |
| 限高三分支同构 | Select.tsx:119、MultiSelect.tsx:133、select-search.tsx:39 | — | 同一限高语义（288px/自适应）三个 CSS 变量名 |
| `SELECT_ITEM_CLASS` | select-search.tsx:47-49 | SelectItem（Select.tsx:330）、MultiSelect 两分支（:139,:290+） | option 行视觉；自研行手动挂 data-* 复用 |
| `toggleValue` | MultiSelect.tsx:54-57 | MultiSelect 两分支 | 勾选数组运算 |
| ROW_PX/CHROME_PX 公式 | ChatComposer.tsx:44-45 | MIN_H/MAX_H 表（:48-77）与内联 style 回退（:168-169） | 行数→px 高度 |

### 11.2 跨 9 件的隐性约定（inventory §3 已证，本次在 9 件中全部复验）

1. **「Input 外观触发器 + 右端图标」是 5 个组件的公共视觉**：DatePicker、DateTimePicker、Select（含 searchable）、MultiSelect——同一类串家族（DatePicker.tsx:29 / Select.tsx:47 / MultiSelect.tsx:50）；日期格 aria-label 格式「y年m月d日」也成惯例（DatePicker.tsx:127）。
2. **纯受控优先**：9 件中 8 件纯受控（SplitPane 是唯一受控/非受控并存件，SplitPane.tsx:56-58）；无组件内部持有业务真值。
3. **`''`/`undefined` 的语义约定**：Select 的空串吞掉（Select.tsx:92-94）、DatePicker/DateTimePicker 空串=未选——「空串是合法的未选值，但 Select 会吞掉回灌」这类约定要写进 Kotlin API 文档。
4. **无障碍三件套**：role + aria-label + 状态属性（combobox/listbox/option/activedescendant、separator+valuemin/max/now、aria-pressed 日期格）。
5. **弹层共用形态**：`data-mobile-sheet` 属性 + `sideOffset={4}` + `align="start"` + select-in 120ms 进入动画，在 4 个弹层组件出现（Select.tsx:108-112 / MultiSelect.tsx:127-131 / DatePicker.tsx:205-208 / DateTimePicker 同型）。
6. **labels 覆盖模式**：`DEFAULT_LABELS + { ...DEFAULT, ...labels }`（ChatComposer.tsx:38-44,139）；默认简体中文。
7. **桌面/移动分界 768px**：限高（max-md:max-h-72）与 sheet 形态同分界。

### 11.3 Compose 侧建议抽取的公共件（design 阶段输入）

| 公共件 | 承载内容 | 服务于 | 置信度 |
|---|---|---|---|
| `NonPopup`（弹层脚手架） | 定位（锚点下方/翻转）、Esc/外部点击关闭、开合状态、小屏 sheet 分支、进出场动画 | DatePicker、DateTimePicker、Select、MultiSelect（4 组件 4 个弹层） | 高 |
| `NonPickerTrigger`（触发器样式件） | Input 外观 + 右端图标 + disabled/data-placeholder 视觉 + focusable | 上述 4 组件 + 未来同形件 | 高 |
| `SearchableList`（可过滤列表核心） | filterByQuery、↑↓Home/End 循环导航 + 高亮 index 钳制、高亮行 bringIntoView、Enter/Space 语义由调用方注入 | Select/MultiSelect searchable；将来任何「搜索 + 列表选择」场景 | 高 |
| `dateUtils.kt` | date.ts 12 函数 1:1 平移（含宽松入参契约） | DatePicker/DateTimePicker + 日程类页面（presetRange/addDaysInput 等本就供页面用） | 高 |
| `diffLines.kt` | LCS 纯算法（IntArray DP + 前后缀裁剪 + del-before-add 回溯偏向） | DiffView；可单测 | 高 |
| `ChatStreamReducer.kt` | streamReducer 1:1 平移 + Flow flush 调度约定 | 聊天模块 | 高 |
| 行高/尺寸常量对 | ROW_PX/CHROME_PX 等效常量（Compose 需按主题实测校准） | ChatComposer | 中 |
| `MiniDecimal` 或 BigDecimal 封装 | sanitize + toFixed(precision, HALF_UP) 归一化 | MoneyInput/QuantityInput | 高 |

### 11.4 迁移红利（蓝本因 DOM 生的复杂度，Compose 侧消失）

1. RemoveScroll 页面滚动锁（Select.tsx:269 / MultiSelect.tsx:258）→ Compose Popup/Dialog 模态天然解决。
2. `data-mobile-sheet` 的 CSS 媒体查询 hack（tokens.css:134-155）→ 按窗口尺寸类分支选 ModalBottomSheet，无 popper 包装层劫持问题。
3. ChatComposer `field-sizing: content`（Chromium 123+ 专属）→ Compose TextField 高度自适应是基础能力。
4. 类串查表 + 无 tailwind-merge 纪律（MIN_H/MAX_H 12 档表、WIDTH_CLASS）→ Modifier 链天然有序，12 档表塌缩成一个 heightIn 公式。
5. callback ref 时序坑（select-search.tsx:98-106 注释「portal 提交晚于 effect」）→ Compose 无此问题。

### 待确认

- ChatComposer 行高公式的 Compose 等效常量（CHROME_PX=50px 的等效值）需实现期实测校准，本报告只给思路。
- IME composition 在 Compose（TextFieldValue.composition）与各输入法的实际行为差异（Enter 是否触发 KeyDown、composition 边界）需 instrumented 抽查——蓝本 isComposing 契约（ChatComposer.test.tsx:42）的 Compose 等价判断方式置信度中。
- SplitPane 的 separator 无障碍角色在 Compose semantics 无内建 Role 对应，方案（stateDescription vs progressBarRangeInfo）留给 design 阶段定。
- useStickToBottom 的「距底 px」在 LazyListState 无一等 API，layoutInfo 推导方案未验证。
- Select searchable 的 `aria-activedescendant` 在 Compose 语义树的等价表达未验证（focus vs selected 语义取舍属 design 决策）。
