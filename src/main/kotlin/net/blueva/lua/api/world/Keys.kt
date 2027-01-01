package net.blueva.lua.api.world

import net.blueva.lua.binding.fail
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Particle
import org.bukkit.block.Biome
import org.bukkit.block.BlockFace
import org.bukkit.block.data.BlockData
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.EntityType
import org.bukkit.potion.PotionEffectType

/** Script-facing registry keys, so scripts never depend on enum names of one server version. */
object Keys {
    private val entityTypes by lazy {
        EntityType.values().filter { it != EntityType.UNKNOWN }.associateBy { it.key.key }
    }
    private val particleAliases = mapOf(
        "dust" to "REDSTONE", "happy_villager" to "VILLAGER_HAPPY", "angry_villager" to "VILLAGER_ANGRY",
        "poof" to "EXPLOSION_NORMAL", "explosion" to "EXPLOSION_LARGE", "explosion_emitter" to "EXPLOSION_HUGE",
        "firework" to "FIREWORKS_SPARK", "enchant" to "ENCHANTMENT_TABLE", "smoke" to "SMOKE_NORMAL",
        "large_smoke" to "SMOKE_LARGE", "splash" to "WATER_SPLASH", "bubble" to "WATER_BUBBLE",
        "totem_of_undying" to "TOTEM", "witch" to "SPELL_WITCH", "effect" to "SPELL", "instant_effect" to "SPELL_INSTANT",
        "enchanted_hit" to "CRIT_MAGIC", "underwater" to "SUSPENDED", "item_snowball" to "SNOWBALL",
        "item_slime" to "SLIME", "dripping_water" to "DRIP_WATER", "dripping_lava" to "DRIP_LAVA",
        "entity_effect" to "SPELL_MOB", "mycelium" to "TOWN_AURA", "block" to "BLOCK_CRACK", "item" to "ITEM_CRACK", "elder_guardian" to "MOB_APPEARANCE",
    )

    private fun clean(key: String) = key.lowercase().removePrefix("minecraft:")

    // Matching normalises the name with a regular expression; scripts repeat a handful of them in loops.
    private val materials = java.util.concurrent.ConcurrentHashMap<String, Material>()

    private fun match(key: String): Material? =
        materials[key] ?: Material.matchMaterial(clean(key))?.also { materials[key] = it }

    fun material(key: String): Material =
        match(key)?.takeUnless { it.name.startsWith("LEGACY_") } ?: fail("unknown material '$key'")

    /** A material key, optionally with its states: `oak_stairs[facing=north]`. */
    fun blockData(key: String): BlockData {
        if ('[' !in key) {
            val material = material(key)
            if (!material.isBlock) fail("'$key' is not a block")
            return material.createBlockData()
        }
        return try {
            Bukkit.createBlockData(key)
        } catch (error: IllegalArgumentException) {
            fail("unknown block '$key'")
        }
    }

    fun isMaterial(key: String): Boolean = match(key) != null

    fun of(material: Material): String = material.key.key

    fun entityType(key: String): EntityType = entityTypes[clean(key)] ?: fail("unknown entity type '$key'")

    fun isEntityType(key: String): Boolean = clean(key) == "player" || clean(key) in entityTypes

    fun entityTypeNames(): List<String> = entityTypes.keys.sorted()

    fun enchantment(key: String): Enchantment =
        Enchantment.getByKey(NamespacedKey.minecraft(clean(key))) ?: fail("unknown enchantment '$key'")

    fun effect(key: String): PotionEffectType =
        PotionEffectType.getByKey(NamespacedKey.minecraft(clean(key))) ?: fail("unknown effect '$key'")

    fun particle(key: String): Particle {
        val name = clean(key)
        return Particle.values().firstOrNull { it.name.equals(name, true) }
            ?: particleAliases[name]?.let { alias -> Particle.values().firstOrNull { it.name == alias } }
            ?: fail("unknown particle '$key'")
    }

    fun biome(key: String): Biome =
        Biome.values().firstOrNull { it.name.equals(clean(key), true) } ?: fail("unknown biome '$key'")

    fun gameMode(name: String): GameMode =
        GameMode.values().firstOrNull { it.name.equals(name, true) } ?: fail("unknown gamemode '$name'")

    fun face(name: String): BlockFace =
        BlockFace.values().firstOrNull { it.name.equals(name, true) } ?: fail("unknown block face '$name'")
}
