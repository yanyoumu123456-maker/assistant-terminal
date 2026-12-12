package com.example.assistantkit.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Locator
import com.example.assistantkit.data.WeatherApi
import com.example.assistantkit.data.WeatherInfo
import com.example.assistantkit.data.WeatherOutcome

/**
 * 今天页顶部的天气行。
 *
 * 有定位授权：拿到坐标 → 一条请求查实时天气。
 * 没授权：先按内容数据里的 city 查，查不到就显示 board.json 里手填的天气，并给一个「授权定位」的入口。
 * 同一时间只有一个请求在跑，失败不重试、不弹窗、不打扰。
 */
/** 进程内缓存：一小时内不重复请求，切页面不会每次都打网络。 */
private object WeatherCache {
    var at: Long = 0L
    var outcome: WeatherOutcome? = null

    fun fresh(): Boolean = System.currentTimeMillis() - at < 60 * 60 * 1000

    fun remember(o: WeatherOutcome) {
        at = System.currentTimeMillis()
        outcome = o
    }
}

@Composable
fun WeatherLine(
    fallbackWeather: String,
    fallbackWind: String,
    city: String,
    refreshKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var info by remember { mutableStateOf<WeatherInfo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf("") }

    fun load(force: Boolean = false) {
        if (!force && WeatherCache.fresh() && WeatherCache.outcome != null) {
            val cached = WeatherCache.outcome!!
            when (cached) {
                is WeatherOutcome.Ok -> {
                    info = cached.info
                    failed = false
                }
                is WeatherOutcome.Fail -> {
                    failed = true
                    errMsg = cached.message
                }
            }
            busy = false
            return
        }
        busy = true
        errMsg = ""
        Locator.current(context) { latLon ->
            Thread {
                val outcome = if (latLon != null) {
                    WeatherApi.fetchByLocation(latLon.first, latLon.second)
                } else {
                    WeatherApi.fetchByCity(city)
                }
                WeatherCache.remember(outcome)
                when (outcome) {
                    is WeatherOutcome.Ok -> {
                        info = outcome.info
                        failed = false
                    }
                    is WeatherOutcome.Fail -> {
                        info = null
                        failed = true
                        errMsg = outcome.message
                    }
                }
                busy = false
            }.start()
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) load() else busy = false
    }

    LaunchedEffect(refreshKey) {
        if (Locator.hasPermission(context)) {
            load(force = refreshKey > 0)
        } else if (!asked) {
            asked = true
            launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val primary = when {
        busy && info == null -> "定位中…"
        info != null -> info!!.line()
        failed && fallbackWeather.isBlank() -> "天气没取到"
        else -> fallbackWeather
    }
    val secondary = when {
        busy && info == null -> ""
        info != null -> info!!.wind()
        else -> fallbackWind
    }

    Column(modifier = modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        if (primary.isNotBlank()) {
            Text(primary, fontSize = 12.sp, fontWeight = FontWeight.W600, color = Pal.t2)
        }
        if (primary.isNotBlank() && secondary.isNotBlank()) {
            Box(
                Modifier
                    .padding(horizontal = 7.dp)
                    .size(3.dp)
                    .background(Pal.t3, CircleShape)
            )
        }
        if (secondary.isNotBlank()) {
            Text(secondary, fontSize = 12.sp, fontWeight = FontWeight.W600, color = Pal.t2)
        }
        if (info == null && !busy) {
            Text(
                if (Locator.hasPermission(context)) "重试" else "授权定位",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Pal.acInk,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .background(Pal.acSoft, RoundedCornerShape(7.dp))
                    .clickable {
                        if (Locator.hasPermission(context)) load(force = true)
                        else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }

    if (failed && errMsg.isNotBlank()) {
        Text(
            "天气失败：" + errMsg,
            fontSize = 9.sp,
            color = Pal.t3,
            lineHeight = 12.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
    }
}
