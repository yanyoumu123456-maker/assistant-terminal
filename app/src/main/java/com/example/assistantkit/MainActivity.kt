package com.example.assistantkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.assistantkit.data.AppLog
import com.example.assistantkit.data.AssetsSource
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.BoardSource
import com.example.assistantkit.data.LocalData
import com.example.assistantkit.data.Schedule
import com.example.assistantkit.data.ScheduleStore
import com.example.assistantkit.data.UiPrefs
import com.example.assistantkit.data.emptyBoard
import com.example.assistantkit.ui.BoardTheme
import com.example.assistantkit.ui.BottomDock
import com.example.assistantkit.ui.LedgerScreen
import com.example.assistantkit.ui.MapScreen
import com.example.assistantkit.ui.NavTab
import com.example.assistantkit.ui.NoticeDialog
import com.example.assistantkit.ui.Pal
import com.example.assistantkit.ui.SettingsScreen
import com.example.assistantkit.ui.TimetableScreen
import com.example.assistantkit.ui.TodayScreen
import com.example.assistantkit.ui.TodayStatics
import com.example.assistantkit.ui.TodoScreen

/**
 * 入口。数据从 data 层取：默认读 assets/board.json，换成别的来源只改下面这一行。
 * 导航顺序：今天、课表、台账、账本、地图、设置；「仅课表」模式下只留今天、课表、设置。
 */
class MainActivity : ComponentActivity() {

    private val source: BoardSource = AssetsSource("board.json")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashLog()
        val board: Board = try {
            source.load(this)
        } catch (e: Exception) {
            emptyBoard()
        }

        setContent {
            BoardTheme {
                BoardApp(board)
            }
        }
    }

    /**
     * 崩了也留一条记录：把异常类型、消息和头几行栈写进日志再落盘，
     * 重开 App 到设置 → 档案 → 日志就能看到，不用连电脑抓 logcat。
     */
    private fun installCrashLog() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                AppLog.d("崩溃", e.javaClass.name + ": " + (e.message ?: ""))
                e.stackTrace.take(14).forEach { AppLog.d("崩溃", "  at " + it.toString()) }
                AppLog.export(applicationContext)
            }
            prev?.uncaughtException(thread, e)
        }
    }
}

private data class Screen(val id: String, val tab: NavTab)

private fun screens(onlyTimetable: Boolean, hideMap: Boolean): List<Screen> = buildList {
    add(Screen("today", NavTab("今天", Icons.Filled.Home)))
    add(Screen("timetable", NavTab("课表", Icons.Filled.DateRange)))
    if (!onlyTimetable) {
        add(Screen("todo", NavTab("台账", Icons.Filled.List)))
        add(Screen("ledger", NavTab("账本", Icons.Filled.ShoppingCart)))
        if (!hideMap) add(Screen("map", NavTab("地图", Icons.Filled.Place)))
    }
    add(Screen("settings", NavTab("设置", Icons.Filled.Settings)))
}

/** 切换时长：一个页面滑进、一个页面滑出，同时进行。 */
private const val SWITCH_MS = 1500

