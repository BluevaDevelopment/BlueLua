package net.blueva.lua.api

import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.duration
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals

class TextApi : ApiModule {
    private val text = Namespace("text").apply {
        function("escape", "(input: string): string") { Text.escape(it.string(1)) }
        function("plain", "(input: string): string") { Text.plain(it.string(1)) }
        function("legacy", "(input: string): string") { Text.fromAmpersand(it.string(1)) }
        function("number", "(value: number, decimals?: integer): string") {
            val decimals = it.optInt(2, 0).coerceIn(0, 10)
            String.format(java.util.Locale.US, "%,.${decimals}f", it.number(1))
        }
        function("duration", "(seconds: duration): string") { Durations.format(it.duration(1)) }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("text", text.table())
    }
}
