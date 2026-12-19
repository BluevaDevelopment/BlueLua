package net.blueva.lua.events

import net.blueva.lua.api.Text
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.runtime.EventField
import net.blueva.lua.runtime.EventMethod
import net.blueva.lua.runtime.EventSpec
import net.blueva.lua.runtime.Subject
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.inventory.ItemStack

/** One script event name and how it maps onto a server event. */
class Definition(
    val name: String,
    val type: Class<out Event>,
    val spec: EventSpec,
    val accept: (Event) -> Boolean,
    val subject: (Event) -> Subject,
    val player: ((Event) -> Player?)?,
    val world: ((Event) -> World?)?,
    val filters: Map<String, (Any) -> String?>,
)

@Suppress("UNCHECKED_CAST")
class Builder<E : Event>(private val name: String, private val type: Class<E>) {
    private val fields = LinkedHashMap<String, EventField>()
    private val methods = LinkedHashMap<String, EventMethod>()
    private val filters = LinkedHashMap<String, (Any) -> String?>()
    private var accept: ((E) -> Boolean)? = null
    private var player: ((E) -> Player?)? = null
    private var world: ((E) -> World?)? = null
    private var entity: ((E) -> Entity?)? = null
    private var block: ((E) -> Block?)? = null
    private var cancelled: ((E) -> Boolean)? = null
    private var cancel: ((E, Boolean) -> Unit)? = null
    private var cancellable = Cancellable::class.java.isAssignableFrom(type)

    fun field(field: String, type: String, get: (E) -> Any?, set: ((E, Args) -> Unit)? = null) {
        fields[field] = EventField(
            type,
            { get(it as E) },
            set?.let { setter -> { event: Any, args: Args -> setter(event as E, args) } },
        )
    }

    fun method(method: String, signature: String, body: (E, Args) -> Any?) {
        methods[method] = EventMethod(signature) { event, args -> body(event as E, args) }
    }

    fun accept(filter: (E) -> Boolean) {
        accept = filter
    }

    fun cancellation(get: (E) -> Boolean, set: (E, Boolean) -> Unit) {
        cancellable = true
        cancelled = get
        cancel = set
    }

    fun player(get: (E) -> Player?) {
        player = get
        field("player", "Player", get)
        if (world == null) world = { get(it)?.world }
    }

    fun entity(field: String = "entity", get: (E) -> Entity?) {
        entity = get
        field(field, "Entity", get)
        filter("entity") { get(it)?.type?.key?.key }
        if (world == null) world = { get(it)?.world }
    }

    fun block(get: (E) -> Block?) {
        block = get
        field("block", "Block", get)
        filter("block") { event -> get(event)?.let { Keys.of(it.type) } }
        if (world == null) world = { get(it)?.world }
    }

    fun item(get: (E) -> ItemStack?, set: ((E, ItemStack?) -> Unit)? = null, field: String = "item") {
        field(field, "Item?", { Items.wrapOrNil(get(it)) }, set?.let { s -> { e, a -> s(e, Items.optItem(a, 1)) } })
        filter("item") { event -> get(event)?.type?.takeIf { it != Material.AIR }?.let(Keys::of) }
    }

    fun filter(filter: String, get: (E) -> String?) {
        filters[filter] = { get(it as E) }
    }

    fun world(get: (E) -> World?) {
        world = get
    }

    fun worldField(get: (E) -> World?) {
        world = get
        field("world", "World", get)
    }

    fun location(field: String, get: (E) -> Location?, set: ((E, Location) -> Unit)? = null) {
        field(
            field, "Location",
            { event -> get(event)?.let { Position.wrap(it) } },
            set?.let { s -> { e, a -> s(e, Position.location(a, 1)) } },
        )
    }

    fun <T : Number> number(field: String, get: (E) -> T, set: ((E, Double) -> Unit)? = null) {
        field(field, "number", { get(it) }, set?.let { s -> { e, a -> s(e, a.number(1)) } })
    }

    fun int(field: String, get: (E) -> Int, set: ((E, Int) -> Unit)? = null) {
        field(field, "integer", { get(it) }, set?.let { s -> { e, a -> s(e, a.int(1)) } })
    }

    fun flag(field: String, get: (E) -> Boolean, set: ((E, Boolean) -> Unit)? = null) {
        field(field, "boolean", { get(it) }, set?.let { s -> { e, a -> s(e, a.boolean(1)) } })
    }

    fun string(field: String, get: (E) -> Any?, set: ((E, String) -> Unit)? = null) {
        field(field, "string", { get(it) }, set?.let { s -> { e, a -> s(e, a.string(1)) } })
    }

    /** A message shown to players: read as MiniMessage, `nil` hides it. */
    fun message(field: String, get: (E) -> String?, set: (E, String?) -> Unit) {
        field(
            field, "string?",
            { event -> get(event)?.let(Text::fromLegacy) },
            { e, a -> set(e, a.optString(1)?.let(Text::legacy)) },
        )
    }

    fun build(): Definition {
        val isCancelled: (Any) -> Boolean = cancelled?.let { get -> { event: Any -> get(event as E) } }
            ?: { event -> (event as? Cancellable)?.isCancelled == true }
        val setCancelled: (Any, Boolean) -> Unit = cancel?.let { set -> { event: Any, value: Boolean -> set(event as E, value) } }
            ?: { event, value -> (event as Cancellable).isCancelled = value }
        val spec = EventSpec(name, cancellable, fields, methods, isCancelled, setCancelled)
        val player = player as ((Event) -> Player?)?
        val entity = entity as ((Event) -> Entity?)?
        val block = block as ((Event) -> Block?)?
        val accept = accept as ((Event) -> Boolean)?
        return Definition(
            name, type, spec,
            { type.isInstance(it) && (accept == null || accept(it)) },
            { event ->
                player?.invoke(event)?.let { Subject.OfEntity(it) }
                    ?: entity?.invoke(event)?.let { Subject.OfEntity(it) }
                    ?: block?.invoke(event)?.let { Subject.OfLocation(it.location) }
                    ?: Subject.Global
            },
            player,
            world as ((Event) -> World?)?,
            filters,
        )
    }
}

class CatalogBuilder {
    val definitions = LinkedHashMap<String, Definition>()
    val unsupported = sortedSetOf<String>()

    /** Server classes that do not exist here leave the name known but unsupported. */
    inline fun <reified E : Event> event(name: String, noinline body: Builder<E>.() -> Unit) {
        try {
            add(Builder(name, E::class.java).apply(body).build())
        } catch (error: LinkageError) {
            unsupported.add(name)
        }
    }

    fun add(definition: Definition) {
        definitions[definition.name] = definition
    }

    /** For events whose class differs between server versions. */
    @Suppress("UNCHECKED_CAST")
    fun reflective(name: String, classNames: List<String>, body: Builder<Event>.() -> Unit) =
        reflective(name, name, classNames, body)

    /** [key] tells apart two server classes behind one script name. */
    @Suppress("UNCHECKED_CAST")
    fun reflective(key: String, name: String, classNames: List<String>, body: Builder<Event>.() -> Unit) {
        for (className in classNames) {
            val type = try {
                Class.forName(className) as Class<Event>
            } catch (error: ClassNotFoundException) {
                continue
            } catch (error: LinkageError) {
                continue
            }
            definitions[key] = Builder(name, type).apply(body).build()
            return
        }
        unsupported.add(key)
    }
}