@Composable
private fun BoardApp(board: Board) {
    val context = LocalContext.current

    var only by remember { mutableStateOf(UiPrefs.onlyTimetable(context)) }
    var assistantOn by remember { mutableStateOf(UiPrefs.assistantOn(context)) }
    var hideMap by remember { mutableStateOf(UiPrefs.hideMap(context)) }
    val list = remember(only, hideMap) { screens(only, hideMap) }

    var index by remember { mutableIntStateOf(0) }
    val current = index.coerceIn(0, list.lastIndex)
    val mapIndex = list.indexOfFirst { it.id == "map" }

    var schedule by remember { mutableStateOf(ScheduleStore.load(context, board)) }
    var local by remember { mutableStateOf(LocalData.load(context)) }
    // 三份视图各摘各的：台账只认本地待办，账本只认本地流水，今天页的静态部分只认 assets。
    // 拆开以后删一条台账只让 todos 换新实例，账本与今天页的参数原样不变，Compose 会跳过它们。
    // 台账天数按当天现算：跨过零点得重算一遍，否则「今天」那一档会一直挂着今天
    var todayKey by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            val d = java.time.LocalDate.now().toString()
            if (d != todayKey) todayKey = d
        }
    }
    val todos = remember(board, local.todos, todayKey) { LocalData.mergedTodos(board, local) }
    val ledger = remember(local.entries, local.baseOpening) { LocalData.ledgerOf(local) }
    val todayStatics = remember(board) { TodayStatics.of(board) }
    var mapRoom by remember { mutableStateOf<String?>(null) }
    var showNotice by remember { mutableStateOf(!UiPrefs.noticeAccepted(context)) }

    fun openMap(room: String) {
        if (mapIndex < 0) return
        mapRoom = room
        index = mapIndex
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Pal.bg)
            // 全局底色：顶部一层很淡的主题蓝，往下淡出。
            // 铺在最底层，各页面不要再自己刷底色，玻璃卡片才有东西可透。
            .background(
                Brush.verticalGradient(
                    0f to Color(0x3A1B62B8),
                    0.32f to Color(0x141B62B8),
                    0.70f to Color(0x001B62B8)
                )
            )
    ) {
        AnimatedContent(
            targetState = current,
            transitionSpec = {
                val forward = targetState >= initialState
                val dir = if (forward) 1 else -1
                val spec = tween<androidx.compose.ui.unit.IntOffset>(SWITCH_MS, easing = FastOutSlowInEasing)
                (slideInHorizontally(animationSpec = spec) { full -> dir * full } +
                    fadeIn(tween(240)))
                    .togetherWith(
                        slideOutHorizontally(animationSpec = spec) { full -> -dir * full } +
                            fadeOut(tween(180))
                    )
            },
            label = "page"
        ) { i ->
            when (list.getOrNull(i)?.id) {
                "today" -> TodayScreen(
                    todayStatics,
                    todos,
                    schedule,
                    localData = local,
                    assistantOn = assistantOn,
                    onLocalData = { local = it },
                    onScheduleChange = { schedule = it },
                    onRefresh = {
                        local = LocalData.load(context)
                        schedule = ScheduleStore.load(context, board)
                    },
                    onOpenMap = { openMap(it) }
                )
                "timetable" -> TimetableScreen(
                    board,
                    schedule,
                    onOpenMap = { openMap(it) },
                    onScheduleChange = { schedule = it }
                )
                "todo" -> TodoScreen(
                    todos,
                    localTodos = local.todos,
                    onAddTodo = { title, sub, days ->
                        val next = local.plusTodos(listOf(LocalData.newTodo(title, sub, days, local.todos)))
                        LocalData.save(context, next)
                        local = next
                    },
                    onDeleteTodo = { rec ->
                        val next = local.minusTodo(rec)
                        LocalData.save(context, next)
                        local = next
                    },
                    onDoneTodo = { rec ->
                        val next = local.finishTodo(rec)
                        LocalData.save(context, next)
                        local = next
                    }
                )
                "ledger" -> LedgerScreen(
                    ledger,
                    localEntries = local.entries,
                    onAddEntry = ({ rec ->
                        val next = local.plusEntries(listOf(rec))
                        LocalData.save(context, next)
                        local = next
                    }),
                    onDeleteEntry = { rec ->
                        val next = local.minusEntry(rec)
                        LocalData.save(context, next)
                        local = next
                    }
                )
                "map" -> MapScreen(board, focusRoom = mapRoom)
                "settings" -> SettingsScreen(
                    onOnlyChange = { only = it },
                    onAssistantChange = { assistantOn = it },
                    onShowNotice = { showNotice = true },
                    onHideMapChange = { hideMap = it },
                    onClearData = {
                        LocalData.save(context, LocalData.Data())
                        ScheduleStore.clear(context)
                        runCatching { UiPrefs.mapImageFile(context).delete() }
                        local = LocalData.Data()
                        schedule = ScheduleStore.load(context, board)
                    },
                    onSchoolChange = {
                        schedule = ScheduleStore.load(context, board)
                    },
                    localData = local,
                    onLocalData = { local = it }
                )
            }
        }

        BottomDock(
            tabs = list.map { it.tab },
            index = current,
            onSelect = { i ->
                if (i == mapIndex) mapRoom = null
                index = i
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (showNotice) {
            NoticeDialog(
                onAccept = {
                    UiPrefs.setNoticeAccepted(context, true)
                    showNotice = false
                },
                onDismiss = { }
            )
        }
    }
}
