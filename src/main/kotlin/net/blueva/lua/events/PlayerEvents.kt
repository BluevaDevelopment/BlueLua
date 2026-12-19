package net.blueva.lua.events

import com.destroystokyo.paper.event.player.PlayerJumpEvent
import net.blueva.lua.api.Text
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.listTable
import net.blueva.lua.binding.strings
import org.bukkit.entity.Player
import org.bukkit.event.block.Action
import org.bukkit.event.block.SignChangeEvent
import org.bukkit.event.enchantment.EnchantItemEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.event.entity.EntityToggleGlideEvent
import org.bukkit.event.entity.EntityToggleSwimEvent
import org.bukkit.event.entity.FoodLevelChangeEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.event.player.AsyncPlayerPreLoginEvent
import org.bukkit.event.player.PlayerAdvancementDoneEvent
import org.bukkit.event.player.PlayerBedEnterEvent
import org.bukkit.event.player.PlayerBedLeaveEvent
import org.bukkit.event.player.PlayerBucketEmptyEvent
import org.bukkit.event.player.PlayerBucketFillEvent
import org.bukkit.event.player.PlayerChangedWorldEvent
import org.bukkit.event.player.PlayerCommandPreprocessEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerEditBookEvent
import org.bukkit.event.player.PlayerExpChangeEvent
import org.bukkit.event.player.PlayerFishEvent
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerArmorStandManipulateEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.event.player.PlayerItemDamageEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerKickEvent
import org.bukkit.event.player.PlayerLevelChangeEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerPortalEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.event.player.PlayerToggleFlightEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.event.player.PlayerToggleSprintEvent
import org.bukkit.inventory.EquipmentSlot

internal fun hand(slot: EquipmentSlot?): String = if (slot == EquipmentSlot.OFF_HAND) "off" else "main"

private fun action(action: Action): String = when (action) {
    Action.LEFT_CLICK_AIR, Action.LEFT_CLICK_BLOCK -> "left"
    Action.RIGHT_CLICK_AIR, Action.RIGHT_CLICK_BLOCK -> "right"
    Action.PHYSICAL -> "physical"
}

private fun changedBlock(event: PlayerMoveEvent): Boolean {
    val to = event.to ?: return false
    return event.from.blockX != to.blockX || event.from.blockY != to.blockY || event.from.blockZ != to.blockZ
}

private fun <E : PlayerMoveEvent> Builder<E>.movement() {
    player { it.player }
    location("from", { it.from })
    location("to", { it.to }, { e, l -> e.setTo(l) })
}

fun CatalogBuilder.playerSession() {
    event<AsyncPlayerPreLoginEvent>("player.pre_login") {
        string("name", { it.name })
        string("uuid", { it.uniqueId })
        string("ip", { it.address.hostAddress })
        cancellation(
            { it.loginResult != AsyncPlayerPreLoginEvent.Result.ALLOWED },
            { e, value ->
                if (value) e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, "") else e.allow()
            },
        )
        method("deny", "(reason: string)") { e, a ->
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Text.legacy(a.string(1)))
        }
    }
    event<PlayerJoinEvent>("player.join") {
        player { it.player }
        flag("first", { !it.player.hasPlayedBefore() })
        message("message", { it.joinMessage }, { e, m -> e.joinMessage = m })
    }
    event<PlayerQuitEvent>("player.quit") {
        player { it.player }
        message("message", { it.quitMessage }, { e, m -> e.quitMessage = m })
        // Only Paper says why; elsewhere this is nil.
        string("reason", { event ->
            runCatching { event.javaClass.getMethod("getReason").invoke(event).toString().lowercase() }.getOrNull()
        })
    }
    event<PlayerKickEvent>("player.kick") {
        player { it.player }
        message("reason", { it.reason }, { e, m -> e.reason = m.orEmpty() })
        message("message", { it.leaveMessage }, { e, m -> e.leaveMessage = m.orEmpty() })
    }
    event<AsyncPlayerChatEvent>("player.chat") {
        player { it.player }
        string("message", { it.message }, { e, m -> e.message = Text.legacy(m) })
        string("format", { it.format }, { e, format ->
            e.format = Text.legacy(format).replace("%", "%%").replace("{name}", "%1\$s").replace("{message}", "%2\$s")
        })
        field("recipients", "Player[]", { listTable(it.recipients) }, { e, a ->
            val table = a.table(1)
            val wanted = (1..table.rawlen()).mapNotNull { index ->
                net.blueva.lua.api.entity.Players.playerType.unwrap(table.get(index)!!)?.live()
            }
            e.recipients.clear()
            e.recipients.addAll(wanted)
        })
    }
    event<PlayerCommandPreprocessEvent>("player.command") {
        player { it.player }
        string("line", { it.message.removePrefix("/") }, { e, line -> e.message = "/" + line.removePrefix("/") })
        string("command", { it.message.removePrefix("/").substringBefore(' ').lowercase() })
        field("args", "string[]", { listTable(it.message.split(' ').drop(1).filter(String::isNotEmpty)) })
    }
}

