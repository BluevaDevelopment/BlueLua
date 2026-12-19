package net.blueva.lua.api.ui

import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.api.world.Region
import net.blueva.lua.api.world.Regions
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.event.player.PlayerTeleportEvent
import java.util.UUID

class WatchedRegion(val region: Region, val script: Script) {
    var enter: LuaFunction? = null
    var leave: LuaFunction? = null
    val inside = HashSet<UUID>()
    var watching = false
}

class RegionsApi : ApiModule, Listener {
    private val watched = LinkedHashSet<WatchedRegion>()

    private val regionType = LuaType<WatchedRegion>("Region").apply {
        field("min", "Location") { with(it.region) { Position.wrap(Location(world, minX.toDouble(), minY.toDouble(), minZ.toDouble())) } }
        field("max", "Location") { with(it.region) { Position.wrap(Location(world, maxX.toDouble(), maxY.toDouble(), maxZ.toDouble())) } }
        field("world", "World") { it.region.world }
        field("volume", "integer") { it.region.volume }
        method("contains", "(location: Location|Player|Entity): boolean") { r, a -> r.region.contains(Position.location(a, 1)) }
        method("players", "(): Player[]") { r, _ -> Bukkit.getOnlinePlayers().filter { r.region.contains(it.location) } }
        method("entities", "(): Entity[]") { r, _ -> r.region.world.entities.filter { r.region.contains(it.location) } }
        method("fill", "(type: string): integer") { r, a ->
            val corner = { x: Int, y: Int, z: Int -> Location(r.region.world, x.toDouble(), y.toDouble(), z.toDouble()) }
            with(r.region) {
                Regions.fill(world, corner(minX, minY, minZ), corner(maxX, maxY, maxZ), Keys.material(a.string(1)))
            }
        }
        method("on_enter", "(handler: function(player: Player))") { r, a ->
            r.enter = a.function(1)
            watch(r)
        }
        method("on_leave", "(handler: function(player: Player))") { r, a ->
            r.leave = a.function(1)
            watch(r)
        }
    }

    init {
        Global.add("region", "(a: Location, b: Location): Region") { args ->
            val first = Position.location(args, 1)
            val second = Position.location(args, 2)
            val world = Position.requireWorld(first)
            if (second.world != world) fail("both corners must be in the same world")
            regionType.wrap(WatchedRegion(Region(world, first, second), Script.current()))
        }
    }

    override fun install(script: Script, globals: Globals) {}

    private fun watch(region: WatchedRegion) {
        if (region.watching) return
        region.watching = true
        region.script.register(
            {
                Bukkit.getOnlinePlayers().filter { region.region.contains(it.location) }.forEach { region.inside.add(it.uniqueId) }
                watched.add(region)
            },
            { watched.remove(region) },
        )
    }

    private fun update(player: Player, location: Location?) {
        if (watched.isEmpty()) return
        for (region in watched.toList()) {
            val inside = location != null && region.region.contains(location)
            val changed = if (inside) region.inside.add(player.uniqueId) else region.inside.remove(player.uniqueId)
            if (!changed) continue
            val handler = (if (inside) region.enter else region.leave) ?: continue
            invoke(region.script, handler, if (inside) "region enter" else "region leave", player, Players.wrap(player))
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun move(event: PlayerMoveEvent) {
        val to = event.to ?: return
        if (event.from.blockX != to.blockX || event.from.blockY != to.blockY || event.from.blockZ != to.blockZ) {
            update(event.player, to)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun teleport(event: PlayerTeleportEvent) {
        update(event.player, event.to)
    }

    @EventHandler
    fun join(event: PlayerJoinEvent) = update(event.player, event.player.location)

    @EventHandler
    fun respawn(event: PlayerRespawnEvent) = update(event.player, event.respawnLocation)

    @EventHandler
    fun quit(event: PlayerQuitEvent) = update(event.player, null)
}
