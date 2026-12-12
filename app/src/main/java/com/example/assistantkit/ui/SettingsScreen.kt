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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.assistantkit.data.LocalData
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.ModelStore
import com.example.assistantkit.data.Providers
import com.example.assistantkit.data.UiPrefs

/**
 * 设置页。放在导航栏最末尾。
 * 里面三块：用哪种界面、助手指令开关、模型 Key 与模型选择。
 */
@Composable
fun SettingsScreen(
    onOnlyChange: (Boolean) -> Unit = {},
    onAssistantChange: (Boolean) -> Unit = {},
    onShowNotice: () -> Unit = {},
    onHideMapChange: (Boolean) -> Unit = {},
    onClearData: () -> Unit = {},
    onSchoolChange: () -> Unit = {},
    localData: LocalData.Data = LocalData.Data(),
    onLocalData: (LocalData.Data) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val provider = Providers.deepseek

    var only by remember { mutableStateOf(UiPrefs.onlyTimetable(context)) }
    var assistant by remember { mutableStateOf(UiPrefs.assistantOn(context)) }
    var key by remember { mutableStateOf(ModelStore.key(context, provider.id)) }
    var keyDraft by remember { mutableStateOf(key) }
    var model by remember { mutableStateOf(ModelStore.model(context, provider.id)) }
    var custom by remember { mutableStateOf(UiPrefs.isCustom(context)) }
    var jwUrl by remember { mutableStateOf(UiPrefs.jwUrl(context)) }
    var plan by remember { mutableStateOf(UiPrefs.periodPlan(context)) }
    var hideMap by remember { mutableStateOf(UiPrefs.hideMap(context)) }
    var mapMsg by remember { mutableStateOf("") }
    var historyLimit by remember { mutableStateOf(UiPrefs.historyLimit(context)) }
    var greetMain by remember { mutableStateOf(UiPrefs.greetingMain(context)) }
    var greetAccent by remember { mutableStateOf(UiPrefs.greetingAccent(context)) }
    val mapPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val f = com.example.assistantkit.data.UiPrefs.mapImageFile(context)
            runCatching {
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    f.outputStream().use { out -> input.copyTo(out) }
                }
            }.onSuccess { mapMsg = "底图已导入，去地图页看看" }
                .onFailure { mapMsg = "导入失败：" + (it.message ?: "") }
        }
    }
    var showDev by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("") }
    var logMsg by remember { mutableStateOf("") }
    var showDone by remember { mutableStateOf(false) }
    var showMonths by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Text("调整界面和助手", fontSize = 12.sp, color = Pal.t3)
        Spacer(Modifier.height(6.dp))
        Text("设置", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)

        Spacer(Modifier.height(20.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("界面", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(10.dp))
                OptionRow(
                    title = "完整首页",
                    desc = "今天、课表、台账、账本、地图",
                    selected = !only,
                    onClick = {
                        only = false
                        UiPrefs.setOnlyTimetable(context, false)
                        onOnlyChange(false)
                    }
                )
                Spacer(Modifier.height(8.dp))
                OptionRow(
                    title = "仅课表",
                    desc = "只留首页和课表，其余入口全部隐藏",
                    selected = only,
                    onClick = {
                        only = true
                        UiPrefs.setOnlyTimetable(context, true)
                        onOnlyChange(true)
                    }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("学校适配", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(10.dp))
                OptionRow(
                    title = "西南政法大学",
                    desc = "教务地址、作息都已内置好",
                    selected = !custom,
                    onClick = {
                        custom = false
                        UiPrefs.setSchool(context, "swupl")
                        jwUrl = UiPrefs.jwUrl(context)
                        plan = UiPrefs.periodPlan(context)
                        onSchoolChange()
                    }
                )
                Spacer(Modifier.height(8.dp))
                OptionRow(
                    title = "其他学校",
                    desc = "自己填教务地址，作息和地图自己定",
                    selected = custom,
                    onClick = {
                        custom = true
                        UiPrefs.setSchool(context, "custom")
                        jwUrl = UiPrefs.jwUrl(context)
                        plan = UiPrefs.periodPlan(context)
                        onSchoolChange()
                    }
                )

                if (custom) {
                    Spacer(Modifier.height(12.dp))
                    Text("教务地址（填域名或完整登录页）", fontSize = 10.sp, color = Pal.t3)
                    Spacer(Modifier.height(5.dp))
                    SmallField(
                        value = jwUrl,
                        hint = "jw.example.edu.cn",
                        onChange = { jwUrl = it },
                        onSave = {
                            UiPrefs.setJwUrl(context, jwUrl)
                            mapMsg = "教务地址已保存"
                        }
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("作息：每天几节、每节多长", fontSize = 10.sp, color = Pal.t3)
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallField(
                            value = plan.firstStart,
                            hint = "08:30",
                            width = 72,
                            onChange = { plan = plan.copy(firstStart = it) },
                            onSave = { UiPrefs.setPeriodPlan(context, plan); UiPrefs.setSchool(context, "custom") }
                        )
                        Spacer(Modifier.width(6.dp))
                        SmallField(
                            value = plan.lessonMinutes.toString(),
                            hint = "40",
                            width = 52,
                            onChange = { plan = plan.copy(lessonMinutes = it.toIntOrNull() ?: plan.lessonMinutes) },
                            onSave = { UiPrefs.setPeriodPlan(context, plan) }
                        )
                        Spacer(Modifier.width(6.dp))
                        SmallField(
                            value = plan.breakMinutes.toString(),
                            hint = "5",
                            width = 48,
                            onChange = { plan = plan.copy(breakMinutes = it.toIntOrNull() ?: plan.breakMinutes) },
                            onSave = { UiPrefs.setPeriodPlan(context, plan) }
                        )
                        Spacer(Modifier.width(6.dp))
                        SmallField(
                            value = plan.count.toString(),
                            hint = "12",
                            width = 48,
                            onChange = { plan = plan.copy(count = it.toIntOrNull() ?: plan.count) },
                            onSave = { UiPrefs.setPeriodPlan(context, plan) }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("依次是第一节开始、每节分钟、课间分钟、每天节数；改完点框里的保存", fontSize = 10.sp, color = Pal.t3)

                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("地图", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(4.dp))
                Text("隐藏后底栏就不出现地图页；也可以换成自己的底图", fontSize = 11.sp, color = Pal.t3)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ToggleChip("隐藏地图", hideMap) {
                        hideMap = !hideMap
                        UiPrefs.setHideMap(context, hideMap)
                        onHideMapChange(hideMap)
                    }
                    Spacer(Modifier.width(8.dp))
                    ToggleChip("导入底图", false) { mapPicker.launch("image/*") }
                }
                if (mapMsg.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(mapMsg, fontSize = 10.sp, color = Pal.acInk)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("首页问候语", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(4.dp))
                Text("两行分开设：上面黑色一行最多 8 字，下面蓝色一行最多 16 字；留空就按时间自动问候", fontSize = 10.sp, color = Pal.t3)
                Spacer(Modifier.height(10.dp))
                Text("黑色那行", fontSize = 10.sp, color = Pal.t3)
                Spacer(Modifier.height(4.dp))
                GreetField(greetMain, "早上好，", 8) { v ->
                    greetMain = v
                    UiPrefs.setGreetingMain(context, v)
                }
                Spacer(Modifier.height(8.dp))
                Text("蓝色那行", fontSize = 10.sp, color = Pal.acInk)
                Spacer(Modifier.height(4.dp))
                GreetField(greetAccent, "祝您生活愉快", 16) { v ->
                    greetAccent = v
                    UiPrefs.setGreetingAccent(context, v)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("助手指令", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (assistant) "开着：一句话就能记台账、记账" else "关着：台账和账本自己在页面里加",
                    fontSize = 11.sp,
                    color = Pal.t3
                )
                Spacer(Modifier.height(10.dp))
                Text("带几条上下文", fontSize = 10.sp, color = Pal.t3)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 5, 10, 20).forEach { n ->
                        ToggleChip(if (n == 0) "不带" else n.toString(), historyLimit == n) {
                            historyLimit = n
                            UiPrefs.setHistoryLimit(context, n)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    ToggleChip("开着", assistant) {
                        assistant = true
                        UiPrefs.setAssistantOn(context, true)
                        onAssistantChange(true)
                    }
                    Spacer(Modifier.width(8.dp))
                    ToggleChip("关闭", !assistant) {
                        assistant = false
                        UiPrefs.setAssistantOn(context, false)
                        onAssistantChange(false)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text(provider.label + " 接口", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(4.dp))
                Text(
                    "地址固定 " + provider.baseUrl + "，只存这台手机里",
                    fontSize = 10.sp,
                    color = Pal.t3
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(38.dp)
                            .background(Pal.bg, RoundedCornerShape(9.dp))
                            .border(1.dp, Pal.line, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp)) {
                            BasicTextField(
                                value = keyDraft,
                                onValueChange = { keyDraft = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 11.sp, color = Pal.t1),
                                modifier = Modifier.fillMaxWidth(),
                                decorationBox = { inner ->
                                    Box(
                                        Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (keyDraft.isEmpty()) {
                                            Text("sk- 开头的 Key", fontSize = 10.sp, color = Pal.t3)
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "保存",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.surface,
                        modifier = Modifier
                            .background(Pal.ac, RoundedCornerShape(8.dp))
                            .pressable {
                                key = keyDraft.trim()
                                ModelStore.setKey(context, provider.id, key)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    provider.models.forEach { m ->
                        ToggleChip(m.label, m.id == model) {
                            model = m.id
                            ModelStore.setModel(context, provider.id, m.id)
                        }
                    }
                }
                if (key.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("当前 Key：" + ModelStore.masked(key), fontSize = 10.sp, color = Pal.t3)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassCard(modifier = Modifier.fillMaxWidth(), radius = 16.dp, elevation = 10.dp) {
            Column(Modifier.padding(16.dp)) {
                Text("档案", fontSize = 12.sp, fontWeight = FontWeight.W800, color = Pal.t2)
                Spacer(Modifier.height(8.dp))
                EntryRow(
                    title = "已完成的待办",
                    value = localData.done.size.toString() + " 条",
                    onClick = { showDone = true }
                )
                Spacer(Modifier.height(8.dp))
                EntryRow(
                    title = "往期账本",
                    value = LocalData.months(localData).size.toString() + " 个月",
                    onClick = { showMonths = true }
                )
                Spacer(Modifier.height(8.dp))
                EntryRow(
                    title = "日志",
                    value = "排查问题用",
                    onClick = {
                        logText = com.example.assistantkit.data.AppLog.lines().takeLast(300).joinToString("\n")
                        logMsg = ""
                        showLog = true
                    }
                )
                Spacer(Modifier.height(8.dp))
                EntryRow(
                    title = "清空本地数据",
                    value = "待办与账目全删",
                    onClick = { showClear = true }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .background(Pal.surface, RoundedCornerShape(13.dp))
                .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                .pressable { showDev = true }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("开发者文档", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
        }

        Spacer(Modifier.height(16.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .background(Pal.surface, RoundedCornerShape(13.dp))
                .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
                .pressable { onShowNotice() }
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("重新看一遍使用须知", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
        }
    }

    if (showDone) {
        ArchiveDialog(
            title = "已完成的待办",
            empty = "还没有完成过的事情",
            lines = localData.done.sortedByDescending { it.finishedAt }.map {
                it.title + (if (it.sub.isBlank()) "" else " · " + it.sub) +
                    "　" + it.finishedAt.take(10)
            },
            onUndo = { index ->
                val rec = localData.done.sortedByDescending { it.finishedAt }[index]
                val next = localData.undoDone(rec)
                LocalData.save(context, next)
                onLocalData(next)
            },
            onClose = { showDone = false },
            onClearAll = {
                val next = localData.copy(done = emptyList())
                LocalData.save(context, next)
                onLocalData(next)
            }
        )
    }

    if (showMonths) {
        val months = LocalData.months(localData)
        ArchiveDialog(
            title = "往期账本",
            empty = "还没有记账记录",
            lines = months.map { m ->
                val open = LocalData.openingFor(localData, m)
                val exp = LocalData.expenseIn(localData, m)
                val inc = LocalData.incomeIn(localData, m)
                LocalData.monthLabel(m) + "　支出 " + String.format("%.2f", exp) +
                    "　结转 " + String.format("%.2f", open) +
                    "　期末 " + String.format("%.2f", open + inc - exp)
            },
            onUndo = null,
            onClose = { showMonths = false }
        )
    }

    if (showLog) {
        NoScrimDialog(onDismissRequest = { showLog = false }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text("日志", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(4.dp))
                Text(
                    "只记动作与失败点，不记内容、不记 Key。",
                    fontSize = 10.sp,
                    color = Pal.t3
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier
                        .height(300.dp)
                        .fillMaxWidth()
                        .background(Pal.bg, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        if (logText.isBlank()) "还没有记录" else logText,
                        fontSize = 9.sp,
                        color = Pal.t2,
                        lineHeight = 13.sp
                    )
                }
                if (logMsg.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(logMsg, fontSize = 10.sp, color = Pal.acInk)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "导出",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.surface,
                        modifier = Modifier
                            .background(Pal.ac, RoundedCornerShape(9.dp))
                            .pressable {
                                val path = com.example.assistantkit.data.AppLog.export(context)
                                logMsg = "已写到 " + path
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Text(
                        "清空",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier
                            .background(Pal.track, RoundedCornerShape(9.dp))
                            .pressable {
                                com.example.assistantkit.data.AppLog.clear(context)
                                logText = ""
                                logMsg = "已清空"
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "关闭",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier
                            .pressable { showLog = false }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showDev) {
        DevDocDialog(onClose = { showDev = false })
    }

    if (showClear) {
        NoScrimDialog(onDismissRequest = { showClear = false }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text("清空本地数据", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(8.dp))
                Text(
                    "会删掉本机的待办、已完成、账目流水和导入的课表；API Key 与各项设置保留。删了找不回来。",
                    fontSize = 12.sp,
                    color = Pal.t2,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "取消",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier.pressable { showClear = false }.padding(8.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "确认清空",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.surface,
                        modifier = Modifier
                            .background(Pal.ac, RoundedCornerShape(9.dp))
                            .pressable {
                                showClear = false
                                onClearData()
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Pal.acSoft else Pal.bg, RoundedCornerShape(11.dp))
            .border(1.dp, if (selected) Pal.ac.copy(alpha = 0.4f) else Pal.line, RoundedCornerShape(11.dp))
            .pressable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(14.dp)
                .height(14.dp)
                .background(if (selected) Pal.ac else Pal.line, RoundedCornerShape(7.dp))
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (selected) Pal.acInk else Pal.t1)
            Text(desc, fontSize = 10.sp, color = Pal.t3)
        }
    }
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = if (on) Pal.surface else Pal.t2,
        modifier = Modifier
            .background(if (on) Pal.ac else Pal.track, RoundedCornerShape(8.dp))
            .pressable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}


@Composable
private fun EntryRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Pal.bg, RoundedCornerShape(11.dp))
            .border(1.dp, Pal.line, RoundedCornerShape(11.dp))
            .pressable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t1, modifier = Modifier.weight(1f))
        Text(value, fontSize = 11.sp, color = Pal.t3)
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 16.sp, color = Pal.t3)
    }
}

@Composable
private fun ArchiveDialog(
    title: String,
    empty: String,
    lines: List<String>,
    onUndo: ((Int) -> Unit)?,
    onClose: () -> Unit,
    onClearAll: (() -> Unit)? = null
) {
    var clearConfirm by remember { mutableStateOf(false) }
    NoScrimDialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .background(Pal.surface, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Spacer(Modifier.height(10.dp))
            if (lines.isEmpty()) {
                Text(empty, fontSize = 12.sp, color = Pal.t3)
            } else {
                Column(Modifier.height(240.dp).verticalScroll(rememberScrollState())) {
                    lines.forEachIndexed { i, line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(line, fontSize = 11.sp, color = Pal.t2, modifier = Modifier.weight(1f))
                            if (onUndo != null) {
                                Text(
                                    "撤回",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Pal.acInk,
                                    modifier = Modifier
                                        .background(Pal.acSoft, RoundedCornerShape(6.dp))
                                        .pressable { onUndo(i) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            // 一键清理：只在这类记录越积越多时才有用，点第一下只是问一句，第二下才真删
            if (onClearAll != null && lines.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                if (!clearConfirm) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Pal.track, RoundedCornerShape(10.dp))
                            .pressable { clearConfirm = true }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "一键清理这 " + lines.size + " 条",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.t2
                        )
                    }
                } else {
                    Text(
                        "清掉之后找不回来，确定吗？",
                        fontSize = 11.sp,
                        color = Pal.t2,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "算了",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.t2,
                            modifier = Modifier
                                .pressable { clearConfirm = false }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "确认清空",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.surface,
                            modifier = Modifier
                                .background(Pal.ac, RoundedCornerShape(8.dp))
                                .pressable {
                                    clearConfirm = false
                                    onClearAll()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Pal.track, RoundedCornerShape(10.dp))
                    .pressable { onClose() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("关闭", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
            }
        }
    }
}


/** 窄输入框：点保存才写进去。 */
@Composable
private fun SmallField(
    value: String,
    hint: String,
    width: Int = 0,
    onChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .let { if (width > 0) it.width(width.dp) else it.weight(1f) }
                .height(36.dp)
                .background(Pal.bg, RoundedCornerShape(8.dp))
                .border(1.dp, Pal.line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.padding(horizontal = 8.dp)) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 11.sp, color = Pal.t1),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (value.isEmpty()) Text(hint, fontSize = 10.sp, color = Pal.t3)
                        inner()
                    }
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "存",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Pal.acInk,
            modifier = Modifier
                .background(Pal.acSoft, RoundedCornerShape(7.dp))
                .pressable { onSave() }
                .padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}


private val DEV_DOC = listOf(
    "一句话" to "一个只读看板加一个会动手的助手：课表、待办、账本、地图放在一起，数据全部留在本机，联网只做两件事——取天气、把一句话交给模型解析成动作。",
    "本软件含 AI 量 100%" to "从界面布局、配色、动效到数据结构、解析规则、提示词，全部由 AI 参与设计与实现；人类负责提需求、拍板与验收。代码里没有一行是抄来的成品架构，都是按需求现搭的。",

    "分层" to "三层。ui 层只管画，不碰 IO；data 层管模型、解析、网络、存储，不碰 Compose；两者靠数据类（Board、Schedule、LocalData.Data）传递。任何页面要写数据，都通过回调交给 MainActivity 再落盘，页面自己不持有可变全局状态。",
    "启动顺序" to "MainActivity 起：读 assets/board.json 得到 Board；读手机本地存储里的 imported_schedule.json 得到 Schedule；读 local_data.json 得到本地台账账本；把本地数据叠加到 Board 上得到最终视图 view。四个对象都在 MainActivity 里，用 remember 保存，页面只接收不可变副本。",
    "叠加规则" to "board.json 是首次启动的空白模板（示例内容已清空，只剩作息）。本地数据是增量：待办并进台账，流水按当月重建整个 Ledger 对象。所以卸载重装等于回到模板，数据不会跟着安装包走。",

    "导航" to "底栏项目由 screens(onlyTimetable, hideMap) 现算：今天、课表常驻；台账、账本、地图在完整模式下出现；地图可以被单独隐藏；设置永远在最后。页面切换用 AnimatedContent 做横向平移，630 毫秒，新旧页同时进退，切换期间底栏不动。",
    "模式裁剪" to "「仅课表」不是禁用而是不渲染：列表里就没有那几项，所以底栏格宽按实际项数平分，也不存在点了跳空的可能；当前下标越界会自动回到第一页。今天页里「点课程跳地图」的入口在无地图时直接返回，不做无效跳转。",

    "时间模型" to "全 App 只有一个时间源 rememberNow()，二十秒跳一次。日期、今天上到哪节、课表当前教学周都从它派生。教学周 = (今天 - 学期第一周周一) / 7 + 1，termStart 为空时不做周次过滤，所有课都显示。",
    "当前课判定" to "把当天课程按起止时间排序，与当前时分比较：落在区间内标「正在上课」，之后最近的一节标「下一节」，再往后的不标，已经结束的变灰。跨零点会自然翻到新的一天。",

    "教务导入" to "内嵌 WebView 打开学校教务，由使用者手动登录（App 不收集账号密码）。登录后注入脚本，在页面同源环境下 POST 课表接口，先试 POST，返回里没有课程字段再试 GET。拿回 JSON 后不按页面结构解析，而是按字段名取值：kcmc 课程名、cdmc 教室、xm 教师、xqj 星期、jc 节次、zcd 周次。拿不到就把原文显示出来供人排错。",
    "周次解析" to "zcd 这类字段可能是 1-16、1-16单、1-16双、1-8、10-16 的任意组合。解析器按顿号或逗号切段，每段识别单双标记与区间，展开成周次集合。空周次视为每周都有。",
    "节次映射" to "课表里的课以 星期 + 起止节次 + 周次集合 存在；渲染时把节次换成具体钟点。钟点来自两处：board.json 的 periods，或设置里的「起始时间 + 每节分钟 + 课间分钟 + 节数」现算，后者优先（仅在其他学校模式下启用）。",
    "调课" to "调课不是改一条记录，而是拆周次：把这一周从原课的周次集合里摘掉，再新建一条同课同师的记录挂到目标周次、目标星期与节次上；原课周次摘空就整条删除。这样既能表达「只调这一次」，也不需要额外的例外表。",
    "撞课" to "同一星期同一节次目前只画一门课，第二门会被挤掉，这是已知缺陷，改进方式是格子里竖向堆叠或加角标计数。",

    "待办分档" to "每条待办只存一个 daysLeft（距今天数）。分档由它现算：小于零逾期、等于零今天、等于一是明天、两到七天临近、八天以上远期、999 及以上视为无期（即没填截止日）。分档口径与电脑端的助手终端一致，颜色也照着它：红、橙、黄、青、灰、米。",
    "完成与撤销" to "点对勾不是删，是搬进 done 列表并记完成时间；已完成在设置里能看，能撤回，撤回后照原到期日回到待办（完成时没记日期的仍为无期）。这份记录可以一键清理，清掉就找不回来。删除与完成是两条路径，互不影响。",

    "账本的月份" to "按自然月分，月份键就是日期的前七位。任何时刻页面只显示当月流水；一号零点一过，当月键变了，页面自动换月，不需要定时任务。",
    "期初结转" to "某月期初 = 起始余额 + 该月之前所有月份的收支净额。所以上月结转是算出来的，不是存下来的，避免两处数字打架。余额 = 期初 + 当月收入 - 当月支出。",
    "分类" to "八类定死：吃饭、学习、数码、生活、交通、娱乐、健康、其他，每类一个固定颜色。模型返回的分类不在这八类里就归一化到最接近的一类，实在不像就归其他。分类颜色不随出现顺序变，所以每月的扇形图配色一致。",
    "扇形图" to "用 Canvas 画环形，按金额占比切角，起点在十二点方向，线宽是半径的三分之一；分类条与扇形图共用同一份分类汇总，颜色取同一张表。收入不计入占比，只进余额。",
    "往期" to "设置里按月列出有流水的月份，每行显示当期支出、上月结转、期末余额；点进当月就是页面上看到的那份数据，所以不需要另存快照。",

    "助手协议" to "请求走 OpenAI 兼容的 /chat/completions，response_format 强制 json_object，temperature 设零，系统提示里写明今天日期、当前教学周、今天有哪些课，并限定输出字段：reply、todos、entries、reschedules。模型不返回动作就只当聊天。",
    "动作执行" to "解析出动作后逐条执行：待办并入台账，流水按今天并入账本，调课按拆周次处理；每步都写磁盘再刷新界面状态。写之前先在对话里回显一条「已记」或「调课」，旁边给撤销。",
    "错误映射" to "不把原始 JSON 甩给使用者：401 说 Key 不对，402 直接说余额不足去充值，429 说太频繁，400 说可能模型名变了，其余按状态码给一句话。",
    "Key 与模型" to "Key 存在 App 私有目录的 SharedPreferences，界面只回显前后几位；服务商是一条 Provider 记录（地址、模型列表、默认模型），加一家是加一条记录，业务代码不动。",

    "地图" to "底图不再随安装包分发，由使用者在「设置 → 地图」里从相册导入，复制到 App 私有目录后从这里读取；没导入就显示占位提示。标注点是相对底图宽高的 0 到 1 的比例，因此换分辨率不用改数据；找教室靠教室号与标注 code 做前缀匹配，长的优先。目前的数据里的标注坐标是按横版校园图标的，换图要按新图重标。",
    "定位" to "已移除。地图只做静态查看，不再申请定位权限。天气那条链路仍用模糊定位换城市，两者互不影响。",

    "存储清单" to "local_data.json：待办、已完成、流水、起始余额；imported_schedule.json：课表与学期开始日；SharedPreferences 三个命名空间：模型 Key 与模型选择、界面开关（模式、助手、地图、学校适配、作息参数）、使用须知是否已读。全部在 App 私有目录，不进相册、不进公共目录、不上传。",
    "视觉规范" to "底色近白、卡片纯白、主色一种蓝；文字三级灰阶；圆角十到十六；间距走八的倍数；触控目标不小于四十八。课程配色是八色相各一深一浅共十六色，课名排序后按序取色，深浅交替拉开辨识度；色块用十二分之一浓度的浅底加左侧三像素纯色竖条，文字统一深墨色，不再给文字上彩色。",

    "构建" to "JDK 17 + Gradle 8.11.1 + AGP 8.7.3 + Kotlin 2.0.21，minSdk 26、targetSdk 35、build-tools 36.0.0。工程路径含中文必须在 gradle.properties 写 android.overridePathCheck=true；debug keystore 放项目根目录并用 rootProject.file 指过去，避免去用户目录找签名文件撞锁。",
    "适配他人学校" to "正方 V9 的学校大多同构：改 JwxtImport 里的登录地址与接口路径即可；字段名不同的学校改 parse 里那几行。非正方的系统（强智、青果、URP）接口与字段完全不同，需要另写解析器，沿用同一份 Lesson 结构即可接上。",
    "已知限制" to "撞课只画一门；非正方系统需要单独适配；没有云同步与备份，数据只在手机上；助手依赖第三方模型服务，额度与可用性不由本软件保证。"
)

@Composable
private fun DevDocDialog(onClose: () -> Unit) {
    NoScrimDialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Pal.bg)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("开发者文档", fontSize = 17.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                    Text("设计思路与底层逻辑，全部摊开写", fontSize = 10.sp, color = Pal.t3)
                }
                Text(
                    "关闭",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier
                        .background(Pal.surface, RoundedCornerShape(8.dp))
                        .pressable { onClose() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                DEV_DOC.forEach { (title, body) ->
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.W800, color = Pal.acInk)
                    Spacer(Modifier.height(4.dp))
                    Text(body, fontSize = 12.sp, color = Pal.t2, lineHeight = 19.sp)
                    Spacer(Modifier.height(14.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun GreetField(
    value: String,
    hint: String,
    limit: Int,
    onChange: (String) -> Unit
) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(Pal.bg, RoundedCornerShape(9.dp))
            .border(1.dp, Pal.line, RoundedCornerShape(9.dp))
            .tapNoRipple { focus.requestFocus() },
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                androidx.compose.foundation.text.BasicTextField(
                    value = value,
                    onValueChange = { onChange(it.take(limit)) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                    decorationBox = { inner ->
                        if (value.isEmpty()) {
                            Text(hint, fontSize = 11.sp, color = Pal.t3)
                        }
                        inner()
                    }
                )
            }
            Text(value.length.toString() + "/" + limit, fontSize = 9.sp, color = Pal.t3)
        }
    }
}
