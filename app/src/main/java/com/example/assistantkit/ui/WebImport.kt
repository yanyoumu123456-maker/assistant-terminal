package com.example.assistantkit.ui

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.assistantkit.data.Jwxt
import com.example.assistantkit.data.Lesson
import com.example.assistantkit.data.UiPrefs
import com.example.assistantkit.data.normalizeDate

/**
 * 教务导入：内置 WebView 打开西政教务 → 使用者自己登录 → 点「读取课表」→
 * 直接调教务的课表接口拿 JSON，按 kcmc/cdmc/xm/xqj/jc/zcd 取值。
 * 导入前要填一次「开学第一周的周一」，用来算教学周。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebImportDialog(
    termStartDefault: String,
    onClose: () -> Unit,
    onLessons: (List<Lesson>, String) -> Unit
) {
    var web by remember { mutableStateOf<WebView?>(null) }

    fun closeAll() {
        runCatching {
            web?.stopLoading()
            web?.destroy()
        }
        web = null
        onClose()
    }
    var status by remember { mutableStateOf("登录后点下面的按钮读取课表") }
    var lessons by remember { mutableStateOf<List<Lesson>>(emptyList()) }
    var raw by remember { mutableStateOf("") }
    var showRaw by remember { mutableStateOf(false) }
    var termStart by remember { mutableStateOf(termStartDefault) }

    val term = Jwxt.guessTerm()
    val termValid = normalizeDate(termStart) != null

    fun read() {
        val view = web ?: return
        status = "正在请求 " + term.first + " 学年 " + Jwxt.termLabel(term.second) + " 的课表…"
        Jwxt.request(view) { json ->
            val parsed = Jwxt.parse(json)
            lessons = parsed.lessons
            raw = parsed.raw
            status = parsed.note
            if (parsed.lessons.isEmpty()) showRaw = true
        }
    }

    NoScrimDialog(
        onDismissRequest = { closeAll() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Pal.bg)
                .padding(top = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("从教务系统导入", fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                    Text(
                        "学期按今天推算：" + term.first + " 学年 " + Jwxt.termLabel(term.second),
                        fontSize = 10.sp,
                        color = Pal.t3
                    )
                }
                Text(
                    "退出登录",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier
                        .background(Pal.track, RoundedCornerShape(8.dp))
                        .pressable {
                            runCatching {
                                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                                android.webkit.CookieManager.getInstance().flush()
                                android.webkit.WebStorage.getInstance().deleteAllData()
                            }
                            status = "已清除登录状态，重新登录一次即可"
                            web?.reload()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "关闭",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier
                        .background(Pal.surface, RoundedCornerShape(8.dp))
                        .pressable { closeAll() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .border(1.dp, Pal.line, RoundedCornerShape(12.dp))
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            @Suppress("DEPRECATION")
                            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            settings.databaseEnabled = true
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    view.evaluateJavascript(Jwxt.NAV_FIX_JS, null)
                                    view.postDelayed(
                                        { view.evaluateJavascript(Jwxt.NAV_FIX_JS, null) },
                                        1200
                                    )
                                }
                            }
                            web = this
                            loadUrl(Jwxt.loginUrl(UiPrefs.jwUrl(context)))
                        }
                    }
                )
            }

            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                TermStartRow(
                    value = termStart,
                    onChange = { termStart = it },
                    hint = "2026-09-07"
                )

                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "读取课表",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk,
                        modifier = Modifier
                            .background(Pal.acSoft, RoundedCornerShape(9.dp))
                            .pressable { read() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Spacer(Modifier.padding(horizontal = 5.dp))
                    if (lessons.isNotEmpty()) {
                        Text(
                            if (termValid) "保存这 " + lessons.size + " 条" else "先填开学日期",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.surface,
                            modifier = Modifier
                                .background(if (termValid) Pal.ac else Pal.t3, RoundedCornerShape(9.dp))
                                .pressable {
                                    if (termValid) {
                                        onLessons(lessons, normalizeDate(termStart) ?: "")
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(status, fontSize = 11.sp, color = Pal.t3)

                if (lessons.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Column(Modifier.height(90.dp).verticalScroll(rememberScrollState())) {
                        lessons.take(12).forEach { l ->
                            Text(
                                "周" + "一二三四五六日".getOrNull(l.day - 1) + " " + l.s1 + "-" + l.s2 + "节　" +
                                    l.name + "　" + l.room + "　" + l.teacher +
                                    (if (l.weeks.isEmpty()) "" else "　" + l.weeks.min() + "-" + l.weeks.max() + "周"),
                                fontSize = 10.sp,
                                color = Pal.t2,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }

                if (raw.isNotBlank()) {
                    Text(
                        if (showRaw) "收起返回内容" else "看接口返回的原文",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t3,
                        modifier = Modifier.pressable { showRaw = !showRaw }
                    )
                    if (showRaw) {
                        Column(Modifier.height(120.dp).verticalScroll(rememberScrollState())) {
                            Text(raw, fontSize = 9.sp, color = Pal.t3, lineHeight = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 开学日期：年、月、日三个独立格子，各自只收数字，中间不留符号。
 * 填齐且合法就自动拼成 2026-09-07 交给上层；不合法时给出提示，不静默存错。
 */
@Composable
fun TermStartRow(
    value: String,
    onChange: (String) -> Unit,
    hint: String = ""
) {
    val iso = normalizeDate(value)
    val parts = (iso ?: "").split("-")
    var year by remember { mutableStateOf(parts.getOrNull(0).orEmpty()) }
    var month by remember { mutableStateOf(parts.getOrNull(1).orEmpty()) }
    var day by remember { mutableStateOf(parts.getOrNull(2).orEmpty()) }

    fun rebuild() {
        val y = year.trim()
        val m = month.trim()
        val d = day.trim()
        if (y.length == 4 && m.isNotEmpty() && d.isNotEmpty()) {
            val padded = y + "-" + m.padStart(2, '0') + "-" + d.padStart(2, '0')
            onChange(normalizeDate(padded) ?: padded)
        } else {
            onChange("")
        }
    }

    val bad = value.isBlank() && (year.isNotEmpty() || month.isNotEmpty() || day.isNotEmpty())

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("开学日期", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
            Spacer(Modifier.width(8.dp))
            DateBox(year, "年", 56.dp) { v ->
                year = v.filter { it.isDigit() }.take(4)
                rebuild()
            }
            Spacer(Modifier.width(5.dp))
            DateBox(month, "月", 40.dp) { v ->
                month = v.filter { it.isDigit() }.take(2)
                rebuild()
            }
            Spacer(Modifier.width(5.dp))
            DateBox(day, "日", 40.dp) { v ->
                day = v.filter { it.isDigit() }.take(2)
                rebuild()
            }
        }
        if (bad) {
            Spacer(Modifier.height(3.dp))
            Text("年月日填全且是真实日期才算数", fontSize = 9.sp, color = Pal.t3)
        }
    }
}

@Composable
private fun DateBox(
    value: String,
    suffix: String,
    width: Dp,
    onValueChange: (String) -> Unit
) {
    Row(
        Modifier
            .width(width)
            .height(34.dp)
            .background(Pal.surface, RoundedCornerShape(8.dp))
            .border(1.dp, if (value.isBlank()) Pal.line else Pal.ac.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                ),
                textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1),
                decorationBox = { inner -> inner() }
            )
        }
        Text(suffix, fontSize = 10.sp, color = Pal.t3)
    }
}
