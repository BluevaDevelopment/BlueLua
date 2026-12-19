package net.blueva.lua.api.world

import net.blueva.lua.binding.fail
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import kotlin.math.max
import kotlin.math.min

/** A block-aligned box, both corners included. */
class Region(val world: World, a: Location, b: Location) {
    val minX = min(a.blockX, b.blockX)
    val minY = min(a.blockY, b.blockY)
    val minZ = min(a.blockZ, b.blockZ)
    val maxX = max(a.blockX, b.blockX)
    val maxY = max(a.blockY, b.blockY)
    val maxZ = max(a.blockZ, b.blockZ)

    val volume: Long get() = (maxX - minX + 1L) * (maxY - minY + 1L) * (maxZ - minZ + 1L)

    fun contains(location: Location): Boolean =
        location.world == world && location.blockX in minX..maxX && location.blockY in minY..maxY &&
            location.blockZ in minZ..maxZ
}

object Regions {
    private const val MAX_BLOCKS = 1_000_000L

    fun check(region: Region): Region {
        if (region.volume > MAX_BLOCKS) fail("region is too large (${region.volume} blocks, limit $MAX_BLOCKS)")
        return region
    }

    fun fill(world: World, a: Location, b: Location, material: Material): Int {
        if (!material.isBlock) fail("${Keys.of(material)} is not a block")
        val region = check(Region(world, a, b))
        var changed = 0
        for (x in region.minX..region.maxX) for (y in region.minY..region.maxY) for (z in region.minZ..region.maxZ) {
            val block = world.getBlockAt(x, y, z)
            if (block.type != material) {
                block.setType(material, false)
                changed++
            }
        }
        return changed
    }
}
