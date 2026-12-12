package com.example.assistantkit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Course
import com.example.assistantkit.data.LocalData
import com.example.assistantkit.data.Schedule
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.Session
import com.example.assistantkit.data.SessionState
import com.example.assistantkit.data.Todo
import com.example.assistantkit.data.buildSessions

/**
 * 今天页要的静态内容，只随 assets/board.json 变。
 * 台账、账本改动都不影响它，于是删一条台账不会带着今天页一起重组。
 */
data class TodayStatics(
    val status: String = "",
    val kicker: String = "",
    val greetingAccent: String = "",
    val weather: String = "",
    val wind: String = "",
    val city: String = "",
    val courses: List<Course> = emptyList(),
    val totalCourses: Int = 0,
    val totalHours: String = ""
) {
    companion object {
        fun of(b: Board) = TodayStatics(
            status = b.status,
            kicker = b.kicker,
            greetingAccent = b.greetingAccent,
            weather = b.weather,
            wind = b.wind,
            city = b.city,
            courses = b.courses,
            totalCourses = b.totalCourses,
            totalHours = b.totalHours
        )
    }
}

@Composable
fun TodayScreen(
    snap: TodayStatics,
    todos: List<Todo>,
    schedule: Schedule,
    localData: LocalData.Data,
    assistantOn: Boolean,
    onRefresh: () -> Unit = {},
    onLocalData: (LocalData.Data) -> Unit,
    onScheduleChange: (Schedule) -> Unit = {},
    modifier: Modifier = Modifier,
    onOpenMap: (String) -> Unit = {}
) {
    var refreshTick by remember { mutableStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val now = rememberNow()
    val date = formatDate(now)
    val sessions = if (schedule.isEmpty) {
        emptyList()
    } else {
        buildSessions(
            schedule.dayTimeline(now.dayOfWeek.value, schedule.weekOf(now.toLocalDate())),
            now
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(date, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (snap.status.isNotBlank()) {
                    Box(Modifier.size(6.dp).background(Pal.ac, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(snap.status, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
                    Spacer(Modifier.width(10.dp))
                }
                Box(
                    Modifier
                        .size(28.dp)
                        .background(Pal.surface, RoundedCornerShape(9.dp))
                        .border(1.dp, Pal.line, RoundedCornerShape(9.dp))
                        .pressable {
                            onRefresh()
                            refreshTick++
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("↻", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (snap.kicker.isNotBlank()) {
            Text(
                snap.kicker.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = 1.2.sp,
                color = Pal.t3
            )
            Spacer(Modifier.height(8.dp))
        }

        val customMain = com.example.assistantkit.data.UiPrefs.greetingMain(context)
        val customAccent = com.example.assistantkit.data.UiPrefs.greetingAccent(context)
        val greet = customMain.ifBlank { greetOf(now.hour) }
        if (greet.isNotBlank()) {
            Text(
                greet,
                fontSize = 26.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.5).sp,
                color = Pal.t1,
                lineHeight = 32.sp
            )
        }
        val accentText = customAccent.ifBlank { snap.greetingAccent }
        if (accentText.isNotBlank()) {
            Text(
                accentText,
                fontSize = 26.sp,
                fontWeight = FontWeight.W800,
                letterSpacing = (-0.5).sp,
                color = Pal.ac,
                lineHeight = 32.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        WeatherLine(
            fallbackWeather = snap.weather,
            fallbackWind = snap.wind,
            city = snap.city,
            refreshKey = refreshTick
        )

        Spacer(Modifier.height(16.dp))

        nowCard(sessions, onOpenMap)

        Spacer(Modifier.height(20.dp))

        if (sessions.isNotEmpty()) {
            SectionHeader("今天", "共 " + sessions.size + " 节")
            sessions.forEach { SessionRow(it, onOpenMap) }
        } else if (!schedule.isEmpty) {
            SectionHeader("今天", "今天没有课")
        } else {
            NowCard(snap.courses.firstOrNull { it.now } ?: snap.courses.firstOrNull(), onOpenMap)

            Spacer(Modifier.height(20.dp))

            SectionHeader("今天", "共 " + snap.totalCourses + " 节" + if (snap.totalHours.isNotEmpty()) " · " + snap.totalHours else "")

            snap.courses.forEach { CourseRow(it, onOpenMap) }
        }

        Spacer(Modifier.height(20.dp))

        val nearLevels = listOf("今天", "明天", "临近")
        val nearTodos = remember(todos) { todos.filter { TodoLevels.of(it.daysLeft) in nearLevels } }
        SectionHeader("要办的事", if (nearTodos.isEmpty()) "眼前没有" else "今天 · 明天 · 临近")

        nearTodos.forEach { TodoCard(it) }
        if (todos.size > nearTodos.size) {
            Text(
                "另外 " + (todos.size - nearTodos.size) + " 条在台账里",
                fontSize = 11.sp,
                color = Pal.t3,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(Modifier.height(22.dp))

        if (assistantOn) {
            AssistantBar(
                localData = localData,
                onLocalData = onLocalData,
                schedule = schedule,
                onScheduleChange = onScheduleChange
            )
        }
    }
}

@Composable
private fun NowCard(c: Course?, onOpenMap: (String) -> Unit) {
    if (c == null) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(16.dp), clip = false,
                ambientColor = Color(0x14101820), spotColor = Color(0x24101820)),
        shape = RoundedCornerShape(16.dp),
        color = Pal.surface,
        border = BorderStroke(1.dp, Pal.line)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(Color(c.color)))
            Column(Modifier.padding(start = 14.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                Text(
                    "正在上课",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    modifier = Modifier
                        .background(Pal.ac, RoundedCornerShape(6.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(9.dp))
                Text(c.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                Spacer(Modifier.height(6.dp))
                Text(c.room + " 教室　·　" + c.teacher, fontSize = 13.sp, color = Pal.t2)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.23f)
                        .height(4.dp)
                        .background(Pal.ac, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "去看看在哪 →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    modifier = Modifier
                        .background(Pal.acSoft, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .pressable { onOpenMap(c.room) }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, right: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.W800, color = Pal.t1)
        Text(right, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
    }
    Spacer(Modifier.height(9.dp))
}

@Composable
private fun CourseRow(c: Course, onOpenMap: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.width(44.dp), horizontalAlignment = Alignment.End) {
            Text(c.start, fontSize = 13.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Text(c.end, fontSize = 10.sp, color = Pal.t3)
        }
        Spacer(Modifier.width(11.dp))
        Box(
            Modifier
                .width(4.dp)
                .height(38.dp)
                .background(Color(c.color), RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(c.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
            Spacer(Modifier.height(3.dp))
            Text(
                c.room + "　" + c.teacher,
                fontSize = 11.sp,
                color = Pal.t3,
                modifier = Modifier.pressable { onOpenMap(c.room) }
            )
        }
    }
}

@Composable
fun TodoCard(t: Todo) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 9.dp)
            .shadow(8.dp, RoundedCornerShape(13.dp), clip = false,
                ambientColor = Color(0x12101820), spotColor = Color(0x20101820)),
        shape = RoundedCornerShape(13.dp),
        color = Pal.surface,
        border = BorderStroke(1.dp, Pal.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).background(Color(t.color), CircleShape))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                Spacer(Modifier.height(3.dp))
                Text(t.sub, fontSize = 11.sp, color = Pal.t3)
            }
            val undated = t.daysLeft >= 999
            Text(
                when {
                    undated -> "无限制"
                    t.daysLeft == 0 -> "今日"
                    t.daysLeft == 1 -> "明日"
                    else -> t.daysLeft.toString() + " 天"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.W800,
                color = if (undated) Color(0xFF9AA1A8) else Pal.acInk,
                modifier = Modifier
                    .background(
                        if (undated) Color(0xFFF0F1F3) else Pal.acSoft,
                        RoundedCornerShape(7.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/** 有导入课表时：正在上的那节，没有就打下一节。 */
@Composable
private fun nowCard(sessions: List<Session>, onOpenMap: (String) -> Unit) {
    val s = sessions.firstOrNull { it.state == SessionState.NOW }
        ?: sessions.firstOrNull { it.state == SessionState.NEXT }
        ?: return
    val color = colorOf(s.timed.lesson.name)
    val label = if (s.state == SessionState.NOW) "正在上课" else "下一节"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                14.dp, RoundedCornerShape(16.dp), clip = false,
                ambientColor = Color(0x14101820), spotColor = Color(0x24101820)
            ),
        shape = RoundedCornerShape(16.dp),
        color = Pal.surface,
        border = BorderStroke(1.dp, Pal.line)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(color))
            Column(Modifier.padding(start = 14.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
                Text(
                    label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    modifier = Modifier
                        .background(if (s.state == SessionState.NOW) Pal.ac else color, RoundedCornerShape(6.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(9.dp))
                Text(s.timed.lesson.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                Spacer(Modifier.height(6.dp))
                Text(
                    s.timed.start + "–" + s.timed.end + "　·　" + s.timed.lesson.room + "　·　" + s.timed.lesson.teacher,
                    fontSize = 13.sp,
                    color = Pal.t2
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "去看看在哪 →",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    modifier = Modifier
                        .background(Pal.acSoft, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .pressable { onOpenMap(s.timed.lesson.room) }
                )
            }
        }
    }
}

@Composable
private fun SessionRow(s: Session, onOpenMap: (String) -> Unit) {
    val lesson = s.timed.lesson
    val done = s.state == SessionState.DONE
    val color = colorOf(lesson.name)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.width(44.dp), horizontalAlignment = Alignment.End) {
            Text(
                s.timed.start,
                fontSize = 13.sp,
                fontWeight = FontWeight.W800,
                color = if (done) Pal.t3 else Pal.t1
            )
            Text(s.timed.end, fontSize = 10.sp, color = Pal.t3)
        }
        Spacer(Modifier.width(11.dp))
        Box(
            Modifier
                .width(4.dp)
                .height(38.dp)
                .background(if (done) Pal.line else color, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                lesson.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (done) Pal.t3 else Pal.t1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                lesson.room + "　" + lesson.teacher,
                fontSize = 11.sp,
                color = Pal.t3,
                modifier = Modifier.pressable { onOpenMap(lesson.room) }
            )
        }
    }
}

/** 按小时给问候，全天都有覆盖。 */
private fun greetOf(hour: Int): String = when (hour) {
    in 5..10 -> "早上好，"
    in 11..12 -> "中午好，"
    in 13..17 -> "下午好，"
    in 18..22 -> "晚上好，"
    else -> "夜深了，"
}
