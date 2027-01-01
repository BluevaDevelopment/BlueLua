package net.blueva.lua.modern

import org.bukkit.Color
import org.bukkit.block.data.BlockData
import org.bukkit.entity.BlockDisplay
import org.bukkit.entity.Display
import org.bukkit.entity.Entity
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.TextDisplay
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Transformation
import org.bukkit.util.Vector
import org.joml.Quaternionf

/** Display entities, since 1.19.4. The setters of one kind return false on the others. */
object Displays {
    fun isDisplay(entity: Entity): Boolean = entity is Display

    fun block(entity: Entity, block: BlockData): Boolean = (entity as? BlockDisplay)?.let { it.block = block } != null

    fun item(entity: Entity, item: ItemStack): Boolean = (entity as? ItemDisplay)?.let { it.setItemStack(item) } != null

    @Suppress("DEPRECATION")
    fun text(entity: Entity, text: String): Boolean = (entity as? TextDisplay)?.let { it.text = text } != null

    fun lineWidth(entity: Entity, width: Int): Boolean = (entity as? TextDisplay)?.let { it.lineWidth = width } != null

    fun shadowed(entity: Entity, value: Boolean): Boolean =
        (entity as? TextDisplay)?.let { it.isShadowed = value } != null

    fun seeThrough(entity: Entity, value: Boolean): Boolean =
        (entity as? TextDisplay)?.let { it.isSeeThrough = value } != null

    fun background(entity: Entity, argb: Int): Boolean =
        (entity as? TextDisplay)?.let { it.backgroundColor = Color.fromARGB(argb) } != null

    /** Null parts keep what the display already has. Rotation is in degrees around each axis. */
    fun transform(entity: Entity, scale: Vector?, translation: Vector?, rotation: Vector?) {
        val display = entity as Display
        val current = display.transformation
        val turned = rotation?.let { Quaternionf().rotationYXZ(radians(it.y), radians(it.x), radians(it.z)) }
        display.transformation = Transformation(
            translation?.toVector3f() ?: current.translation,
            turned ?: current.leftRotation,
            scale?.toVector3f() ?: current.scale,
            current.rightRotation,
        )
    }

    fun interpolate(entity: Entity, ticks: Int) {
        val display = entity as Display
        display.interpolationDuration = ticks
        display.interpolationDelay = 0
    }

    fun teleportDuration(entity: Entity, ticks: Int) {
        (entity as Display).teleportDuration = ticks
    }

    fun brightness(entity: Entity, block: Int, sky: Int) {
        (entity as Display).brightness = Display.Brightness(block, sky)
    }

    fun viewRange(entity: Entity, range: Float) {
        (entity as Display).viewRange = range
    }

    fun billboard(entity: Entity, name: String): Boolean {
        val mode = Display.Billboard.values().firstOrNull { it.name.equals(name, true) } ?: return false
        (entity as Display).billboard = mode
        return true
    }

    private fun radians(degrees: Double) = Math.toRadians(degrees).toFloat()
}
