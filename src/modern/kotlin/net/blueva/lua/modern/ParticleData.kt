package net.blueva.lua.modern

import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle

/** Particle data that the oldest servers do not have. */
object ParticleData {
    fun spell(color: Color, power: Float): Any = Particle.Spell(color, power)

    fun trail(target: Location, color: Color, ticks: Int): Any = Particle.Trail(target, color, ticks)
}
