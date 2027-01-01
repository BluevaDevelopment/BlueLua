package net.blueva.lua.api.entity

import net.blueva.foundation.menus.bedrock.Bedrock
import net.blueva.foundation.players.Players as FoundationPlayers
import net.blueva.lua.api.Text
import net.blueva.lua.api.item.Inventories
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.md_5.bungee.api.ChatMessageType
import net.md_5.bungee.chat.ComponentSerializer
import org.bukkit.BanList
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.util.Date
import java.util.UUID

/** Parts of the player API that live in other modules. */
interface PlayerExtensions {
    fun open(player: Player, args: Args): Boolean
    fun data(uuid: UUID): Any
    fun placeholder(player: Player, text: String): String
}

class Players(private val plugin: Plugin, private val runtime: Runtime, private val extensions: PlayerExtensions) : ApiModule {
    val views = Views(plugin)
    private val cooldowns = HashMap<String, Long>()

    private val players = Namespace("players").apply {
        function("get", "(name: string): Player?") { Bukkit.getPlayerExact(it.string(1)) }
        function("by_uuid", "(uuid: string): Player?") { args -> uuid(args.string(1))?.let { Bukkit.getPlayer(it) } }
        function("all", "(): Player[]") { Bukkit.getOnlinePlayers().toList() }
        function("count", "(): integer") { Bukkit.getOnlinePlayers().size }
        function("random", "(): Player?") { Bukkit.getOnlinePlayers().randomOrNull() }
        suspending("offline", "(name_or_uuid: string): OfflinePlayer?") { args ->
            val key = args.string(1)
            Execution.await(
                "players.offline",
                {
                    @Suppress("DEPRECATION")
                    val found = uuid(key)?.let { Bukkit.getOfflinePlayer(it) } ?: Bukkit.getOfflinePlayer(key)
                    found.takeIf { it.isOnline || it.hasPlayedBefore() }
                },
                { player -> player?.let { offlineType.wrap(it) } },
            )
        }
        function("broadcast", "(text: string, permission?: string): integer") { args ->
            val permission = args.optString(2)
            val json = Text.json(args.string(1))
            val targets = Bukkit.getOnlinePlayers().filter { permission == null || it.hasPermission(permission) }
            val message = ComponentSerializer.parse(json)
            targets.forEach { it.spigot().sendMessage(*message) }
            targets.size
        }
    }

    init {
        register()
        registerOffline()
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("players", players.table())
    }

    private fun uuid(text: String): UUID? =
        if (text.length == 36) runCatching { UUID.fromString(text) }.getOrNull() else null

    private fun send(player: Player, json: String) {
        player.spigot().sendMessage(*ComponentSerializer.parse(json))
    }

    private fun text(name: String, get: (Player) -> String, set: (Player, String) -> Unit) =
        playerType.field(name, "string", { p, a -> set(p.live(), Text.legacy(a.string(1))) }) { Text.fromLegacy(get(it.live())) }

    private fun flag(name: String, get: (Player) -> Boolean, set: ((Player, Boolean) -> Unit)? = null) =
        playerType.field(name, "boolean", set?.let { s -> { p, a -> s(p.live(), a.boolean(1)) } }) { get(it.live()) }

    private fun number(name: String, get: (Player) -> Number, set: (Player, Double) -> Unit) =
        playerType.field(name, "number", { p, a -> set(p.live(), a.number(1)) }) { get(it.live()).toDouble() }

    private fun whole(name: String, get: (Player) -> Int, set: (Player, Int) -> Unit) =
        playerType.field(name, "integer", { p, a -> set(p.live(), a.int(1)) }) { get(it.live()) }

    private fun method(name: String, signature: String, body: (Player, Args) -> Any?) =
        playerType.method(name, signature) { ref, args -> body(ref.live(), args) }

