package com.example.assistantkit.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 课程表：一节课的模型、CSV 解析、本地存放、以及「今天上什么 / 现在上到哪」的推算。
 *
 * CSV 列沿用课程表类 App 的通行写法（只是结构参考）：
 *   课程名称,星期,开始节数,结束节数,老师,地点,周数
 * 星期认 1–7、一–日、周一、星期一；周数认 1-16、1-16单、1-16双、1-8、10-16；
 * 老师或地点空着就写「—」，不报错。第一行若是表头会自动跳过。
 */

data class Period(val index: Int, val start: String, val end: String)

data class Lesson(
    val name: String,
    val day: Int,
    val s1: Int,
    val s2: Int,
    val weeks: Set<Int>,
    val teacher: String,
    val room: String,
    /** 教务给的周次原文，详情里并排显示，方便对账。 */
    val raw: String = ""
) {
    /** 周次没解析出来时不再默认「每周都有」，而是标记成未知。 */
    val weeksUnknown: Boolean get() = weeks.isEmpty()
}

data class Schedule(
    val termStart: String,
    val periods: List<Period>,
    val lessons: List<Lesson>
) {
    val isEmpty: Boolean get() = lessons.isEmpty()

    fun period(index: Int): Period? = periods.firstOrNull { it.index == index }

    /** 今天第几教学周；没有学期开始日时返回 null（表示不做周次过滤）。 */
    fun weekOf(date: LocalDate): Int? {
        val start = termStart.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val days = ChronoUnit.DAYS.between(start, date)
        if (days < 0) return null
        return (days / 7).toInt() + 1
    }

    /**
     * 某天、某一周有哪些课。
     * 周次没认出来的（weeks 为空）不再当「每周都上」：它们在课表页下面单独列出来，等用户补。
     * week 为 null 表示还没设开学日期，这时不做周次过滤。
     */
    fun lessonsOn(day: Int, week: Int?): List<Lesson> =
        lessons.filter { it.day == day && (week == null || it.weeks.contains(week)) }
            .sortedBy { it.s1 }

    /** 某天按时间排好的一串课，附带起止钟点。 */
    fun dayTimeline(day: Int, week: Int?): List<Timed> =
        lessonsOn(day, week).mapNotNull { l ->
            val p1 = period(l.s1) ?: return@mapNotNull null
            val p2 = period(l.s2) ?: return@mapNotNull null
            Timed(l, p1.start, p2.end)
        }

    companion object {
        val DEFAULT_PERIODS = listOf(
            Period(1, "08:00", "08:45"),
            Period(2, "08:55", "09:40"),
            Period(3, "10:00", "10:45"),
            Period(4, "10:55", "11:40"),
            Period(5, "14:00", "14:45"),
            Period(6, "14:55", "15:40"),
            Period(7, "16:00", "16:45"),
            Period(8, "16:55", "17:40"),
            Period(9, "19:00", "19:45"),
            Period(10, "19:55", "20:40"),
            Period(11, "20:50", "21:35"),
            Period(12, "21:45", "22:30")
        )
    }
}

data class Timed(val lesson: Lesson, val start: String, val end: String)

enum class SessionState { NOW, NEXT, LATER, DONE }

data class Session(val timed: Timed, val state: SessionState)

object WeeksText {

    /**
     * 把教务那种「7-9周(单)，8-12周」展开成周次集合。括号、顿号、逗号、第字都吃。
     *
     * 教务常把节次写在周次前面，形如「(1-2节)5-16周」「(11-12节)6-13周,15周」。
     * 这段必须先剥掉：否则按逗号切出来的第一段含「节」字会被整段跳过，
     * 周次就只剩后半截甚至全空——「茶马古道显示成每周都有」就是这么来的。
     */
    fun parse(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        var t = raw
        t = t.replace("（", "(").replace("）", ")")
        t = t.replace(Regex("\\(\\s*[0-9]+\\s*[-~至]?\\s*[0-9]*\\s*节\\s*\\)"), "")
        t = t.replace(Regex("第?\\s*[0-9]+\\s*[-~至]?\\s*[0-9]*\\s*节"), "")
        t = t.replace("，", ",").replace("、", ",").replace("；", ",").replace(";", ",")
        t = t.replace("周", "").replace("第", "").replace(" ", "")
        val out = sortedSetOf<Int>()
        t.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { seg ->
            if (seg.contains("节")) return@forEach
            val odd = seg.contains("单")
            val even = seg.contains("双")
            val body = seg.replace("(", "").replace(")", "").replace("单", "").replace("双", "")
            val nums = Regex("[0-9]+").findAll(body).map { it.value.toInt() }.toList()
            if (nums.size >= 2) {
                val a = minOf(nums[0], nums[1])
                val b = maxOf(nums[0], nums[1])
                for (w in a..b) {
                    if ((!odd || w % 2 == 1) && (!even || w % 2 == 0)) out.add(w)
                }
            } else if (nums.size == 1) {
                out.add(nums[0])
            }
        }
        return out
    }
}

