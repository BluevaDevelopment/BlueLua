package net.blueva.lua.api.entity

import net.blueva.foundation.npc.Skin
import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.Text
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.modern.Displays
import net.blueva.lua.modern.Mannequins
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.bukkit.util.Vector
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** How an entity looks: skin, description, invisibility and what a display shows. */
object Appearance {
    private val displayKeys = setOf(
        "block", "item", "text", "scale", "translation", "rotation", "brightness", "billboard", "interpolation",
        "teleport_duration", "view_range", "background", "line_width", "shadowed", "see_through",
    )
    private val standKeys = setOf("base_plate", "marker", "small", "arms")
    private val fieldKeys = listOf(
        "name", "name_visible", "gravity", "invulnerable", "glowing", "silent", "persistent", "ai", "invisible",
        "max_health", "health", "fire_ticks", "velocity", "skin", "description",
    )
    private val spawnKeys = fieldKeys.toSet() + standKeys + setOf("display", "attributes")

    private const val DISPLAY = "{ block?: string, item?: Item|string, text?: string, scale?: number|Vector, " +
        "translation?: Vector, rotation?: Vector, brightness?: integer|table, billboard?: string, " +
        "interpolation?: duration, teleport_duration?: duration, view_range?: number, background?: string, " +
        "line_width?: integer, shadowed?: boolean, see_through?: boolean }"

    var plugin: Plugin? = null
    private val loading = ConcurrentHashMap<UUID, String>()

    // Servers before 1.19.4 and 1.21.9, and Spigot, do not have these types.
    private val displays by lazy { runCatching { Class.forName("org.bukkit.entity.Display") }.isSuccess }
    private val mannequins by lazy {
        runCatching {
            Class.forName("org.bukkit.entity.Mannequin").getMethod("getProfile")
            Class.forName("io.papermc.paper.datacomponent.item.ResolvableProfile")
        }.isSuccess
    }

    fun isMannequin(entity: Entity): Boolean = mannequins && Mannequins.isMannequin(entity)

    fun register(type: LuaType<EntityRef>) {
        type.field("invisible", "boolean", { e, a -> setInvisible(e.live(), a.boolean(1)) }) {
            when (val entity = it.live()) {
                is ArmorStand -> !entity.isVisible
                is LivingEntity -> entity.isInvisible
                else -> false
            }
        }
        type.field("skin", "string|table|nil", { e, a -> setSkin(e.live(), a.value(1)) }) { skin(it.live()) }
        type.field("description", "string?", { e, a ->
            val entity = e.live()
            if (!isMannequin(entity)) fail("only mannequins have a description")
            Mannequins.description(entity, a.optString(1)?.takeIf { it.isNotEmpty() }?.let(Text::component))
        }) { ref ->
            ref.live().takeIf(::isMannequin)?.let { Mannequins.description(it) }?.let(Text::fromComponent)
        }
        type.method("display", "(options: $DISPLAY)") { e, a -> display(e.live(), a.table(1)) }
    }

    private fun setInvisible(entity: Entity, value: Boolean) {
        when (entity) {
            is Player -> fail("players cannot be made invisible, use hide or the invisibility effect")
            is ArmorStand -> entity.isVisible = !value
            is LivingEntity -> entity.isInvisible = value
            else -> fail("this entity cannot be invisible")
        }
    }

    private fun skin(entity: Entity): Any? {
        val texture = when {
            entity is Player -> playerSkin(entity)
            isMannequin(entity) -> Mannequins.texture(entity)
            else -> null
        } ?: return null
        return mapOf("value" to texture.first, "signature" to texture.second)
    }

    private fun playerSkin(player: Player): Pair<String, String?>? = try {
        player.playerProfile.properties.firstOrNull { it.name == "textures" }?.let { it.value to it.signature }
    } catch (error: NoSuchMethodError) {
        Skin.fromPlayer(player)?.let { it.value to it.signature }
    }

    private fun setSkin(entity: Entity, value: LuaValue) {
        if (!isMannequin(entity)) fail("only mannequins can change their skin")
        if (value is LuaTable) {
            val texture = texture(value)
            loading.remove(entity.uniqueId)
            Mannequins.texture(entity, texture.first, texture.second)
        } else {
            if (value.type() != LuaValue.TSTRING) fail("a skin is a player name or { value = , signature = }")
            val name = value.tojstring()
            if (!name.matches(Regex("\\w{1,16}"))) fail("'$name' is not a player name")
            load(entity, name)
        }
    }

    /** Looked up here because the server itself does not do it in offline mode, as behind a proxy. */
    private fun load(entity: Entity, name: String) {
        val owner = plugin ?: return
        loading[entity.uniqueId] = name
        Skin.fetchByName(owner, name) { skin ->
            // Unless another one was set meanwhile.
            if (loading.remove(entity.uniqueId, name) && skin != null) {
                Scheduler.runAtEntity(owner, entity, Runnable { Mannequins.texture(entity, skin.value, skin.signature) })
            }
        }
    }

    /** Value and signature from `{ value = , signature = }`. */
    fun texture(table: LuaTable): Pair<String, String?> {
        val options = Options(table, "skin", setOf("value", "signature"))
        return (options.string("value") ?: fail("a skin needs a 'value'")) to options.string("signature")
    }