    private fun register() {
        playerType.field("name", "string", stale = true) { it.live().name }
        playerType.field("ip", "string") { it.live().address?.address?.hostAddress ?: "" }
        playerType.field("locale", "string") { it.live().locale }
        playerType.field("client", "string") { ref ->
            val player = ref.live()
            runCatching { player.javaClass.getMethod("getClientBrandName").invoke(player) as String? }.getOrNull() ?: ""
        }
        playerType.field("online", "boolean", stale = true) { it.valid }
        playerType.field("ping", "integer") { it.live().ping }
        flag("bedrock", { Bedrock.isBedrockPlayer(it) })
        flag("sneaking", { it.isSneaking })
        flag("sprinting", { it.isSprinting })
        flag("flying", { it.isFlying }, { p, v -> p.isFlying = v })
        flag("allow_flight", { it.allowFlight }, { p, v -> p.allowFlight = v })
        flag("op", { it.isOp }, { p, v -> p.isOp = v })
        text("display_name", { it.displayName }, { p, v -> p.setDisplayName(v) })
        text("tab_name", { it.playerListName }, { p, v -> p.setPlayerListName(v) })
        number("saturation", { it.saturation }, { p, v -> p.saturation = v.toFloat().coerceIn(0f, 20f) })
        number("xp", { it.exp }, { p, v -> p.exp = v.toFloat().coerceIn(0f, 0.9999f) })
        number("walk_speed", { it.walkSpeed }, { p, v -> p.walkSpeed = v.toFloat().coerceIn(-1f, 1f) })
        number("fly_speed", { it.flySpeed }, { p, v -> p.flySpeed = v.toFloat().coerceIn(-1f, 1f) })
        whole("food", { it.foodLevel }, { p, v -> p.foodLevel = v.coerceIn(0, 20) })
        whole("level", { it.level }, { p, v -> if (v < 0) fail("level cannot be negative") else p.level = v })
        playerType.field("gamemode", "string", { p, a -> p.live().gameMode = Keys.gameMode(a.string(1)) }) {
            it.live().gameMode
        }
        playerType.field("time", "integer?", { p, a ->
            val player = p.live()
            if (a.has(1)) {
                Overrides.set(player, "time", a.int(1).toLong(), { null }, ::setTime)
            } else {
                Overrides.clear(player, "time")
            }
        }) { ref ->
            val player = ref.live()
            if (player.isPlayerTimeRelative && player.playerTimeOffset == 0L) null else player.playerTime % 24_000
        }
        playerType.field("compass_target", "Location", { p, a -> p.live().compassTarget = Position.location(a, 1) }) {
            Position.wrap(it.live().compassTarget)
        }
        playerType.field("first_join", "number") { it.live().firstPlayed / 1000.0 }
        playerType.field("last_seen", "number") { it.live().lastPlayed / 1000.0 }
        playerType.field("inventory", "PlayerInventory") { Inventories.wrap(it.live().inventory) }
        playerType.field("ender_chest", "Inventory") { Inventories.wrap(it.live().enderChest) }
        playerType.field("target_block", "Block?") { ref -> ref.live().getTargetBlockExact(5)?.let { Blocks.wrap(it) } }
        playerType.field("target_entity", "Entity?") { ref ->
            val player = ref.live()
            player.world.rayTraceEntities(player.eyeLocation, player.eyeLocation.direction, 5.0) { it != player }?.hitEntity
        }
        playerType.field("data", "Data", stale = true) { extensions.data(it.uuid) }

        method("send", "(text: string)") { p, a -> send(p, Text.json(a.string(1))) }
        method("actionbar", "(text: string)") { p, a ->
            p.spigot().sendMessage(ChatMessageType.ACTION_BAR, *ComponentSerializer.parse(Text.json(a.string(1))))
        }
        method("title", "(title: string|table, subtitle?: string)") { p, a -> title(p, a) }
        method("clear_title", "()") { p, _ -> p.resetTitle() }
        method("chat", "(message: string)") { p, a ->
            val message = a.string(1)
            if (message.startsWith("/")) a.invalid(1, "use run for commands")
            p.chat(message)
        }
        method("run", "(command: string): boolean") { p, a -> p.performCommand(a.string(1).removePrefix("/")) }
        method("sound", "(key: string, options?: table)") { p, a ->
            val options = Options(a.optTable(2), "Player:sound", setOf("volume", "pitch", "location"))
            val at = options.value("location").let { if (it.isnil()) p.location else Position.locationType.unwrap(it) }
                ?: fail("option 'location' must be a Location")
            p.playSound(at, a.string(1), options.number("volume", 1.0).toFloat(), options.number("pitch", 1.0).toFloat())
        }
        method("stop_sound", "(key?: string)") { p, a ->
            val key = a.optString(1)
            if (key != null) {
                p.stopSound(key)
            } else {
                runCatching { p.javaClass.getMethod("stopAllSounds").invoke(p) }
                    .onFailure { org.bukkit.Sound.values().forEach { sound -> p.stopSound(sound) } }
            }
        }
        method("particle", "(key: string, location: Location, options?: table)") { p, a ->
            Particles.spawn(a.string(1), Position.location(a, 2), a.optTable(3), p)
        }
        method("kick", "(reason?: string)") { p, a -> p.kickPlayer(a.optString(1)?.let(Text::legacy)) }
        method("ban", "(options?: { reason?: string, duration?: duration, kick?: boolean })") { p, a ->
            ban(p.name, a)
            if (Options(a.optTable(1), "ban", setOf("reason", "duration", "kick")).boolean("kick", true)) {
                p.kickPlayer(Options(a.optTable(1), "ban", setOf("reason", "duration", "kick")).string("reason")?.let(Text::legacy))
            }
        }
        method("heal", "(amount?: number)") { p, a ->
            Entities.setHealth(p, if (a.has(1)) p.health + a.number(1) else Entities.maxHealth(p))
        }
        method("feed", "(amount?: integer)") { p, a ->
            p.foodLevel = (if (a.has(1)) p.foodLevel + a.int(1) else 20).coerceIn(0, 20)
            if (!a.has(1)) p.saturation = 20f
        }
        method("kill", "()") { p, _ -> p.health = 0.0 }
        method("has_effect", "(key: string): boolean") { p, a -> p.hasPotionEffect(Keys.effect(a.string(1))) }
        method("clear_effect", "(key: string)") { p, a -> p.removePotionEffect(Keys.effect(a.string(1))) }
        method("give", "(item: Item|string, amount?: integer): integer") { p, a -> Inventories.add(p.inventory, a, 1) }
        method("take", "(item: Item|string, amount?: integer): boolean") { p, a -> Inventories.remove(p.inventory, a, 1) }
        method("has", "(item: Item|string, amount?: integer): boolean") { p, a ->
            Inventories.count(p.inventory, a, 1) >= a.optInt(2, 1)
        }
        method("open", "(target: Inventory|Menu)") { p, a ->
            val inventory = Inventories.unwrap(a.value(1))
            if (inventory != null) p.openInventory(inventory) else if (!extensions.open(p, a)) a.bad(1, "Inventory or Menu")
            Unit
        }
        method("close", "()") { p, _ -> p.closeInventory() }
        method("has_permission", "(node: string): boolean") { p, a -> p.hasPermission(a.string(1)) }
        method("hide", "(player: Player, options?: { listed?: boolean })") { p, a ->
            val other = playerType.check(a, 1).live()
            val listed = Options(a.optTable(2), "Player:hide", setOf("listed")).boolean("listed", false)
            if (!listed || !views.hideListed(p, other)) p.hidePlayer(plugin, other)
            val script = Script.current()
            val key = "hidden:${p.uniqueId}:${other.uniqueId}"
            if (key !in script.attachments) {
                val registration = script.register {
                    script.attachments.remove(key)
                    if (p.isOnline && other.isOnline) views.show(p, other)
                }
                script.attachments[key] = registration
            }
        }
        method("show", "(player: Player)") { p, a ->
            val other = playerType.check(a, 1).live()
            (Script.current().attachments["hidden:${p.uniqueId}:${other.uniqueId}"] as? net.blueva.lua.runtime.Registration)?.remove()
            views.show(p, other)
        }
        method("replace_blocks", "(blocks?: table)") { p, a ->
            val blocks = a.optTable(1)
            if (blocks != null) views.replaceBlocks(p, blocks) else views.restoreBlocks(p)
        }
        method("cooldown", "(key: string, duration: duration): boolean, number?") { p, a ->
            val key = "${Script.current().name}:${p.uniqueId}:${a.string(1)}"
            val now = System.currentTimeMillis()
            val until = cooldowns[key] ?: 0
            if (until > now) {
                net.blueva.lua.binding.varargs(false, (until - now) / 1000.0)
            } else {
                if (cooldowns.size > 10_000) cooldowns.values.removeIf { it <= now }
                cooldowns[key] = now + (a.duration(2) * 1000).toLong()
                true
            }
        }
        method("connect", "(server: string)") { p, a ->
            val bytes = java.io.ByteArrayOutputStream()
            java.io.DataOutputStream(bytes).use {
                it.writeUTF("Connect")
                it.writeUTF(a.string(1))
            }
            p.sendPluginMessage(plugin, "BungeeCord", bytes.toByteArray())
        }
        method("placeholder", "(text: string): string") { p, a -> extensions.placeholder(p, a.string(1)) }
        playerType.equality { a, b -> a == b }
        playerType.string { "Player(${it.live().name})" }
    }