object ScheduleCsv {

    private val WEEK_MAP = mapOf(
        "一" to 1, "周一" to 1, "星期一" to 1, "1" to 1,
        "二" to 2, "周二" to 2, "星期二" to 2, "2" to 2,
        "三" to 3, "周三" to 3, "星期三" to 3, "3" to 3,
        "四" to 4, "周四" to 4, "星期四" to 4, "4" to 4,
        "五" to 5, "周五" to 5, "星期五" to 5, "5" to 5,
        "六" to 6, "周六" to 6, "星期六" to 6, "6" to 6,
        "日" to 7, "天" to 7, "周日" to 7, "周天" to 7, "星期日" to 7, "星期天" to 7, "7" to 7
    )

    /** 解析 CSV，返回课程列表；解析不了的行走 notParsed。 */
    fun parse(text: String): Pair<List<Lesson>, List<String>> {
        val lessons = mutableListOf<Lesson>()
        val bad = mutableListOf<String>()
        val lines = text.removePrefix("\uFEFF").lines().map { it.trim() }.filter { it.isNotBlank() }

        lines.forEachIndexed { index, raw ->
            val cols = splitRow(raw)
            if (index == 0 && (cols.any { it.contains("课程名称") } || cols.any { it.contains("星期") })) {
                return@forEachIndexed
            }
            if (cols.size < 7) {
                bad.add(raw)
                return@forEachIndexed
            }
            val day = WEEK_MAP[cols[1].replace(" ", "")]
            val s1 = cols[2].trim().toIntOrNull()
            val s2 = cols[3].trim().toIntOrNull()
            val weeks = parseWeeks(cols[6])
            if (day == null || s1 == null || s2 == null || weeks.isEmpty()) {
                bad.add(raw)
                return@forEachIndexed
            }
            lessons.add(
                Lesson(
                    name = cols[0].trim(),
                    day = day,
                    s1 = minOf(s1, s2),
                    s2 = maxOf(s1, s2),
                    weeks = weeks.toSet(),
                    teacher = cols[4].trim().ifBlank { "—" },
                    room = cols[5].trim().ifBlank { "—" }
                )
            )
        }
        return lessons to bad
    }

