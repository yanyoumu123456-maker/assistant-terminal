package com.example.assistantkit.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 天气：优先 Open-Meteo（给经纬度就给数据，不用注册、不用 Key），
 * 连不上再退到 uapis.cn 兜一层；两个都不行就把失败原因原样交给界面显示。
 *
 * 之前只挂 uapis 一家，它是第三方聚合站，挂了整条天气链路就空白，所以改成主备两源。
 */

data class WeatherInfo(
    val city: String,
    val weather: String,
    val temperature: Double,
    val windDirection: String,
    val windPower: String,
    val humidity: Int,
    val tempMax: Double = Double.NaN,
    val tempMin: Double = Double.NaN
) {
    /** 只给天气现象和今日最低–最高，当前温度不显示。 */
    fun line(): String {
        val range = if (tempMax.isFinite() && tempMin.isFinite()) {
            fmt(tempMin) + "–" + fmt(tempMax)
        } else ""
        return listOf(weather, range).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun fmt(v: Double): String {
        val r = Math.round(v * 10.0) / 10.0
        return r.toString().removeSuffix(".0") + "°"
    }

    fun wind(): String = listOf(windDirection, windPower).filter { it.isNotBlank() }.joinToString(" ")
}

sealed class WeatherOutcome {
    data class Ok(val info: WeatherInfo) : WeatherOutcome()
    data class Fail(val message: String) : WeatherOutcome()
}

object WeatherApi {

    private const val OPEN_METEO = "https://api.open-meteo.com/v1/forecast"
    private const val UAPIS = "https://uapis.cn/api/v1/misc/weather"
    private const val TIMEOUT_MS = 7000

    fun fetchByLocation(lat: Double, lon: Double): WeatherOutcome {
        val reasons = mutableListOf<String>()

        openMeteo(lat, lon).fold(
            onSuccess = {
                AppLog.d("weather", "Open-Meteo 成功 " + it.line())
                return WeatherOutcome.Ok(it)
            },
            onFailure = {
                AppLog.d("weather", "Open-Meteo 失败：" + (it.message ?: "unknown"))
                reasons.add("Open-Meteo：" + (it.message ?: "失败"))
            }
        )
        uapis(lat, lon).fold(
            onSuccess = {
                AppLog.d("weather", "uapis 成功 " + it.line())
                return WeatherOutcome.Ok(it)
            },
            onFailure = {
                AppLog.d("weather", "uapis 失败：" + (it.message ?: "unknown"))
                reasons.add("uapis：" + (it.message ?: "失败"))
            }
        )

        return WeatherOutcome.Fail(reasons.joinToString("；"))
    }

    fun fetchByCity(city: String): WeatherOutcome {
        if (city.isBlank()) return WeatherOutcome.Fail("没有城市名")
        val reasons = mutableListOf<String>()
        uapisByCity(city).fold(
            onSuccess = { return WeatherOutcome.Ok(it) },
            onFailure = { reasons.add("uapis：" + (it.message ?: "失败")) }
        )
        return WeatherOutcome.Fail(reasons.joinToString("；"))
    }

    private fun openMeteo(lat: Double, lon: Double): Result<WeatherInfo> = runCatching {
        val url = OPEN_METEO + "?latitude=" + lat + "&longitude=" + lon +
            "&current=temperature_2m,weather_code,wind_speed_10m,wind_direction_10m,relative_humidity_2m" +
            "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1" +
            "&timezone=Asia%2FShanghai"
        val body = get(url, auth = null)
        val root = JSONObject(body)
        val cur = root.getJSONObject("current")
        var tMax = Double.NaN
        var tMin = Double.NaN
        root.optJSONObject("daily")?.let { d ->
            d.optJSONArray("temperature_2m_max")?.optDouble(0, Double.NaN)?.let { tMax = it }
            d.optJSONArray("temperature_2m_min")?.optDouble(0, Double.NaN)?.let { tMin = it }
        }
        WeatherInfo(
            city = "",
            weather = wmoText(cur.optInt("weather_code", -1)),
            temperature = cur.optDouble("temperature_2m", Double.NaN),
            windDirection = windDirText(cur.optDouble("wind_direction_10m", Double.NaN)),
            windPower = windPowerText(cur.optDouble("wind_speed_10m", Double.NaN)),
            humidity = cur.optInt("relative_humidity_2m", -1),
            tempMax = tMax,
            tempMin = tMin
        )
    }

    private fun uapis(lat: Double, lon: Double): Result<WeatherInfo> = runCatching {
        val body = get(UAPIS + "?lat=" + lat + "&lon=" + lon, auth = null)
        val o = JSONObject(body)
        WeatherInfo(
            city = o.optString("city"),
            weather = o.optString("weather"),
            temperature = o.optDouble("temperature", Double.NaN),
            windDirection = o.optString("wind_direction"),
            windPower = o.optString("wind_power"),
            humidity = o.optInt("humidity", -1)
        )
    }

    private fun uapisByCity(city: String): Result<WeatherInfo> = runCatching {
        val q = java.net.URLEncoder.encode(city, "UTF-8")
        val body = get(UAPIS + "?city=" + q, auth = null)
        val o = JSONObject(body)
        WeatherInfo(
            city = o.optString("city"),
            weather = o.optString("weather"),
            temperature = o.optDouble("temperature", Double.NaN),
            windDirection = o.optString("wind_direction"),
            windPower = o.optString("wind_power"),
            humidity = o.optInt("humidity", -1)
        )
    }

    private fun get(url: String, auth: String?): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "assistantkit")
                if (auth != null) setRequestProperty("Authorization", auth)
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP " + code)
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            try { conn?.disconnect() } catch (e: Exception) { }
        }
    }

    /** WMO 天气码 → 中文。 */
    private fun wmoText(code: Int): String = when (code) {
        0 -> "晴"
        1 -> "晴间多云"
        2 -> "多云"
        3 -> "阴"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "冻毛毛雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        66, 67 -> "冻雨"
        71 -> "小雪"
        73 -> "中雪"
        75 -> "大雪"
        77 -> "米雪"
        80 -> "阵雨"
        81 -> "强阵雨"
        82 -> "暴雨"
        85 -> "阵雪"
        86 -> "强阵雪"
        95 -> "雷阵雨"
        96, 99 -> "雷暴伴冰雹"
        else -> ""
    }

    private fun windDirText(deg: Double): String {
        if (!deg.isFinite()) return ""
        val dirs = listOf("北风", "东北风", "东风", "东南风", "南风", "西南风", "西风", "西北风")
        val idx = (((deg % 360) + 360) % 360 / 45.0).toInt() % 8
        return dirs[idx]
    }

    /** km/h → 风力等级（蒲福风级简化）。 */
    private fun windPowerText(kmh: Double): String {
        if (!kmh.isFinite()) return ""
        val level = when {
            kmh < 1 -> 0
            kmh < 6 -> 1
            kmh < 12 -> 2
            kmh < 20 -> 3
            kmh < 29 -> 4
            kmh < 39 -> 5
            kmh < 50 -> 6
            kmh < 62 -> 7
            kmh < 75 -> 8
            kmh < 89 -> 9
            else -> 10
        }
        return level.toString() + " 级"
    }
}

/**
 * 定位：只要模糊位置，够换城市用。
 * 先取系统缓存的位置（快），没有再单独请求一次。
 */
object Locator {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    private fun lastKnown(context: Context): Pair<Double, Double>? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        for (provider in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
            val loc: Location? = try {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            } catch (e: Exception) {
                null
            }
            if (loc != null) return loc.latitude to loc.longitude
        }
        return null
    }

    fun current(context: Context, onDone: (Pair<Double, Double>?) -> Unit) {
        if (!hasPermission(context)) {
            onDone(null)
            return
        }
        lastKnown(context)?.let {
            onDone(it)
            return
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onDone(null)
            return
        }
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> {
                onDone(null)
                return
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { loc: Location? -> onDone(loc?.let { it.latitude to it.longitude }) }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(
                    provider,
                    object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            onDone(location.latitude to location.longitude)
                        }
                        override fun onProviderDisabled(provider: String) { onDone(null) }
                        override fun onProviderEnabled(provider: String) {}
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    },
                    Looper.getMainLooper()
                )
            }
        } catch (e: Exception) {
            onDone(null)
        }
    }
}
