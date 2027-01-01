package net.blueva.lua.api.service

import me.clip.placeholderapi.PlaceholderAPI
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.toLua
import net.blueva.lua.binding.varargs
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

private class Expansion(private val plugin: Plugin, private val runtime: Runtime) : PlaceholderExpansion() {
    val handlers = HashMap<String, Pair<Script, LuaFunction>>()

    override fun getIdentifier() = "bluelua"
    override fun getAuthor() = "Blueva"
    override fun getVersion(): String = plugin.description.version
    override fun persist() = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        val id = params.substringBefore('_')
        val (script, handler) = handlers[params] ?: handlers[id] ?: return null
        if (script.closed) return null
        return try {
            script.enter {
                val who = player?.player?.let { Players.wrap(it) } ?: toLua(null)
                val rest = if (handlers.containsKey(params)) "" else params.substringAfter('_', "")
                val result = handler.invoke(varargs(who, rest)).arg1()
                if (result.isnil()) "" else Text.legacy(result.tojstring())
            }
        } catch (error: Exception) {
            runtime.report(script, "placeholder $id", error.message ?: error.toString())
            ""
        }
    }
}

class PlaceholdersApi(private val plugin: Plugin, private val runtime: Runtime) : ApiModule {
    private var expansion: Expansion? = null

    private val placeholders = Namespace("placeholders").apply {
        function("register", "(id: string, handler: function(player: Player?, params: string): string)") { placeholder(it) }
    }

    private fun placeholder(args: Args) {
        val script = Script.current()
        val id = args.string(1)
        val handler = args.function(2)
        if (!id.matches(Regex("[a-z0-9-]+(_[a-z0-9-]+)*"))) args.invalid(1, "use a-z, 0-9, - and _")
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) fail("this needs PlaceholderAPI")
        val target = expansion ?: Expansion(plugin, runtime).also {
            it.register()
            expansion = it
        }
        val entry = script to handler
        script.register({ target.handlers[id] = entry }, { target.handlers.remove(id, entry) })
    }

    fun applyPlaceholders(player: Player?, text: String): String {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) return text
        return PlaceholderAPI.setPlaceholders(player as OfflinePlayer?, text)
    }

    fun close() {
        expansion?.unregister()
        expansion = null
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("placeholders", placeholders.table())
    }
}
