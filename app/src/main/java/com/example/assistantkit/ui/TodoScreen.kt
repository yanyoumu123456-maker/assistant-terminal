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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.LocalData
import com.example.assistantkit.data.Todo

/**
 * 台账页。不再按分组显示，只按日期分五档：逾期 / 今天 / 一周内 / 长期 / 无期限。
 * daysLeft 约定：小于零是逾期，零是今天，一到七是一周内，八到 998 是长期，999 及以上当无期限。
 * 助手指令关掉时，底部有手填入口；自己加进来的条目可以删。
 */
@Composable
fun TodoScreen(
    snap: Board,
    localTodos: List<LocalData.TodoRec> = emptyList(),
    onAddTodo: ((LocalData.TodoRec) -> Unit)? = null,
    onDeleteTodo: ((LocalData.TodoRec) -> Unit)? = null,
    onDoneTodo: ((LocalData.TodoRec) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val buckets = TodoLevels.ORDER.map { name ->
        name to snap.todos.filter { TodoLevels.of(it.daysLeft) == name }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Text("共 " + snap.todos.size + " 条", fontSize = 12.sp, color = Pal.t3)
        Spacer(Modifier.height(6.dp))
        Text("台账", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)

        Spacer(Modifier.height(16.dp))

        buckets.forEach { (name, items) ->
            BucketHead(name, items.size)
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                        .background(Color(0x66FFFFFF), RoundedCornerShape(13.dp))
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("没有", fontSize = 11.sp, color = Pal.t3)
                }
            } else {
                items.forEach { t ->
                    val rec = localTodos.firstOrNull {
                        it.title == t.title && it.sub == t.sub && it.daysLeft == t.daysLeft
                    }
                    TodoRow(
                        todo = t,
                        rec = rec,
                        onDone = { rec?.let { onDoneTodo?.invoke(it) } },
                        onDelete = { rec?.let { onDeleteTodo?.invoke(it) } }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (onAddTodo != null) {
            ManualAddCard(
                title = "＋ 加一条台账",
                fields = listOf(
                    "title" to "事项",
                    "sub" to "补充说明",
                    "daysLeft" to "几天后到期（不填=无期限）"
                )
            ) { v ->
                val title = v.getOrNull(0).orEmpty().trim()
                if (title.isNotEmpty()) {
                    val days = v.getOrNull(2).orEmpty().trim().toIntOrNull() ?: 999
                    onAddTodo(
                        LocalData.TodoRec(
                            title = title,
                            sub = v.getOrNull(1).orEmpty().trim(),
                            daysLeft = if (days < 0) 0 else days
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun BucketHead(name: String, count: Int) {
    val color = TodoLevels.color(name)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(14.dp).background(color, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(7.dp))
            Text(name, fontSize = 14.sp, fontWeight = FontWeight.W800, color = Pal.t2, letterSpacing = 0.5.sp)
            Spacer(Modifier.width(7.dp))
            Text(
                count.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Pal.t2,
                modifier = Modifier
                    .background(Pal.track, RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun TodoRow(todo: Todo, rec: LocalData.TodoRec?, onDone: () -> Unit, onDelete: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        radius = 14.dp,
        elevation = 7.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(46.dp)
                    .background(TodoLevels.color(TodoLevels.of(todo.daysLeft)), RoundedCornerShape(2.dp))
            )
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(todo.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        todo.sub.ifBlank {
                            when {
                                todo.daysLeft >= 999 -> "无期限"
                                todo.daysLeft < 0 -> "已逾期"
                                else -> "还有 " + todo.daysLeft + " 天"
                            }
                        },
                        fontSize = 11.sp,
                        color = Pal.t3
                    )
                }
                val levelColor = TodoLevels.color(TodoLevels.of(todo.daysLeft))
                Text(
                    TodoLevels.badge(todo.daysLeft),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.W800,
                    color = levelColor,
                    modifier = Modifier
                        .background(levelColor.copy(alpha = 0.12f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
                if (rec != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(22.dp)
                            .background(Pal.acSoft, CircleShape)
                            .clickable(onClick = onDone),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
                    }
                }
                if (rec != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(22.dp)
                            .background(Pal.track, CircleShape)
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
                    }
                }
            }
        }
    }
}

/**
 * 台账分档，口径照电脑上那份助手终端（D:\dsh2\si-learn\assistant.html + qq-bridge\terminal_api.py）：
 * 逾期、今天、明天、临近（两到七天）、远期（八天以上）、无期（没填截止日）。
 * 天数约定：999 及以上当作没填。配色也照它来。
 */
object TodoLevels {

    val ORDER = listOf("逾期", "今天", "明天", "临近", "远期", "无期")

    private val COLORS = mapOf(
        "逾期" to 0xFFEF4444,
        "今天" to 0xFFF97316,
        "明天" to 0xFFEAB308,
        "临近" to 0xFF06B6D4,
        "远期" to 0xFF94A3B8,
        "无期" to 0xFFD8D2C6
    )

    fun of(daysLeft: Int): String = when {
        daysLeft >= 999 -> "无期"
        daysLeft < 0 -> "逾期"
        daysLeft == 0 -> "今天"
        daysLeft == 1 -> "明天"
        daysLeft <= 7 -> "临近"
        else -> "远期"
    }

    fun color(level: String): Color = Color(COLORS[level] ?: 0xFF94A3B8)

    fun badge(daysLeft: Int): String = when {
        daysLeft >= 999 -> "无期限"
        daysLeft < 0 -> "逾期 " + (-daysLeft) + " 天"
        daysLeft == 0 -> "今天到期"
        else -> daysLeft.toString() + " 天后"
    }
}