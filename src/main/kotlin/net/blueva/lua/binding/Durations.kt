package net.blueva.lua.binding

object Durations {
    private val part = Regex("(\\d+(?:\\.\\d+)?)(ms|t|s|m|h|d)")

    /** Seconds, or null when the text is not a duration. */
    fun parse(text: String): Double? {
        var total = 0.0
        var end = 0
        for (match in part.findAll(text)) {
            if (match.range.first != end) return null
            end = match.range.last + 1
            val amount = match.groupValues[1].toDouble()
            total += amount * when (match.groupValues[2]) {
                "ms" -> 0.001
                "t" -> 0.05
                "s" -> 1.0
                "m" -> 60.0
                "h" -> 3600.0
                else -> 86400.0
            }
        }
        return if (end == 0 || end != text.length) null else total
    }

    fun ticks(seconds: Double): Long = Math.ceil(seconds * 20.0 - 1e-6).toLong().coerceAtLeast(0)

    fun format(seconds: Double): String {
        var left = Math.ceil(seconds).toLong().coerceAtLeast(0)
        if (left == 0L) return "0s"
        val parts = ArrayList<String>()
        for ((unit, size) in listOf("d" to 86400L, "h" to 3600L, "m" to 60L, "s" to 1L)) {
            if (left >= size) {
                parts.add("${left / size}$unit")
                left %= size
            }
        }
        return parts.joinToString(" ")
    }
}

fun Args.duration(index: Int): Double {
    val value = value(index)
    val seconds = when (value.type()) {
        net.blueva.luak.LuaValue.TNUMBER -> number(index)
        net.blueva.luak.LuaValue.TSTRING -> Durations.parse(value.tojstring()) ?: invalid(index, "not a duration")
        else -> bad(index, "duration")
    }
    if (seconds < 0) invalid(index, "duration cannot be negative")
    return seconds
}

fun Options.duration(key: String, default: Double): Double {
    val value = value(key)
    if (value.isnil()) return default
    val seconds = if (value.type() == net.blueva.luak.LuaValue.TNUMBER) value.todouble() else {
        Durations.parse(value.tojstring()) ?: fail("option '$key' is not a duration")
    }
    if (seconds < 0 || seconds.isNaN()) fail("option '$key' is not a duration")
    return seconds
}
