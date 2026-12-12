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
 * 天气：一条请求搞定，不注册、不要 Key。
 *
 * 拿到经纬度直接打 https://uapis.cn/api/v1/misc/weather?lat=..&lon=..，
 * 它会把坐标反查成城市并返回中文字段；没有定位权限时可以改用 ?city=城市名。
 *
 * 接口随时可能变，所以这里失败一律返回 null，由界面退回 board.json 里手填的天气。
 * 将来换源只改 fetch()，别的地方不用动。
 */

data class WeatherInfo(
    val city: String,
    val weather: String,
    val temperature: Double,
    val windDirection: String,
    val windPower: String,
    val humidity: Int
) {
    /** 一行给界面用：小雨 10.5° */
    fun line(): String {
        val t = if (temperature.isFinite()) {
            val rounded = Math.round(temperature * 10.0) / 10.0
            rounded.toString().removeSuffix(".0") + "°"
        } else ""
        return listOf(weather, t).filter { it.isNotBlank() }.joinToString(" ")
    }

    fun wind(): String = listOf(windDirection, windPower).filter { it.isNotBlank() }.joinToString(" ")
}

object WeatherApi {

    private const val ENDPOINT = "https://uapis.cn/api/v1/misc/weather"
    private const val TIMEOUT_MS = 6000

    fun fetchByLocation(lat: Double, lon: Double): WeatherInfo? =
        fetch("$ENDPOINT?lat=$lat&lon=$lon")

    fun fetchByCity(city: String): WeatherInfo? {
        if (city.isBlank()) return null
        val q = java.net.URLEncoder.encode(city, "UTF-8")
        return fetch("$ENDPOINT?city=$q")
    }

    private fun fetch(url: String): WeatherInfo? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "assistantkit")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(body)
            WeatherInfo(
                city = o.optString("city"),
                weather = o.optString("weather"),
                temperature = o.optDouble("temperature", Double.NaN),
                windDirection = o.optString("wind_direction"),
                windPower = o.optString("wind_power"),
                humidity = o.optInt("humidity", -1)
            )
        } catch (e: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (e: Exception) { }
        }
    }
}

/**
 * 定位：只要模糊位置，够反查城市用。
 * 先取系统缓存的位置（快），没有再单独请求一次（慢，但准一些）。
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
            } catch (e: SecurityException) {
                null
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
        } catch (e: SecurityException) {
            onDone(null)
        } catch (e: Exception) {
            onDone(null)
        }
    }
}
