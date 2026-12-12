package com.example.assistantkit.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.Schedule
import com.example.assistantkit.data.ScheduleCsv
import com.example.assistantkit.data.ScheduleStore

/**
 * 课表页。
 *
 * 有导入的课表（CSV）就按导入数据渲染：行是节次（来自 board.json 的 periods），列是星期。
 * 还没导入就退回 board.json 里的示例课表。
 * 右上角「教务导入」：内嵌浏览器登录教务，直接取课表接口的数据。
 */

private val DAY_NAMES = listOf("一", "二", "三", "四", "五", "六", "日")
private const val ROW_HEIGHT = 64

@Composable
fun TimetableScreen(
    board: Board,
    schedule: Schedule,
    modifier: Modifier = Modifier,
    onOpenMap: (String) -> Unit = {},
    onScheduleChange: (Schedule) -> Unit = {}
) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var showWeb by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<com.example.assistantkit.data.Lesson>?>(null) }
    var pendingTerm by remember { mutableStateOf(schedule.termStart) }
    var pendingNote by remember { mutableStateOf("") }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        Thread {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            }.getOrNull()
            if (text == null) {
                message = "读不到这个文件"
                return@Thread
            }
            val (lessons, bad) = ScheduleCsv.parse(text)
            if (lessons.isEmpty()) {
                message = "没解析出课程，检查是否七列"
                return@Thread
            }
            pendingNote = if (bad.isEmpty()) "" else "跳过 " + bad.size + " 行没认出"
            pending = lessons
            message = "解析到 " + lessons.size + " 门课，填开学日期后保存"
        }.start()
    }

    val now = rememberNow()
    val currentWeek = schedule.weekOf(now.toLocalDate())
    var pickedWeek by remember { mutableStateOf<Int?>(null) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<com.example.assistantkit.data.Lesson?>(null) }
    var showTerm by remember { mutableStateOf(false) }
    var termDraft by remember { mutableStateOf(schedule.termStart) }
    val maxWeek = maxOf(
        currentWeek ?: 1,
        schedule.lessons.flatMap { it.weeks }.maxOrNull() ?: 1,
        16
    ).coerceAtLeast(1)
    val week = pickedWeek?.coerceIn(1, maxWeek) ?: currentWeek
    val dayCount = maxOf(5, schedule.lessons.maxOfOrNull { it.day } ?: 5).coerceAtMost(DAY_NAMES.size)
    val periodCount = maxOf(
        schedule.periods.maxOfOrNull { it.index } ?: 12,
        schedule.lessons.maxOfOrNull { it.s2 } ?: 12,
        12
    ).coerceIn(1, 20)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.padding(start = 4.dp).weight(1f)) {
                val label = if (schedule.termStart.isNotBlank()) {
                    if (week != null) "第 " + week + " 教学周" else "学期日期未设置"
                } else {
                    "未设置学期开始日，按全部周次显示"
                }
                Text(label, fontSize = 12.sp, color = Pal.t3)
                Spacer(Modifier.height(6.dp))
                Text("课表", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (schedule.isEmpty) "还没有导入课表" else "本周 " + weekLessons(schedule, week).size + " 节",
                    fontSize = 12.sp,
                    color = Pal.t2
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "开学日期",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    modifier = Modifier
                        .background(Pal.acSoft, RoundedCornerShape(8.dp))
                        .pressable { showTerm = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "教务导入",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    modifier = Modifier
                        .background(Pal.acSoft, RoundedCornerShape(8.dp))
                        .pressable { showWeb = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )

            }
        }

        if (!schedule.isEmpty) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Pal.surface, RoundedCornerShape(11.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeekStep("‹", enabled = week != null && week > 1) {
                    pickedWeek = ((week ?: 1) - 1).coerceAtLeast(1)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .pressable { showWeekPicker = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (week == null) "全部周次" else "第 " + week + " 周（点这里选周）",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.W800,
                        color = Pal.t1
                    )
                }
                WeekStep("›", enabled = week != null && week < maxWeek) {
                    pickedWeek = ((week ?: 1) + 1).coerceAtMost(maxWeek)
                }
                if (currentWeek != null && week != currentWeek) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "回到本周",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk,
                        modifier = Modifier
                            .background(Pal.acSoft, RoundedCornerShape(7.dp))
                            .pressable { pickedWeek = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(message, fontSize = 11.sp, color = Pal.acInk)
        }

        Spacer(Modifier.height(18.dp))

        if (schedule.isEmpty) {
            EmptyTimetable(board, onOpenMap)
        } else {
            ImportedGrid(schedule, week, dayCount, periodCount, onLessonClick = { detail = it })
            UnresolvedLessons(schedule) { detail = it }
        }
    }

    if (showTerm) {
        NoScrimDialog(onDismissRequest = { showTerm = false }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text("开学日期", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(4.dp))
                Text("第一周的周一，用来算教学周", fontSize = 10.sp, color = Pal.t3)
                Spacer(Modifier.height(12.dp))
                TermStartRow(value = termDraft, onChange = { termDraft = it })
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "取消",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier.pressable { showTerm = false }.padding(8.dp)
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
                                val t = com.example.assistantkit.data.normalizeDate(termDraft) ?: ""
                                val next = schedule.copy(termStart = t)
                                com.example.assistantkit.data.ScheduleStore.save(context, next)
                                onScheduleChange(next)
                                pickedWeek = null
                                com.example.assistantkit.data.AppLog.d("schedule", "开学日期改为 " + t)
                                showTerm = false
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }

    val shown = detail
    if (shown != null) {
        LessonDetailDialog(
            lesson = shown,
            onDismiss = { detail = null },
            onOpenMap = { onOpenMap(shown.room) },
            onSave = { edited ->
                val next = schedule.copy(
                    lessons = schedule.lessons.map { l ->
                        if (l == shown) edited else l
                    }
                )
                com.example.assistantkit.data.ScheduleStore.save(context, next)
                onScheduleChange(next)
                detail = null
            }
        )
    }

    if (showWeekPicker) {
        NoScrimDialog(onDismissRequest = { showWeekPicker = false }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text("跳到第几周", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(10.dp))
                Column(Modifier.height(280.dp).verticalScroll(rememberScrollState())) {
                    (1..maxWeek).chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { w ->
                                val on = week == w
                                Text(
                                    w.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (on) Pal.surface else Pal.t2,
                                    modifier = Modifier
                                        .width(48.dp)
                                        .background(
                                            if (on) Pal.ac else if (w == currentWeek) Pal.acSoft else Pal.bg,
                                            RoundedCornerShape(9.dp)
                                        )
                                        .pressable {
                                            pickedWeek = w
                                            showWeekPicker = false
                                        }
                                        .padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "浅蓝是当前教学周",
                    fontSize = 10.sp,
                    color = Pal.t3
                )
            }
        }
    }

    if (showWeb) {
        WebImportDialog(
            termStartDefault = schedule.termStart,
            onClose = { showWeb = false },
            onLessons = { lessons, term ->
                val next = schedule.copy(lessons = lessons, termStart = term)
                ScheduleStore.save(context, next)
                onScheduleChange(next)
                pickedWeek = null
                message = ""
                showWeb = false
            }
        )
    }

    val toSave = pending
    if (toSave != null) {
        NoScrimDialog(onDismissRequest = { pending = null }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text("导入 " + toSave.size + " 门课", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                if (pendingNote.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(pendingNote, fontSize = 11.sp, color = Pal.t3)
                }
                Spacer(Modifier.height(12.dp))
                TermStartRow(
                    value = pendingTerm,
                    onChange = { pendingTerm = it },
                    hint = "2026-09-07"
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "取消",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier.pressable { pending = null }.padding(8.dp)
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
                                val term = com.example.assistantkit.data.normalizeDate(pendingTerm)
                                if (term == null) {
                                    pendingNote = "开学日期格式不对，写成 2026-09-07"
                                } else {
                                    val next = schedule.copy(lessons = toSave, termStart = term)
                                    ScheduleStore.save(context, next)
                                    onScheduleChange(next)
                                    message = ""
                                    pickedWeek = null
                                    pending = null
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

private fun weekLessons(schedule: Schedule, week: Int?): List<com.example.assistantkit.data.Lesson> =
    schedule.lessons.filter { it.weeks.isNotEmpty() && (week == null || it.weeks.contains(week)) }

/**
 * 周次没认出来的课不在格子里按每周显示，改在网格下面列出来。
 * 点一条打开详情，里面的「改这一节」能手动把周次补上；补完它就进格子，这条自己消失。
 */
@Composable
private fun UnresolvedLessons(
    schedule: Schedule,
    onPick: (com.example.assistantkit.data.Lesson) -> Unit
) {
    val unknown = schedule.lessons
        .filter { it.weeksUnknown }
        .distinctBy { it.name + "/" + it.day + "/" + it.s1 + "/" + it.s2 }
    if (unknown.isEmpty()) return

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
    ) {
        Text(
            "周次没认出来的课（" + unknown.size + " 条）",
            fontSize = 13.sp,
            fontWeight = FontWeight.W800,
            color = Pal.t1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "这几门不放进上面的格子，点一条可以手动把周次补上",
            fontSize = 10.sp,
            color = Pal.t3
        )
        Spacer(Modifier.height(10.dp))
        unknown.forEach { l ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .background(Pal.surface, RoundedCornerShape(11.dp))
                    .border(1.dp, Pal.line, RoundedCornerShape(11.dp))
                    .pressable { onPick(l) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(l.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "周" + ("一二三四五六日".getOrNull(l.day - 1)?.toString() ?: "?") +
                                " 第 " + l.s1 + "-" + l.s2 + " 节" +
                                if (l.raw.isBlank()) "" else "　·　" + l.raw,
                            fontSize = 10.sp,
                            color = Pal.t3
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("补周次", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "修复请联系开发者 QQ：3240374564",
            fontSize = 10.sp,
            color = Pal.t3
        )
    }
}

@Composable
private fun ImportedGrid(
    schedule: Schedule,
    week: Int?,
    dayCount: Int,
    periodCount: Int,
    onLessonClick: (com.example.assistantkit.data.Lesson) -> Unit
) {
    val allNames = schedule.lessons.map { it.name }.distinct()

    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.width(44.dp))
        val todayDow = java.time.LocalDate.now().dayOfWeek.value
        DAY_NAMES.take(dayCount).forEachIndexed { i, n ->
            val isToday = (i + 1) == todayDow
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    n,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.W800,
                    color = if (isToday) Pal.surface else Pal.t3,
                    modifier = if (isToday) {
                        Modifier
                            .background(Pal.ac, RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    } else Modifier
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.width(44.dp)) {
            (1..periodCount).forEach { p ->
                val period = schedule.period(p)
                Box(Modifier.height(ROW_HEIGHT.dp).fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp, end = 6.dp)) {
                        Text(p.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
                        if (period != null) {
                            Text(period.start, fontSize = 8.sp, color = Pal.t3.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }

        (1..dayCount).forEach { day ->
            Column(Modifier.weight(1f).padding(horizontal = 2.5.dp)) {
                val todayLessons = schedule.lessonsOn(day, week)
                var p = 1
                while (p <= periodCount) {
                    val lesson = todayLessons.firstOrNull { it.s1 == p }
                        ?: todayLessons.firstOrNull { it.s1 <= p && p <= it.s2 }
                    if (lesson != null && lesson.s1 == p) {
                        val span = (lesson.s2 - lesson.s1 + 1).coerceAtMost(periodCount - p + 1)
                        val p1 = schedule.period(lesson.s1)
                        val p2 = schedule.period(lesson.s2)
                        val timeText = if (p1 != null && p2 != null) p1.start + "-" + p2.end else ""
                        ClassBlock(
                            name = lesson.name,
                            room = lesson.room,
                            timeText = timeText,
                            span = span,
                            color = lessonColor(allNames, lesson.name),
                            onClick = { onLessonClick(lesson) }
                        )
                        p += span
                    } else if (lesson != null) {
                        // 被上面的跨节课程覆盖，这块高度已经算进去了
                        p += 1
                    } else {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((ROW_HEIGHT - 6).dp)
                                .background(Pal.track.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.height(5.dp))
                        p += 1
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassBlock(
    name: String,
    room: String,
    timeText: String = "",
    span: Int,
    color: Color,
    onClick: () -> Unit
) {
    var pressAt by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val ring by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressAt != null) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(900),
        label = "ring"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((ROW_HEIGHT * span - 5).dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        pressAt = offset
                        tryAwaitRelease()
                        pressAt = null
                    },
                    onTap = { onClick() }
                )
            }
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
    ) {
        // 按下处扩散的圆环
        val at = pressAt
        if (at != null) {
            androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                val maxR = size.minDimension * 0.9f
                drawCircle(
                    color = color.copy(alpha = 0.25f * (1f - ring)),
                    radius = maxR * (0.15f + 0.85f * ring),
                    center = androidx.compose.ui.geometry.Offset(at.x.coerceIn(0f, size.width), at.y.coerceIn(0f, size.height)),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                )
            }
        }

        // 左边一条纯色竖条，颜色只在这里和底色里出现
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(color, RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))
        )
        Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 7.dp, bottom = 6.dp)) {
            Text(
                name,
                fontSize = 11.sp,
                fontWeight = FontWeight.W800,
                color = Pal.t1,
                lineHeight = 15.sp,
                maxLines = if (span > 1) 4 else 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                room,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Pal.t2.copy(alpha = 0.75f)
            )
            if (timeText.isNotBlank() && span > 1) {
                Spacer(Modifier.height(2.dp))
                Text(
                    timeText,
                    fontSize = 8.sp,
                    color = Pal.t3,
                    lineHeight = 10.sp
                )
            }
        }
    }
    Spacer(Modifier.height(5.dp))
}

/** 没导入课表时：显示 board.json 里的示例课表，并提示怎么导入。 */
@Composable
private fun EmptyTimetable(board: Board, onOpenMap: (String) -> Unit) {
    if (board.timetable.isEmpty()) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, Pal.line, RoundedCornerShape(14.dp))
                .background(Color(0x66FFFFFF), RoundedCornerShape(14.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("点右上角「教务导入」", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
            Spacer(Modifier.height(6.dp))
            Text(
                "登录教务系统后点「读取课表」，会直接取你在教务里的课表",
                fontSize = 11.sp,
                color = Pal.t3.copy(alpha = 0.85f)
            )
        }
        return
    }

    val slots = board.slots
    val dayCount = 5
    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.width(44.dp))
        DAY_NAMES.take(dayCount).forEach { n ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(n, fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t3)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    slots.forEach { slot ->
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.TopEnd) {
                Text(
                    slot,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t3,
                    modifier = Modifier.padding(top = 6.dp, end = 6.dp)
                )
            }
            (1..dayCount).forEach { d ->
                val cls = board.timetable.firstOrNull { it.day == d && it.start == slot }
                Box(Modifier.weight(1f).padding(horizontal = 2.dp)) {
                    if (cls == null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(Pal.track.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                        )
                    } else {
                        ClassBlock(name = cls.name, room = cls.room, span = 1, color = Color(cls.color)) { onOpenMap(cls.room) }
                    }
                }
            }
        }
    }
}


@Composable
private fun WeekStep(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .background(if (enabled) Pal.acSoft else Pal.track, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Pal.acInk else Pal.t3
        )
    }
}


/** 点课程后的详情：字段、解析出的周次、教务原文，附一个手动改的入口。 */
@Composable
private fun LessonDetailDialog(
    lesson: com.example.assistantkit.data.Lesson,
    onDismiss: () -> Unit,
    onOpenMap: () -> Unit,
    onSave: (com.example.assistantkit.data.Lesson) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf(lesson.day.toString()) }
    var s1 by remember { mutableStateOf(lesson.s1.toString()) }
    var s2 by remember { mutableStateOf(lesson.s2.toString()) }
    var weeksText by remember {
        mutableStateOf(lesson.weeks.sorted().joinToString(","))
    }

    NoScrimDialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .background(Pal.surface, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Text(lesson.name, fontSize = 16.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Spacer(Modifier.height(10.dp))

            DetailRow("教师", lesson.teacher)
            DetailRow("教室", lesson.room)
            DetailRow(
                "时间",
                "周" + ("一二三四五六日".getOrNull(lesson.day - 1)?.toString() ?: "?") +
                    " 第 " + lesson.s1 + "-" + lesson.s2 + " 节"
            )
            DetailRow(
                "周次",
                if (lesson.weeksUnknown) "未识别" else weeksTextOf(lesson.weeks)
            )
            if (lesson.raw.isNotBlank()) {
                DetailRow("教务原文", lesson.raw)
            }

            Spacer(Modifier.height(10.dp))

            if (!editing) {
                Row {
                    Text(
                        "改这一节",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk,
                        modifier = Modifier
                            .background(Pal.acSoft, RoundedCornerShape(8.dp))
                            .pressable { editing = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "看教室",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk,
                        modifier = Modifier
                            .background(Pal.acSoft, RoundedCornerShape(8.dp))
                            .pressable { onOpenMap() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiniField("周几", day, 40) { day = it }
                    Spacer(Modifier.width(6.dp))
                    MiniField("起", s1, 36) { s1 = it }
                    Spacer(Modifier.width(6.dp))
                    MiniField("止", s2, 36) { s2 = it }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("周次", fontSize = 10.sp, color = Pal.t3)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(Pal.bg, RoundedCornerShape(8.dp))
                            .border(1.dp, Pal.line, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(Modifier.padding(horizontal = 8.dp)) {
                            BasicTextField(
                                value = weeksText,
                                onValueChange = { weeksText = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.sp, color = Pal.t1),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("写成 1-16 或 1-16单、1-16双，多段用逗号分开", fontSize = 9.sp, color = Pal.t3)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "取消",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier.pressable { editing = false }.padding(8.dp)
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
                                val nd = day.trim().toIntOrNull() ?: lesson.day
                                val a = s1.trim().toIntOrNull() ?: lesson.s1
                                val b = s2.trim().toIntOrNull() ?: lesson.s2
                                val w = com.example.assistantkit.data.WeeksText.parse(weeksText)
                                onSave(
                                    lesson.copy(
                                        day = nd.coerceIn(1, 7),
                                        s1 = minOf(a, b),
                                        s2 = maxOf(a, b),
                                        weeks = w,
                                        raw = weeksText
                                    )
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

private fun weeksTextOf(weeks: Set<Int>): String {
    if (weeks.isEmpty()) return "—"
    val sorted = weeks.sorted()
    return sorted.joinToString(",")
}

@Composable
private fun DetailRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, fontSize = 11.sp, color = Pal.t3, modifier = Modifier.width(64.dp))
        Text(v.ifBlank { "—" }, fontSize = 12.sp, color = Pal.t1, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MiniField(label: String, value: String, width: Int, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 10.sp, color = Pal.t3)
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier
                .width(width.dp)
                .height(34.dp)
                .background(Pal.bg, RoundedCornerShape(8.dp))
                .border(1.dp, Pal.line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.padding(horizontal = 6.dp)) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 11.sp, color = Pal.t1),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
