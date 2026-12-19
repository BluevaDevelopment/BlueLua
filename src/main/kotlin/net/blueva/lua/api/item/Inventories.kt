package net.blueva.lua.api.item

import net.blueva.lua.api.Text
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory

/** Inventories created by scripts, which keep their title. */
class ScriptInventory(val title: String) : InventoryHolder {
    lateinit var content: Inventory
    override fun getInventory(): Inventory = content
}

/** Slots are 1-based, as everything else in Lua. */
object Inventories {
    val inventoryType = LuaType<Inventory>("Inventory")
    private val playerType = LuaType<PlayerInventory>("PlayerInventory", parent = inventoryType)

    fun wrap(inventory: Inventory): LuaValue =
        if (inventory is PlayerInventory) playerType.wrap(inventory) else inventoryType.wrap(inventory)

    fun unwrap(value: LuaValue): Inventory? = inventoryType.unwrap(value)

    fun create(args: Args): Inventory {
        val title = Text.legacy(args.optString(2) ?: "")
        val holder = ScriptInventory(args.optString(2) ?: "")
        val first = args.value(1)
        holder.content = if (first.type() == LuaValue.TNUMBER) {
            val rows = args.int(1)
            if (rows !in 1..6) args.invalid(1, "rows must be between 1 and 6")
            Bukkit.createInventory(holder, rows * 9, title)
        } else {
            val name = args.string(1)
            val type = InventoryType.values().firstOrNull { it.name.equals(name, true) && it.isCreatable }
                ?: args.invalid(1, "unknown inventory type")
            Bukkit.createInventory(holder, type, title)
        }
        return holder.content
    }

    private fun slot(inventory: Inventory, args: Args, index: Int): Int {
        val slot = args.int(index)
        if (slot !in 1..inventory.size) args.invalid(index, "slot must be between 1 and ${inventory.size}")
        return slot - 1
    }

    private fun storage(inventory: Inventory): List<ItemStack> =
        inventory.storageContents.filterNotNull().filter { !it.type.isAir }

    private fun matcher(args: Args, index: Int): (ItemStack) -> Boolean {
        val wanted = Items.item(args, index)
        return if (Items.isKey(args, index)) { item -> item.type == wanted.type } else { item -> item.isSimilar(wanted) }
    }

    fun count(inventory: Inventory, args: Args, index: Int): Int {
        val matches = matcher(args, index)
        return storage(inventory).filter(matches).sumOf { it.amount }
    }

    fun add(inventory: Inventory, args: Args, index: Int): Int {
        val item = Items.item(args, index)
        var left = args.optInt(index + 1, item.amount)
        if (left < 0 || left > 100_000) args.invalid(index + 1, "amount must be between 0 and 100000")
        while (left > 0) {
            val stack = item.clone()
            stack.amount = minOf(left, maxOf(stack.maxStackSize, 1))
            val rejected = inventory.addItem(stack).values.sumOf { it.amount }
            left -= stack.amount - rejected
            if (rejected > 0) break
        }
        return left
    }

    /** Removes nothing unless the whole amount is there. */
    fun remove(inventory: Inventory, args: Args, index: Int): Boolean {
        val matches = matcher(args, index)
        var left = args.optInt(index + 1, Items.item(args, index).amount)
        if (left < 0) args.invalid(index + 1, "amount cannot be negative")
        if (storage(inventory).filter(matches).sumOf { it.amount } < left) return false
        val contents = inventory.storageContents
        for ((slot, item) in contents.withIndex()) {
            if (left <= 0) break
            if (item == null || item.type.isAir || !matches(item)) continue
            val taken = minOf(item.amount, left)
            left -= taken
            if (taken == item.amount) contents[slot] = null else item.amount -= taken
        }
        inventory.storageContents = contents
        return true
    }

    private fun equipment(name: String, get: (PlayerInventory) -> ItemStack?, set: (PlayerInventory, ItemStack?) -> Unit) {
        playerType.field(name, "Item?", { i, a -> set(i, Items.optItem(a, 1)) }) { Items.wrapOrNil(get(it)) }
    }

    init {
        inventoryType.field("size", "integer") { it.size }
        inventoryType.field("type", "string") { it.type }
        inventoryType.field("title", "string") { (it.holder as? ScriptInventory)?.title ?: "" }
        inventoryType.field("viewers", "Player[]") { it.viewers.toList() }
        inventoryType.method("get", "(slot: integer): Item?") { i, a -> Items.wrapOrNil(i.getItem(slot(i, a, 1))) }
        inventoryType.method("set", "(slot: integer, item?: Item|string)") { i, a -> i.setItem(slot(i, a, 1), Items.optItem(a, 2)) }
        inventoryType.method("add", "(item: Item|string, amount?: integer): integer") { i, a -> add(i, a, 1) }
        inventoryType.method("remove", "(item: Item|string, amount?: integer): boolean") { i, a -> remove(i, a, 1) }
        inventoryType.method("count", "(item: Item|string): integer") { i, a -> count(i, a, 1) }
        inventoryType.method("contains", "(item: Item|string, amount?: integer): boolean") { i, a ->
            count(i, a, 1) >= a.optInt(2, 1)
        }
        inventoryType.method("first_empty", "(): integer?") { i, _ -> i.firstEmpty().takeIf { it >= 0 }?.let { it + 1 } }
        inventoryType.method("items", "(): table<integer, Item>") { i, _ ->
            val table = LuaTable()
            i.contents.forEachIndexed { slot, item -> if (item != null && !item.type.isAir) table.set(slot + 1, Items.wrap(item)) }
            table
        }
        inventoryType.method("clear", "()") { i, _ -> i.clear() }
        inventoryType.string { "Inventory(${it.type.name.lowercase()}, ${it.size})" }

        playerType.field("held_slot", "integer", { i, a ->
            val slot = a.int(1)
            if (slot !in 1..9) a.invalid(1, "must be between 1 and 9")
            i.heldItemSlot = slot - 1
        }) { it.heldItemSlot + 1 }
        equipment("main_hand", { it.itemInMainHand }, { i, item -> i.setItemInMainHand(item) })
        equipment("off_hand", { it.itemInOffHand }, { i, item -> i.setItemInOffHand(item) })
        equipment("helmet", { it.helmet }, { i, item -> i.helmet = item })
        equipment("chestplate", { it.chestplate }, { i, item -> i.chestplate = item })
        equipment("leggings", { it.leggings }, { i, item -> i.leggings = item })
        equipment("boots", { it.boots }, { i, item -> i.boots = item })
    }
}
