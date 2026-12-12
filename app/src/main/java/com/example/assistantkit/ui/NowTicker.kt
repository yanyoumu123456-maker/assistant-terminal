package com.example.assistantkit.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.util.Locale

/**
 * 页面上的时间一律从这里取，跟手机系统时间走，不写死在数据里。
 * 二十秒刷一次：分钟数变了能自己跳，不必每分钟重排整页。
 */

private val WEEK_CN = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(20_000)
        }
    }
    return now
}

fun formatClock(t: LocalDateTime): String =
    String.format(Locale.US, "%02d:%02d", t.hour, t.minute)

fun formatDate(t: LocalDateTime): String =
    t.monthValue.toString() + " 月 " + t.dayOfMonth + " 日 · " + WEEK_CN[t.dayOfWeek.value - 1]
