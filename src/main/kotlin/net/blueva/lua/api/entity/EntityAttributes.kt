package net.blueva.lua.api.entity

import net.blueva.foundation.attributes.Attributes
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.fail
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

/** Attributes by the key the game uses today, whatever prefix the running version gives them. */
object EntityAttributes {
    private val known = ConcurrentHashMap<String, Optional<Attribute>>()

    fun find(key: String): Attribute? = known.getOrPut(key) {
        val name = key.lowercase().removePrefix("minecraft:").uppercase()
        val found = Attributes.match(name, "GENERIC_$name", "PLAYER_$name", "ZOMBIE_$name", "HORSE_$name")
        Optional.ofNullable(found as Attribute?)
    }.orElse(null)

    /** Before 1.20.5 only horses had a jump strength. */
    fun supported(key: String): Boolean = find(key)?.let { !it.toString().contains("HORSE_") } ?: false

    private fun required(key: String): Attribute = find(key) ?: fail("this server has no attribute '$key'")

    fun set(entity: LivingEntity, key: String, value: Double) {
        val attribute = required(key)
        val instance = entity.getAttribute(attribute) ?: fail("this entity has no attribute '$key'")
        Overrides.set(entity, name(attribute), value, { instance.baseValue }) { target, base ->
            (target as LivingEntity).getAttribute(attribute)?.baseValue = base as Double
        }
    }

    private fun name(attribute: Attribute) = "attribute:$attribute"

    fun register(type: LuaType<EntityRef>) {
        type.method("attribute", "(name: string, value?: number): number?") { e, a ->
            val entity: Entity = e.live()
            val key = a.string(1)
            if (a.has(2)) set(Entities.living(entity), key, a.number(2))
            (entity as? LivingEntity)?.getAttribute(required(key))?.value
        }
        type.method("reset_attribute", "(name: string)") { e, a ->
            Overrides.clear(e.live(), name(required(a.string(1))))
        }
    }
}
