package net.blueva.lua.api.world

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.HostFunction
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.toLua
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Entity
import org.bukkit.util.Vector

/** Location and Vector are values: scripts get copies and writing them back is explicit. */
object Position {
    val vectorType = LuaType<Vector>("Vector")
    val locationType = LuaType<Location>("Location")

    fun wrap(location: Location) = locationType.wrap(location.clone())
    fun wrap(vector: Vector) = vectorType.wrap(vector.clone())

    fun world(args: Args, index: Int): World {
        Worlds.worldType.unwrap(args.value(index))?.let { return it }
        val name = args.string(index)
        return Bukkit.getWorld(name) ?: fail("there is no world called '$name'")
    }

    /** A Location, or the location of an entity or block. */
    fun location(args: Args, index: Int): Location {
        val value = args.value(index)
        locationType.unwrap(value)?.let { return it.clone() }
        net.blueva.lua.api.entity.Entities.entityType.unwrap(value)?.let { return it.live().location }
        Blocks.blockType.unwrap(value)?.let { return it.location }
        args.bad(index, "Location")
    }

    fun optLocation(args: Args, index: Int): Location? = if (args.has(index)) location(args, index) else null

    fun vector(args: Args, index: Int): Vector =
        vectorType.unwrap(args.value(index))?.clone() ?: args.bad(index, "Vector")

    private fun axis(name: String, get: (Location) -> Double, set: (Location, Double) -> Unit) =
        locationType.field(name, "number", { l, a -> set(l, a.number(1)) }) { get(it) }

    init {
        axis("x", { it.x }, { l, v -> l.x = v })
        axis("y", { it.y }, { l, v -> l.y = v })
        axis("z", { it.z }, { l, v -> l.z = v })
        locationType.field("yaw", "number", { l, a -> l.yaw = a.number(1).toFloat() }) { it.yaw.toDouble() }
        locationType.field("pitch", "number", { l, a -> l.pitch = a.number(1).toFloat() }) { it.pitch.toDouble() }
        locationType.field("world", "World", { l, a -> l.world = world(a, 1) }) { it.world }
        locationType.field("block_x", "integer") { it.blockX }
        locationType.field("block_y", "integer") { it.blockY }
        locationType.field("block_z", "integer") { it.blockZ }
        locationType.method("clone", "(): Location") { l, _ -> wrap(l) }
        locationType.method("add", "(x: number|Vector, y?: number, z?: number): Location") { l, a -> shift(l, a, 1.0) }
        locationType.method("sub", "(x: number|Vector, y?: number, z?: number): Location") { l, a -> shift(l, a, -1.0) }
        locationType.method("distance", "(other: Location): number") { l, a ->
            val other = location(a, 1)
            if (other.world != l.world) fail("cannot measure the distance between two worlds")
            l.distance(other)
        }
        locationType.method("direction", "(): Vector") { l, _ -> wrap(l.direction) }
        locationType.method("block", "(): Block") { l, _ -> Blocks.wrap(requireWorld(l).getBlockAt(l)) }
        locationType.method("center", "(): Location") { l, _ ->
            wrap(Location(l.world, l.blockX + 0.5, l.blockY + 0.5, l.blockZ + 0.5, l.yaw, l.pitch))
        }
        locationType.method("toward", "(other: Location): Vector") { l, a ->
            val delta = location(a, 1).toVector().subtract(l.toVector())
            wrap(if (delta.lengthSquared() == 0.0) delta else delta.normalize())
        }
        locationType.string { "Location(${it.world?.name}, ${format(it.x)}, ${format(it.y)}, ${format(it.z)})" }
        locationType.operator("__add", HostFunction("Location:__add") {
            wrap(location(it, 1).add(vector(it, 2)))
        })
        locationType.operator("__sub", HostFunction("Location:__sub") {
            wrap(location(it, 1).subtract(vector(it, 2)))
        })

        vectorType.field("x", "number", { v, a -> v.x = a.number(1) }) { it.x }
        vectorType.field("y", "number", { v, a -> v.y = a.number(1) }) { it.y }
        vectorType.field("z", "number", { v, a -> v.z = a.number(1) }) { it.z }
        vectorType.method("length", "(): number") { v, _ -> v.length() }
        vectorType.method("normalize", "(): Vector") { v, _ ->
            wrap(if (v.lengthSquared() == 0.0) v.clone() else v.clone().normalize())
        }
        vectorType.method("dot", "(other: Vector): number") { v, a -> v.dot(vector(a, 1)) }
        vectorType.method("cross", "(other: Vector): Vector") { v, a -> wrap(v.clone().crossProduct(vector(a, 1))) }
        vectorType.method("clone", "(): Vector") { v, _ -> wrap(v) }
        vectorType.string { "Vector(${format(it.x)}, ${format(it.y)}, ${format(it.z)})" }
        vectorType.operator("__add", HostFunction("Vector:__add") { wrap(vector(it, 1).add(vector(it, 2))) })
        vectorType.operator("__sub", HostFunction("Vector:__sub") { wrap(vector(it, 1).subtract(vector(it, 2))) })
        vectorType.operator("__mul", HostFunction("Vector:__mul") {
            val scalarFirst = it.value(1).type() == net.blueva.luak.LuaValue.TNUMBER
            wrap(vector(it, if (scalarFirst) 2 else 1).multiply(it.number(if (scalarFirst) 1 else 2)))
        })
    }

    private fun format(value: Double) = String.format(java.util.Locale.US, "%.2f", value)

    fun requireWorld(location: Location): World = location.world ?: fail("this location has no world")

    private fun shift(location: Location, args: Args, sign: Double): Any {
        val delta = vectorType.unwrap(args.value(1))?.clone()
            ?: Vector(args.number(1), args.optNumber(2, 0.0), args.optNumber(3, 0.0))
        return toLua(wrap(location.clone().add(delta.multiply(sign))))
    }

    fun entityLocation(entity: Entity) = wrap(entity.location)
}
