package net.blueva.lua.events

import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.listTable
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.entity.CreatureSpawnEvent
import org.bukkit.event.entity.EntityBreedEvent
import org.bukkit.event.entity.EntityChangeBlockEvent
import org.bukkit.event.entity.EntityCombustEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.EntityExplodeEvent
import org.bukkit.event.entity.EntityTameEvent
import org.bukkit.event.entity.EntityTargetEvent
import org.bukkit.event.entity.ItemDespawnEvent
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.vehicle.VehicleDestroyEvent

fun CatalogBuilder.entities() {
    event<CreatureSpawnEvent>("entity.spawn") {
        entity { it.entity }
        location("location", { it.location })
        string("reason", { it.spawnReason.name.lowercase() })
    }
    event<EntityDeathEvent>("entity.death") {
        accept { it.entity !is Player }
        entity { it.entity }
        field("killer", "Entity?", { it.entity.killer })
        int("xp", { it.droppedExp }, { e, v -> e.droppedExp = v })
        field("drops", "Item[]", { event -> listTable(event.drops.map { Items.wrap(it) }) }, { e, a ->
            val table = a.table(1)
            val items = (1..table.rawlen()).map { Items.item(Args(table.get(it)!!, "event.drops"), 1) }
            e.drops.clear()
            e.drops.addAll(items)
        })
    }
    event<EntityDamageEvent>("entity.damage") {
        accept { it.entity !is Player }
        entity { it.entity }
        number("damage", { it.damage }, { e, v -> e.damage = v })
        number("final_damage", { it.finalDamage })
        string("cause", { it.cause.name.lowercase() })
        filter("cause") { it.cause.name.lowercase() }
        field("attacker", "Entity?", { (it as? EntityDamageByEntityEvent)?.damager })
    }
    event<EntityTargetEvent>("entity.target") {
        accept { it.entity !is Player }
        entity { it.entity }
        field("target", "Entity?", { it.target }, { e, a ->
            e.target = if (a.has(1)) net.blueva.lua.api.entity.Entities.entity(a, 1) else null
        })
        string("reason", { it.reason.name.lowercase() })
    }
    event<EntityExplodeEvent>("entity.explode") {
        entity { it.entity }
        location("location", { it.location })
        number("yield", { it.yield }, { e, v -> e.yield = v.toFloat() })
        blockList({ it.blockList() })
    }
    event<EntityBreedEvent>("entity.breed") {
        entity { it.entity }
        field("mother", "Entity", { it.mother })
        field("father", "Entity", { it.father })
        field("breeder", "Entity?", { it.breeder })
        int("xp", { it.experience }, { e, v -> e.experience = v })
    }
    event<EntityTameEvent>("entity.tame") {
        entity { it.entity }
        field("player", "Player?", { it.owner as? Player })
    }
    for ((name, classes) in listOf(
        "entity.mount" to listOf("org.bukkit.event.entity.EntityMountEvent", "org.spigotmc.event.entity.EntityMountEvent"),
        "entity.dismount" to listOf("org.bukkit.event.entity.EntityDismountEvent", "org.spigotmc.event.entity.EntityDismountEvent"),
    )) {
        val vehicle = if (name == "entity.mount") "getMount" else "getDismounted"
        reflective(name, classes) {
            entity { (it as org.bukkit.event.entity.EntityEvent).entity }
            field("vehicle", "Entity", { it.javaClass.getMethod(vehicle).invoke(it) })
        }
    }
    event<EntityChangeBlockEvent>("entity.change_block") {
        entity { it.entity }
        field("block", "Block", { net.blueva.lua.api.world.Blocks.wrap(it.block) })
        filter("block") { Keys.of(it.block.type) }
        string("to", { Keys.of(it.to) })
    }
    event<EntityCombustEvent>("entity.combust") {
        entity { it.entity }
        field("duration", "number", { it.duration }, { e, a -> e.duration = a.duration(1).toInt() })
    }
    event<ProjectileLaunchEvent>("projectile.launch") {
        entity { it.entity }
        field("shooter", "Entity?", { it.entity.shooter as? LivingEntity })
    }
    event<ProjectileHitEvent>("projectile.hit") {
        entity { it.entity }
        field("shooter", "Entity?", { it.entity.shooter as? LivingEntity })
        field("block", "Block?", { event -> event.hitBlock?.let { net.blueva.lua.api.world.Blocks.wrap(it) } })
        field("target", "Entity?", { it.hitEntity })
        filter("block") { event -> event.hitBlock?.let { Keys.of(it.type) } }
    }
    event<VehicleDestroyEvent>("vehicle.destroy") {
        entity { it.vehicle }
        field("attacker", "Entity?", { it.attacker })
    }
    event<ItemSpawnEvent>("item.spawn") {
        field("entity", "Entity", { it.entity })
        item({ it.entity.itemStack })
        world { it.entity.world }
    }
    event<ItemDespawnEvent>("item.despawn") {
        field("entity", "Entity", { it.entity })
        item({ it.entity.itemStack })
        world { it.entity.world }
    }
}