    private fun display(entity: Entity, table: LuaTable) {
        if (!displays || !Displays.isDisplay(entity)) fail("this entity is not a display")
        val options = Options(table, "display", displayKeys)
        fun only(key: String, kind: String, applied: Boolean) {
            if (!applied) fail("option '$key' only works on $kind")
        }
        // First, so what follows is what gets interpolated.
        if (options.has("interpolation")) Displays.interpolate(entity, ticks(options, "interpolation"))
        if (options.has("teleport_duration")) {
            val ticks = ticks(options, "teleport_duration").coerceAtMost(59)
            try {
                Displays.teleportDuration(entity, ticks)
            } catch (error: NoSuchMethodError) {
                fail("teleport_duration is not supported on this server")
            }
        }
        options.string("block")?.let { only("block", "block_display", Displays.block(entity, Keys.blockData(it))) }
        if (options.has("item")) {
            val value = options.value("item")
            val item = Items.itemType.unwrap(value)?.clone() ?: Items.create(options.string("item")!!, null)
            only("item", "item_display", Displays.item(entity, item))
        }
        options.string("text")?.let { only("text", "text_display", Displays.text(entity, Text.legacy(it))) }
        if (options.has("line_width")) {
            only("line_width", "text_display", Displays.lineWidth(entity, options.int("line_width", 200)))
        }
        if (options.has("shadowed")) {
            only("shadowed", "text_display", Displays.shadowed(entity, options.boolean("shadowed", false)))
        }
        if (options.has("see_through")) {
            only("see_through", "text_display", Displays.seeThrough(entity, options.boolean("see_through", false)))
        }
        options.string("background")?.let {
            only("background", "text_display", Displays.background(entity, Entities.argb(it)))
        }
        val scale = vector(options, "scale", single = true)
        val translation = vector(options, "translation")
        val rotation = vector(options, "rotation")
        if (scale != null || translation != null || rotation != null) {
            Displays.transform(entity, scale, translation, rotation)
        }
        if (options.has("brightness")) brightness(entity, options)
        if (options.has("view_range")) Displays.viewRange(entity, options.number("view_range", 1.0).toFloat())
        options.string("billboard")?.let {
            if (!Displays.billboard(entity, it)) fail("unknown billboard '$it' (fixed, vertical, horizontal or center)")
        }
    }

    private fun ticks(options: Options, key: String): Int =
        Durations.ticks(options.duration(key, 0.0)).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

    private fun vector(options: Options, key: String, single: Boolean = false): Vector? {
        val value = options.value(key)
        if (value.isnil()) return null
        Position.vectorType.unwrap(value)?.let { return it }
        if (single && value.type() == LuaValue.TNUMBER) return value.todouble().let { Vector(it, it, it) }
        fail("option '$key' in display must be ${if (single) "a number or " else ""}a Vector")
    }

    private fun brightness(entity: Entity, options: Options) {
        val value = options.value("brightness")
        val (block, sky) = if (value is LuaTable) {
            val parts = Options(value, "brightness", setOf("block", "sky"))
            parts.int("block", 0) to parts.int("sky", 0)
        } else {
            options.int("brightness", 15).let { it to it }
        }
        if (block !in 0..15 || sky !in 0..15) fail("brightness goes from 0 to 15")
        Displays.brightness(entity, block, sky)
    }

    private val spawnMethod: Method by lazy {
        World::class.java.methods.first {
            it.name == "spawn" && it.parameterCount == 3 && it.parameterTypes[2].simpleName == "Consumer"
        }
    }

    /** Options are applied before the entity enters the world, so nobody sees it without them. */
    fun spawn(world: World, at: Location, type: EntityType, table: LuaTable): Entity {
        val options = Options(table, "World:spawn", spawnKeys)
        // The consumer class of this method depends on the server version.
        val consumer = spawnMethod.parameterTypes[2]
        val prepare = Proxy.newProxyInstance(consumer.classLoader ?: javaClass.classLoader, arrayOf(consumer)) { self, method, args ->
            when (method.name) {
                "accept" -> prepare(args[0] as Entity, options)
                "equals" -> self === args[0]
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "spawn options"
                else -> throw UnsupportedOperationException(method.name)
            }
        }
        return try {
            spawnMethod.invoke(world, at, type.entityClass, prepare) as Entity
        } catch (error: InvocationTargetException) {
            throw error.targetException
        }
    }

    private fun prepare(entity: Entity, options: Options) {
        for (key in standKeys) {
            if (!options.has(key)) continue
            val stand = entity as? ArmorStand ?: fail("option '$key' only works on armor_stand")
            val value = options.boolean(key, false)
            when (key) {
                "base_plate" -> stand.setBasePlate(value)
                "marker" -> stand.isMarker = value
                "small" -> stand.isSmall = value
                "arms" -> stand.setArms(value)
            }
        }
        val ref = EntityRef(entity)
        for (key in fieldKeys) if (options.has(key)) Entities.entityType.assign(ref, key, options.value(key))
        options.table("attributes")?.entries()?.forEach { (key, value) ->
            if (value.type() != LuaValue.TNUMBER) fail("attribute '${key.tojstring()}' must be a number")
            EntityAttributes.set(Entities.living(entity), key.tojstring(), value.todouble())
        }
        options.table("display")?.let { display(entity, it) }
    }
}
