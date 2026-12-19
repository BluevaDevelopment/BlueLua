package net.blueva.lua.api.entity

import net.blueva.lua.api.data.PersistentData
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.api.Text
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.fail
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect

object Entities {
    val entityType = LuaType<EntityRef>("Entity", valid = { it.valid })

    /** Folia only moves entities asynchronously, so there the new location shows a tick later. */
    fun move(entity: Entity, target: org.bukkit.Location): Boolean {
        if (!net.blueva.foundation.scheduler.Scheduler.isFoliaRuntime()) return entity.teleport(target)
        entity.javaClass.getMethod("teleportAsync", org.bukkit.Location::class.java).invoke(entity, target)
        return true
    }

    fun wrap(entity: Entity): LuaValue = entityType.wrap(EntityRef(entity))

    fun unwrap(value: LuaValue): Entity? =
        entityType.unwrap(value)?.live() ?: Players.playerType.unwrap(value)?.live()

    fun entity(args: Args, index: Int): Entity {
        val entity = unwrap(args.value(index)) ?: args.bad(index, "Entity")
        if (!entity.isValid && entity !is Player) fail("this entity is no longer valid")
        return entity
    }

    fun optEntity(args: Args, index: Int): Entity? = if (args.has(index)) entity(args, index) else null

    fun living(entity: Entity): LivingEntity = entity as? LivingEntity ?: fail("this entity is not alive")

    fun maxHealth(entity: LivingEntity): Double = entity.getAttribute(Attribute.GENERIC_MAX_HEALTH)?.value ?: entity.health

    fun setHealth(entity: LivingEntity, health: Double) {
        entity.health = health.coerceIn(0.0, maxHealth(entity))
    }

