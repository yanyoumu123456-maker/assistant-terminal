package com.example.assistantkit.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.LocalData
import com.example.assistantkit.data.Todo

/**
 * 台账：六档按截止远近分组，只做展示与操作，分档口径统一交给 TodoLevels。
 * 只接收它自己那份待办，不拿整份 Board：删一条不会牵动别的页面。
 */
@Composable
fun TodoScreen(
    todos: List<Todo>,
    localTodos: List<LocalData.TodoRec> = emptyList(),
    onAddTodo: ((LocalData.TodoRec) -> Unit)? = null,
    onDeleteTodo: ((LocalData.TodoRec) -> Unit)? = null,
    onDoneTodo: ((LocalData.TodoRec) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val buckets = remember(todos) {
        TodoLevels.ORDER.map { name ->
            name to todos.filter { TodoLevels.of(it.daysLeft) == name }
        }
    }
    // 本地记录按内容建索引，避免每行都线性查找一遍
    val recIndex = remember(localTodos) {
        localTodos.associateBy { it.title + "|" + it.sub + "|" + it.daysLeft }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp
        )
    ) {
        item(key = "head") {
            Column {
                Text("共 " + todos.size + " 条", fontSize = 12.sp, color = Pal.t3)
                Spacer(Modifier.height(6.dp))
                Text("台账", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(16.dp))
            }
        }

        buckets.forEach { (name, items) ->
            item(key = "bh-" + name) { BucketHead(name, items.size) }
            if (items.isEmpty()) {
                item(key = "empty-" + name) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                            .background(Color(0x66FFFFFF), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("没有", fontSize = 11.sp, color = Pal.t3)
                    }
                }
            } else {
                items(
                    count = items.size,
                    key = { i -> name + "|" + items[i].title + "|" + items[i].daysLeft + "|" + items[i].sub }
                ) { i ->
                    // 这一层只负责位移动画：卡片带投影，淡入淡出会闪

                    val t = items[i]
                    val rec = recIndex[t.title + "|" + t.sub + "|" + t.daysLeft]
                    Box(
                        Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = androidx.compose.animation.core.spring(
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
                            )
                        )
                    ) {
                        TodoRow(
                            todo = t,
                            rec = rec,
                            onDone = { rec?.let { onDoneTodo?.invoke(it) } },
                            onDelete = { rec?.let { onDeleteTodo?.invoke(it) } }
                        )
                    }
                }
            }
            item(key = "gap-" + name) { Spacer(Modifier.height(18.dp)) }
        }

        if (onAddTodo != null) {
            item(key = "add") {
                var showAdd by remember { mutableStateOf(false) }
                Column {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Pal.surface, RoundedCornerShape(13.dp))
                            .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                            .pressable { showAdd = true }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("＋ 加一条台账", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
                    }
                }
                if (showAdd) {
                    TodoAddDialog(
                        onDismiss = { showAdd = false },
                        onConfirm = { title, sub, days ->
                            onAddTodo(LocalData.TodoRec(title, sub, days))
                            showAdd = false
                        }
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
private fun TodoRow(
    todo: Todo,
    rec: LocalData.TodoRec?,
    onDone: () -> Unit,
    onDelete: () -> Unit
) {
    Box(Modifier.fillMaxWidth()) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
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
                                    todo.daysLeft == 0 -> "今天到期"
                                    else -> "还有 " + todo.daysLeft + " 天"
                                }
                            },
                            fontSize = 11.sp,
                            color = Pal.t3
                        )
                    }
                    val level = TodoLevels.of(todo.daysLeft)
                    val levelColor = TodoLevels.color(level)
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
                                .pressable(onClick = onDone),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .size(22.dp)
                                .background(Pal.track, CircleShape)
                                .pressable(onClick = onDelete),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
                        }
                    }
                }
            }
        }
    }
}

/** 台账分档口径：逾期、今天、明天、临近（两到七天）、远期（八天以上）、无期（没填截止日）。 */
object TodoLevels {

    val ORDER = listOf("逾期", "今天", "明天", "临近", "远期", "无期")

    private val COLORS = mapOf(
        "逾期" to 0xFFEF4444,
        "今天" to 0xFFF97316,
        "明天" to 0xFFEAB308,
        "临近" to 0xFF06B6D4,
        "远期" to 0xFF94A3B8,
        "无期" to 0xFFB9B2A6
    )

    fun of(daysLeft: Int): String = when {
        daysLeft < 0 -> "逾期"
        daysLeft == 0 -> "今天"
        daysLeft == 1 -> "明天"
        daysLeft in 2..7 -> "临近"
        daysLeft in 8..998 -> "远期"
        else -> "无期"
    }

    fun color(name: String): Color = Color(COLORS[name] ?: 0xFF94A3B8)

    fun badge(daysLeft: Int): String = when {
        daysLeft >= 999 -> "无限制"
        daysLeft < 0 -> "逾期 " + (-daysLeft) + " 天"
        daysLeft == 0 -> "今日"
        daysLeft == 1 -> "明日"
        else -> daysLeft.toString() + " 天"
    }
}

/** 手填台账：事项、补充，档位直接点标签，不用算天数。 */
@Composable
private fun TodoAddDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var sub by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("今天") }

    val levels = listOf("逾期" to -1, "今天" to 0, "明天" to 1, "临近" to 3, "远期" to 10, "无限制" to 999)

    NoScrimDialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .background(Pal.surface, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Text("加一条台账", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Spacer(Modifier.height(12.dp))
            DialogField("事项", title) { title = it }
            Spacer(Modifier.height(8.dp))
            DialogField("补充说明", sub) { sub = it }
            Spacer(Modifier.height(12.dp))
            Text("什么时候到期", fontSize = 10.sp, color = Pal.t3)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                levels.take(3).forEach { (name, _) -> LevelChip(name, level == name) { level = name } }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                levels.drop(3).forEach { (name, _) -> LevelChip(name, level == name) { level = name } }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "取消",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier.pressable(onClick = onDismiss).padding(8.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "保存",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.surface,
                    modifier = Modifier
                        .background(Pal.ac, RoundedCornerShape(9.dp))
                        .pressable {
                            val days = levels.firstOrNull { it.first == level }?.second ?: 0
                            if (title.trim().isNotEmpty()) onConfirm(title.trim(), sub.trim(), days)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun LevelChip(name: String, on: Boolean, onClick: () -> Unit) {
    val color = TodoLevels.color(if (name == "无限制") "无期" else name)
    Text(
        name,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (on) Pal.surface else color,
        modifier = Modifier
            .background(if (on) color else color.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun DialogField(label: String, value: String, onChange: (String) -> Unit) {
    Column {
        Text(label, fontSize = 10.sp, color = Pal.t3)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(Pal.bg, RoundedCornerShape(9.dp))
                .border(1.dp, Pal.line, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.padding(horizontal = 10.dp)) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
