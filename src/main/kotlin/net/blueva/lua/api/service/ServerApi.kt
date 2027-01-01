package net.blueva.lua.api.service

import me.clip.placeholderapi.PlaceholderAPI
import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.EntityAttributes
import net.blueva.lua.api.world.Keys
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Options
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.plugin.Plugin

private object Server

/** From "1.21.11-R0.1-SNAPSHOT" or "26.3.build.278-stable". */
internal fun gameVersion(bukkit: String): String = Regex("\\d+(\\.\\d+)*").find(bukkit)?.value ?: bukkit

class ServerApi(private val plugin: Plugin) : ApiModule {
    private val serverType = LuaType<Server>("Server").apply {
        field("version", "string") { gameVersion(Bukkit.getBukkitVersion()) }
        field("name", "string") { Bukkit.getName() }
        field("tps", "number") { reflect("getTPS")?.let { (it as DoubleArray)[0] } ?: 20.0 }
        field("mspt", "number") { reflect("getAverageTickTime") ?: 0.0 }
        field("max_players", "integer") { Bukkit.getMaxPlayers() }
        field("motd", "string") { Text.fromLegacy(Bukkit.getMotd()) }
        field("folia", "boolean") { Scheduler.isFoliaRuntime() }
        method("run", "(command: string, options?: { silent?: boolean }): boolean") { _, a ->
            val command = a.string(1).removePrefix("/")
            val silent = Options(a.optTable(2), "Server:run", setOf("silent")).boolean("silent", false)
            dispatch(if (silent) quiet else Bukkit.getConsoleSender(), command)
        }
        method("plugin", "(name: string): { name: string, version: string, enabled: boolean }?") { _, a ->
            plugin(a.string(1))?.let {
                mapOf("name" to it.name, "version" to it.description.version, "enabled" to it.isEnabled)
            }
        }
        method("placeholder", "(text: string): string") { _, a -> placeholder(a.string(1)) }
        method("supports", "(feature: string): boolean") { _, a -> supports(a.string(1)) }
        method("shutdown", "()") { _, _ -> Bukkit.shutdown() }
    }

    /** Set by the plugin, since the event catalogue lives elsewhere. */
    var eventSupported: (String) -> Boolean = { false }

    /** Set by the plugin: resolves placeholders that need no player. */
    var placeholder: (String) -> String = { it }

    /** Console permissions, output dropped. Spigot has no such sender, so there the output stays. */
    private val quiet: CommandSender by lazy {
        try {
            Bukkit.getServer().createCommandSender { }
        } catch (error: NoSuchMethodError) {
            Bukkit.getConsoleSender()
        }
    }

    /** Folia only takes console commands on the global region: from any other thread it runs a tick later. */
    private fun dispatch(sender: CommandSender, command: String): Boolean {
        if (Scheduler.isGlobalTickThread()) return Bukkit.dispatchCommand(sender, command)
        Scheduler.sync(plugin, Runnable { Bukkit.dispatchCommand(sender, command) })
        return true
    }

    private fun plugin(name: String): Plugin? = Bukkit.getPluginManager().getPlugin(name)
        ?: Bukkit.getPluginManager().plugins.firstOrNull { it.name.equals(name, true) }

    private fun reflect(method: String): Any? =
        runCatching { Bukkit.getServer().javaClass.getMethod(method).invoke(Bukkit.getServer()) }.getOrNull()

    private fun supports(feature: String): Boolean = when {
        feature.startsWith("event:") -> eventSupported(feature.removePrefix("event:"))
        feature.startsWith("attribute:") -> EntityAttributes.supported(feature.removePrefix("attribute:"))
        feature.startsWith("entity:") -> Keys.isEntityType(feature.removePrefix("entity:"))
        feature.startsWith("plugin:") -> plugin(feature.removePrefix("plugin:"))?.isEnabled == true
        feature == "folia" -> Scheduler.isFoliaRuntime()
        feature == "forms" -> Bukkit.getPluginManager().getPlugin("floodgate") != null ||
            Bukkit.getPluginManager().getPlugin("Geyser-Spigot") != null
        feature == "dialogs" -> net.blueva.foundation.menus.dialogs.Dialogs.supported()
        feature == "economy" -> Bukkit.getPluginManager().getPlugin("Vault") != null
        feature == "placeholders" -> Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null
        else -> false
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("server", serverType.wrap(Server))
    }
}
