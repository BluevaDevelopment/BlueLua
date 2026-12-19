package net.blueva.lua.events

import net.blueva.lua.api.item.Items
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.listTable
import org.bukkit.block.Block
import org.bukkit.event.Event
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockBurnEvent
import org.bukkit.event.block.BlockDamageEvent
import org.bukkit.event.block.BlockDispenseEvent
import org.bukkit.event.block.BlockExplodeEvent
import org.bukkit.event.block.BlockFadeEvent
import org.bukkit.event.block.BlockFormEvent
import org.bukkit.event.block.BlockFromToEvent
import org.bukkit.event.block.BlockGrowEvent
import org.bukkit.event.block.BlockIgniteEvent
import org.bukkit.event.block.BlockPhysicsEvent
import org.bukkit.event.block.BlockPistonEvent
import org.bukkit.event.block.BlockPistonExtendEvent
import org.bukkit.event.block.BlockPistonRetractEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.block.BlockRedstoneEvent
import org.bukkit.event.block.BlockSpreadEvent
import org.bukkit.event.block.LeavesDecayEvent

/** A list of blocks that a handler may replace to change what is affected. */
internal fun <E : Event> Builder<E>.blockList(get: (E) -> MutableList<Block>) {
    field("blocks", "Block[]", { event -> listTable(get(event).map { Blocks.wrap(it) }) }, { e, a ->
        val table = a.table(1)
        val wanted = (1..table.rawlen()).map {
            Blocks.blockType.unwrap(table.get(it)!!) ?: a.invalid(1, "must be a list of blocks")
        }
        get(e).clear()
        get(e).addAll(wanted)
    })
}

/** Set by handlers that replace the drops; applied once the whole event is known not to be cancelled. */
object PendingDrops {
    val drops = java.util.WeakHashMap<BlockBreakEvent, List<org.bukkit.inventory.ItemStack>>()
}

fun CatalogBuilder.blocks() {
    event<BlockBreakEvent>("block.break") {
        player { it.player }
        block { it.block }
        item({ it.player.inventory.itemInMainHand })
        int("xp", { it.expToDrop }, { e, v -> e.expToDrop = v })
        field("drops", "Item[]", { event ->
            val drops = PendingDrops.drops[event] ?: event.block.getDrops(event.player.inventory.itemInMainHand, event.player).toList()
            listTable(drops.map { Items.wrap(it) })
        }, { e, a ->
            val table = a.table(1)
            PendingDrops.drops[e] = (1..table.rawlen()).map { Items.item(Args(table.get(it)!!, "event.drops"), 1) }
        })
    }
    event<BlockPlaceEvent>("block.place") {
        player { it.player }
        block { it.blockPlaced }
        field("against", "Block", { Blocks.wrap(it.blockAgainst) })
        item({ it.itemInHand })
        string("hand", { hand(it.hand) })
        filter("hand") { hand(it.hand) }
    }
    event<BlockDamageEvent>("block.damage") {
        player { it.player }
        block { it.block }
        flag("instant", { it.instaBreak }, { e, v -> e.instaBreak = v })
    }
    event<BlockBurnEvent>("block.burn") {
        block { it.block }
        field("source", "Block?", { event -> event.ignitingBlock?.let { Blocks.wrap(it) } })
    }
    event<BlockIgniteEvent>("block.ignite") {
        block { it.block }
        string("cause", { it.cause.name.lowercase() })
        filter("cause") { it.cause.name.lowercase() }
        field("player", "Player?", { it.player })
    }
    event<BlockSpreadEvent>("block.spread") {
        block { it.block }
        field("source", "Block", { Blocks.wrap(it.source) })
        string("to", { Keys.of(it.newState.type) })
    }
    event<BlockGrowEvent>("block.grow") {
        accept { it !is BlockFormEvent }
        block { it.block }
        string("to", { Keys.of(it.newState.type) })
    }
    event<BlockFadeEvent>("block.fade") {
        block { it.block }
        string("to", { Keys.of(it.newState.type) })
    }
    event<BlockFormEvent>("block.form") {
        accept { it !is BlockSpreadEvent }
        block { it.block }
        string("to", { Keys.of(it.newState.type) })
    }
    event<BlockFromToEvent>("block.flow") {
        block { it.block }
        field("to", "Block", { Blocks.wrap(it.toBlock) })
    }
    event<BlockPhysicsEvent>("block.physics") {
        block { it.block }
        field("source", "Block", { Blocks.wrap(it.sourceBlock) })
    }
    event<BlockRedstoneEvent>("block.redstone") {
        block { it.block }
        int("from", { it.oldCurrent })
        int("current", { it.newCurrent }, { e, v -> e.newCurrent = v.coerceIn(0, 15) })
    }
    event<BlockPistonExtendEvent>("block.piston") {
        piston(true) { it.blocks }
    }
    // Retraction is the same script event from a second server class.
    reflective("block.piston#retract", "block.piston", listOf(BlockPistonRetractEvent::class.java.name)) {
        block { (it as BlockPistonEvent).block }
        string("direction", { (it as BlockPistonEvent).direction.name.lowercase() })
        flag("extending", { false })
        field("blocks", "Block[]", { event -> listTable((event as BlockPistonRetractEvent).blocks.map { Blocks.wrap(it) }) })
    }
    event<BlockDispenseEvent>("block.dispense") {
        block { it.block }
        item({ it.item }, { e, item -> if (item != null) e.item = item })
        field("velocity", "Vector", { Position.wrap(it.velocity) }, { e, a -> e.velocity = Position.vector(a, 1) })
    }
    event<BlockExplodeEvent>("block.explode") {
        block { it.block }
        number("yield", { it.yield }, { e, v -> e.yield = v.toFloat() })
        blockList { it.blockList() }
    }
    event<LeavesDecayEvent>("leaves.decay") {
        block { it.block }
    }
}

private fun <E : BlockPistonEvent> Builder<E>.piston(extending: Boolean, blocks: (E) -> List<Block>) {
    block { it.block }
    string("direction", { it.direction.name.lowercase() })
    flag("extending", { extending })
    field("blocks", "Block[]", { event -> listTable(blocks(event).map { Blocks.wrap(it) }) })
}
