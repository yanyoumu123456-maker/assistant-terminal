package com.example.assistantkit.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 一套固定的配色，页面里一律走 Pal.xxx，不写死颜色。
 * 想改观感就改这里的常量，没有多主题切换。
 */
object Pal {
    val bg = Color(0xFFF7F8F9)
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE5E8EB)
    val track = Color(0xFFEDEFF1)
    val t1 = Color(0xFF15181B)
    val t2 = Color(0xFF646C74)
    val t3 = Color(0xFF9AA1A8)
    val ac = Color(0xFF1B62B8)
    val acInk = Color(0xFF12508F)
    val acSoft = Color(0xFFE7F0FA)
}

/** 块状图表的固定色板，色盲安全（Okabe-Ito），按出现顺序取用。 */
val ChartColors: List<Color> = listOf(
    Color(0xFF0072B2),
    Color(0xFF009E73),
    Color(0xFFE69F00),
    Color(0xFFCC79A7),
    Color(0xFFD55E00),
    Color(0xFF56B4E9),
    Color(0xFFF0E442),
    Color(0xFF8A7600)
)

fun chartColor(index: Int): Color = ChartColors[index % ChartColors.size]

/** 按名字稳定取色：同一门课每次都是同一个颜色。 */
fun colorOf(key: String): Color {
    if (key.isEmpty()) return ChartColors[0]
    var h = key.hashCode() % ChartColors.size
    if (h < 0) h += ChartColors.size
    return chartColor(h)
}

@Composable
fun BoardTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Pal.ac,
        onPrimary = Color.White,
        primaryContainer = Pal.acSoft,
        onPrimaryContainer = Pal.acInk,
        background = Pal.bg,
        onBackground = Pal.t1,
        surface = Pal.surface,
        onSurface = Pal.t1,
        outline = Pal.line
    )
    MaterialTheme(colorScheme = colors, content = content)
}

/**
 * 课程配色：固定八色，饱和压到六成五，明暗交替两档。
 * 不给用户和模型临时调色，也不用哈希随机落色——
 * 按课名排序后依次取色，同一学期稳定，相邻两色深浅交错便于区分。
 */
val LessonPalette: List<Color> = listOf(
    Color(0xFFC93C4A), // 红 · 深
    Color(0xFFEE8A93), // 红 · 浅
    Color(0xFFD9731F), // 橙 · 深
    Color(0xFFF0A863), // 橙 · 浅
    Color(0xFF7A9E1F), // 黄绿 · 深
    Color(0xFFA9C46A), // 黄绿 · 浅
    Color(0xFF2E8B57), // 绿 · 深
    Color(0xFF74BE9A), // 绿 · 浅
    Color(0xFF17868C), // 青 · 深
    Color(0xFF6FC0C4), // 青 · 浅
    Color(0xFF2E6BD1), // 蓝 · 深
    Color(0xFF7EA3E8), // 蓝 · 浅
    Color(0xFF6B4BC4), // 紫 · 深
    Color(0xFFA28DE0), // 紫 · 浅
    Color(0xFFC0347F), // 粉 · 深
    Color(0xFFE68DBB)  // 粉 · 浅
)

/** 按课名在全部课名里的排序位置取色，越界就循环。 */
fun lessonColor(allNames: List<String>, name: String): Color {
    if (allNames.isEmpty()) return LessonPalette[0]
    val idx = allNames.sorted().indexOf(name)
    val i = if (idx >= 0) idx else 0
    return LessonPalette[i % LessonPalette.size]
}