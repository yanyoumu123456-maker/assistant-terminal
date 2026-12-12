package com.example.assistantkit.data

import android.content.Context

/**
 * 模型服务商。照 DSH 的形状来：接口地址、Key、可选模型分开放，
 * 换模型不改代码，加一家是往 all 里加一条记录。
 * 现在只预置 DeepSeek 一家。
 */
data class Provider(
    val id: String,
    val label: String,
    val baseUrl: String,
    val models: List<ModelInfo>,
    val defaultModel: String
)

data class ModelInfo(val id: String, val label: String, val note: String)

object Providers {

    val deepseek = Provider(
        id = "deepseek",
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        models = listOf(
            ModelInfo("deepseek-flash", "deepseek-flash", "快、便宜，适合解析指令"),
            ModelInfo("deepseek-v4-pro", "deepseek-v4-pro", "更强，也贵一些")
        ),
        defaultModel = "deepseek-flash"
    )

    val all: List<Provider> = listOf(deepseek)

    fun byId(id: String?): Provider = all.firstOrNull { it.id == id } ?: deepseek
}

/**
 * Key 与模型选择存在 App 私有目录的 SharedPreferences 里，不上传。
 * 界面上只回显后四位。
 */
object ModelStore {

    private const val PREFS = "assistant_model"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun key(context: Context, providerId: String): String =
        prefs(context).getString("key_" + providerId, "").orEmpty()

    fun setKey(context: Context, providerId: String, value: String) {
        prefs(context).edit().putString("key_" + providerId, value.trim()).apply()
    }

    fun model(context: Context, providerId: String): String {
        val p = Providers.byId(providerId)
        val saved = prefs(context).getString("model_" + providerId, null)
        return if (saved != null && p.models.any { it.id == saved }) saved else p.defaultModel
    }

    fun setModel(context: Context, providerId: String, value: String) {
        prefs(context).edit().putString("model_" + providerId, value).apply()
    }

    fun masked(key: String): String {
        if (key.isBlank()) return ""
        if (key.length <= 8) return "••••"
        return key.take(3) + "••••" + key.takeLast(4)
    }
}