fun CatalogBuilder.playerMovement() {
    event<PlayerMoveEvent>("player.move") {
        movement()
        accept { it !is PlayerTeleportEvent && changedBlock(it) }
    }
    event<PlayerMoveEvent>("player.look") {
        movement()
        accept { event ->
            val to = event.to
            to != null && event !is PlayerTeleportEvent && (event.from.yaw != to.yaw || event.from.pitch != to.pitch)
        }
    }
    event<PlayerJumpEvent>("player.jump") {
        player { it.player }
        location("from", { it.from })
        location("to", { it.to })
    }
    event<PlayerTeleportEvent>("player.teleport") {
        movement()
        string("cause", { it.cause.name.lowercase() })
    }
    event<PlayerChangedWorldEvent>("player.world_change") {
        player { it.player }
        field("from", "World", { it.from })
        field("to", "World", { it.player.world })
    }
    event<PlayerToggleSneakEvent>("player.sneak") {
        player { it.player }
        flag("sneaking", { it.isSneaking })
    }
    event<PlayerToggleSprintEvent>("player.sprint") {
        player { it.player }
        flag("sprinting", { it.isSprinting })
    }
    event<PlayerToggleFlightEvent>("player.fly") {
        player { it.player }
        flag("flying", { it.isFlying })
    }
    event<EntityToggleGlideEvent>("player.glide") {
        player { it.entity as? Player }
        flag("gliding", { it.isGliding })
        accept { it.entity is Player }
    }
    event<EntityToggleSwimEvent>("player.swim") {
        player { it.entity as? Player }
        flag("swimming", { it.isSwimming })
        accept { it.entity is Player }
    }
    event<PlayerPortalEvent>("player.portal") {
        movement()
        string("cause", { it.cause.name.lowercase() })
    }
}

