package net.blueva.lua.api.entity

import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import java.util.UUID

/** A handle keeps the identity; the server object behind it can change. */
open class EntityRef(protected var cached: Entity) {
    val uuid: UUID = cached.uniqueId

    /** Not isValid: that stays false for entities in chunks that do not tick yet. */
    open val valid: Boolean get() = !live().isDead

    open fun live(): Entity {
        // A chunk reload brings the same entity back as a new object.
        if (cached.isDead) runCatching { Bukkit.getEntity(uuid) }.getOrNull()?.let { cached = it }
        return cached
    }

    override fun equals(other: Any?): Boolean = other is EntityRef && other.uuid == uuid
    override fun hashCode(): Int = uuid.hashCode()
}

/** Follows the player across relogs, which create a new server object. */
class PlayerRef(player: Player) : EntityRef(player) {
    private fun current(): Player {
        val known = cached as Player
        if (known.isOnline) return known
        val fresh = Bukkit.getPlayer(uuid) ?: return known
        cached = fresh
        return fresh
    }

    override val valid: Boolean get() = current().isOnline

    override fun live(): Player = current()
}
