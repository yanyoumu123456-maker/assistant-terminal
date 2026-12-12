package com.example.assistantkit.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * 助手指令与手填写下来的数据，存在 App 私有目录的 local_data.json。
 *
 * 台账：待办、已完成。
 * 账本：按自然月分，每个月一号零点切月，期初等于上个月的期末结转。
 */
object LocalData {

    data class TodoRec(val title: String, val sub: String, val daysLeft: Int)

    data class DoneRec(val title: String, val sub: String, val finishedAt: String)

    data class EntryRec(
        val iso: String,
        val item: String,
        val cat: String,
        val sub: String,
        val amount: Double,
        val kind: String = "expense"
    ) {
        val isIncome: Boolean get() = kind == "income"
        val month: String get() = iso.take(7)
    }

    data class Data(
        val todos: List<TodoRec> = emptyList(),
        val entries: List<EntryRec> = emptyList(),
        val done: List<DoneRec> = emptyList(),
        val baseOpening: Double = 0.0
    ) {
        val isEmpty: Boolean get() = todos.isEmpty() && entries.isEmpty()

        fun plusTodos(recs: List<TodoRec>) = copy(todos = todos + recs)

        fun plusEntries(recs: List<EntryRec>) = copy(entries = entries + recs)

        fun dropLastTodo() = copy(todos = if (todos.isEmpty()) todos else todos.dropLast(1))

        fun dropLastEntry() = copy(entries = if (entries.isEmpty()) entries else entries.dropLast(1))

        fun minusTodo(rec: TodoRec) = copy(todos = todos.filterNot { it == rec })

        fun minusEntry(rec: EntryRec) = copy(entries = entries.filterNot { it == rec })

        fun finishTodo(rec: TodoRec): Data = copy(
            todos = todos.filterNot { it == rec },
            done = done + DoneRec(rec.title, rec.sub, LocalDateTime.now().toString())
        )

        fun undoDone(rec: DoneRec): Data = copy(
            done = done.filterNot { it == rec },
            todos = todos + TodoRec(rec.title, rec.sub, 999)
        )
    }

    private const val FILE = "local_data.json"