fun CatalogBuilder.playerActions() {
    event<PlayerInteractEvent>("player.interact") {
        player { it.player }
        string("action", { action(it.action) })
        field("block", "Block?", { event -> event.clickedBlock?.let { Blocks.wrap(it) } })
        string("face", { if (it.clickedBlock == null) null else it.blockFace.name.lowercase() })
        item({ it.item })
        string("hand", { hand(it.hand) })
        filter("block") { event -> event.clickedBlock?.let { Keys.of(it.type) } }
        filter("action") { action(it.action) }
        filter("hand") { hand(it.hand) }
        // Bukkit reports air clicks as already cancelled, so only the item use says anything.
        cancellation(
            { it.useItemInHand() == org.bukkit.event.Event.Result.DENY },
            { e, value -> e.isCancelled = value },
        )
    }
    event<PlayerInteractEntityEvent>("player.interact_entity") {
        player { it.player }
        entity { it.rightClicked }
        item({ it.player.inventory.getItem(it.hand) })
        string("hand", { hand(it.hand) })
        filter("hand") { hand(it.hand) }
    }
    // Armor stands only report the positional form of the interaction.
    reflective("player.interact_entity#armor_stand", "player.interact_entity", listOf(PlayerArmorStandManipulateEvent::class.java.name)) {
        player { (it as PlayerArmorStandManipulateEvent).player }
        entity { (it as PlayerArmorStandManipulateEvent).rightClicked }
        item({ (it as PlayerArmorStandManipulateEvent).playerItem })
        string("hand", { hand((it as PlayerArmorStandManipulateEvent).hand) })
        filter("hand") { hand((it as PlayerArmorStandManipulateEvent).hand) }
    }
    event<EntityDamageByEntityEvent>("player.attack") {
        accept { it.damager is Player }
        player { it.damager as? Player }
        entity { it.entity }
        item({ (it.damager as? Player)?.inventory?.itemInMainHand })
        number("damage", { it.damage }, { e, v -> e.damage = v })
    }
    event<PlayerItemConsumeEvent>("player.consume") {
        player { it.player }
        item({ it.item }, { e, item -> e.setItem(item) })
        // Added to the server event in 1.19; older ones only ever mean the main hand.
        string("hand", { event ->
            runCatching { hand(event.javaClass.getMethod("getHand").invoke(event) as EquipmentSlot) }.getOrDefault("main")
        })
        filter("hand") { event ->
            runCatching { hand(event.javaClass.getMethod("getHand").invoke(event) as EquipmentSlot) }.getOrDefault("main")
        }
    }
    event<PlayerFishEvent>("player.fish") {
        player { it.player }
        string("state", { it.state.name.lowercase() })
        field("entity", "Entity?", { it.caught })
        int("xp", { it.expToDrop }, { e, v -> e.expToDrop = v })
    }
    event<PlayerSwapHandItemsEvent>("player.swap_hands") {
        player { it.player }
        field("main", "Item?", { Items.wrapOrNil(it.mainHandItem) }, { e, a -> e.mainHandItem = Items.optItem(a, 1) })
        field("off", "Item?", { Items.wrapOrNil(it.offHandItem) }, { e, a -> e.offHandItem = Items.optItem(a, 1) })
    }
    event<PlayerItemHeldEvent>("player.hotbar") {
        player { it.player }
        int("from", { it.previousSlot + 1 })
        int("to", { it.newSlot + 1 })
    }
    event<PlayerDropItemEvent>("player.drop") {
        player { it.player }
        field("entity", "Entity", { it.itemDrop })
        item({ it.itemDrop.itemStack }, { e, item -> if (item != null) e.itemDrop.itemStack = item })
    }
    event<EntityPickupItemEvent>("player.pickup") {
        accept { it.entity is Player }
        player { it.entity as? Player }
        field("entity", "Entity", { it.item })
        item({ it.item.itemStack }, { e, item -> if (item != null) e.item.itemStack = item })
        int("remaining", { it.remaining })
    }
    event<PlayerBucketFillEvent>("player.bucket_fill") {
        player { it.player }
        block { it.blockClicked }
        string("bucket", { Keys.of(it.bucket) })
        item({ it.itemStack }, { e, item -> e.setItemStack(item) }, "result")
    }
    event<PlayerBucketEmptyEvent>("player.bucket_empty") {
        player { it.player }
        block { it.block }
        string("bucket", { Keys.of(it.bucket) })
        item({ it.itemStack }, { e, item -> e.setItemStack(item) }, "result")
    }
    event<SignChangeEvent>("player.sign_edit") {
        player { it.player }
        block { it.block }
        field("lines", "string[]", { event -> listTable(event.lines.map { Text.fromLegacy(it.orEmpty()) }) }, { e, a ->
            val table = a.table(1)
            for (index in 0 until 4) {
                val line = table.get(index + 1)!!
                e.setLine(index, if (line.isnil()) "" else Text.legacy(line.tojstring()))
            }
        })
    }
    event<PlayerEditBookEvent>("player.book_edit") {
        player { it.player }
        flag("signing", { it.isSigning })
        field("title", "string?", { it.newBookMeta.title }, { e, a ->
            val meta = e.newBookMeta
            meta.title = a.string(1)
            e.newBookMeta = meta
        })
        field("pages", "string[]", { event -> listTable(event.newBookMeta.pages.map { Text.fromLegacy(it) }) }, { e, a ->
            val meta = e.newBookMeta
            meta.pages = a.table(1).strings().map(Text::legacy)
            e.newBookMeta = meta
        })
    }
    event<PlayerBedEnterEvent>("player.bed_enter") {
        player { it.player }
        block { it.bed }
    }
    event<PlayerBedLeaveEvent>("player.bed_leave") {
        player { it.player }
        block { it.bed }
    }
}

