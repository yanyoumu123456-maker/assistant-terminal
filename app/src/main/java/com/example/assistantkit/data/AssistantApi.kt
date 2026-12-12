package com.example.assistantkit.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 助手指令：一句话交给模型，模型只回结构化 JSON，App 照着执行。
 *
 * 走 OpenAI 兼容的 /chat/completions，DeepSeek 官方就吃这套；
 * response_format 设成 json_object，逼它别输出自由文本。
 * 报错按状态码翻译成人话，402 直接说余额不足。
 */
object AssistantApi {

    private const val TIMEOUT_MS = 20000

    data class Reschedule(
        val name: String,
        val fromWeek: Int,
        val fromDay: Int,
        val fromS1: Int,
        val fromS2: Int,
        val toWeek: Int,
        val toDay: Int,
        val toS1: Int,
        val toS2: Int
    )

    data class Result(
        val reply: String,
        val todos: List<LocalData.TodoRec>,
        val entries: List<LocalData.EntryRec>,
        val reschedules: List<Reschedule> = emptyList()
    )

    sealed class Outcome {
        data class Ok(val result: Result) : Outcome()
        data class Err(val message: String) : Outcome()
    }

    private fun systemPrompt(today: LocalDate, extra: String): String {
        val dateText = today.toString()
        return """
            你是一个手机看板 App 的指令解析器。用户用一句话交办事情，你只输出 JSON，不要额外的文字。
            输出格式（字段按需给，没有就给空数组）：
            {"reply":"给用户看的一句话，简短","todos":[{"title":"事项","sub":"补充说明","daysLeft":3}],"entries":[{"amount":12.5,"item":"午饭","cat":"吃饭","sub":"备注"}]}
            规则：
            - 今天是 $dateText，用户说「明天」「下周三」这类相对日期时，换算成距今天的天数写进 daysLeft，不要写日期字符串。
            - 用户没有说时间限制的，就不要给 daysLeft 这个字段，它会当作「无限制」，不要硬填 0。
            - 金额只认用户说过的数字，不要自己编。分类只能从这些里选一个：${LedgerCats.forPrompt()}，不在这几类就填「其他」。
            - 只是聊天或者问问题，就把 todos 和 entries 都留空，回答写在 reply 里。
            - 不确定就不要写动作，宁可问回去。
            - 要调课时给 reschedules 数组，每项：
              {"name":"课程名","fromWeek":8,"fromDay":3,"fromS1":3,"fromS2":4,"toWeek":9,"toDay":5,"toS1":5,"toS2":6}
              星期用 1-7，节次用数字，周次用教学周序号；不确定是哪一周就问回去，不要瞎填。
            - 记收入时给 entries 里那一项加 "type":"income"。
            $extra
        """.trimIndent()
    }

    fun ask(
        provider: Provider,
        model: String,
        key: String,
        userText: String,
        today: LocalDate = LocalDate.now(),
        extraContext: String = "",
        history: List<Pair<String, String>> = emptyList()
    ): Outcome {
        if (key.isBlank()) return Outcome.Err("还没填 API Key")
        if (userText.isBlank()) return Outcome.Err("说一句话再发")

        val body = JSONObject().apply {
            put("model", model)
            put("stream", false)
            put("temperature", 0)
            put("max_tokens", 800)
            put("response_format", JSONObject().put("type", "json_object"))
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt(today, extraContext)))
                    history.forEach { (role, content) ->
                        if (content.isNotBlank()) {
                            put(JSONObject().put("role", role).put("content", content))
                        }
                    }
                    put(JSONObject().put("role", "user").put("content", userText))
                }
            )
        }

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(provider.baseUrl.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer " + key.trim())
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errText = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                AppLog.d("assistant", "HTTP " + code + "：" + errText.take(120))
                return Outcome.Err(explain(code, errText))
            }

            val text = conn.inputStream.bufferedReader().use { it.readText() }
            parse(text)
        } catch (e: Exception) {
            Outcome.Err("连不上：" + (e.message ?: e.javaClass.simpleName))
        } finally {
            try { conn?.disconnect() } catch (e: Exception) { }
        }
    }

    private fun explain(code: Int, body: String): String = when (code) {
        401 -> "Key 不对，检查一下有没有粘全"
        402 -> "余额不足，去 DeepSeek 平台充值后再用"
        429 -> "请求太频繁，等一会儿再发"
        400 -> "请求被拒，可能是模型名变了"
        500, 502, 503, 504 -> "服务端暂时故障，稍后再试"
        else -> "出错了（HTTP " + code + "）"
    }

    private fun parse(raw: String): Outcome {
        val content = try {
            JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        } catch (e: Exception) {
            return Outcome.Err("返回格式看不懂，可能是模型没按 JSON 回")
        }

        val obj = try {
            JSONObject(extractJson(content))
        } catch (e: Exception) {
            return Outcome.Err("返回的不是 JSON：" + content.take(80))
        }

        val todos = mutableListOf<LocalData.TodoRec>()
        obj.optJSONArray("todos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                if (title.isEmpty()) continue
                todos.add(
                    LocalData.newTodo(
                        title = title,
                        sub = o.optString("sub").trim(),
                        daysLeft = o.optInt("daysLeft", 999).let { if (it <= 0 && !o.has("daysLeft")) 999 else maxOf(it, 0) },
                        existing = todos
                    )
                )
            }
        }

        val iso = LocalData.todayIso()
        val entries = mutableListOf<LocalData.EntryRec>()
        obj.optJSONArray("entries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val amount = o.optDouble("amount", Double.NaN)
                if (amount.isNaN() || amount <= 0.0) continue
                entries.add(
                    LocalData.EntryRec(
                        iso = iso,
                        item = o.optString("item").trim().ifBlank { "未命名支出" },
                        cat = LedgerCats.normalize(o.optString("cat")),
                        sub = o.optString("sub").trim(),
                        amount = amount,
                        kind = if (o.optString("type") == "income") "income" else "expense"
                    )
                )
            }
        }

        val reschedules = mutableListOf<Reschedule>()
        obj.optJSONArray("reschedules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                val fw = o.optInt("fromWeek", -1)
                val fd = o.optInt("fromDay", -1)
                val fs1 = o.optInt("fromS1", -1)
                val fs2 = o.optInt("fromS2", fs1)
                val tw = o.optInt("toWeek", -1)
                val td = o.optInt("toDay", -1)
                val ts1 = o.optInt("toS1", -1)
                val ts2 = o.optInt("toS2", ts1)
                if (name.isEmpty() || fw <= 0 || fd !in 1..7 || fs1 <= 0 || tw <= 0 || td !in 1..7 || ts1 <= 0) continue
                reschedules.add(Reschedule(name, fw, fd, fs1, fs2, tw, td, ts1, ts2))
            }
        }

        return Outcome.Ok(Result(obj.optString("reply").trim(), todos, entries, reschedules))
    }

    /** 模型偶尔会包一层 ```json，剥掉。 */
    private fun extractJson(text: String): String {
        val t = text.trim()
        val start = t.indexOf('{')
        val end = t.lastIndexOf('}')
        return if (start >= 0 && end > start) t.substring(start, end + 1) else t
    }
}
