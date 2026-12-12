package com.example.assistantkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.AssistantApi
import com.example.assistantkit.data.LocalData
import com.example.assistantkit.data.ModelStore
import com.example.assistantkit.data.Schedule
import com.example.assistantkit.data.Providers

/**
 * 首页底部的助手指令。Key 和模型在「设置」页里配，这里只管说话。
 * 输入框是定高的，文字和光标垂直居中。
 */
@Composable
fun AssistantBar(
    localData: LocalData.Data,
    onLocalData: (LocalData.Data) -> Unit,
    schedule: Schedule,
    onScheduleChange: (Schedule) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val provider = Providers.deepseek
    val key = ModelStore.key(context, provider.id)
    val model = ModelStore.model(context, provider.id)

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // 只保留最近 30 句，长时间挂着也不会越攒越多
    var log by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    // 传给模型的历史（role 到 content），只保留最近若干轮，条数上限在设置里
    var history by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    val historyLimit = ModelStore.let { com.example.assistantkit.data.UiPrefs.historyLimit(context) }
    fun pushLog(vararg items: Pair<String, String>) {
        val next = log + items.toList()
        log = if (next.size > 30) next.takeLast(30) else next
    }
    var undo by remember { mutableStateOf<Pair<String, Int>?>(null) }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        if (key.isBlank()) {
            pushLog("提示" to "先去「设置」里填 DeepSeek 的 Key")
            return
        }
        busy = true
        input = ""
        pushLog("你" to text)
        val week = schedule.weekOf(java.time.LocalDate.now())
        val day = java.time.LocalDate.now().dayOfWeek.value
        val todayLessons = schedule.dayTimeline(day, week)
        val extra = buildString {
            append("\n当前教学周：")
            append(if (week == null) "未设置学期开始日" else "第 " + week + " 周")
            append("；今天是 ").append(java.time.LocalDate.now()).append("，周")
            append("一二三四五六日".getOrNull(day - 1))
            append("。")
            if (todayLessons.isEmpty()) {
                append("今天没有课。")
            } else {
                append("今天的课：")
                todayLessons.forEach { t ->
                    append("第").append(t.lesson.s1).append("-").append(t.lesson.s2).append("节 ")
                        .append(t.lesson.name).append("（").append(t.lesson.room).append("）；")
                }
            }
        }
        Thread {
            val cap = historyLimit.coerceIn(0, 20)
            val past = if (cap == 0) emptyList() else history.takeLast(cap)
            when (val outcome = AssistantApi.ask(provider, model, key, text, extraContext = extra, history = past)) {
                is AssistantApi.Outcome.Ok -> {
                    val r = outcome.result
                    var next = localData
                    val added = mutableListOf<String>()
                    if (r.todos.isNotEmpty()) {
                        next = next.plusTodos(r.todos)
                        r.todos.forEach { added.add("台账 · " + it.title) }
                    }
                    if (r.entries.isNotEmpty()) {
                        next = next.plusEntries(r.entries)
                        r.entries.forEach { added.add("账本 · " + it.item + " " + it.amount + " 元 · " + it.cat) }
                    }
                    var sched = schedule
                    if (r.reschedules.isNotEmpty()) {
                        r.reschedules.forEach { op ->
                            val (after, msg) = com.example.assistantkit.data.moveLesson(
                                sched, op.name,
                                op.fromWeek, op.fromDay, op.fromS1, op.fromS2,
                                op.toWeek, op.toDay, op.toS1, op.toS2
                            )
                            sched = after
                            added.add("调课 · " + msg)
                        }
                        com.example.assistantkit.data.ScheduleStore.save(context, sched)
                        onScheduleChange(sched)
                    }
                    if (added.isNotEmpty()) {
                        LocalData.save(context, next)
                        onLocalData(next)
                        undo = (if (r.entries.isNotEmpty()) "entry" else "todo") to
                            if (r.entries.isNotEmpty()) r.entries.size else r.todos.size
                    }
                    val turn = listOf(
                        "user" to text.take(200),
                        "assistant" to r.reply.ifBlank { "好的" }.take(300)
                    )
                    history = (history + turn).takeLast(40)
                    pushLog(*((listOf("助手" to ("【AI 生成】" + r.reply.ifBlank { "好的" })) + added.map { "已记" to it }).toTypedArray()))
                }
                is AssistantApi.Outcome.Err -> pushLog("出错" to outcome.message)
            }
            busy = false
        }.start()
    }

    fun undoLast() {
        val u = undo ?: return
        var next = localData
        repeat(u.second) {
            next = if (u.first == "entry") next.dropLastEntry() else next.dropLastTodo()
        }
        LocalData.save(context, next)
        onLocalData(next)
        pushLog("已撤销" to "最后那条删掉了")
        undo = null
    }

    GlassCard(modifier = modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("助手指令", fontSize = 13.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (key.isBlank()) "未填 Key · 去设置" else ModelStore.masked(key) + " · " + model,
                        fontSize = 10.sp,
                        color = Pal.t3
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "清除上下文",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk,
                        modifier = Modifier
                            .background(Pal.acSoft, RoundedCornerShape(7.dp))
                            .pressable {
                                history = emptyList()
                                log = emptyList()
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(Pal.bg, RoundedCornerShape(10.dp))
                        .border(1.dp, Pal.line, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(Modifier.padding(horizontal = 10.dp)) {
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1, lineHeight = 16.sp),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                Box(
                                    Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (input.isEmpty()) {
                                        Text(
                                            "例：午饭 12 块记吃饭 / 下周三交宪法作业",
                                            fontSize = 10.sp,
                                            color = Pal.t3
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    if (busy) "…" else "发送",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.surface,
                    modifier = Modifier
                        .background(if (busy) Pal.t3 else Pal.ac, RoundedCornerShape(10.dp))
                        .pressable { if (!busy) send() }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }

            if (log.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                log.takeLast(6).forEach { (who, text) ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .width(5.dp)
                                .height(5.dp)
                                .background(
                                    when (who) {
                                        "你" -> Pal.t3
                                        "助手" -> Pal.ac
                                        "已记" -> Pal.acInk
                                        else -> Pal.line
                                    },
                                    CircleShape
                                )
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text,
                            fontSize = 11.sp,
                            color = when (who) {
                                "出错", "提示" -> Pal.t3
                                else -> Pal.t1
                            },
                            lineHeight = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (undo != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "撤销刚才那条",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    modifier = Modifier
                        .background(Pal.acSoft, RoundedCornerShape(7.dp))
                        .pressable { undoLast() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
