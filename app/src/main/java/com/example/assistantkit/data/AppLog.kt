package com.example.assistantkit.data

import android.content.Context
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 极简日志：只记动作与失败点，不记内容、不记 Key、不记账号。
 * 内存里留最近两千行，同时追加写到应用私有目录的 assistant-log.txt；
 * 设置页可以查看、清空、导出成 txt，别人报问题时发这个文件就够定位。
 */
object AppLog {

    private const val MAX = 2000
    private const val FILE = "assistant-log.txt"

    private val buffer = ArrayDeque<String>()
    private val stamp = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

    @Synchronized
    fun d(tag: String, message: String) {
        val line = LocalDateTime.now().format(stamp) + " [" + tag + "] " + message
        buffer.addLast(line)
        while (buffer.size > MAX) buffer.removeFirst()
    }

    @Synchronized
    fun lines(): List<String> = buffer.toList()

    @Synchronized
    fun clear(context: Context) {
        buffer.clear()
        runCatching { file(context).delete() }
    }

    private fun file(context: Context): File = File(context.filesDir, FILE)

    /** 落盘：把内存里的行写进私有目录，返回路径。 */
    @Synchronized
    fun export(context: Context): String {
        val f = file(context)
        runCatching { f.writeText(lines().joinToString("\n")) }
        return f.absolutePath
    }

    /** 启动时把上次的日志读回来，最多两千行。 */
    @Synchronized
    fun restore(context: Context) {
        if (buffer.isNotEmpty()) return
        runCatching {
            val f = file(context)
            if (!f.exists()) return@runCatching
            f.readLines().takeLast(MAX).forEach { buffer.addLast(it) }
        }
    }
}
