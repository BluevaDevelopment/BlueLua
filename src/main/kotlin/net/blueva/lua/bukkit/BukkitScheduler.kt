package net.blueva.lua.bukkit

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.runtime.Cancellable
import net.blueva.lua.runtime.Subject
import net.blueva.lua.runtime.TaskScheduler
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

class BukkitScheduler(private val plugin: Plugin) : TaskScheduler {
    override fun later(subject: Subject, ticks: Long, run: () -> Unit): Cancellable {
        if (!plugin.isEnabled) return Cancellable { }
        val delay = ticks.coerceAtLeast(1)
        val task = Runnable { run() }
        val handle = when (subject) {
            Subject.Global -> Scheduler.runLater(plugin, task, delay)
            is Subject.OfEntity -> Scheduler.runAtEntityLater(plugin, subject.entity, task, delay)
            is Subject.OfLocation -> Scheduler.runAtLocationLater(plugin, subject.location, task, delay)
        }
        return Cancellable { handle.cancel() }
    }

    override fun async(run: () -> Unit) {
        if (plugin.isEnabled) Scheduler.runAsync(plugin, Runnable { run() })
    }

    override fun alive(subject: Subject): Boolean = when (subject) {
        is Subject.OfEntity -> {
            val entity = subject.entity
            if (entity is Player) entity.isOnline else !entity.isDead
        }
        else -> true
    }
}
