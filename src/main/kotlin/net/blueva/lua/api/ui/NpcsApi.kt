package net.blueva.lua.api.ui

import net.blueva.foundation.hologram.Hologram
import net.blueva.foundation.hologram.Holograms
import net.blueva.foundation.npc.NPCs
import net.blueva.foundation.npc.Npc
import net.blueva.foundation.npc.Skin
import net.blueva.foundation.npc.event.NpcClickEvent
import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Appearance
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerEvent
import org.bukkit.plugin.Plugin
import java.util.UUID

class LiveNpc(val npc: Npc, val script: Script, var name: String, var click: LuaFunction?) : Display() {
    override val location: Location get() = npc.location
    private var label: Hologram? = null

    override fun showTo(player: Player) {
        npc.showTo(player)
        label?.showTo(player)
    }

    override fun hideFrom(player: Player) {
        npc.hideFrom(player)
        label?.hideFrom(player)
    }

    /** The vanilla tag has no colors or spaces, so the name is drawn above it. Folia cannot hide that tag. */
    fun rename(text: String) {
        name = text
        npc.name(Text.legacy(text))
        if (Scheduler.isFoliaRuntime() || !Holograms.isSupported()) {
            npc.nameVisible(text.isNotEmpty())
            return
        }
        val current = label
        when {
            text.isEmpty() -> {
                current?.destroy()
                label = null
            }
            current != null -> current.text(listOf(Text.legacy(text)))
            else -> {
                label = Holograms.create(above(npc.location), listOf(Text.legacy(text)))
                redraw()
            }
        }
    }

    fun move(to: Location) {
        npc.teleport(to)
        label?.teleport(above(to))
    }

    fun removeLabel() {
        label?.destroy()
        label = null
    }

    private fun above(at: Location) = at.clone().add(0.0, LABEL_HEIGHT, 0.0)

    private companion object {
        const val LABEL_HEIGHT = 2.05
    }
}

class NpcsApi(private val plugin: Plugin, private val tracker: DisplayTracker) : ApiModule, Listener {
    private val npcType = LuaType<LiveNpc>("Npc")
    private val npcs = HashMap<UUID, LiveNpc>()
    private var npcsReady = false

    private val npcNamespace = Namespace("npcs").apply {
        function("create", "(location: Location, options?: { name?: string, skin?: string|table, look_at_players?: boolean, glow?: string, on_click?: function }): Npc") {
            npc(it)
        }
    }

    init {
        register()
    }

    private fun npc(args: Args): Any {
        val script = Script.current()
        val location = Position.location(args, 1)
        val options = Options(args.optTable(2), "npcs.create", setOf("name", "skin", "look_at_players", "glow", "on_click"))
        val glow = options.string("glow")?.let(::glowColor)
        if (!npcsReady) {
            NPCs.init(plugin)
            Holograms.init(plugin)
            npcsReady = true
        }
        val name = options.string("name", "")!!
        val npc = try {
            NPCs.create(location, Text.plain(name))
        } catch (error: Throwable) {
            fail("NPCs are not supported on this server: ${error.message}")
        }
        val live = LiveNpc(npc, script, name, options.function("on_click"))
        live.rename(name)
        npcs[npc.uuid] = live
        live.registration = script.register({ tracker.add(live) }) {
            tracker.remove(live)
            npcs.remove(npc.uuid)
            live.removeLabel()
            // The library removes an NPC by moving it out of every registry.
            val destroy = npc.javaClass.getMethod("destroy")
            destroy.isAccessible = true
            destroy.invoke(npc)
        }
        if (options.has("skin")) skin(live, options.value("skin").takeIf { it is LuaTable } ?: lua(options.string("skin")!!))
        if (glow != null) npc.glow(glow)
        if (options.boolean("look_at_players", false)) npc.lookAtClosestPlayer(true)
        return npcType.wrap(live)
    }

    /** A player name, looked up online, or the texture itself. */
    private fun skin(live: LiveNpc, value: LuaValue) {
        if (value is LuaTable) {
            val (texture, signature) = Appearance.texture(value)
            live.npc.skin(Skin.of(texture, signature))
            return
        }
        Skin.fetchByName(plugin, value.tojstring()) { fetched ->
            if (live.registration.active && fetched != null) live.npc.skin(fetched)
        }
    }

    private fun glowColor(name: String): ChatColor =
        ChatColor.values().firstOrNull { it.isColor && it.name.equals(name, true) } ?: fail("unknown glow color '$name'")

    private fun register() {
        npcType.field("name", "string", { n, a -> n.rename(a.string(1)) }) { it.name }
        npcType.field("location", "Location", { n, a -> n.move(Position.location(a, 1)) }) {
            Position.wrap(it.npc.location)
        }
        npcType.field("glow", "string?", { n, a -> n.npc.glow(a.optString(1)?.let(::glowColor)) }) {
            it.npc.glowColor?.name?.lowercase()
        }
        npcType.method("on_click", "(handler: function)") { n, a -> n.click = a.function(1) }
        npcType.method("look_at", "(player: Player)") { n, a -> n.npc.lookAt(Players.player(a, 1)) }
        npcType.method("skin", "(player_name: string|table)") { n, a ->
            skin(n, a.value(1).takeIf { it is LuaTable } ?: lua(a.string(1)))
        }
        npcType.method("equip", "(item?: Item|string)") { n, a ->
            val item = Items.optItem(a, 1)
            if (item != null) n.npc.equipment(item) else n.npc.equipment()
        }
        npcType.method("show", "(player: Player)") { n, a -> n.show(Players.player(a, 1)) }
        npcType.method("hide", "(player: Player)") { n, a -> n.hide(Players.player(a, 1)) }
        npcType.method("remove", "()") { n, _ -> n.registration.remove() }
    }

    @EventHandler
    fun click(event: NpcClickEvent) {
        clicked(npcs[event.npc.uuid] ?: return, event.player, event.clickType.name.lowercase())
    }

    private fun clicked(live: LiveNpc, player: Player, kind: String) {
        val handler = live.click ?: return
        val click = LuaTable()
        click.set("player", Players.wrap(player))
        click.set("npc", npcType.wrap(live))
        click.set("click", lua(kind))
        invoke(live.script, handler, "npc click", player, click)
    }

    private val lastClick = HashMap<UUID, Long>()

    /** Paper's event: the library's detection misses attacks on 1.21.11. */
    fun listenUnknownEntityClicks() {
        @Suppress("UNCHECKED_CAST")
        val type = runCatching {
            Class.forName("com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent") as Class<out PlayerEvent>
        }.getOrNull() ?: return
        Bukkit.getPluginManager().registerEvent(type, this, EventPriority.NORMAL, { _, event ->
            if (!type.isInstance(event)) return@registerEvent
            val player = (event as PlayerEvent).player
            val id = type.getMethod("getEntityId").invoke(event) as Int
            val live = npcs.values.firstOrNull { it.npc.entityId == id } ?: return@registerEvent
            val attack = type.getMethod("isAttack").invoke(event) as Boolean
            // The client sends an interaction once per hand and sometimes twice.
            val now = System.currentTimeMillis()
            if (now - (lastClick[player.uniqueId] ?: 0) < 250) return@registerEvent
            lastClick[player.uniqueId] = now
            clicked(live, player, if (attack) "left" else "right")
        }, plugin)
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("npcs", npcNamespace.table())
    }
}
