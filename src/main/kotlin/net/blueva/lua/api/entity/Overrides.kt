package net.blueva.lua.api.entity

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.runtime.Script
import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.Plugin
import java.util.UUID

/** Values scripts lend to an entity. The previous one comes back on unload, and before a leaving player is saved. */
object Overrides : Listener {
    var plugin: Plugin? = null

    private data class Key(val entity: UUID, val name: String)

    private class Lent(val original: Any?, val apply: (Entity, Any?) -> Unit) {
        /** One value per script, the last one written at the end. */
        val values = LinkedHashMap<Script, Any?>()
    }

    private val lent = HashMap<Key, Lent>()
    private var sweepAt = 512

    @Synchronized
    fun set(entity: Entity, name: String, value: Any?, original: () -> Any?, apply: (Entity, Any?) -> Unit) {
        val script = Script.current()
        script.attachment("overrides") { script.register { release(script) } }
        val entry = lent.getOrPut(Key(entity.uniqueId, name)) { Lent(original(), apply) }
        entry.values.remove(script)
        entry.values[script] = value
        apply(entity, value)
        if (lent.size > sweepAt) {
            lent.keys.removeIf { Bukkit.getEntity(it.entity) == null && it.entity != entity.uniqueId }
            sweepAt = maxOf(512, lent.size * 2)
        }
    }

    /** Gives back what the running script lent, if anything. */
    @Synchronized
    fun clear(entity: Entity, name: String) {
        drop(Key(entity.uniqueId, name), Script.current(), entity)
    }

    @Synchronized
    private fun release(script: Script) {
        script.attachments.remove("overrides")
        for (key in lent.keys.toList()) {
            if (script in lent.getValue(key).values) drop(key, script, Bukkit.getEntity(key.entity))
        }
    }

    private fun drop(key: Key, script: Script, entity: Entity?) {
        val entry = lent[key] ?: return
        if (script !in entry.values) return
        val value = entry.values.entries.last()
        entry.values.remove(script)
        val next = if (entry.values.isEmpty()) entry.original else entry.values.values.last()
        if (entry.values.isEmpty()) lent.remove(key)
        if (entity != null && value.key === script) onOwnThread(entity) { entry.apply(entity, next) }
    }

    private fun onOwnThread(entity: Entity, run: () -> Unit) {
        val owner = plugin
        if (owner == null || !Scheduler.isFoliaRuntime() || Scheduler.isOwnedByCurrentRegion(entity)) return run()
        // While the server stops there is nobody left to run it.
        if (owner.isEnabled) Scheduler.runAtEntity(owner, entity, Runnable(run))
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun quit(event: PlayerQuitEvent) = restore(event.player)

    @Synchronized
    private fun restore(player: Player) {
        for (key in lent.keys.filter { it.entity == player.uniqueId }) {
            lent.remove(key)?.let { it.apply(player, it.original) }
        }
    }
}
