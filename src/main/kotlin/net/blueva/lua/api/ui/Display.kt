package net.blueva.lua.api.ui

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.runtime.Registration
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerChangedWorldEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.plugin.Plugin
import java.util.UUID

/** The library shows nothing by itself, so who sees what is tracked here. */
abstract class Display {
    lateinit var registration: Registration
    private val hidden = HashSet<UUID>()
    private val shown = HashSet<UUID>()

    protected abstract val location: Location
    protected abstract fun showTo(player: Player)
    protected abstract fun hideFrom(player: Player)

    fun hide(player: Player) {
        hidden.add(player.uniqueId)
        sync(player)
    }

    fun show(player: Player) {
        hidden.remove(player.uniqueId)
        sync(player)
    }

    fun sync(player: Player) {
        val at = location
        val visible = player.uniqueId !in hidden && player.world == at.world && player.location.distanceSquared(at) < RANGE
        if (visible && shown.add(player.uniqueId)) showTo(player) else if (!visible) forget(player)
    }

    /** Shows it again to whoever is already seeing it, after gaining a part. */
    protected fun redraw() = shown.mapNotNull(Bukkit::getPlayer).forEach(::showTo)

    /** The client dropped it, or is about to: the next sync sends it again. */
    fun forget(player: Player) {
        if (shown.remove(player.uniqueId)) hideFrom(player)
    }

    private companion object {
        const val RANGE = 64.0 * 64.0
    }
}

/** Keeps each display shown to the players who can see it. */
class DisplayTracker(private val plugin: Plugin) : Listener {
    private val displays = LinkedHashSet<Display>()
    private var task: Scheduler.Task? = null

    fun add(display: Display) {
        displays.add(display)
        Bukkit.getOnlinePlayers().forEach(display::sync)
        if (task == null) task = Scheduler.runTimer(plugin, Runnable { update() }, 10, 10)
    }

    fun remove(display: Display) {
        displays.remove(display)
    }

    private fun update() {
        if (displays.isEmpty()) return
        for (player in Bukkit.getOnlinePlayers()) displays.toList().forEach { it.sync(player) }
    }

    private fun forget(player: Player) = displays.toList().forEach { it.forget(player) }

    @EventHandler
    fun quit(event: PlayerQuitEvent) = forget(event.player)

    @EventHandler
    fun respawn(event: PlayerRespawnEvent) = forget(event.player)

    @EventHandler
    fun worldChange(event: PlayerChangedWorldEvent) = forget(event.player)
}