    private fun splitRow(row: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuote = false
        var i = 0
        while (i < row.length) {
            val c = row[i]
            when {
                c == '"' -> {
                    if (inQuote && i + 1 < row.length && row[i + 1] == '"') {
                        sb.append('"'); i++
                    } else inQuote = !inQuote
                }
                (c == ',' || c == '\t') && !inQuote -> {
                    out.add(sb.toString()); sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    /** 周数：1-16 / 1-16单 / 1-16双 / 1-8、10-16 / 单 3 / 3,5,7 */
    fun parseWeeks(raw: String): Set<Int> {
        val s = raw.trim().replace("周", "").replace(" ", "")
        if (s.isEmpty()) return emptySet()
        val result = sortedSetOf<Int>()
        s.split("、", ",", "，").map { it.trim() }.filter { it.isNotEmpty() }.forEach { seg ->
            val odd = seg.contains("单")
            val even = seg.contains("双")
            val body = seg.replace("单", "").replace("双", "")
            val nums = body.split("-", "—", "~").filter { it.isNotBlank() }.mapNotNull { it.toIntOrNull() }
            when {
                nums.size >= 2 -> {
                    val r = minOf(nums[0], nums[1])..maxOf(nums[0], nums[1])
                    r.forEach { w -> if (!odd || w % 2 == 1) if (!even || w % 2 == 0) result.add(w) }
                }
                nums.size == 1 -> result.add(nums[0])
            }
        }
        return result
    }
}

object ScheduleStore {

    /** 每档一个文件：西政与其他学校互不覆盖。 */
    private fun fileName(context: Context): String =
        "imported_schedule_" + UiPrefs.school(context) + ".json"

    private fun file(context: Context): java.io.File {
        val scoped = java.io.File(context.filesDir, fileName(context))
        val legacy = java.io.File(context.filesDir, "imported_schedule.json")
        // 旧版本只有一份文件，升级时归到当前档位，避免更新后课表凭空消失
        if (!scoped.exists() && legacy.exists()) {
            runCatching { legacy.copyTo(scoped, overwrite = false) }
        }
        return scoped
    }

    fun load(context: Context, board: Board): Schedule {
        val file = file(context)
        val periods = UiPrefs.customPeriods(context)
            ?: if (board.periods.isNotEmpty()) board.periods else Schedule.DEFAULT_PERIODS
        val termStart = board.termStart
        if (!file.exists()) return Schedule(termStart, periods, emptyList())
        return try {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("lessons") ?: JSONArray()
            val lessons = mutableListOf<Lesson>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val weeks = mutableSetOf<Int>()
                o.optJSONArray("weeks")?.let { wa ->
                    for (j in 0 until wa.length()) weeks.add(wa.optInt(j))
                }
                lessons.add(
                    Lesson(
                        name = o.optString("name"),
                        day = o.optInt("day", 1),
                        s1 = o.optInt("s1", 1),
                        s2 = o.optInt("s2", 1),
                        weeks = weeks,
                        teacher = o.optString("teacher", "—"),
                        room = o.optString("room", "—"),
                        raw = o.optString("raw", "")
                    )
                )
            }
            Schedule(
                termStart = root.optString("termStart", termStart),
                periods = periods,
                lessons = lessons
            )
        } catch (e: Exception) {
            Schedule(termStart, periods, emptyList())
        }
    }

    fun save(context: Context, schedule: Schedule) {
        val arr = JSONArray()
        schedule.lessons.forEach { l ->
            val o = JSONObject()
            o.put("name", l.name)
            o.put("day", l.day)
            o.put("s1", l.s1)
            o.put("s2", l.s2)
            o.put("teacher", l.teacher)
            o.put("room", l.room)
            o.put("raw", l.raw)
            val wa = JSONArray()
            l.weeks.sorted().forEach { wa.put(it) }
            o.put("weeks", wa)
            arr.put(o)
        }
        val root = JSONObject()
        root.put("termStart", schedule.termStart)
        root.put("lessons", arr)
        file(context).writeText(root.toString())
    }

    fun clear(context: Context) {
        val file = file(context)
        if (file.exists()) file.delete()
    }
}

/** 把某天的一串课换算成「正在上 / 下一节 / 还没到 / 已结束」。 */
fun buildSessions(timeline: List<Timed>, now: LocalDateTime): List<Session> {
    val nowMin = now.hour * 60 + now.minute
    var nextMarked = false
    return timeline.map { t ->
        val startMin = toMinutes(t.start)
        val endMin = toMinutes(t.end)
        val state = when {
            nowMin >= startMin && nowMin < endMin -> SessionState.NOW
            nowMin < startMin -> if (!nextMarked) {
                nextMarked = true
                SessionState.NEXT
            } else SessionState.LATER
            else -> SessionState.DONE
        }
        Session(t, state)
    }
}

fun toMinutes(hhmm: String): Int {
    val parts = hhmm.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return h * 60 + m
}

/** 把 2026-9-7 / 2026.9.7 / 2026/9/7 / 20260907 统一成 2026-09-07；认不出返回 null。 */
fun normalizeDate(raw: String): String? {
    val s = raw.trim()
    if (s.isEmpty()) return null
    val parts = s.split("-", ".", "/", "年", "月", "日").filter { it.isNotBlank() }
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return runCatching { java.time.LocalDate.of(y, m, d).toString() }.getOrNull()
    }
    if (s.length == 8 && s.all { it.isDigit() }) {
        val y = s.substring(0, 4).toIntOrNull() ?: return null
        val m = s.substring(4, 6).toIntOrNull() ?: return null
        val d = s.substring(6, 8).toIntOrNull() ?: return null
        return runCatching { java.time.LocalDate.of(y, m, d).toString() }.getOrNull()
    }
    return null
}

/**
 * 调课：把某门课在某一周的那一次，挪到别的周、别的星期、别的节次。
 *
 * 做法是把周次拆开——原课把这一周摘掉（摘空就整条删），再新建一条挂到目标周次上。
 * 摸不到原课时返回原课表并给出原因，不做任何猜测。
 */
fun moveLesson(
    schedule: Schedule,
    name: String,
    fromWeek: Int,
    fromDay: Int,
    fromS1: Int,
    fromS2: Int,
    toWeek: Int,
    toDay: Int,
    toS1: Int,
    toS2: Int
): Pair<Schedule, String> {
    val target = schedule.lessons.firstOrNull {
        it.name == name && it.day == fromDay && it.s1 == fromS1 && it.s2 == fromS2
    } ?: schedule.lessons.firstOrNull { it.name == name && it.day == fromDay && it.s1 == fromS1 }
    ?: return schedule to ("找不到「" + name + "」这一节")

    val newWeeks = target.weeks - fromWeek
    val lessons = schedule.lessons.toMutableList()
    lessons.remove(target)
    if (newWeeks.isNotEmpty()) {
        lessons.add(target.copy(weeks = newWeeks))
    }
    lessons.add(
        target.copy(
            day = toDay,
            s1 = minOf(toS1, toS2),
            s2 = maxOf(toS1, toS2),
            weeks = setOf(toWeek)
        )
    )
    return schedule.copy(lessons = lessons) to
        (target.name + "：第 " + fromWeek + " 周 周" + "一二三四五六日".getOrNull(fromDay - 1) +
            " " + fromS1 + "-" + fromS2 + " 节 → 第 " + toWeek + " 周 周" +
            "一二三四五六日".getOrNull(toDay - 1) + " " + toS1 + "-" + toS2 + " 节")
}