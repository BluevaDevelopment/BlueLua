package net.blueva.lua.api.ui

import net.blueva.foundation.scheduler.Scheduler
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.item.Items
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.list
import net.blueva.lua.binding.lua
import net.blueva.lua.events.OwnInventory
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin

private class Pages(val slots: List<Int>, var entries: List<LuaValue>, val render: LuaFunction, val click: LuaFunction?)

class Menu(val script: Script, val title: String, rows: Int) : InventoryHolder, OwnInventory {
    private val contents: Inventory = Bukkit.createInventory(this, rows * 9, Text.legacy(title))
    val buttons = HashMap<Int, LuaFunction>()
    var onClose: LuaFunction? = null
    var page = 0
    private var pages: Any? = null
    var updater: net.blueva.foundation.scheduler.Scheduler.Task? = null

    override fun getInventory(): Inventory = contents

    fun set(slot: Int, item: ItemStack?, click: LuaFunction?) {
        contents.setItem(slot, item)
        if (click == null) buttons.remove(slot) else buttons[slot] = click
    }

    fun paginate(slots: List<Int>, entries: List<LuaValue>, render: LuaFunction, click: LuaFunction?) {
        pages = Pages(slots, entries, render, click)
        page = 0
        render()
    }

    val pageCount: Int
        get() {
            val current = pages as Pages? ?: return 1
            return maxOf((current.entries.size + current.slots.size - 1) / current.slots.size, 1)
        }

    fun show(number: Int) {
        page = number.coerceIn(0, pageCount - 1)
        render()
    }

    fun render() {
        val current = pages as Pages? ?: return
        script.enter {
            current.slots.forEachIndexed { index, slot ->
                val entry = current.entries.getOrNull(page * current.slots.size + index)
                if (entry == null) {
                    set(slot, null, null)
                } else {
                    val item = current.render.call(entry)!!
                    set(slot, if (item.isnil()) null else Items.item(Args(item, "paginate"), 1), null)
                    current.click?.let { handler -> buttons[slot] = Bound(handler, entry) }
                }
            }
        }
    }

    /** A click handler that also receives the entry drawn in its slot. */
    private class Bound(private val handler: LuaFunction, private val entry: LuaValue) : net.blueva.luak.lib.VarArgFunction() {
        override fun invoke(args: net.blueva.luak.Varargs): net.blueva.luak.Varargs = handler.invoke(args)

        override suspend fun invokeSuspend(args: net.blueva.luak.Varargs): net.blueva.luak.Varargs =
            handler.invokeSuspend(net.blueva.lua.binding.varargs(args.arg1(), entry))
    }

    fun close() {
        updater?.cancel()
        updater = null
        for (viewer in contents.viewers.toList()) viewer.closeInventory()
    }
}

class Menus(private val plugin: Plugin) : ApiModule, Listener {
    val menuType = LuaType<Menu>("Menu")

    private val namespace = Namespace("menus").apply {
        function("create", "(options: { title?: string, rows?: integer }): Menu") { create(it) }
    }

    init {
        register()
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("menus", namespace.table())
    }

    fun open(player: Player, args: Args): Boolean {
        val menu = menuType.unwrap(args.value(1)) ?: return false
        if (menu.script.closed) fail("this menu belongs to an unloaded script")
        player.openInventory(menu.inventory)
        return true
    }

    private fun create(args: Args): Any {
        val script = Script.current()
        val options = Options(args.optTable(1), "menus.create", setOf("title", "rows"))
        val rows = options.int("rows", 3)
        if (rows !in 1..6) fail("a menu has between 1 and 6 rows")
        val menu = Menu(script, options.string("title", "")!!, rows)
        script.register { menu.close() }
        return menuType.wrap(menu)
    }

    private fun slot(menu: Menu, args: Args, index: Int): Int {
        val slot = args.int(index)
        if (slot !in 1..menu.inventory.size) args.invalid(index, "slot must be between 1 and ${menu.inventory.size}")
        return slot - 1
    }