    fun effect(target: LivingEntity, args: Args) {
        val type = Keys.effect(args.string(1))
        val ticks = Durations.ticks(args.duration(2)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val options = Options(args.optTable(3), "effect", setOf("level", "particles", "icon"))
        val level = options.int("level", 1)
        if (level !in 1..256) fail("effect level must be between 1 and 256")
        target.addPotionEffect(
            PotionEffect(type, ticks, level - 1, false, options.boolean("particles", true), options.boolean("icon", true)),
        )
    }

    fun particle(key: String, at: Location, table: LuaTable?, only: Player?) {
        val particle = Keys.particle(key)
        val options = Options(table, "particle", setOf("count", "offset", "speed", "color", "size", "block", "item"))
        val count = options.int("count", 1).coerceIn(0, 10_000)
        val spread = options.value("offset").let { value ->
            Position.vectorType.unwrap(value) ?: org.bukkit.util.Vector(value.todouble(), value.todouble(), value.todouble())
        }
        val speed = options.number("speed", 0.0)
        val data: Any? = when (particle.dataType) {
            Void::class.java -> null
            Particle.DustOptions::class.java ->
                Particle.DustOptions(color(options.string("color", "#ff0000")!!), options.number("size", 1.0).toFloat())
            org.bukkit.block.data.BlockData::class.java ->
                Keys.material(options.string("block", "stone")!!).createBlockData()
            org.bukkit.inventory.ItemStack::class.java -> Items.create(options.string("item", "stone")!!, null)
            else -> fail("the particle '$key' is not supported yet")
        }
        if (only != null) {
            only.spawnParticle(particle, at, count, spread.x, spread.y, spread.z, speed, data)
        } else {
            Position.requireWorld(at).spawnParticle(particle, at, count, spread.x, spread.y, spread.z, speed, data)
        }
    }

    fun color(hex: String): Color {
        val value = hex.removePrefix("#").toIntOrNull(16)
        if (value == null || hex.removePrefix("#").length != 6) fail("colors look like '#ff8800'")
        return Color.fromRGB(value)
    }

    private fun flag(name: String, get: (Entity) -> Boolean, set: (Entity, Boolean) -> Unit) =
        entityType.field(name, "boolean", { e, a -> set(e.live(), a.boolean(1)) }) { get(it.live()) }

    init {
        entityType.field("uuid", "string", stale = true) { it.uuid }
        entityType.field("type", "string", stale = true) { it.live().type.key.key }
        entityType.field("world", "World") { it.live().world }
        entityType.field("location", "Location", { e, a -> move(e.live(), Position.location(a, 1)) }) {
            Position.wrap(it.live().location)
        }
        entityType.field("velocity", "Vector", { e, a -> e.live().velocity = Position.vector(a, 1) }) {
            Position.wrap(it.live().velocity)
        }
        entityType.field("name", "string", { e, a ->
            if (e.live() is Player) fail("use display_name for players")
            val name = a.optString(1)
            @Suppress("DEPRECATION")
            e.live().customName = name?.let(Text::legacy)
        }) { ref ->
            val entity = ref.live()
            if (entity is Player) entity.name else {
                @Suppress("DEPRECATION")
                entity.customName?.let { Text.fromLegacy(it) }
            }
        }
        flag("name_visible", { it.isCustomNameVisible }, { e, v -> e.isCustomNameVisible = v })
        flag("gravity", { it.hasGravity() }, { e, v -> e.setGravity(v) })
        flag("invulnerable", { it.isInvulnerable }, { e, v -> e.isInvulnerable = v })
        flag("glowing", { it.isGlowing }, { e, v -> e.isGlowing = v })
        flag("silent", { it.isSilent }, { e, v -> e.isSilent = v })
        flag("persistent", { it.isPersistent }, { e, v -> e.isPersistent = v })
        flag("ai", { (it as? LivingEntity)?.hasAI() ?: false }, { e, v -> living(e).setAI(v) })
        entityType.field("health", "number", { e, a -> setHealth(living(e.live()), a.number(1)) }) {
            living(it.live()).health
        }
        entityType.field("max_health", "number", { e, a ->
            val value = a.number(1)
            if (value <= 0 || value > 2048) a.invalid(1, "must be between 0 and 2048")
            living(e.live()).getAttribute(Attribute.GENERIC_MAX_HEALTH)!!.baseValue = value
        }) { maxHealth(living(it.live())) }
        entityType.field("fire_ticks", "integer", { e, a -> e.live().fireTicks = a.int(1) }) { it.live().fireTicks }
        entityType.field("passengers", "Entity[]") { it.live().passengers }
        entityType.field("vehicle", "Entity?") { it.live().vehicle }
        entityType.field("target", "Entity?", { e, a ->
            val mob = e.live() as? Mob ?: fail("only mobs have a target")
            mob.target = optEntity(a, 1)?.let { living(it) }
        }) { (it.live() as? Mob)?.target }
        entityType.field("equipment", "table?") { ref ->
            val equipment = (ref.live() as? LivingEntity)?.equipment ?: return@field null
            mapOf(
                "helmet" to Items.wrapOrNil(equipment.helmet),
                "chestplate" to Items.wrapOrNil(equipment.chestplate),
                "leggings" to Items.wrapOrNil(equipment.leggings),
                "boots" to Items.wrapOrNil(equipment.boots),
                "main_hand" to Items.wrapOrNil(equipment.itemInMainHand),
                "off_hand" to Items.wrapOrNil(equipment.itemInOffHand),
            )
        }
        entityType.field("data", "Data") { PersistentData.ofEntity(it.live()) }

        entityType.method("teleport", "(target: Location|Entity): boolean") { e, a -> move(e.live(), Position.location(a, 1)) }
        entityType.method("remove", "()") { e, _ ->
            if (e.live() is Player) fail("players cannot be removed, use kick")
            e.live().remove()
        }
        entityType.method("damage", "(amount: number, source?: Entity)") { e, a ->
            val source = optEntity(a, 2)
            val target = living(e.live())
            if (source != null) target.damage(a.number(1), source) else target.damage(a.number(1))
        }
        entityType.method("mount", "(vehicle: Entity): boolean") { e, a -> entity(a, 1).addPassenger(e.live()) }
        entityType.method("eject", "()") { e, _ -> e.live().eject() }
        entityType.method("equip", "(slot: string, item?: Item|string)") { e, a ->
            val equipment = living(e.live()).equipment ?: fail("this entity cannot hold equipment")
            val item = Items.optItem(a, 2)
            when (a.string(1)) {
                "helmet" -> equipment.helmet = item
                "chestplate" -> equipment.chestplate = item
                "leggings" -> equipment.leggings = item
                "boots" -> equipment.boots = item
                "main_hand" -> equipment.setItemInMainHand(item)
                "off_hand" -> equipment.setItemInOffHand(item)
                else -> a.invalid(1, "unknown equipment slot")
            }
        }
        entityType.method("effect", "(key: string, duration: duration, options?: table)") { e, a -> effect(living(e.live()), a) }
        entityType.method("clear_effects", "()") { e, _ ->
            val target = living(e.live())
            target.activePotionEffects.forEach { target.removePotionEffect(it.type) }
        }
        entityType.method("path_to", "(target: Location|Entity, speed?: number): boolean") { e, a ->
            val mob = e.live() as? Mob ?: fail("only mobs can walk to a place")
            val destination = Position.location(a, 1)
            try {
                val pathfinder = mob.javaClass.getMethod("getPathfinder").invoke(mob)
                pathfinder.javaClass.getMethod("moveTo", Location::class.java, java.lang.Double.TYPE)
                    .also { it.isAccessible = true }
                    .invoke(pathfinder, destination, a.optNumber(2, 1.0)) as Boolean
            } catch (error: NoSuchMethodException) {
                fail("path_to is not supported on this server")
            }
        }
        entityType.equality { a, b -> a == b }
        entityType.string { "Entity(${it.live().type.key.key}, ${it.uuid})" }
    }
}
