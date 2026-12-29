package net.blueva.lua.api.service

import me.clip.placeholderapi.PlaceholderAPI
import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.Text
import net.blueva.lua.binding.LuaType
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.Bukkit

private object Server

/** From "1.21.11-R0.1-SNAPSHOT" or "26.3.build.278-stable". */
internal fun gameVersion(bukkit: String): String = Regex("\\d+(\\.\\d+)*").find(bukkit)?.value ?: bukkit

class ServerApi : ApiModule {
    private val serverType = LuaType<Server>("Server").apply {
        field("version", "string") { gameVersion(Bukkit.getBukkitVersion()) }
        field("name", "string") { Bukkit.getName() }
        field("tps", "number") { reflect("getTPS")?.let { (it as DoubleArray)[0] } ?: 20.0 }
        field("mspt", "number") { reflect("getAverageTickTime") ?: 0.0 }
        field("max_players", "integer") { Bukkit.getMaxPlayers() }
        field("motd", "string") { Text.fromLegacy(Bukkit.getMotd()) }
        field("folia", "boolean") { Scheduler.isFoliaRuntime() }
        method("run", "(command: string): boolean") { _, a ->
            val command = a.string(1).removePrefix("/")
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)
        }
        method("supports", "(feature: string): boolean") { _, a -> supports(a.string(1)) }
        method("shutdown", "()") { _, _ -> Bukkit.shutdown() }
    }

    /** Set by the plugin, since the event catalogue lives elsewhere. */
    var eventSupported: (String) -> Boolean = { false }

    private fun reflect(method: String): Any? =
        runCatching { Bukkit.getServer().javaClass.getMethod(method).invoke(Bukkit.getServer()) }.getOrNull()

    private fun supports(feature: String): Boolean = when {
        feature.startsWith("event:") -> eventSupported(feature.removePrefix("event:"))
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
