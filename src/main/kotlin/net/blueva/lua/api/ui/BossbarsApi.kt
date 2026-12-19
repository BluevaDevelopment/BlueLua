package net.blueva.lua.api.ui

import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.Bukkit
import org.bukkit.boss.BarColor
import org.bukkit.boss.BarFlag
import org.bukkit.boss.BarStyle
import org.bukkit.boss.BossBar
import org.bukkit.entity.Player

class Bar(val bar: BossBar, var text: String)

class BossbarsApi : ApiModule {
    private val barType = LuaType<Bar>("BossBar")

    private val bossbars = Namespace("bossbars").apply {
        function("create", "(text: string, options?: { color?: string, style?: string, progress?: number }): BossBar") { bossbar(it) }
    }

    init {
        register()
    }

    private fun color(name: String): BarColor =
        BarColor.values().firstOrNull { it.name.equals(name, true) } ?: fail("unknown bar color '$name'")

    private fun style(name: String): BarStyle = when (name) {
        "solid" -> BarStyle.SOLID
        "segmented_6" -> BarStyle.SEGMENTED_6
        "segmented_10" -> BarStyle.SEGMENTED_10
        "segmented_12" -> BarStyle.SEGMENTED_12
        "segmented_20" -> BarStyle.SEGMENTED_20
        else -> fail("unknown bar style '$name'")
    }

    private fun bossbar(args: Args): Any {
        val script = Script.current()
        val text = args.string(1)
        val options = Options(args.optTable(2), "bossbars.create", setOf("color", "style", "progress"))
        val bar = Bukkit.createBossBar(
            Text.legacy(text),
            color(options.string("color", "white")!!),
            style(options.string("style", "solid")!!),
            *arrayOf<BarFlag>(),
        )
        bar.progress = options.number("progress", 1.0).coerceIn(0.0, 1.0)
        script.register { bar.removeAll() }
        return barType.wrap(Bar(bar, text))
    }

    private fun register() {
        barType.field("text", "string", { b, a ->
            b.text = a.string(1)
            b.bar.setTitle(Text.legacy(b.text))
        }) { it.text }
        barType.field("progress", "number", { b, a -> b.bar.progress = a.number(1).coerceIn(0.0, 1.0) }) { it.bar.progress }
        barType.field("color", "string", { b, a -> b.bar.color = color(a.string(1)) }) { it.bar.color }
        barType.field("visible", "boolean", { b, a -> b.bar.isVisible = a.boolean(1) }) { it.bar.isVisible }
        barType.field("players", "Player[]") { it.bar.players }
        barType.method("add", "(player: Player)") { b, a -> b.bar.addPlayer(Players.player(a, 1)) }
        barType.method("remove", "(player: Player)") { b, a -> b.bar.removePlayer(Players.player(a, 1)) }
        barType.method("clear", "()") { b, _ -> b.bar.removeAll() }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("bossbars", bossbars.table())
    }
}
