package com.example.assistantkit.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.LedgerCats
import com.example.assistantkit.data.Ledger
import com.example.assistantkit.data.LedgerEntry
import com.example.assistantkit.data.LocalData
import java.util.Locale

private fun money(v: Double): String = String.format(Locale.US, "%.2f", v)

@Composable
fun LedgerScreen(
    ledger: Ledger,
    localEntries: List<LocalData.EntryRec> = emptyList(),
    onAddEntry: ((LocalData.EntryRec) -> Unit)? = null,
    onDeleteEntry: ((LocalData.EntryRec) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val l = ledger

    // 按大类汇总
    val cats = mutableListOf<Pair<String, Double>>()
    l.days.forEach { d -> d.entries.filterNot { it.isIncome }.forEach { e ->
        val i = cats.indexOfFirst { it.first == e.cat }
        if (i >= 0) cats[i] = cats[i].first to cats[i].second + e.amount
        else cats.add(e.cat to e.amount)
    } }
    cats.sortByDescending { it.second }
    val catTotal = cats.sumOf { it.second }.takeIf { it > 0 } ?: 1.0

    // 类别颜色按出现顺序从色板里取，类别名不写死；entries 里给了 color 就用数据里的
    fun colorFor(name: String): Color = Color(LedgerCats.color(name))

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Text(l.month, fontSize = 12.sp, color = Pal.t3)
        Spacer(Modifier.height(6.dp))
        Text("账本", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)

        Spacer(Modifier.height(18.dp))

        // 余额卡：深色渐变 + 投影
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(20.dp),
                    clip = false,
                    ambientColor = Color(0x300C2430),
                    spotColor = Color(0x440C2430)
                )
                .background(
                    Brush.linearGradient(listOf(Color(0xFF17353F), Color(0xFF0D4A5B))),
                    RoundedCornerShape(20.dp)
                )
                .padding(20.dp)
        ) {
            Column {
                Text(
                    "当前余额",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFA9C6D4),
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        money(l.balance),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.W800,
                        color = Color.White,
                        letterSpacing = (-1.2).sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .background(Color(0x33FF8A65), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "本月已花 " + money(l.expense),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFB59B)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row {
                    Col3("支出", money(l.expense))
                    Spacer(Modifier.width(28.dp))
                    Col3("收入", money(l.income))
                    Spacer(Modifier.width(28.dp))
                    Col3("上月结转", money(l.opening))
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // 分类占比
        GlassCard(radius = 16.dp, elevation = 12.dp) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("这个月花在哪", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                    Text(money(catTotal), fontSize = 11.sp, color = Pal.t3)
                }
                Spacer(Modifier.height(14.dp))
                cats.forEachIndexed { i, (name, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(colorFor(name), CircleShape))
                        Spacer(Modifier.width(9.dp))
                        Text(name, fontSize = 12.sp, color = Pal.t2, modifier = Modifier.width(38.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .weight(1f)
                                .height(9.dp)
                                .background(Pal.track, RoundedCornerShape(5.dp))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((amount / catTotal).toFloat().coerceIn(0.05f, 1f))
                                    .height(9.dp)
                                    .background(colorFor(name), RoundedCornerShape(5.dp))
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            money(amount),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.t2,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                    if (i < cats.size - 1) Spacer(Modifier.height(10.dp))
                }
            }
        }

        // 扇形图：放在「这个月花在哪」下面，同一份分类数据
        Spacer(Modifier.height(16.dp))

        GlassCard(radius = 16.dp, elevation = 12.dp) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text("分类占比", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                    Text(money(catTotal) + " 元", fontSize = 11.sp, color = Pal.t3)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryPie(
                        slices = cats.map { Triple(it.first, it.second, colorFor(it.first)) },
                        total = catTotal,
                        modifier = Modifier.size(132.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        cats.take(6).forEach { (name, amount) ->
                            Row(
                                Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(8.dp).background(colorFor(name), CircleShape))
                                Spacer(Modifier.width(7.dp))
                                Text(name, fontSize = 11.sp, color = Pal.t2, modifier = Modifier.weight(1f))
                                Text(
                                    (amount / catTotal * 100).toInt().toString() + "%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Pal.t2
                                )
                            }
                        }
                    }
                }
            }
        }

        // 流水
        l.days.forEach { d ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(d.date, fontSize = 13.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                    Spacer(Modifier.width(7.dp))
                    Text(d.weekday, fontSize = 11.sp, color = Pal.t3)
                }
                Text("−" + money(d.sum), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
            }
            d.entries.forEach { e ->
                val rec = localEntries.firstOrNull {
                    it.item == e.item && it.cat == e.cat && it.amount == e.amount && it.sub == e.sub
                }
                EntryRow(
                    e = e,
                    tint = e.color?.let { c -> Color(c) } ?: colorFor(e.cat),
                    deletable = rec != null && onDeleteEntry != null,
                    onDelete = { rec?.let { onDeleteEntry?.invoke(it) } }
                )
            }
        }

        if (onAddEntry != null) {
            Spacer(Modifier.height(16.dp))
            var showExpense by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Pal.bg, RoundedCornerShape(13.dp))
                    .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                    .pressable { showExpense = true }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("＋ 记一笔支出", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
            }
            if (showExpense) {
                ExpenseAddDialog(
                    onDismiss = { showExpense = false },
                    onConfirm = { itemName, amt, catName ->
                        onAddEntry(
                            LocalData.EntryRec(
                                iso = LocalData.todayIso(),
                                item = itemName,
                                cat = catName,
                                sub = "",
                                amount = amt,
                                kind = "expense"
                            )
                        )
                        showExpense = false
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            ManualAddCard(
                title = "＋ 记一笔收入",
                fields = listOf(
                    "amount" to "金额（元）",
                    "item" to "来源（生活费/兼职/红包…）"
                )
            ) { v ->
                val amount = v.getOrNull(0).orEmpty().trim().toDoubleOrNull()
                if (amount != null && amount > 0) {
                    onAddEntry(
                        LocalData.EntryRec(
                            iso = LocalData.todayIso(),
                            item = v.getOrNull(1).orEmpty().trim().ifBlank { "收入" },
                            cat = "其他",
                            sub = "",
                            amount = amount,
                            kind = "income"
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun Col3(k: String, v: String) {
    Column {
        Text(k, fontSize = 10.sp, color = Color(0xFF8FAEBD), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(v, fontSize = 15.sp, fontWeight = FontWeight.W800, color = Color.White)
    }
}

@Composable
private fun EntryRow(e: LedgerEntry, tint: Color, deletable: Boolean = false, onDelete: () -> Unit = {}) {
    val shown = if (e.isIncome) "+" + money(e.amount) else money(e.amount)
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        radius = 13.dp,
        elevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .background(tint.copy(alpha = 0.14f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(9.dp).background(tint, CircleShape))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.item, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                Spacer(Modifier.height(4.dp))
                Text(
                    e.cat + " · " + e.sub,
                    fontSize = 11.sp,
                    color = Pal.t3
                )
            }
            Text(
                shown,
                fontSize = 16.sp,
                fontWeight = FontWeight.W800,
                color = if (e.isIncome) Color(0xFF2E8B57) else Pal.t1
            )
            if (deletable) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(22.dp)
                        .background(Pal.track, CircleShape)
                        .pressable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
                }
            }
        }
    }
}

/** 分类扇形图：一圈按比例切，起点在十二点方向。 */
@Composable
private fun CategoryPie(
    slices: List<Triple<String, Double, Color>>,
    total: Double,
    modifier: Modifier = Modifier
) {
    val sum = if (total > 0) total else 1.0
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.34f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        var start = -90f
        if (slices.isEmpty()) {
            drawArc(
                color = PalCopy.track(),
                startAngle = start,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize
            )
        } else {
            slices.forEach { (_, amount, color) ->
                val sweep = (amount / sum * 360.0).toFloat().coerceAtLeast(0.6f)
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = arcSize,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = strokeWidth,
                        cap = androidx.compose.ui.graphics.StrokeCap.Butt
                    )
                )
                start += sweep
            }
        }
    }
}

private object PalCopy {
    fun track() = androidx.compose.ui.graphics.Color(0xFFEDEFF1)
}

/**
 * 记一笔支出：事由和金额照填，分类点标签选。
 * 以前分类是个输入框，靠 LedgerCats.normalize 猜着归并，输错就静默落到「其他」；
 * 现在直接点，颜色用的就是分类统计里那一套，选哪个就是哪个。
 */
@Composable
private fun ExpenseAddDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String) -> Unit
) {
    var item by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(LedgerCats.NAMES.first()) }

    NoScrimDialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .background(Pal.surface, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Text("记一笔支出", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Spacer(Modifier.height(12.dp))
            LedgerField("事由", item) { item = it }
            Spacer(Modifier.height(8.dp))
            LedgerField("金额（元）", amountText) { amountText = it }
            Spacer(Modifier.height(12.dp))
            Text("分类", fontSize = 10.sp, color = Pal.t3)
            Spacer(Modifier.height(6.dp))
            LedgerCats.NAMES.chunked(4).forEach { rowCats ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowCats.forEach { name -> CatChip(name, cat == name) { cat = name } }
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(6.dp))
            val amount = amountText.trim().toDoubleOrNull()
            val ok = amount != null && amount > 0
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "取消",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier.pressable { onDismiss() }.padding(8.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "保存",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ok) Pal.surface else Pal.t3,
                    modifier = Modifier
                        .background(if (ok) Pal.ac else Pal.track, RoundedCornerShape(9.dp))
                        .pressable {
                            val a = amountText.trim().toDoubleOrNull()
                            if (a != null && a > 0) {
                                onConfirm(item.trim().ifBlank { "未命名支出" }, a, cat)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun CatChip(name: String, on: Boolean, onClick: () -> Unit) {
    val c = Color(LedgerCats.color(name))
    Text(
        name,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (on) Color.White else c,
        modifier = Modifier
            .background(if (on) c else c.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun LedgerField(label: String, value: String, onChange: (String) -> Unit) {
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