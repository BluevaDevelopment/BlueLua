package net.blueva.lua.api.entity

import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.fail
import net.blueva.lua.modern.ParticleData
import net.blueva.luak.LuaTable
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Vibration
import org.bukkit.block.data.BlockData
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Vector

object Particles {
    private val keys = setOf(
        "count", "offset", "speed", "color", "to_color", "size", "block", "item", "power", "roll", "delay", "target",
        "duration",
    )

    fun spawn(key: String, at: Location, table: LuaTable?, only: Player?) {
        val particle = Keys.particle(key)
        val options = Options(table, "particle", keys)
        var count = options.int("count", 1).coerceIn(0, 10_000)
        var spread = options.value("offset").let { value ->
            Position.vectorType.unwrap(value) ?: Vector(value.todouble(), value.todouble(), value.todouble())
        }
        var speed = options.number("speed", 0.0)
        val data = data(particle, key, at, options)
        // Before 1.20.5 potion particles took their color from the offset of a single one.
        if (particle.name == "SPELL_MOB" && options.has("color")) {
            val color = Entities.color(options.string("color")!!)
            count = 0
            speed = 1.0
            spread = Vector(color.red / 255.0, color.green / 255.0, color.blue / 255.0)
        }
        if (only != null) {
            only.spawnParticle(particle, at, count, spread.x, spread.y, spread.z, speed, data)
        } else {
            Position.requireWorld(at).spawnParticle(particle, at, count, spread.x, spread.y, spread.z, speed, data)
        }
    }

    private fun data(particle: Particle, key: String, at: Location, options: Options): Any? {
        fun color(option: String, default: String): Color = Entities.color(options.string(option, default)!!)
        fun ticks(option: String, default: Double) =
            Durations.ticks(options.duration(option, default)).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        val type = particle.dataType
        return when (type) {
            Void::class.java -> null
            Particle.DustOptions::class.java ->
                Particle.DustOptions(color("color", "#ff0000"), options.number("size", 1.0).toFloat())
            Particle.DustTransition::class.java -> Particle.DustTransition(
                color("color", "#ff0000"), color("to_color", "#ffffff"), options.number("size", 1.0).toFloat(),
            )
            BlockData::class.java -> Keys.blockData(options.string("block", "stone")!!)
            ItemStack::class.java -> Items.create(options.string("item", "stone")!!, null)
            Color::class.java -> color("color", "#ffffff")
            Integer::class.java -> ticks("delay", 0.0)
            java.lang.Float::class.java -> if (options.has("roll")) {
                options.number("roll", 0.0).toFloat()
            } else {
                options.number("power", if (particle.name == "DRAGON_BREATH") 1.0 else 0.0).toFloat()
            }
            Vibration::class.java -> {
                val target = target(options) ?: at
                Vibration(at, Vibration.Destination.BlockDestination(target), ticks("duration", 1.0))
            }
            // By name: these classes are missing on older servers.
            else -> when (type.simpleName) {
                "Spell" -> ParticleData.spell(color("color", "#ffffff"), options.number("power", 1.0).toFloat())
                "Trail" -> ParticleData.trail(target(options) ?: at, color("color", "#ffffff"), ticks("duration", 1.0))
                else -> fail("the particle '$key' is not supported yet")
            }
        }
    }

    private fun target(options: Options): Location? {
        val value = options.value("target")
        if (value.isnil()) return null
        return Position.locationType.unwrap(value) ?: Entities.unwrap(value)?.location
            ?: fail("option 'target' in particle must be a Location or an Entity")
    }
}
