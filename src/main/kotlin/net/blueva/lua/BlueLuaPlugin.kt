package net.blueva.lua

import net.blueva.foundation.hologram.Holograms
import net.blueva.foundation.npc.NPCs
import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.EventsApi
import net.blueva.lua.api.JsonApi
import net.blueva.lua.api.LogApi
import net.blueva.lua.api.ProjectApi
import net.blueva.lua.api.StoreApi
import net.blueva.lua.api.SubjectResolver
import net.blueva.lua.api.TaskApi
import net.blueva.lua.api.TextApi
import net.blueva.lua.api.TimeApi
import net.blueva.lua.api.YamlApi
import net.blueva.lua.api.entity.Entities
import net.blueva.lua.api.entity.PlayerExtensions
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.item.Inventories
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.service.ChannelsApi
import net.blueva.lua.api.service.ConfigApi
import net.blueva.lua.api.service.DbApi
import net.blueva.lua.api.service.EconomyApi
import net.blueva.lua.api.service.FilesApi
import net.blueva.lua.api.service.HttpApi
import net.blueva.lua.api.service.PermissionsApi
import net.blueva.lua.api.service.PlaceholdersApi
import net.blueva.lua.api.service.ServerApi
import net.blueva.lua.api.ui.BossbarsApi
import net.blueva.lua.api.ui.DisplayTracker
import net.blueva.lua.api.ui.HologramsApi
import net.blueva.lua.api.ui.Menus
import net.blueva.lua.api.ui.NpcsApi
import net.blueva.lua.api.ui.Prompts
import net.blueva.lua.api.ui.RecipesApi
import net.blueva.lua.api.ui.RegionsApi
import net.blueva.lua.api.ui.SidebarsApi
import net.blueva.lua.api.ui.TablistApi
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Constructors
import net.blueva.lua.api.world.Position
import net.blueva.lua.api.world.Worlds
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Wrappers
import net.blueva.lua.bukkit.BukkitScheduler
import net.blueva.lua.command.CommandRegistry
import net.blueva.lua.command.CommandsApi
import net.blueva.lua.events.BukkitEvents
import net.blueva.lua.runtime.Host
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Subject
import org.bstats.bukkit.Metrics
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.Vector
import java.io.File
import java.util.UUID

class BlueLuaPlugin : JavaPlugin() {
    private var runtime: Runtime? = null
    private var events: BukkitEvents? = null
    private var placeholders: PlaceholdersApi? = null
    private var watcher: Watcher? = null
    private var settings = YamlConfiguration()

    val watching: Boolean get() = watcher?.running == true

    /** Script time per server tick, averaged over the last five seconds. */
    @Volatile
    var nanosPerTick = 0L
        private set

    override fun onEnable() {
        val firstRun = !File(dataFolder, "scripts").exists()
        val host = Host(dataFolder, logger, BukkitScheduler(this))
        host.scriptsFolder.mkdirs()
        host.projectsFolder.mkdirs()
        if (firstRun) {
            saveResource("scripts/welcome.lua", false)
            Examples.copyTo(host.projectsFolder)
        }

        val runtime = Runtime(host)
        this.runtime = runtime
        loadSettings()
        registerWrappers()
        registerModules(runtime)

        val command = PluginCommand(this, runtime)
        getCommand("bluelua")!!.apply {
            setExecutor(command)
            tabCompleter = command
        }

        writeStubs()
        runtime.loadAll()
        logger.info(Messages.loaded(runtime.loaded().size) + failureSummary(runtime))
        // Runs on the first tick, once every plugin and world is up.
        Scheduler.runLater(this, Runnable { runtime.ready() }, 1)
        val interval = settings.getLong("save_interval", 60).coerceAtLeast(5) * 20
        Scheduler.runTimerAsync(this, Runnable {
            runtime.stores.flush { name, error -> runtime.report(name, "store", error.message ?: error.toString()) }
        }, interval, interval)
        var sampled = 0L
        Scheduler.runTimerAsync(this, Runnable {
            val total = runtime.profiler.spent.get()
            nanosPerTick = (total - sampled) / 100
            sampled = total
        }, 100, 100)
        watch(settings.getBoolean("watch", false))
        if (settings.getBoolean("metrics", true)) Metrics(this, BSTATS_ID)
        if (settings.getBoolean("check_for_updates", true)) {
            Scheduler.runAsync(this, Runnable { UpdateChecker(logger).check(description.version) })
        }
    }

