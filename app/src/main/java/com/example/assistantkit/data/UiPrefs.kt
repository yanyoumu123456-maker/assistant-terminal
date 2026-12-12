package com.example.assistantkit.data

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * 界面与适配开关，只存本机。
 *
 * 隔离规则：西政（swupl）与「其他学校」（custom）是两套互不相干的档位。
 * 教务地址、作息参数、地图底图、导入的课表都按档分开存，切换档位只看到自己那份。
 * 台账与账本不分档——它们跟人走，与学校无关。
 */
object UiPrefs {

    const val SWUPL = "swupl"
    const val CUSTOM = "custom"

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

    /** 助手指令带多少条历史；0 表示不带上下文。 */
    fun historyLimit(context: Context): Int = prefs(context).getInt("historyLimit", 20)

    fun setHistoryLimit(context: Context, value: Int) {
        prefs(context).edit().putInt("historyLimit", value.coerceIn(0, 20)).apply()
    }

    /** 自定义问候：黑色那行与蓝色那行分开存，空着就用按时间的默认。 */
    fun greetingMain(context: Context): String =
        prefs(context).getString("greetingMain", "") ?: ""

    fun setGreetingMain(context: Context, value: String) {
        prefs(context).edit().putString("greetingMain", value.take(8)).apply()
    }

    fun greetingAccent(context: Context): String =
        prefs(context).getString("greetingAccent", "") ?: ""

    fun setGreetingAccent(context: Context, value: String) {
        prefs(context).edit().putString("greetingAccent", value.take(16)).apply()
    }

    fun hideMap(context: Context): Boolean = prefs(context).getBoolean("hideMap", false)

    fun setHideMap(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("hideMap", value).apply()
    }

    fun school(context: Context): String = prefs(context).getString("school", SWUPL) ?: SWUPL

    fun setSchool(context: Context, value: String) {
        prefs(context).edit().putString("school", value).apply()
        AppLog.d("school", "切换到 " + value)
    }

    fun isCustom(context: Context): Boolean = school(context) == CUSTOM

    /** 当前档位下该用哪个教务地址；西政档固定内置，不受其他档影响。 */
    fun jwUrl(context: Context): String {
        if (!isCustom(context)) return Jwxt.SWUPL_LOGIN
        return prefs(context).getString("jwUrl_custom", "") ?: ""
    }

    fun setJwUrl(context: Context, value: String) {
        prefs(context).edit().putString("jwUrl_custom", value.trim()).apply()
    }

    /** 地图底图：每档一份文件。 */
    fun mapImage(context: Context): String {
        val f = File(context.filesDir, "map_" + school(context) + ".jpg")
        migrateLegacyMap(context, f)
        return if (f.exists()) f.absolutePath else ""
    }

    fun mapImageFile(context: Context): File = File(context.filesDir, "map_" + school(context) + ".jpg")

    private fun migrateLegacyMap(context: Context, target: File) {
        val legacy = File(context.filesDir, "map_custom.jpg")
        if (!target.exists() && legacy.exists()) {
            runCatching { legacy.copyTo(target, overwrite = false) }
        }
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
        val raw = prefs(context).getString("periodPlan_custom", "") ?: ""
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
        prefs(context).edit().putString("periodPlan_custom", o.toString()).apply()
    }

    /** 只有「其他学校」档才用自定义作息；西政档用数据里内置的那份。 */
    fun customPeriods(context: Context): List<Period>? =
        if (isCustom(context)) periodPlan(context).build() else null
}
