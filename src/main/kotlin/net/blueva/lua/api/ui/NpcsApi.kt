package net.blueva.lua.api.ui

import net.blueva.foundation.npc.NPCs
import net.blueva.foundation.npc.Npc
import net.blueva.foundation.npc.Skin
import net.blueva.foundation.npc.event.NpcClickEvent
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import java.util.UUID

class LiveNpc(val npc: Npc, val script: Script, var name: String, var click: LuaFunction?) {
    lateinit var registration: Registration
}

class NpcsApi(private val plugin: Plugin) : ApiModule, Listener {
    private val npcType = LuaType<LiveNpc>("Npc")
    private val npcs = HashMap<UUID, LiveNpc>()
    private var npcsReady = false

    private val npcNamespace = Namespace("npcs").apply {
        function("create", "(location: Location, options?: { name?: string, skin?: string, look_at_players?: boolean, on_click?: function }): Npc") {
            npc(it)
        }
    }

    init {
        register()
    }

    private fun npc(args: Args): Any {
        val script = Script.current()
        val location = Position.location(args, 1)
        val options = Options(args.optTable(2), "npcs.create", setOf("name", "skin", "look_at_players", "on_click"))
        if (!npcsReady) {
            NPCs.init(plugin)
            npcsReady = true
        }
        val name = options.string("name", "")!!
        val npc = try {
            NPCs.create(location, Text.legacy(name))
        } catch (error: Throwable) {
            fail("NPCs are not supported on this server: ${error.message}")
        }
        val live = LiveNpc(npc, script, name, options.function("on_click"))
        npcs[npc.uuid] = live
        live.registration = script.register {
            npcs.remove(npc.uuid)
            // The library removes an NPC by moving it out of every registry.
            val destroy = npc.javaClass.getMethod("destroy")
            destroy.isAccessible = true
            destroy.invoke(npc)
        }
        options.string("skin")?.let { skin ->
            Skin.fetchByName(plugin, skin) { fetched -> if (live.registration.active && fetched != null) npc.skin(fetched) }
        }
        if (options.boolean("look_at_players", false)) npc.lookAtClosestPlayer(true)
        return npcType.wrap(live)
    }

    private fun register() {
        npcType.field("name", "string", { n, a ->
            n.name = a.string(1)
            n.npc.name(Text.legacy(n.name))
        }) { it.name }
        npcType.field("location", "Location", { n, a -> n.npc.teleport(Position.location(a, 1)) }) {
            Position.wrap(it.npc.location)
        }
        npcType.method("on_click", "(handler: function)") { n, a -> n.click = a.function(1) }
        npcType.method("look_at", "(player: Player)") { n, a -> n.npc.lookAt(Players.player(a, 1)) }
        npcType.method("skin", "(player_name: string)") { n, a ->
            Skin.fetchByName(plugin, a.string(1)) { fetched -> if (n.registration.active && fetched != null) n.npc.skin(fetched) }
        }
        npcType.method("equip", "(item?: Item|string)") { n, a ->
            val item = Items.optItem(a, 1)
            if (item != null) n.npc.equipment(item) else n.npc.equipment()
        }
        npcType.method("remove", "()") { n, _ -> n.registration.remove() }
    }

    @EventHandler
    fun click(event: NpcClickEvent) {
        val live = npcs[event.npc.uuid] ?: return
        val handler = live.click ?: return
        val click = LuaTable()
        click.set("player", Players.wrap(event.player))
        click.set("npc", npcType.wrap(live))
        click.set("click", net.blueva.lua.binding.lua(event.clickType.name.lowercase()))
        invoke(live.script, handler, "npc click", event.player, click)
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("npcs", npcNamespace.table())
    }
}