fun CatalogBuilder.playerState() {
    event<PlayerDeathEvent>("player.death") {
        player { it.entity }
        field("killer", "Entity?", { it.entity.killer })
        string("cause", { it.entity.lastDamageCause?.cause?.name?.lowercase() })
        message("message", { it.deathMessage }, { e, m -> e.deathMessage = m })
        flag("keep_inventory", { it.keepInventory }, { e, v ->
            e.keepInventory = v
            if (v) e.drops.clear()
        })
        flag("keep_level", { it.keepLevel }, { e, v ->
            e.keepLevel = v
            if (v) e.droppedExp = 0
        })
        int("xp", { it.droppedExp }, { e, v -> e.droppedExp = v })
        field("drops", "Item[]", { event -> listTable(event.drops.map { Items.wrap(it) }) }, { e, a ->
            val table = a.table(1)
            val items = (1..table.rawlen()).map { Items.item(net.blueva.lua.binding.Args(table.get(it)!!, "event.drops"), 1) }
            e.drops.clear()
            e.drops.addAll(items)
        })
    }
    event<PlayerRespawnEvent>("player.respawn") {
        player { it.player }
        location("location", { it.respawnLocation }, { e, l -> e.respawnLocation = l })
        flag("bed", { it.isBedSpawn })
    }
    event<EntityDamageEvent>("player.damage") {
        accept { it.entity is Player }
        player { it.entity as? Player }
        number("damage", { it.damage }, { e, v -> e.damage = v })
        number("final_damage", { it.finalDamage })
        string("cause", { it.cause.name.lowercase() })
        filter("cause") { it.cause.name.lowercase() }
        field("attacker", "Entity?", { (it as? EntityDamageByEntityEvent)?.damager })
    }
    event<EntityRegainHealthEvent>("player.heal") {
        accept { it.entity is Player }
        player { it.entity as? Player }
        number("amount", { it.amount }, { e, v -> e.amount = v })
        string("reason", { it.regainReason.name.lowercase() })
    }
    event<FoodLevelChangeEvent>("player.food") {
        player { it.entity as? Player }
        int("level", { it.foodLevel }, { e, v -> e.foodLevel = v.coerceIn(0, 20) })
        item({ it.item })
    }
    event<PlayerExpChangeEvent>("player.xp") {
        player { it.player }
        int("amount", { it.amount }, { e, v -> e.amount = v })
    }
    event<PlayerLevelChangeEvent>("player.level") {
        player { it.player }
        int("from", { it.oldLevel })
        int("to", { it.newLevel })
    }
    event<PlayerGameModeChangeEvent>("player.gamemode") {
        player { it.player }
        string("gamemode", { it.newGameMode.name.lowercase() })
    }
    event<PlayerAdvancementDoneEvent>("player.advancement") {
        player { it.player }
        string("advancement", { it.advancement.key.toString().removePrefix("minecraft:") })
    }
    event<PlayerItemDamageEvent>("player.item_damage") {
        player { it.player }
        item({ it.item })
        int("damage", { it.damage }, { e, v -> e.damage = v })
    }
    event<CraftItemEvent>("player.craft") {
        player { it.whoClicked as? Player }
        field("result", "Item?", { Items.wrapOrNil(it.inventory.result) }, { e, a -> e.inventory.result = Items.optItem(a, 1) })
        string("recipe", { (it.recipe as? org.bukkit.Keyed)?.key?.toString()?.removePrefix("minecraft:") })
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
        flag("shift", { it.isShiftClick })
    }
    event<EnchantItemEvent>("player.enchant") {
        player { it.enchanter }
        item({ it.item })
        int("cost", { it.expLevelCost }, { e, v -> e.expLevelCost = v })
        field("enchants", "table", { event ->
            net.blueva.lua.binding.mapTable(event.enchantsToAdd.entries.associate { it.key.key.key to it.value })
        }, { e, a ->
            val wanted = a.table(1).entries().map { Keys.enchantment(it.first.tojstring()) to it.second.toint() }
            e.enchantsToAdd.clear()
            wanted.forEach { e.enchantsToAdd[it.first] = it.second }
        })
    }
}
