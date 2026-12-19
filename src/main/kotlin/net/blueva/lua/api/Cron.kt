package net.blueva.lua.api

import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Five field cron: minute, hour, day of month, month, day of week (0 or 7 is Sunday). */
class Cron private constructor(private val fields: List<Set<Int>>, private val anyDay: Boolean, private val anyWeekday: Boolean) {
    private fun matchesDay(time: ZonedDateTime): Boolean {
        val day = time.dayOfMonth in fields[2]
        val weekday = time.dayOfWeek.value % 7 in fields[4]
        // As in cron, restricting both means either one is enough.
        return if (anyDay || anyWeekday) day && weekday else day || weekday
    }

    fun next(after: ZonedDateTime): ZonedDateTime? {
        var time = after.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        val limit = after.plusYears(5)
        while (time.isBefore(limit)) {
            time = when {
                time.monthValue !in fields[3] -> time.plusMonths(1).withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS)
                !matchesDay(time) -> time.plusDays(1).truncatedTo(ChronoUnit.DAYS)
                time.hour !in fields[1] -> time.plusHours(1).truncatedTo(ChronoUnit.HOURS)
                time.minute !in fields[0] -> time.plusMinutes(1)
                else -> return time
            }
        }
        return null
    }

    companion object {
        private val ranges = listOf(0..59, 0..23, 1..31, 1..12, 0..7)

        fun parse(expression: String): Cron? {
            val parts = expression.trim().split(Regex("\\s+"))
            if (parts.size != 5) return null
            val fields = parts.mapIndexed { index, part -> field(part, ranges[index]) ?: return null }.toMutableList()
            fields[4] = fields[4].map { it % 7 }.toSet()
            return Cron(fields, parts[2] == "*", parts[4] == "*")
        }

        private fun field(text: String, range: IntRange): Set<Int>? {
            val values = HashSet<Int>()
            for (item in text.split(',')) {
                val step = if ('/' in item) item.substringAfter('/').toIntOrNull() ?: return null else 1
                if (step < 1) return null
                val base = item.substringBefore('/')
                val (from, to) = when {
                    base == "*" -> range.first to range.last
                    '-' in base -> (base.substringBefore('-').toIntOrNull() ?: return null) to
                        (base.substringAfter('-').toIntOrNull() ?: return null)
                    else -> {
                        val value = base.toIntOrNull() ?: return null
                        value to if ('/' in item) range.last else value
                    }
                }
                if (from !in range || to !in range || from > to) return null
                for (value in from..to step step) values.add(value)
            }
            return values
        }
    }
}
