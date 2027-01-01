package net.blueva.lua.api.world

import net.blueva.foundation.gamerules.GameRules
import net.blueva.lua.api.entity.Appearance
import net.blueva.lua.api.entity.Particles
import net.blueva.lua.api.item.Items
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.Bukkit
import org.bukkit.Difficulty
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.WorldType

object Worlds : ApiModule {
    val worldType = LuaType<World>("World")

    private val worlds = Namespace("worlds").apply {
        function("get", "(name: string): World?") { Bukkit.getWorld(it.string(1)) }
        function("all", "(): World[]") { Bukkit.getWorlds() }
        function("create", "(name: string, options?: { environment?: string, type?: string, seed?: integer, generator?: string }): World") {
            create(it)
        }
        function("unload", "(name: string, save?: boolean): boolean") { Bukkit.unloadWorld(it.string(1), it.optBoolean(2, true)) }
    }

    private fun create(args: Args): World? {
        val name = args.string(1)
        if (!name.matches(Regex("[A-Za-z0-9_-]+"))) args.invalid(1, "invalid world name")
        val options = Options(args.optTable(2), "worlds.create", setOf("environment", "type", "seed", "generator"))
        val creator = WorldCreator(name)
        options.string("environment")?.let { wanted ->
            creator.environment(
                World.Environment.values().firstOrNull { it.name.equals(wanted, true) } ?: fail("unknown environment '$wanted'"),
            )
        }
        options.string("type")?.let { wanted ->
            creator.type(WorldType.values().firstOrNull { it.name.equals(wanted, true) } ?: fail("unknown world type '$wanted'"))
        }
        if (options.has("seed")) creator.seed(options.value("seed").tolong())
        options.string("generator")?.let { creator.generator(it) }
        return creator.createWorld()
    }

