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

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                    "关闭",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.t2,
                    modifier = Modifier
                        .background(Pal.surface, RoundedCornerShape(8.dp))
                        .clickable { onClose() }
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
                            .clickable { read() }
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
                                .clickable {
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
                        modifier = Modifier.clickable { showRaw = !showRaw }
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

/** 开学日期输入行：所有导入方式都用这一个，保证口径一致。 */
@Composable
fun TermStartRow(
    value: String,
    onChange: (String) -> Unit,
    hint: String
) {
    val ok = normalizeDate(value) != null
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("开学日期", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Pal.t2)
        Spacer(Modifier.padding(horizontal = 6.dp))
        Box(
            Modifier
                .width(150.dp)
                .background(Pal.surface, RoundedCornerShape(8.dp))
                .border(1.dp, if (ok || value.isBlank()) Pal.line else Pal.ac, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(hint, fontSize = 10.sp, color = Pal.t3)
                    }
                    inner()
                }
            )
        }
    }
}
