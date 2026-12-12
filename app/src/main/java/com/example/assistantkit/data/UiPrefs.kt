package com.example.assistantkit.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 界面与适配开关，只存本机。
 *
 *  school        适配对象：swupl（西政，带了预设）或 custom（其他学校，自己填）
 *  assistantOn   助手指令开关，关掉后台账/账本改成手动录入
 *  onlyTimetable 仅课表模式（只留首页和课表）
 *  jwUrl         custom 模式下的教务入口地址
 *  periods       custom 模式下的作息表（自定义节次）
 *  hideMap       隐藏地图页
 *  mapImage      自己导入的底图（存在 App 私有目录）
 */
object UiPrefs {

    private const val PREFS = "assistant_ui"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun noticeAccepted(context: Context): Boolean =
        prefs(context).getBoolean("noticeAccepted", false)

    fun setNoticeAccepted(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("noticeAccepted", value).apply()
    }

    fun assistantOn(context: Context): Boolean = prefs(context).getBoolean("assistantOn", true)

    fun setAssistantOn(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("assistantOn", value).apply()
    }

    fun onlyTimetable(context: Context): Boolean = prefs(context).getBoolean("onlyTimetable", false)

    fun setOnlyTimetable(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("onlyTimetable", value).apply()
    }

    fun school(context: Context): String = prefs(context).getString("school", "swupl") ?: "swupl"

    fun setSchool(context: Context, value: String) {
        prefs(context).edit().putString("school", value).apply()
    }

    fun isCustom(context: Context): Boolean = school(context) == "custom"

    fun jwUrl(context: Context): String =
        prefs(context).getString("jwUrl", "") ?: ""

    fun setJwUrl(context: Context, value: String) {
        prefs(context).edit().putString("jwUrl", value.trim()).apply()
    }

    fun hideMap(context: Context): Boolean = prefs(context).getBoolean("hideMap", false)

    fun setHideMap(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("hideMap", value).apply()
    }

    fun mapImage(context: Context): String = prefs(context).getString("mapImage", "") ?: ""

    fun setMapImage(context: Context, value: String) {
        prefs(context).edit().putString("mapImage", value).apply()
    }

    /** 自定义节次的生成参数：起始时间、每节分钟、课间分钟、总节数。 */
    data class PeriodPlan(
        val firstStart: String = "08:30",
        val lessonMinutes: Int = 40,
        val breakMinutes: Int = 5,
        val count: Int = 12
    ) {
        fun build(): List<Period> {
            val out = mutableListOf<Period>()
            var cur = firstStart
            repeat(count.coerceIn(1, 24)) { i ->
                val end = add(cur, lessonMinutes)
                out.add(Period(i + 1, cur, end))
                cur = add(end, breakMinutes)
            }
            return out
        }

        private fun add(hhmm: String, minutes: Int): String {
            val parts = hhmm.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 30
            val total = h * 60 + m + minutes
            return String.format("%02d:%02d", (total / 60) % 24, total % 60)
        }
    }

    fun periodPlan(context: Context): PeriodPlan {
        val raw = prefs(context).getString("periodPlan", "") ?: ""
        if (raw.isBlank()) return PeriodPlan()
        return runCatching {
            val o = JSONObject(raw)
            PeriodPlan(
                firstStart = o.optString("firstStart", "08:30"),
                lessonMinutes = o.optInt("lessonMinutes", 40),
                breakMinutes = o.optInt("breakMinutes", 5),
                count = o.optInt("count", 12)
            )
        }.getOrDefault(PeriodPlan())
    }

    fun setPeriodPlan(context: Context, plan: PeriodPlan) {
        val o = JSONObject()
            .put("firstStart", plan.firstStart)
            .put("lessonMinutes", plan.lessonMinutes)
            .put("breakMinutes", plan.breakMinutes)
            .put("count", plan.count)
        prefs(context).edit().putString("periodPlan", o.toString()).apply()
    }

    /** custom 模式且有自定义作息时返回它，否则返回 null（走数据里的 periods）。 */
    fun customPeriods(context: Context): List<Period>? =
        if (isCustom(context)) periodPlan(context).build() else null

    fun jsonOfPeriods(periods: List<Period>): String {
        val arr = JSONArray()
        periods.forEach { arr.put(JSONObject().put("index", it.index).put("start", it.start).put("end", it.end)) }
        return arr.toString()
    }
}
