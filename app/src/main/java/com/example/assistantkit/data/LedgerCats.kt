package com.example.assistantkit.data

/**
 * 记账小分类：定死八类，颜色也定死。
 * 助手给的分类不在这八类里就归「其他」，不允许模型自己造新类。
 * 顺序与配色与电脑端保持一致（吃饭、学习、数码、生活、交通、娱乐、健康、其他）。
 */
object LedgerCats {

    data class Cat(val name: String, val color: Long)

    val ALL = listOf(
        Cat("吃饭", 0xFFEF4444),
        Cat("学习", 0xFF3B82F6),
        Cat("数码", 0xFF8B5CF6),
        Cat("生活", 0xFF10B981),
        Cat("交通", 0xFFF59E0B),
        Cat("娱乐", 0xFFEC4899),
        Cat("健康", 0xFF14B8A6),
        Cat("其他", 0xFF94A3B8)
    )

    val NAMES: List<String> = ALL.map { it.name }

    fun color(name: String): Long = ALL.firstOrNull { it.name == name }?.color ?: 0xFF94A3B8

    fun normalize(raw: String?): String {
        val s = (raw ?: "").trim()
        if (s.isEmpty()) return "其他"
        val exact = NAMES.firstOrNull { it == s }
        if (exact != null) return exact
        // 近义归并
        val guess = when {
            s.contains("饭") || s.contains("吃") || s.contains("餐") || s.contains("饮") || s.contains("零食") -> "吃饭"
            s.contains("书") || s.contains("课") || s.contains("学") || s.contains("资料") || s.contains("打印") -> "学习"
            s.contains("电") || s.contains("数码") || s.contains("手机") || s.contains("配件") -> "数码"
            s.contains("车") || s.contains("交通") || s.contains("地铁") || s.contains("公交") || s.contains("打车") -> "交通"
            s.contains("玩") || s.contains("娱乐") || s.contains("电影") || s.contains("游戏") -> "娱乐"
            s.contains("药") || s.contains("医") || s.contains("健康") || s.contains("体检") -> "健康"
            else -> "其他"
        }
        return guess
    }

    /** 给助手指令的提示词用，保证模型只在这八类里选。 */
    fun forPrompt(): String = NAMES.joinToString("、")
}
