package net.blueva.lua.api

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals

class LogApi(private val runtime: Runtime) : ApiModule {
    private val log = Namespace("log").apply {
        function("info", "(message: any)") { write(it, "info") }
        function("warn", "(message: any)") { write(it, "warn") }
        function("error", "(message: any)") { write(it, "error") }
    }

    private fun write(args: Args, level: String) {
        val text = "[${Script.current().name}] ${args.value(1).tojstring()}"
        when (level) {
            "info" -> runtime.host.logger.info(text)
            "warn" -> runtime.host.logger.warning(text)
            else -> runtime.host.logger.severe(text)
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("log", log.table())
    }
}
