package net.blueva.lua.api.world

import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Script
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.plugin.Plugin
import java.util.UUID

class LoadedArea(val chunks: Int) {
    lateinit var registration: Registration
}

/** Chunks scripts keep loaded. The server has one ticket per plugin, so overlapping areas are counted. */
object LoadedAreas {
    private const val MAX_CHUNKS = 1024

    var plugin: Plugin? = null
    private val areaType = LuaType<LoadedArea>("LoadedArea")
    private val holders = HashMap<Triple<UUID, Int, Int>, Int>()

    init {
        areaType.field("chunks", "integer") { it.chunks }
        areaType.method("remove", "()") { area, _ -> area.registration.remove() }
    }

    fun keep(world: World, a: Location, b: Location): Any {
        val xs = (minOf(a.blockX, b.blockX) shr 4)..(maxOf(a.blockX, b.blockX) shr 4)
        val zs = (minOf(a.blockZ, b.blockZ) shr 4)..(maxOf(a.blockZ, b.blockZ) shr 4)
        val count = (xs.last - xs.first + 1L) * (zs.last - zs.first + 1L)
        if (count > MAX_CHUNKS) fail("this area has $count chunks, the limit is $MAX_CHUNKS")
        val area = LoadedArea(count.toInt())
        val id = world.uid
        area.registration = Script.current().register({
            each(xs, zs) { x, z ->
                if (holders.merge(Triple(id, x, z), 1, Int::plus) == 1) world.addPluginChunkTicket(x, z, plugin!!)
            }
        }) {
            val loaded = Bukkit.getWorld(id)
            each(xs, zs) { x, z ->
                val left = holders.merge(Triple(id, x, z), -1) { now, change -> (now + change).takeIf { it > 0 } }
                if (left == null) loaded?.removePluginChunkTicket(x, z, plugin!!)
            }
        }
        return areaType.wrap(area)
    }

    private inline fun each(xs: IntRange, zs: IntRange, run: (Int, Int) -> Unit) {
        for (x in xs) for (z in zs) run(x, z)
    }
}