    private fun setTime(player: org.bukkit.entity.Entity, time: Any?) {
        FoundationPlayers.setTime(player as Player, time as Long?)
    }

    private fun title(player: Player, args: Args) {
        var title = ""
        var subtitle = ""
        var times = Triple(10L, 70L, 20L)
        if (args.value(1) is net.blueva.luak.LuaTable) {
            val options = Options(args.table(1), "Player:title", setOf("title", "subtitle", "fade_in", "stay", "fade_out"))
            title = options.string("title", "")!!
            subtitle = options.string("subtitle", "")!!
            times = Triple(
                Durations.ticks(options.duration("fade_in", 0.5)),
                Durations.ticks(options.duration("stay", 3.5)),
                Durations.ticks(options.duration("fade_out", 1.0)),
            )
        } else {
            title = args.string(1)
            subtitle = args.optString(2) ?: ""
        }
        player.sendTitle(Text.legacy(title), Text.legacy(subtitle), times.first.toInt(), times.second.toInt(), times.third.toInt())
    }

    private fun ban(name: String, args: Args) {
        val options = Options(args.optTable(1), "ban", setOf("reason", "duration", "kick"))
        val expires = if (options.has("duration")) {
            Date(System.currentTimeMillis() + (options.duration("duration", 0.0) * 1000).toLong())
        } else {
            null
        }
        Bukkit.getBanList(BanList.Type.NAME).addBan(name, options.string("reason"), expires, "BlueLua")
    }

