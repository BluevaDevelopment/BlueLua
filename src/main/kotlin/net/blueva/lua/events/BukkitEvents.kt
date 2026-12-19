package net.blueva.lua.events

import net.blueva.lua.api.world.Keys
import net.blueva.lua.runtime.EventCatalog
import net.blueva.lua.runtime.EventInfo
import net.blueva.lua.runtime.Priority
import net.blueva.lua.runtime.Runtime
import org.bukkit.Bukkit
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.Plugin

/** The catalogue, and the server listeners that exist only while some script needs them. */
class BukkitEvents : EventCatalog {
    private val catalog = CatalogBuilder().apply {
        playerSession()
        playerMovement()
        playerActions()
        playerState()
        entities()
        blocks()
        inventories()
        worlds()
        server()
    }
    private val listeners = HashMap<Pair<String, Priority>, List<Listener>>()

    /** Names a script can subscribe to; `name#variant` entries are second server classes for one. */
    val names: List<String> get() = (catalog.definitions.keys + catalog.unsupported).filter { '#' !in it }.sorted()

    fun definition(name: String): Definition? = catalog.definitions[name]

    override fun info(name: String): EventInfo? {
        val definition = catalog.definitions[name] ?: return null
        val world = definition.world
        val player = definition.player
        return EventInfo(
            definition.spec.cancellable,
            definition.filters,
            world?.let { get -> { source: Any -> get(source as Event)?.name } },
            player?.let { get -> { source: Any, permission: String -> get(source as Event)?.hasPermission(permission) == true } },
        )
    }

    override fun unsupported(name: String): Boolean = name in catalog.unsupported

    override fun validate(filter: String, value: String): Boolean = when (filter) {
        "block", "item" -> Keys.isMaterial(value)
        "entity" -> Keys.isEntityType(value)
        "hand" -> value == "main" || value == "off"
        "action" -> value == "left" || value == "right" || value == "physical"
        else -> true
    }

    fun attach(plugin: Plugin, runtime: Runtime) {
        runtime.events.listening = { name, priority, wanted ->
            if (wanted) listen(plugin, runtime, name, priority) else ignore(name, priority)
        }
    }

    private fun listen(plugin: Plugin, runtime: Runtime, name: String, priority: Priority) {
        val definitions = catalog.definitions.values.filter { it.name.substringBefore('#') == name }
        if (definitions.isEmpty() || (name to priority) in listeners) return
        val bukkit = EventPriority.valueOf(priority.name)
        listeners[name to priority] = definitions.map { definition ->
            val listener = object : Listener {}
            val executor = EventExecutor { _, event ->
                if (!definition.accept(event)) return@EventExecutor
                try {
                    runtime.events.dispatch(definition.spec, event, priority) { definition.subject(event) }
                } catch (error: Exception) {
                    runtime.report("-", "event $name", error.message ?: error.toString())
                }
            }
            Bukkit.getPluginManager().registerEvent(definition.type, listener, bukkit, executor, plugin, false)
            listener
        }
        if (name == "block.break") listenDrops(plugin, priority)
    }

    private fun ignore(name: String, priority: Priority) {
        listeners.remove(name to priority)?.forEach { HandlerList.unregisterAll(it) }
    }

    /** Replaced drops are only spawned once nothing else can cancel the break. */
    private fun listenDrops(plugin: Plugin, priority: Priority) {
        if (("#drops" to priority) in listeners) return
        if (listeners.keys.any { it.first == "#drops" }) return
        val listener = object : Listener {}
        Bukkit.getPluginManager().registerEvent(BlockBreakEvent::class.java, listener, EventPriority.MONITOR, { _, event ->
            if (event !is BlockBreakEvent) return@registerEvent
            val drops = PendingDrops.drops.remove(event) ?: return@registerEvent
            if (event.isCancelled) return@registerEvent
            event.isDropItems = false
            val at = event.block.location.add(0.5, 0.25, 0.5)
            drops.forEach { at.world?.dropItemNaturally(at, it) }
        }, plugin, false)
        listeners["#drops" to priority] = listOf(listener)
    }

    fun close() {
        listeners.values.forEach { list -> list.forEach { HandlerList.unregisterAll(it) } }
        listeners.clear()
    }
}
