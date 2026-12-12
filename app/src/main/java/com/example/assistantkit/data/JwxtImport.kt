package com.example.assistantkit.data

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * 正方 V9（西政：njwxt.swupl.edu.cn）课表导入。
 *
 * 不再抓页面表格、不再猜单元格格式，改成直接调教务自己的课表接口：
 *   POST /jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151
 *   body: xnm(学年) & xqm(学期, 3=第一学期, 12=第二学期, 16=短学期) & kzlx=ck
 * 在已登录的 WebView 里 fetch 这个地址，cookie 自动带上，拿回 JSON，
 * 按课程对象里的字段取值：kcmc 课程名、cdmc 教室、xm 教师、xqj 星期、jc 节次、zcd 周次。
 *
 * 这套字段名和取值方式取自社区里针对正方 V9 的开源适配（xtu-ems-api、小爱课程表适配脚本、zfn_api）。
 * 接口若变，这里会拿不到数据，界面会把原始返回显示出来。
 */

object Jwxt {

    const val SWUPL_LOGIN = "https://njwxt.swupl.edu.cn/jwglxt/xtgl/login_slogin.html"

    /** 用户填的教务地址可以是完整登录页，也可以只填域名，两种都认。 */
    fun loginUrl(raw: String): String {
        val s = raw.trim().trimEnd('/')
        if (s.isBlank()) return SWUPL_LOGIN
        return if (s.contains("login_slogin")) s else s + "/jwglxt/xtgl/login_slogin.html"
    }
    private const val KB_PATH = "/jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151"

    /** 学年学期：3 = 第一学期，12 = 第二学期，16 = 短学期。 */
    fun guessTerm(): Pair<String, String> {
        val now = java.time.LocalDate.now()
        val startYear = if (now.monthValue >= 8) now.year else now.year - 1
        val xqm = when (now.monthValue) {
            8, 9, 10, 11, 12, 1 -> "3"
            2, 3, 4, 5, 6 -> "12"
            else -> "16"
        }
        return startYear.toString() to xqm
    }

    fun termLabel(xqm: String): String = when (xqm) {
        "3" -> "第一学期"
        "12" -> "第二学期"
        "16" -> "短学期"
        else -> xqm
    }

    /**
 * 在课表页里请求一次课表。
 *
 * 社区里两种写法都有人用：小爱课程表适配脚本用 POST 带表单体，
 * 也有实现直接把 xnm/xqm 拼在查询串上发 GET（grep.app 上 hdu 那份就是 GET）。
 * 所以这里先 POST，拿回来不含 kcmc 就再用 GET 试一次，谁通用谁。
 */
fun fetchJs(xnm: String, xqm: String): String = """
    (function () {
      window.__kbResult = '';
      var base = '$KB_PATH';
      var qs = '&xnm=' + '$xnm' + '&xqm=' + '$xqm' + '&kzlx=ck';
      function good(t) { return !!t && t.indexOf('kcmc') >= 0; }
      function done(t) { window.__kbResult = t || ''; }
      fetch(base, {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
        body: 'xnm=$xnm&xqm=$xqm&kzlx=ck'
      }).then(function (r) { return r.text(); })
        .then(function (t) {
          if (good(t)) { done(t); return; }
          return fetch(base + qs, { credentials: 'include' })
            .then(function (r2) { return r2.text(); })
            .then(function (t2) { done(good(t2) ? t2 : (t2 || t)); });
        })
        .catch(function (e) { done('ERR:' + e); });
      return 'started';
    })()
""".trimIndent()

    /**
     * 正方 V9 的菜单不少是用 window.open 或 target="_blank" 打开的，
     * WebView 默认没有多窗口支持，表现就是「点了没反应」。
     * 这里把它们改成本窗口跳转，顶层文档和所有 iframe 都改一遍。
     */
    val NAV_FIX_JS: String = """
        (function () {
          function fix(doc) {
            try {
              doc.querySelectorAll('a[target]').forEach(function (a) { a.target = '_self'; });
              doc.querySelectorAll('form[target]').forEach(function (f) { f.target = '_self'; });
            } catch (e) {}
          }
          try {
            window.open = function (u) { if (u) { window.location.href = u; } return null; };
            fix(document);
            for (var i = 0; i < window.frames.length; i++) {
              try {
                window.frames[i].open = window.open;
                fix(window.frames[i].document);
              } catch (e) {}
            }
          } catch (e) {}
        })()
    """.trimIndent()

    const val READ_JS = "(window.__kbResult || '')"

    /** 发起请求，等一会儿再取结果：取不到就报「没拿到」。 */
    fun request(web: WebView, onResult: (String) -> Unit) {
        val (xnm, xqm) = guessTerm()
        web.evaluateJavascript(fetchJs(xnm, xqm)) { }
        Handler(Looper.getMainLooper()).postDelayed({
            web.evaluateJavascript(READ_JS) { result ->
                val text = runCatching {
                    val decoded = JSONTokener(result ?: "").nextValue()
                    if (decoded is String) decoded else (result ?: "")
                }.getOrDefault("")
                onResult(text)
            }
        }, 1500)
    }