    private fun registerOffline() {
        offlineType.field("uuid", "string") { it.uniqueId }
        offlineType.field("name", "string?") { it.name }
        offlineType.field("online", "boolean") { it.isOnline }
        offlineType.field("player", "Player?") { it.player }
        offlineType.field("first_join", "number") { it.firstPlayed / 1000.0 }
        offlineType.field("last_seen", "number") { it.lastPlayed / 1000.0 }
        offlineType.field("banned", "boolean") { it.isBanned }
        offlineType.field("op", "boolean", { p, a -> p.isOp = a.boolean(1) }) { it.isOp }
        offlineType.field("whitelisted", "boolean", { p, a -> p.isWhitelisted = a.boolean(1) }) { it.isWhitelisted }
        offlineType.field("data", "Data") { extensions.data(it.uniqueId) }
        offlineType.method("ban", "(options?: table)") { p, a -> ban(p.name ?: fail("this player has no known name"), a) }
        offlineType.method("unban", "()") { p, _ -> Bukkit.getBanList(BanList.Type.NAME).pardon(p.name ?: return@method null) }
        offlineType.equality { a, b -> a.uniqueId == b.uniqueId }
        offlineType.string { "OfflinePlayer(${it.name})" }
    }

    companion object {
        val playerType = LuaType<PlayerRef>("Player", parent = Entities.entityType, valid = { it.valid })
        val offlineType = LuaType<OfflinePlayer>("OfflinePlayer")

        fun wrap(player: Player) = playerType.wrap(PlayerRef(player))

        fun player(args: Args, index: Int): Player = playerType.check(args, index).live()
    }
}
