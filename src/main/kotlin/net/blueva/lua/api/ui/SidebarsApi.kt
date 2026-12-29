package net.blueva.lua.api.ui

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.foundation.scoreboard.BfScoreboard
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.strings
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.util.UUID

class Sidebar(val script: Script, var title: String, var lines: LuaValue) {
    val boards = HashMap<UUID, BfScoreboard>()

    private fun render(player: Player): List<String> {
        val source = lines
        val table = if (source is LuaFunction) script.enter { source.call(Players.wrap(player))!! } else source
        if (table !is LuaTable) fail("sidebar lines must be a list or a function returning one")
        return table.strings().take(15).map(Text::legacy)
    }

    fun show(player: Player) {
        // A relog creates a new player object, and the old board would write to the closed connection.
        val board = boards[player.uniqueId]?.takeIf { it.player === player }
            ?: BfScoreboard(player).also { boards[player.uniqueId] = it }
        board.updateTitle(Text.legacy(title))
        board.updateLines(render(player))
    }

    fun hide(uuid: UUID) {
        boards.remove(uuid)?.let { if (!it.isDeleted && it.player.isOnline) it.delete() }
    }

    fun update() {
        for ((uuid, board) in boards.entries.toList()) {
            val player = Bukkit.getPlayer(uuid)
            if (player == null || board.player !== player) {
                boards.remove(uuid)
                if (player != null) show(player)
                continue
            }
            try {
                show(player)
            } catch (error: Exception) {
                script.runtime.report(script, "sidebar", error.message ?: error.toString())
            }
        }
    }
}

class SidebarsApi(private val plugin: Plugin) : ApiModule {
    private val sidebarType = LuaType<Sidebar>("Sidebar")

    private val sidebars = Namespace("sidebars").apply {
        function("create", "(options: { title?: string, lines: string[]|function, update_every?: duration }): Sidebar") {
            sidebar(it)
        }
    }

    init {
        register()
    }

    private fun sidebar(args: Args): Any {
        val script = Script.current()
        val options = Options(args.table(1), "sidebars.create", setOf("title", "lines", "update_every"))
        val lines = options.value("lines")
        if (lines !is LuaTable && lines !is LuaFunction) fail("sidebars.create needs lines")
        val sidebar = Sidebar(script, options.string("title", "")!!, lines)
        val interval = options.duration("update_every", if (lines is LuaFunction) 1.0 else 0.0)
        var task: Scheduler.Task? = null
        script.register(
            {
                if (interval > 0) {
                    val ticks = Durations.ticks(interval).coerceAtLeast(1)
                    task = Scheduler.runTimer(plugin, Runnable { sidebar.update() }, ticks, ticks)
                }
            },
            {
                task?.cancel()
                sidebar.boards.keys.toList().forEach(sidebar::hide)
            },
        )
        return sidebarType.wrap(sidebar)
    }

    private fun register() {
        sidebarType.field("title", "string", { s, a ->
            s.title = a.string(1)
            s.update()
        }) { it.title }
        sidebarType.field("lines", "string[]|function", { s, a ->
            val value = a.value(1)
            if (value !is LuaTable && value !is LuaFunction) a.bad(1, "list or function")
            s.lines = value
            s.update()
        }) { it.lines }
        sidebarType.method("show", "(player: Player)") { s, a -> s.show(Players.player(a, 1)) }
        sidebarType.method("hide", "(player: Player)") { s, a -> s.hide(Players.player(a, 1).uniqueId) }
        sidebarType.method("update", "()") { s, _ -> s.update() }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("sidebars", sidebars.table())
    }
}
