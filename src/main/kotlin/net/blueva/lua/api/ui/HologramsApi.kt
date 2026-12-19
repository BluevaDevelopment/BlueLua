package net.blueva.lua.api.ui

import net.blueva.foundation.hologram.Hologram
import net.blueva.foundation.hologram.Holograms
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.strings
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.plugin.Plugin

class LiveHologram(val hologram: Hologram, var lines: List<String>) {
    lateinit var registration: Registration
}

class HologramsApi(private val plugin: Plugin) : ApiModule {
    private val hologramType = LuaType<LiveHologram>("Hologram")
    private var hologramsReady = false

    private val holograms = Namespace("holograms").apply {
        function("create", "(location: Location, lines: string[]): Hologram") { hologram(it) }
    }

    init {
        register()
    }

    private fun hologram(args: Args): Any {
        val script = Script.current()
        val location = Position.location(args, 1)
        val lines = args.table(2).strings()
        if (!hologramsReady) {
            Holograms.init(plugin)
            hologramsReady = true
        }
        if (!Holograms.isSupported()) fail("holograms are not supported on this server")
        val live = LiveHologram(Holograms.create(location, lines.map(Text::legacy)), lines)
        live.registration = script.register { live.hologram.destroy() }
        return hologramType.wrap(live)
    }

    private fun register() {
        hologramType.field("lines", "string[]", { h, a ->
            h.lines = a.table(1).strings()
            h.hologram.text(h.lines.map(Text::legacy))
        }) { it.lines }
        hologramType.field("location", "Location", { h, a -> h.hologram.teleport(Position.location(a, 1)) }) {
            Position.wrap(it.hologram.location)
        }
        hologramType.method("show", "(player: Player)") { h, a -> h.hologram.showTo(Players.player(a, 1)) }
        hologramType.method("hide", "(player: Player)") { h, a -> h.hologram.hideFrom(Players.player(a, 1)) }
        hologramType.method("remove", "()") { h, _ -> h.registration.remove() }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("holograms", holograms.table())
    }
}