    init {
        worldType.field("name", "string") { it.name }
        worldType.field("environment", "string") { it.environment }
        worldType.field("time", "integer", { w, a -> w.time = a.int(1).toLong() }) { it.time }
        worldType.field("raining", "boolean", { w, a -> w.setStorm(a.boolean(1)) }) { it.hasStorm() }
        worldType.field("thundering", "boolean", { w, a -> w.isThundering = a.boolean(1) }) { it.isThundering }
        worldType.field("difficulty", "string", { w, a ->
            val name = a.string(1)
            w.difficulty = Difficulty.values().firstOrNull { it.name.equals(name, true) } ?: a.invalid(1, "unknown difficulty")
        }) { it.difficulty }
        worldType.field("spawn_location", "Location", { w, a ->
            w.spawnLocation = Position.location(a, 1)
        }) { Position.wrap(it.spawnLocation) }
        worldType.field("players", "Player[]") { it.players }
        worldType.field("min_height", "integer") { it.minHeight }
        worldType.field("max_height", "integer") { it.maxHeight }
        worldType.field("seed", "integer") { it.seed }
        worldType.field("border_size", "number", { w, a -> w.worldBorder.size = a.number(1) }) { it.worldBorder.size }
        worldType.field("border_center", "Location", { w, a -> w.worldBorder.center = Position.location(a, 1) }) {
            Position.wrap(it.worldBorder.center)
        }
        worldType.method("block", "(x: integer, y: integer, z: integer): Block") { w, a ->
            Blocks.wrap(w.getBlockAt(a.int(1), a.int(2), a.int(3)))
        }
        worldType.method("entities", "(type?: string): Entity[]") { w, a ->
            val type = a.optString(1)?.let { it.removePrefix("minecraft:") }
            w.entities.filter { type == null || it.type.key.key == type }
        }
        worldType.method("nearby", "(location: Location, radius: number, type?: string): Entity[]") { w, a ->
            val center = Position.location(a, 1)
            val radius = a.number(2)
            val type = a.optString(3)?.removePrefix("minecraft:")
            center.world = w
            w.getNearbyEntities(center, radius, radius, radius) {
                (type == null || it.type.key.key == type) && it.location.distanceSquared(center) <= radius * radius
            }.toList()
        }
        worldType.method("spawn", "(type: string, location: Location, options?: table): Entity") { w, a ->
            val type = Keys.entityType(a.string(1))
            if (!type.isSpawnable) a.invalid(1, "this entity cannot be spawned")
            val at = Position.location(a, 2)
            at.world = w
            val options = a.optTable(3)
            if (options == null) w.spawnEntity(at, type) else Appearance.spawn(w, at, type, options)
        }
        worldType.method("drop", "(item: Item|string, location: Location): Entity") { w, a ->
            val at = Position.location(a, 2)
            at.world = w
            w.dropItemNaturally(at, Items.item(a, 1))
        }
        worldType.method("explode", "(location: Location, power: number, options?: { fire?: boolean, blocks?: boolean })") { w, a ->
            val at = Position.location(a, 1)
            val options = Options(a.optTable(3), "World:explode", setOf("fire", "blocks"))
            at.world = w
            w.createExplosion(at, a.number(2).toFloat(), options.boolean("fire", false), options.boolean("blocks", true))
        }
        worldType.method("lightning", "(location: Location, effect_only?: boolean)") { w, a ->
            val at = Position.location(a, 1)
            at.world = w
            if (a.optBoolean(2, false)) w.strikeLightningEffect(at) else w.strikeLightning(at)
            Unit
        }
        worldType.method("particle", "(key: string, location: Location, options?: table)") { w, a ->
            val at = Position.location(a, 2)
            at.world = w
            Particles.spawn(a.string(1), at, a.optTable(3), null)
        }
        worldType.method("sound", "(key: string, location: Location, options?: table)") { w, a ->
            val at = Position.location(a, 2)
            val options = Options(a.optTable(3), "World:sound", setOf("volume", "pitch"))
            w.playSound(at, a.string(1), options.number("volume", 1.0).toFloat(), options.number("pitch", 1.0).toFloat())
        }
        worldType.method("fill", "(a: Location, b: Location, type: string): integer") { w, a ->
            Regions.fill(w, Position.location(a, 1), Position.location(a, 2), Keys.material(a.string(3)))
        }
        worldType.method("raycast", "(from: Location, distance: number): { block?: Block, entity?: Entity, position: Location }?") { w, a ->
            val from = Position.location(a, 1)
            val hit = w.rayTrace(from, from.direction, a.number(2), org.bukkit.FluidCollisionMode.NEVER, true, 0.0) {
                it.location.distanceSquared(from) > 2.25
            } ?: return@method null
            val result = HashMap<String, Any>()
            hit.hitBlock?.let { result["block"] = Blocks.wrap(it) }
            hit.hitEntity?.let { result["entity"] = it }
            result["position"] = Position.wrap(hit.hitPosition.toLocation(w))
            result
        }
        worldType.method("keep_loaded", "(a: Location, b?: Location): LoadedArea") { w, a ->
            val from = Position.location(a, 1)
            LoadedAreas.keep(w, from, Position.optLocation(a, 2) ?: from)
        }
        worldType.method("rule", "(name: string, value?: any): any") { w, a ->
            val name = a.string(1)
            if (a.has(2)) {
                val value = a.value(2)
                val changed = if (value.isboolean()) {
                    GameRules.set(w, name, value.toboolean())
                } else {
                    spellings(name).any { setRaw(w, it, value.tojstring()) }
                }
                if (!changed) a.invalid(1, "unknown game rule or value")
            }
            rule(w, name) ?: a.invalid(1, "unknown game rule")
        }
        worldType.method("save", "()") { w, _ -> w.save() }
        worldType.string { "World(${it.name})" }
    }

    /** 1.21.11 renamed rules to snake case; scripts keep working with either. */
    private fun spellings(name: String) =
        listOf(name, name.replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase()).distinct()

    @Suppress("DEPRECATION")
    private fun setRaw(world: World, name: String, value: String): Boolean =
        runCatching { world.setGameRuleValue(name, value) }.getOrDefault(false)

    private fun rule(world: World, name: String): Any? {
        @Suppress("DEPRECATION")
        val raw = spellings(name).firstNotNullOfOrNull { spelling ->
            runCatching { world.getGameRuleValue(spelling) }.getOrNull()?.takeIf { it.isNotEmpty() }
        }
        if (raw != null) return raw.toBooleanStrictOrNull() ?: raw.toLongOrNull() ?: raw
        // Servers that renamed rules only answer through the library, which knows boolean rules.
        if (!GameRules.isSupported(world, name)) return null
        val value = GameRules.getBoolean(world, name, false)
        return value.takeIf { it == GameRules.getBoolean(world, name, true) }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("worlds", worlds.table())
    }
}