    data class ParseResult(val lessons: List<Lesson>, val raw: String, val note: String)

    fun parse(json: String): ParseResult {
        val raw = json.take(4000)
        if (json.isBlank()) return ParseResult(emptyList(), raw, "没拿到返回，确认已经登录且停在教务页面")
        if (json.startsWith("ERR:")) return ParseResult(emptyList(), raw, "请求失败：" + json.removePrefix("ERR:"))

        val objects = mutableListOf<JSONObject>()
        runCatching { collect(JSONTokener(json).nextValue(), objects) }

        val rows = objects.filter { it.has("kcmc") || it.has("kcbm") }
        AppLog.d("jwxt", "返回里课程对象 " + rows.size + " 条")
        if (rows.isEmpty()) {
            return ParseResult(emptyList(), raw, "返回里没找到课程字段，可能是未选学期或接口变了")
        }

        val lessons = rows.mapNotNull { o ->
            val name = o.optString("kcmc").ifBlank { o.optString("kcbm") }.trim()
            val day = o.optString("xqj").trim().toIntOrNull()
            val jc = o.optString("jc").ifBlank { o.optString("jcs") }
            val span = parseSpan(jc)
            if (name.isBlank() || day == null || span == null) return@mapNotNull null
            val rawZcd = o.optString("zcd").ifBlank { o.optString("zcmc") }
            val weeks = WeeksText.parse(rawZcd)
            Lesson(
                name = name,
                day = day.coerceIn(1, 7),
                s1 = span.first,
                s2 = span.second,
                weeks = weeks,
                teacher = o.optString("xm").ifBlank { o.optString("jsxm") }.trim().ifBlank { "—" },
                room = o.optString("cdmc").trim().ifBlank { "—" },
                raw = rawZcd.trim()
            )
        }.distinctBy { it.name + "/" + it.day + "/" + it.s1 + "/" + it.s2 }

        val unknownCount = lessons.count { it.weeksUnknown }
        AppLog.d(
            "jwxt",
            "解析出 " + lessons.size + " 条；周次未识别 " + unknownCount +
                " 条；节次范围 " + (lessons.minOfOrNull { it.s1 } ?: 0) + "-" + (lessons.maxOfOrNull { it.s2 } ?: 0)
        )
        val note = when {
            lessons.isEmpty() -> "有课程字段但没解析出来，把下面的原文发我"
            unknownCount > 0 -> "识别到 " + lessons.size + " 条，其中 " + unknownCount +
                " 条周次没认出来，导入后可到课表下面手动补。修复请联系开发者 QQ：3240374564"
            else -> "识别到 " + lessons.size + " 条课程记录"
        }
        return ParseResult(lessons, raw, note)
    }

    /**
     * 从节次字段里取「第几节到第几节」。
     *
     * 教务有时把周次也串在同一个字段里，形如「(6-7节)5-16周」。
     * 原来直接抓全部数字，得到 6、7、5、16，取最小最大就成了第 5 到第 16 节——
     * 「第 8 周的宪法课跑到第 5 节」正是这个原因。所以先截到「节」字为止再取数字。
     */
    private fun parseSpan(jc: String): Pair<Int, Int>? {
        var s = jc.replace("（", "(").replace("）", ")").trim()
        val cut = s.indexOf('节')
        if (cut >= 0) {
            val head = s.substring(0, cut)
            val open = head.lastIndexOf('(')
            s = if (open >= 0) head.substring(open + 1) else head
        }
        val cleaned = s.replace("第", "").replace("节", "").replace(" ", "").trim()
        // 有的学校把两节连写成四位，如 0102 表示第 1、2 节
        if (cleaned.matches(Regex("[0-9]{4}"))) {
            val a = cleaned.substring(0, 2).toIntOrNull() ?: return null
            val b = cleaned.substring(2, 4).toIntOrNull() ?: return null
            if (a in 1..20 && b in 1..20) return minOf(a, b) to maxOf(a, b)
        }
        val nums = Regex("[0-9]+").findAll(cleaned).map { it.value.toInt() }.toList()
        if (nums.isEmpty()) return null
        return if (nums.size >= 2) {
            val a = minOf(nums[0], nums[1]); val b = maxOf(nums[0], nums[1])
            if (b - a > 6) nums[0] to nums[0] else a to b
        } else nums[0] to nums[0]
    }

    private fun collect(node: Any?, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                out.add(node)
                node.keys().forEach { collect(node.opt(it), out) }
            }
            is JSONArray -> for (i in 0 until node.length()) collect(node.opt(i), out)
        }
    }
}
