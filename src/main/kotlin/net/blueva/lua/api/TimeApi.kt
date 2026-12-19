package net.blueva.lua.api

import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TimeApi : ApiModule {
    private val time = Namespace("time").apply {
        function("now", "(): number") { System.currentTimeMillis() / 1000.0 }
        function("millis", "(): integer") { System.currentTimeMillis() }
        function("tick", "(): integer") { System.nanoTime() / 50_000_000 }
        function("date", "(format: string, time?: number): string") {
            val instant = Instant.ofEpochMilli((it.optNumber(2, System.currentTimeMillis() / 1000.0) * 1000).toLong())
            val pattern = it.string(1)
            DateTimeFormatter.ofPattern(strftime(pattern)).withZone(ZoneId.systemDefault()).format(instant)
        }
    }

    /** Accepts the familiar % directives and turns them into a Java date pattern. */
    private fun strftime(format: String): String {
        val result = StringBuilder()
        var index = 0
        while (index < format.length) {
            val char = format[index]
            if (char == '%' && index + 1 < format.length) {
                val pattern = when (format[index + 1]) {
                    'd' -> "dd"
                    'm' -> "MM"
                    'Y' -> "yyyy"
                    'y' -> "yy"
                    'H' -> "HH"
                    'M' -> "mm"
                    'S' -> "ss"
                    'B' -> "MMMM"
                    'A' -> "EEEE"
                    else -> null
                }
                if (pattern != null) {
                    result.append(pattern)
                    index += 2
                    continue
                }
            }
            if (char == '\'') result.append("''") else if (char.isLetter()) result.append('\'').append(char).append('\'') else {
                if (char in "[]{}#") result.append('\'').append(char).append('\'') else result.append(char)
            }
            index++
        }
        return result.toString()
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("time", time.table())
    }
}
