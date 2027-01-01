package net.blueva.lua.api.service

import net.blueva.lua.api.Yaml
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.io.File

class ConfigApi(private val dataFolder: (Script) -> File) : ApiModule {
    private val config = Namespace("config").apply {
        function("load", "(defaults?: table): table") { load(it) }
        function("save", "(values: table)") {
            val file = configFile()
            file.parentFile.mkdirs()
            write(file, it.table(1))
        }
    }

    private fun configFile(): File {
        val script = Script.current()
        return if (script.project) File(script.source, "settings.yml") else File(dataFolder(script), "settings.yml")
    }

    private fun write(file: File, values: LuaTable) {
        val previous = if (file.isFile) file.readText() else ""
        file.writeText(Yaml.update(previous, values))
    }

    /** Missing keys are filled from the defaults and written back. */
    private fun load(args: Args): LuaValue {
        val file = configFile()
        val current = if (file.isFile) {
            try {
                Yaml.decode(file.readText()) as LuaTable
            } catch (error: Exception) {
                fail("${file.name} is not valid YAML")
            }
        } else {
            LuaTable()
        }
        val defaults = args.optTable(1) ?: return current
        if (merge(current, defaults) || !file.isFile) {
            file.parentFile.mkdirs()
            write(file, current)
        }
        return current
    }

    private fun merge(target: LuaTable, defaults: LuaTable): Boolean {
        var changed = false
        for ((key, value) in defaults.entries()) {
            val existing = target.get(key)
            if (existing.isnil()) {
                target.set(key, value)
                changed = true
            } else if (existing is LuaTable && value is LuaTable && value.rawlen() == 0) {
                changed = merge(existing, value) || changed
            }
        }
        return changed
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("config", config.table())
    }
}
