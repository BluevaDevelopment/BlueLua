package net.blueva.lua.events

import net.blueva.lua.api.Text
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.listTable
import net.blueva.lua.binding.strings
import org.bukkit.entity.Player
import org.bukkit.event.inventory.FurnaceSmeltEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryMoveItemEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.inventory.PrepareItemCraftEvent
import org.bukkit.event.server.ServerCommandEvent
import org.bukkit.event.server.ServerListPingEvent
import org.bukkit.event.weather.LightningStrikeEvent
import org.bukkit.event.weather.ThunderChangeEvent
import org.bukkit.event.weather.WeatherChangeEvent
import org.bukkit.event.world.ChunkLoadEvent
import org.bukkit.event.world.ChunkUnloadEvent
import org.bukkit.event.world.PortalCreateEvent
import org.bukkit.event.world.StructureGrowEvent
import org.bukkit.event.world.TimeSkipEvent
import org.bukkit.event.world.WorldLoadEvent
import org.bukkit.event.world.WorldSaveEvent
import org.bukkit.event.world.WorldUnloadEvent

/** Menus built by scripts handle their own clicks. */
interface OwnInventory

fun CatalogBuilder.inventories() {
    event<InventoryOpenEvent>("inventory.open") {
        accept { it.inventory.holder !is OwnInventory }
        player { it.player as? Player }
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
    }
    event<InventoryCloseEvent>("inventory.close") {
        accept { it.inventory.holder !is OwnInventory }
        player { it.player as? Player }
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
        string("reason", { event ->
            runCatching { event.javaClass.getMethod("getReason").invoke(event).toString().lowercase() }.getOrDefault("unknown")
        })
    }
    event<InventoryClickEvent>("inventory.click") {
        accept { it.view.topInventory.holder !is OwnInventory }
        player { it.whoClicked as? Player }
        field("inventory", "Inventory?", { event -> event.clickedInventory?.let { Items.wrap(it) } })
        int("slot", { it.slot + 1 })
        item({ it.currentItem })
        field("cursor", "Item?", { Items.wrapOrNil(it.cursor) })
        string("click", { it.click.name.lowercase() })
        string("action", { it.action.name.lowercase() })
    }
    event<InventoryDragEvent>("inventory.drag") {
        accept { it.view.topInventory.holder !is OwnInventory }
        player { it.whoClicked as? Player }
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
        field("slots", "integer[]", { event -> listTable(event.inventorySlots.map { it + 1 }) })
        field("items", "table", { event ->
            val table = net.blueva.luak.LuaTable()
            event.newItems.forEach { (slot, item) -> table.set(slot + 1, Items.wrap(item)) }
            table
        })
    }
    event<InventoryMoveItemEvent>("inventory.move_item") {
        field("source", "Inventory", { Items.wrap(it.source) })
        field("destination", "Inventory", { Items.wrap(it.destination) })
        item({ it.item }, { e, item -> if (item != null) e.item = item })
    }
    event<PrepareItemCraftEvent>("craft.prepare") {
        player { it.view.player as? Player }
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
        field("result", "Item?", { Items.wrapOrNil(it.inventory.result) }, { e, a -> e.inventory.result = Items.optItem(a, 1) })
    }
    event<PrepareAnvilEvent>("anvil.prepare") {
        player { it.view.player as? Player }
        field("inventory", "Inventory", { Items.wrap(it.inventory) })
        field("result", "Item?", { Items.wrapOrNil(it.result) }, { e, a -> e.result = Items.optItem(a, 1) })
        int("cost", { it.inventory.repairCost }, { e, v -> e.inventory.repairCost = v })
    }
    event<FurnaceSmeltEvent>("furnace.smelt") {
        block { it.block }
        field("source", "Item?", { Items.wrapOrNil(it.source) })
        field("result", "Item?", { Items.wrapOrNil(it.result) }, { e, a -> e.result = Items.item(a, 1) })
    }
}

fun CatalogBuilder.worlds() {
    event<WorldLoadEvent>("world.load") { worldField { it.world } }
    event<WorldUnloadEvent>("world.unload") { worldField { it.world } }
    event<WorldSaveEvent>("world.save") { worldField { it.world } }
    event<ChunkLoadEvent>("chunk.load") {
        worldField { it.world }
        int("x", { it.chunk.x })
        int("z", { it.chunk.z })
        flag("new", { it.isNewChunk })
    }
    event<ChunkUnloadEvent>("chunk.unload") {
        worldField { it.world }
        int("x", { it.chunk.x })
        int("z", { it.chunk.z })
    }
    event<WeatherChangeEvent>("world.weather") {
        worldField { it.world }
        flag("raining", { it.toWeatherState() })
    }
    event<ThunderChangeEvent>("world.thunder") {
        worldField { it.world }
        flag("thundering", { it.toThunderState() })
    }
    event<LightningStrikeEvent>("world.lightning") {
        worldField { it.world }
        location("location", { it.lightning.location })
        string("cause", { it.cause.name.lowercase() })
    }
    event<TimeSkipEvent>("world.time_skip") {
        worldField { it.world }
        int("amount", { it.skipAmount.toInt() }, { e, v -> e.skipAmount = v.toLong() })
        string("reason", { it.skipReason.name.lowercase() })
    }
    event<PortalCreateEvent>("portal.create") {
        worldField { it.world }
        field("blocks", "Block[]", { event -> listTable(event.blocks.map { Blocks.wrap(it.block) }) })
        string("reason", { it.reason.name.lowercase() })
        field("entity", "Entity?", { it.entity })
    }
    event<StructureGrowEvent>("structure.grow") {
        location("location", { it.location })
        string("type", { it.species.name.lowercase() })
        field("blocks", "Block[]", { event -> listTable(event.blocks.map { Blocks.wrap(it.block) }) })
        field("player", "Player?", { it.player })
        world { it.world }
    }
}

fun CatalogBuilder.server() {
    event<ServerListPingEvent>("server.list_ping") {
        string("ip", { it.address.hostAddress })
        string("motd", { Text.fromLegacy(it.motd) }, { e, m -> e.motd = Text.legacy(m) })
        int("max_players", { it.maxPlayers }, { e, v -> e.maxPlayers = v })
        int("online", { it.numPlayers }, { e, v ->
            runCatching { e.javaClass.getMethod("setNumPlayers", Integer.TYPE).invoke(e, v) }
                .onFailure { net.blueva.lua.binding.fail("changing the player count is not supported on this server") }
        })
    }
    event<ServerCommandEvent>("server.console_command") {
        string("command", { it.command }, { e, c -> e.command = c })
    }
    reflective("server.tab_complete", listOf("com.destroystokyo.paper.event.server.AsyncTabCompleteEvent")) {
        fun call(event: Any, method: String): Any? = event.javaClass.getMethod(method).invoke(event)
        field("sender", "Player?", { call(it, "getSender") as? Player })
        string("buffer", { call(it, "getBuffer") })
        field("completions", "string[]", { event -> listTable(call(event, "getCompletions") as List<*>) }, { e, a ->
            e.javaClass.getMethod("setCompletions", List::class.java).invoke(e, a.table(1).strings())
        })
    }
}
