package net.blueva.lua.command

import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandMap
import org.bukkit.command.SimpleCommandMap
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/** Adds and removes commands on the running server. */
class CommandRegistry(private val plugin: Plugin) {
    private var syncQueued = false

    private val map: CommandMap by lazy {
        Bukkit.getServer().javaClass.getMethod("getCommandMap").invoke(Bukkit.getServer()) as CommandMap
    }

    @Suppress("UNCHECKED_CAST")
    private val known: MutableMap<String, Command> by lazy {
        val field = SimpleCommandMap::class.java.getDeclaredField("knownCommands")
        field.isAccessible = true
        field.get(map) as MutableMap<String, Command>
    }

    /** Returns false when another plugin keeps one of the names; the namespaced form still works. */
    fun register(command: Command, override: Boolean): Boolean {
        val names = listOf(command.name) + command.aliases
        if (override) names.forEach { known.remove(it.lowercase()) }
        val main = map.register("bluelua", command)
        sync()
        return main
    }

    fun unregister(command: Command) {
        // Paper backs this map with its own tree, whose iterators cannot remove.
        val names = known.entries.filter { it.value === command }.map { it.key }
        names.forEach { known.remove(it) }
        command.unregister(map)
        sync()
    }

    /** Sends players the new command tree, once per tick however many commands changed. */
    private fun sync() {
        if (syncQueued || !plugin.isEnabled) return
        syncQueued = true
        net.blueva.foundation.scheduler.Scheduler.runLater(plugin, Runnable {
            syncQueued = false
            runCatching {
                val method = Bukkit.getServer().javaClass.getDeclaredMethod("syncCommands")
                method.isAccessible = true
                method.invoke(Bukkit.getServer())
            }
            Bukkit.getOnlinePlayers().forEach(Player::updateCommands)
        }, 1)
    }
}
