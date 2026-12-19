package net.blueva.lua.api.ui

import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.entity.Player

class TablistApi : ApiModule {
    private val tablist = Namespace("tablist").apply {
        function("set", "(player: Player, options: { header?: string, footer?: string })") { args ->
            val player = Players.player(args, 1)
            val options = Options(args.table(2), "tablist.set", setOf("header", "footer"))
            player.setPlayerListHeaderFooter(
                Text.legacy(options.string("header", "")!!),
                Text.legacy(options.string("footer", "")!!),
            )
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("tablist", tablist.table())
    }
}
