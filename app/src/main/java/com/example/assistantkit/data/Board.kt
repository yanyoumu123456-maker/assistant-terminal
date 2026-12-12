package com.example.assistantkit.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 数据模型 + JSON 读取。
 *
 * 这个 App 本身不含任何业务数据：所有内容都来自一份 JSON（默认 assets/board.json）。
 * 谁用就把自己那份 JSON 换上，字段见 README.md。所有字段都按「缺了就给默认值」处理，
 * 少写字段不会崩。
 */

data class Course(
    val name: String,
    val start: String,
    val end: String,
    val room: String,
    val teacher: String,
    val color: Long,
    val now: Boolean = false
)

data class Todo(
    val title: String,
    val sub: String,
    val daysLeft: Int,
    val color: Long,
    /** 唯一标识：本地待办用它当列表 key，也用来认出被点的是哪一条。静态待办留空。 */
    val id: String = ""
)

data class TodoGroup(val name: String, val items: List<Todo>)

data class LedgerEntry(
    val item: String,
    val cat: String,
    val sub: String,
    val amount: Double,
    val color: Long? = null,
    val kind: String = "expense"
) {
    val isIncome: Boolean get() = kind == "income"
}

data class LedgerDay(
    val date: String,
    val weekday: String,
    val sum: Double,
    val entries: List<LedgerEntry>
)

data class Ledger(
    val month: String,
    val balance: Double,
    val expense: Double,
    val income: Double,
    val opening: Double,
    val days: List<LedgerDay>
)

data class ClassItem(
    val day: Int,
    val name: String,
    val start: String,
    val end: String,
    val room: String,
    val teacher: String,
    val color: Long
)

/** 地图上的一个标注点。x/y 是相对底图宽高的 0–1 比例。 */
data class Spot(
    val code: String,
    val label: String,
    val note: String,
    val x: Float,
    val y: Float
)

data class MapSpec(
    val title: String,
    val imageName: String,
    val spots: List<Spot>,
    val samples: List<String>,
    val north: Double = 0.0,
    val south: Double = 0.0,
    val west: Double = 0.0,
    val east: Double = 0.0
) {
    /** 四个边界都填了才能把经纬度换算成底图上的位置。 */
    fun hasBounds(): Boolean =
        north != 0.0 && south != 0.0 && west != 0.0 && east != 0.0 &&
            north > south && east > west
}

data class Board(
    val clock: String,
    val status: String,
    val kicker: String,
    val greeting: String,
    val greetingAccent: String,
    val weather: String,
    val wind: String,
    val city: String,
    val undatedCount: Int,
    val totalCourses: Int,
    val totalHours: String,
    val courses: List<Course>,
    val todos: List<Todo>,
    val todoGroups: List<TodoGroup>,
    val ledger: Ledger,
    val timetable: List<ClassItem>,
    val slots: List<String>,
    val termStart: String,
    val periods: List<Period>,
    val weekLabel: String,
    val weekSummary: String,
    val todayIndex: Int,
    val map: MapSpec
)

object BoardJson {

    private const val FALLBACK = 0xFF9AA1A8L

    fun parseColor(s: String?, fallback: Long = FALLBACK): Long {
        if (s.isNullOrBlank()) return fallback
        val t = s.trim()
        return try {
            when {
                t.startsWith("#") -> 0xFF000000L or t.substring(1).toLong(16)
                else -> t.toLong()
            }
        } catch (e: Exception) {
            fallback
        }
    }