    private fun register() {
        menuType.field("title", "string") { it.title }
        menuType.field("size", "integer") { it.inventory.size }
        menuType.field("page", "integer", { m, a -> m.show(a.int(1) - 1) }) { it.page + 1 }
        menuType.field("page_count", "integer") { it.pageCount }
        menuType.method("button", "(slot: integer, item: Item|string, on_click: function)") { m, a ->
            m.set(slot(m, a, 1), Items.item(a, 2), a.function(3))
        }
        menuType.method("item", "(slot: integer, item?: Item|string)") { m, a -> m.set(slot(m, a, 1), Items.optItem(a, 2), null) }
        menuType.method("fill", "(item: Item|string)") { m, a ->
            val item = Items.item(a, 1)
            for (slot in 0 until m.inventory.size) if (m.inventory.getItem(slot) == null) m.set(slot, item, null)
        }
        menuType.method("border", "(item: Item|string)") { m, a ->
            val item = Items.item(a, 1)
            val rows = m.inventory.size / 9
            for (slot in 0 until m.inventory.size) {
                val row = slot / 9
                val column = slot % 9
                if (row == 0 || row == rows - 1 || column == 0 || column == 8) m.set(slot, item, null)
            }
        }
        menuType.method("clear", "()") { m, _ ->
            m.inventory.clear()
            m.buttons.clear()
        }
        menuType.method("paginate", "(slots: integer[], entries: any[], render: function, on_click?: function)") { m, a ->
            val slots = a.table(1).list().map {
                val slot = it.toint()
                if (slot !in 1..m.inventory.size) a.invalid(1, "slot out of range")
                slot - 1
            }
            if (slots.isEmpty()) a.invalid(1, "needs at least one slot")
            m.paginate(slots, a.table(2).list(), a.function(3), a.optFunction(4))
        }
        menuType.method("next_page", "()") { m, _ -> m.show(m.page + 1) }
        menuType.method("previous_page", "()") { m, _ -> m.show(m.page - 1) }
        menuType.method("on_close", "(handler: function)") { m, a -> m.onClose = a.function(1) }
        menuType.method("update_every", "(interval: duration, render: function)") { m, a ->
            val ticks = Durations.ticks(a.duration(1)).coerceAtLeast(1)
            val function = a.function(2)
            val self = menuType.wrap(m)
            m.updater?.cancel()
            m.updater = Scheduler.runTimer(plugin, Runnable {
                if (m.inventory.viewers.isNotEmpty()) invoke(m.script, function, "menu update", null, self)
            }, ticks, ticks)
        }
        menuType.method("open", "(player: Player)") { m, a -> Players.player(a, 1).openInventory(m.inventory) }
        menuType.method("close", "()") { m, _ -> m.inventory.viewers.toList().forEach { it.closeInventory() } }
        menuType.string { "Menu(${it.title})" }
    }

    @EventHandler
    fun click(event: InventoryClickEvent) {
        val menu = event.view.topInventory.holder as? Menu ?: return
        event.isCancelled = true
        val player = event.whoClicked as? Player ?: return
        if (event.clickedInventory !== event.view.topInventory) return
        val handler = menu.buttons[event.slot] ?: return
        val click = LuaTable()
        click.set("player", Players.wrap(player))
        click.set("slot", lua(event.slot + 1))
        click.set("click", lua(event.click.name.lowercase()))
        click.set("item", Items.wrapOrNil(event.currentItem))
        click.set("menu", menuType.wrap(menu))
        // Acting on the inventory inside its own click event corrupts it, so wait a tick.
        Scheduler.runAtEntityLater(plugin, player, Runnable {
            invoke(menu.script, handler, "menu click", player, click)
        }, 1L)
    }

    @EventHandler
    fun drag(event: InventoryDragEvent) {
        if (event.view.topInventory.holder is Menu) event.isCancelled = true
    }

    @EventHandler
    fun closed(event: InventoryCloseEvent) {
        val menu = event.view.topInventory.holder as? Menu ?: return
        val handler = menu.onClose ?: return
        val player = event.player as? Player ?: return
        if (!menu.script.closed && plugin.isEnabled) invoke(menu.script, handler, "menu close", player, Players.wrap(player))
    }
}