    /** Editor definitions matching this exact version, refreshed on every start. */
    private fun writeStubs() {
        val target = File(dataFolder, "types/bluelua.d.lua")
        target.parentFile.mkdirs()
        getResource("bluelua.d.lua")?.use { input -> target.outputStream().use { input.copyTo(it) } }
    }

    private fun failureSummary(runtime: Runtime) =
        if (runtime.failures().isEmpty()) "" else Messages.failedCount(runtime.failures().size)

    override fun onDisable() {
        watcher?.stop()
        runtime?.unloadAll("shutdown")
        events?.close()
        placeholders?.close()
        runCatching { NPCs.close() }
        runCatching { Holograms.close() }
        Scheduler.cancelTasks(this)
    }

    fun loadSettings() {
        val file = File(dataFolder, "settings.yml")
        if (!file.exists()) saveResource("settings.yml", false)
        settings = YamlConfiguration.loadConfiguration(file)
        val host = runtime?.host ?: return
        host.javaAccess = settings.getBoolean("java_access", false)
        host.limits.instructions = settings.getLong("limits.instructions", 10_000_000).coerceAtLeast(10_000)
        host.limits.memory = settings.getLong("limits.memory_mb", 128).coerceAtLeast(8) * 1024 * 1024
        host.limits.tasks = settings.getInt("limits.tasks", 10_000).coerceAtLeast(1)
    }

    fun watch(enabled: Boolean) {
        val current = watcher ?: Watcher(this, runtime ?: return).also { watcher = it }
        if (enabled) current.start() else current.stop()
    }

    private fun registerWrappers() {
        // Most specific first: the first match wins.
        Wrappers.register(Player::class.java, Players::wrap)
        Wrappers.register(Entity::class.java, Entities::wrap)
        Wrappers.register(World::class.java) { Worlds.worldType.wrap(it) }
        Wrappers.register(Block::class.java) { Blocks.wrap(it) }
        Wrappers.register(Location::class.java) { Position.wrap(it) }
        Wrappers.register(Vector::class.java) { Position.wrap(it) }
        Wrappers.register(ItemStack::class.java) { Items.wrap(it) }
        Wrappers.register(Inventory::class.java) { Inventories.wrap(it) }
    }

    private fun registerModules(runtime: Runtime) {
        val catalog = BukkitEvents()
        events = catalog
        catalog.attach(this, runtime)

        val store = StoreApi(runtime)
        val menus = Menus(this)
        val server = ServerApi()
        server.eventSupported = { catalog.definition(it) != null }
        val placeholderApi = PlaceholdersApi(this, runtime)
        placeholders = placeholderApi
        val extensions = object : PlayerExtensions {
            override fun open(player: Player, args: Args): Boolean = menus.open(player, args)

            override fun data(uuid: UUID): Any = store.playerData(Script.current().name, uuid)

            override fun placeholder(player: Player, text: String): String = placeholderApi.applyPlaceholders(player, text)
        }
        val players = Players(this, runtime, extensions)
        Prompts(this)
        val regions = RegionsApi()
        val tracker = DisplayTracker(this)
        val holograms = HologramsApi(this, tracker)
        val npcs = NpcsApi(this, tracker)

        runtime.modules.addAll(
            listOf(
                EventsApi(runtime, catalog),
                ProjectApi(runtime),
                LogApi(runtime),
                TaskApi(runtime, SubjectResolver { value ->
                    Entities.unwrap(value)?.let { Subject.OfEntity(it) }
                        ?: Position.locationType.unwrap(value)?.let { Subject.OfLocation(it) }
                        ?: Blocks.blockType.unwrap(value)?.let { Subject.OfLocation(it.location) }
                }),
                store,
                TextApi(),
                TimeApi(),
                JsonApi(),
                YamlApi(),
                CommandsApi(runtime, CommandRegistry(this)),
                Constructors(),
                Worlds,
                players,
                menus,
                SidebarsApi(this),
                BossbarsApi(),
                TablistApi(),
                holograms,
                npcs,
                regions,
                RecipesApi(),
                DbApi { it.dataFolder },
                HttpApi(),
                FilesApi { it.dataFolder },
                ConfigApi { it.dataFolder },
                server,
                EconomyApi(),
                PermissionsApi(),
                placeholderApi,
                ChannelsApi(this),
            ),
        )
        npcs.listenUnknownEntityClicks()
        val manager = Bukkit.getPluginManager()
        listOf(menus, tracker, npcs, regions).forEach { manager.registerEvents(it, this) }
    }

    private companion object {
        const val BSTATS_ID = 36166
    }
}