    fun load(context: Context): Data {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return Data()
        return try {
            val root = JSONObject(file.readText())
            val todos = mutableListOf<TodoRec>()
            root.optJSONArray("todos")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    todos.add(
                        TodoRec(
                            title = o.optString("title"),
                            sub = o.optString("sub"),
                            daysLeft = o.optInt("daysLeft", 999)
                        )
                    )
                }
            }
            val done = mutableListOf<DoneRec>()
            root.optJSONArray("done")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    done.add(
                        DoneRec(
                            title = o.optString("title"),
                            sub = o.optString("sub"),
                            finishedAt = o.optString("finishedAt")
                        )
                    )
                }
            }
            val entries = mutableListOf<EntryRec>()
            root.optJSONArray("entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    entries.add(
                        EntryRec(
                            iso = o.optString("iso"),
                            item = o.optString("item"),
                            cat = o.optString("cat"),
                            sub = o.optString("sub"),
                            amount = o.optDouble("amount", 0.0),
                            kind = o.optString("kind", "expense")
                        )
                    )
                }
            }
            Data(todos, entries, done, root.optDouble("baseOpening", 0.0))
        } catch (e: Exception) {
            Data()
        }
    }

    fun save(context: Context, data: Data) {
        // 写盘放后台单线程：主线程做文件 IO 会让列表补位动画掉帧
        val json = buildJson(data).toString()
        val file = java.io.File(context.filesDir, FILE)
        SAver.submit { runCatching { file.writeText(json) } }
    }

    private fun buildJson(data: Data): org.json.JSONObject {

        val todos = JSONArray()
        data.todos.forEach {
            todos.put(JSONObject().put("title", it.title).put("sub", it.sub).put("daysLeft", it.daysLeft))
        }
        val done = JSONArray()
        data.done.forEach {
            done.put(JSONObject().put("title", it.title).put("sub", it.sub).put("finishedAt", it.finishedAt))
        }
        val entries = JSONArray()
        data.entries.forEach {
            entries.put(
                JSONObject()
                    .put("iso", it.iso)
                    .put("item", it.item)
                    .put("cat", it.cat)
                    .put("sub", it.sub)
                    .put("amount", it.amount)
                    .put("kind", it.kind)
            )
        }
        val root = JSONObject()
            .put("todos", todos)
            .put("done", done)
            .put("entries", entries)
            .put("baseOpening", data.baseOpening)
        return root
    }

    private object SAver {
        private val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        fun submit(task: () -> Unit) {
            executor.execute(task)
        }
    }

    fun currentMonth(): String = YearMonth.now().toString()

    /** 有流水的月份，倒序；总是把当月放进来。 */
    fun months(data: Data): List<String> {
        val set = data.entries.map { it.month }.filter { it.isNotBlank() }.toSortedSet(compareByDescending { it })
        set.add(currentMonth())
        return set.toList().sortedDescending()
    }

    /** 某月的期初：起始余额加上之前所有月份的收支净额。 */
    fun openingFor(data: Data, month: String): Double {
        val before = data.entries.filter { it.month < month }
        val net = before.sumOf { if (it.isIncome) it.amount else -it.amount }
        return data.baseOpening + net
    }

    fun entriesIn(data: Data, month: String): List<EntryRec> = data.entries.filter { it.month == month }

    fun expenseIn(data: Data, month: String): Double =
        entriesIn(data, month).filterNot { it.isIncome }.sumOf { it.amount }

    fun incomeIn(data: Data, month: String): Double =
        entriesIn(data, month).filter { it.isIncome }.sumOf { it.amount }

    fun closingFor(data: Data, month: String): Double =
        openingFor(data, month) + incomeIn(data, month) - expenseIn(data, month)

    /** 本地待办在界面上的颜色，与 assets 里的静态待办区分开。 */
    private const val LOCAL_TODO_COLOR = 0xFF0072B2

    /**
     * 台账页要的那份待办：assets 里的静态待办加本地待办。
     * 只读 data.todos，记一笔账不会让它变，于是台账页不必跟着重组。
     */
    fun mergedTodos(board: Board, data: Data): List<Todo> {
        if (data.todos.isEmpty()) return board.todos
        val extra = data.todos.map { Todo(it.title, it.sub, it.daysLeft, LOCAL_TODO_COLOR) }
        return board.todos + extra
    }

    /**
     * 账本页要的当月账本：只读本地流水与期初。
     * 删一条台账不会让它变，账本页因此不动。
     */
    fun ledgerOf(data: Data): Ledger {
        val month = currentMonth()
        val opening = openingFor(data, month)
        val expense = expenseIn(data, month)
        val income = incomeIn(data, month)
        val monthEntries = entriesIn(data, month)

        val days = monthEntries.groupBy { it.iso }.toSortedMap(compareByDescending { it }).map { (iso, list) ->
            LedgerDay(
                date = dateLabel(iso),
                weekday = weekdayLabel(iso),
                sum = list.filterNot { it.isIncome }.sumOf { it.amount },
                entries = list.map { LedgerEntry(it.item, it.cat, it.sub, it.amount, kind = it.kind) }
            )
        }

        return Ledger(
            month = monthLabel(month),
            balance = opening + income - expense,
            expense = expense,
            income = income,
            opening = opening,
            days = days
        )
    }

    /** 把本地数据叠到 board 上：台账并入待办，账本用当月数据重建。保留给需要整份快照的地方。 */
    fun applyTo(board: Board, data: Data): Board = board.copy(
        todos = mergedTodos(board, data),
        ledger = ledgerOf(data)
    )

    fun monthLabel(month: String): String {
        val parts = month.split("-")
        if (parts.size < 2) return month
        val y = parts[0]
        val m = parts[1].trimStart('0')
        return y + " 年 " + m + " 月"
    }

    fun dateLabel(iso: String): String {
        val parts = iso.split("-")
        if (parts.size < 3) return iso
        return parts[1].trimStart('0') + " 月 " + parts[2].trimStart('0') + " 日"
    }

    fun weekdayLabel(iso: String): String {
        val d = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return ""
        val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return names[d.dayOfWeek.value - 1]
    }

    fun todayLabel(): Pair<String, String> {
        val now = LocalDateTime.now()
        val iso = now.toLocalDate().toString()
        return dateLabel(iso) to weekdayLabel(iso)
    }

    fun todayDate(): LocalDate = LocalDate.now()

    fun todayIso(): String = LocalDate.now().toString()

    /** 距今天数，用于台账分档。 */
    fun daysUntil(iso: String): Int =
        runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(iso)).toInt() }
            .getOrDefault(999)
}