    fun parse(text: String): Board {
        val root = JSONObject(text)

        val today = root.optJSONObject("today") ?: JSONObject()
        val courses = mutableListOf<Course>()
        today.optJSONArray("courses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                courses.add(
                    Course(
                        name = o.optString("name"),
                        start = o.optString("start"),
                        end = o.optString("end"),
                        room = o.optString("room"),
                        teacher = o.optString("teacher"),
                        color = parseColor(o.optString("color")),
                        now = o.optBoolean("now", false)
                    )
                )
            }
        }

        val todos = mutableListOf<Todo>()
        root.optJSONArray("todos")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { todos.add(readTodo(it)) }
        }

        val groups = mutableListOf<TodoGroup>()
        root.optJSONArray("todoGroups")?.let { arr ->
            for (i in 0 until arr.length()) {
                val g = arr.optJSONObject(i) ?: continue
                val items = mutableListOf<Todo>()
                g.optJSONArray("items")?.let { ia ->
                    for (j in 0 until ia.length()) ia.optJSONObject(j)?.let { items.add(readTodo(it)) }
                }
                groups.add(TodoGroup(g.optString("name"), items))
            }
        }

        val lo = root.optJSONObject("ledger") ?: JSONObject()
        val days = mutableListOf<LedgerDay>()
        lo.optJSONArray("days")?.let { da ->
            for (i in 0 until da.length()) {
                val d = da.optJSONObject(i) ?: continue
                val entries = mutableListOf<LedgerEntry>()
                d.optJSONArray("entries")?.let { ea ->
                    for (j in 0 until ea.length()) {
                        val e = ea.optJSONObject(j) ?: continue
                        entries.add(
                            LedgerEntry(
                                item = e.optString("item"),
                                cat = e.optString("cat"),
                                sub = e.optString("sub"),
                                amount = e.optDouble("amount", 0.0),
                                color = e.optString("color").takeIf { it.isNotBlank() }
                                    ?.let { parseColor(it) }
                            )
                        )
                    }
                }
                days.add(
                    LedgerDay(
                        date = d.optString("date"),
                        weekday = d.optString("weekday"),
                        sum = d.optDouble("sum", 0.0),
                        entries = entries
                    )
                )
            }
        }
        val ledger = Ledger(
            month = lo.optString("month"),
            balance = lo.optDouble("balance", 0.0),
            expense = lo.optDouble("expense", 0.0),
            income = lo.optDouble("income", 0.0),
            opening = lo.optDouble("opening", 0.0),
            days = days
        )

        val timetable = mutableListOf<ClassItem>()
        root.optJSONArray("timetable")?.let { ta ->
            for (i in 0 until ta.length()) {
                val o = ta.optJSONObject(i) ?: continue
                timetable.add(
                    ClassItem(
                        day = o.optInt("day", 1),
                        name = o.optString("name"),
                        start = o.optString("start"),
                        end = o.optString("end"),
                        room = o.optString("room"),
                        teacher = o.optString("teacher"),
                        color = parseColor(o.optString("color"))
                    )
                )
            }
        }

        val mo = root.optJSONObject("map") ?: JSONObject()
        val spots = mutableListOf<Spot>()
        mo.optJSONArray("spots")?.let { sa ->
            for (i in 0 until sa.length()) {
                val o = sa.optJSONObject(i) ?: continue
                spots.add(
                    Spot(
                        code = o.optString("code"),
                        label = o.optString("label"),
                        note = o.optString("note"),
                        x = o.optDouble("x", 0.5).toFloat(),
                        y = o.optDouble("y", 0.5).toFloat()
                    )
                )
            }
        }
        val samples = mutableListOf<String>()
        mo.optJSONArray("samples")?.let { sa ->
            for (i in 0 until sa.length()) sa.optString(i).takeIf { it.isNotBlank() }?.let { samples.add(it) }
        }
        val bo = mo.optJSONObject("bounds") ?: JSONObject()
        val map = MapSpec(
            title = mo.optString("title"),
            imageName = mo.optString("image"),
            spots = spots,
            samples = samples,
            north = bo.optDouble("north", 0.0),
            south = bo.optDouble("south", 0.0),
            west = bo.optDouble("west", 0.0),
            east = bo.optDouble("east", 0.0)
        )

        return Board(
            clock = root.optString("clock"),
            status = root.optString("status"),
            kicker = root.optString("kicker"),
            greeting = root.optString("greeting"),
            greetingAccent = root.optString("greetingAccent"),
            weather = root.optString("weather"),
            wind = root.optString("wind"),
            city = root.optString("city"),
            undatedCount = root.optInt("undatedCount", 0),
            totalCourses = today.optInt("totalCourses", courses.size),
            totalHours = today.optString("totalHours"),
            courses = courses,
            todos = todos,
            todoGroups = groups,
            ledger = ledger,
            timetable = timetable,
            slots = strings(root.optJSONArray("slots")),
            termStart = root.optString("termStart"),
            periods = periods(root.optJSONArray("periods")),
            weekLabel = root.optString("weekLabel"),
            weekSummary = root.optString("weekSummary"),
            todayIndex = root.optInt("todayIndex", -1),
            map = map
        )
    }

    private fun periods(arr: JSONArray?): List<Period> {
        if (arr == null) return emptyList()
        val out = mutableListOf<Period>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val index = o.optInt("index", 0)
            val start = o.optString("start")
            val end = o.optString("end")
            if (index > 0 && start.isNotBlank() && end.isNotBlank()) out.add(Period(index, start, end))
        }
        return out.sortedBy { it.index }
    }
    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
    }

    private fun readTodo(o: JSONObject) = Todo(
        title = o.optString("title"),
        sub = o.optString("sub"),
        daysLeft = o.optInt("daysLeft", 0),
        color = parseColor(o.optString("color")),
        id = o.optString("id")
    )
}

/**
 * 数据从哪来。换地方只换实现，页面不用动。
 *
 * 例：接网络 → 实现 load() 里做一次请求、拿到 JSON 后交给 BoardJson.parse()。
 */
interface BoardSource {
    fun load(context: Context): Board
}

/** 默认实现：读 assets 里的 JSON 文件。 */
class AssetsSource(private val assetName: String = "board.json") : BoardSource {
    override fun load(context: Context): Board {
        val text = context.assets.open(assetName).bufferedReader().use { it.readText() }
        return BoardJson.parse(text)
    }
}

/** 把 JSON 直接写在代码里（适合当模板改）。 */
class InlineSource(private val json: String) : BoardSource {
    override fun load(context: Context): Board = BoardJson.parse(json)
}

/** 读不到数据时用的空板，保证界面不崩、只显示空态。 */
fun emptyBoard(): Board = BoardJson.parse("{}")
