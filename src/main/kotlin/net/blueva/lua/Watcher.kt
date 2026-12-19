package net.blueva.lua

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.runtime.Projects
import net.blueva.lua.runtime.Runtime
import org.bukkit.plugin.Plugin

/** Reloads a script shortly after its files stop changing. */
class Watcher(private val plugin: Plugin, private val runtime: Runtime) {
    private var task: Scheduler.Task? = null
    private var seen: Map<String, Long> = emptyMap()
    private val pending = HashMap<String, Long>()

    val running: Boolean get() = task != null

    fun start() {
        if (running) return
        seen = scan()
        pending.clear()
        task = Scheduler.runTimerAsync(plugin, Runnable { poll() }, 20, 10)
    }

    fun stop() {
        task?.cancel()
        task = null
    }

    private fun scan(): Map<String, Long> {
        val (units, broken) = Projects.discover(runtime.host.scriptsFolder, runtime.host.projectsFolder)
        val result = HashMap<String, Long>()
        for ((name, unit) in units) {
            val files = Projects.luaFiles(unit) +
                if (unit.project) listOf(java.io.File(unit.source, "project.yml")) else emptyList()
            result[name] = files.fold(files.size.toLong()) { stamp, file -> stamp * 31 + file.lastModified() + file.length() }
        }
        for (name in broken.keys) result[name] = -1
        return result
    }

    private fun poll() {
        val now = scan()
        val changed = (now.keys + seen.keys).filter { now[it] != seen[it] }
        seen = now
        changed.forEach { pending[it] = System.currentTimeMillis() }
        // Editors save in several steps, so wait until a file has been quiet.
        val ready = pending.filterValues { System.currentTimeMillis() - it >= 400 }.keys.toList()
        for (name in ready) {
            pending.remove(name)
            Scheduler.runLater(plugin, Runnable {
                val outcome = runtime.reload(name)
                if (outcome.ok) plugin.logger.info(Messages.fileReloaded(name))
            }, 1)
        }
    }
}
