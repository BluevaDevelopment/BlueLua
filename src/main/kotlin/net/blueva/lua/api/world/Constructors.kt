package net.blueva.lua.api.world

import net.blueva.lua.api.item.Inventories
import net.blueva.lua.api.item.Items
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.HostFunction
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs
import net.blueva.luak.lib.VarArgFunction
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.util.Vector

/** `loc`, `vec`, `inventory` and the callable `item` table. */
class Constructors : ApiModule {
    init {
        Global.add("loc", "(x: number, y: number, z: number, world?: World|string, yaw?: number, pitch?: number): Location") {
            val world = if (it.has(4)) Position.world(it, 4) else Bukkit.getWorlds().first()
            Position.wrap(
                Location(
                    world, it.number(1), it.number(2), it.number(3),
                    it.optNumber(5, 0.0).toFloat(), it.optNumber(6, 0.0).toFloat(),
                ),
            )
        }
        Global.add("vec", "(x: number, y: number, z: number): Vector") {
            Position.wrap(Vector(it.number(1), it.number(2), it.number(3)))
        }
        Global.add("inventory", "(rows_or_type: integer|string, title?: string): Inventory") {
            Inventories.wrap(Inventories.create(it))
        }
    }

    override fun install(script: Script, globals: Globals) {
        val item = LuaTable()
        item.set("deserialize", HostFunction("item.deserialize") { Items.wrap(Items.deserialize(it.string(1))) })
        item.set("head", HostFunction("item.head") { Items.wrap(Items.head(it.string(1))) })
        val create = HostFunction("item") { args -> Items.wrap(Items.create(args.string(1), args.optTable(2))) }
        val meta = LuaTable()
        meta.set(
            "__call",
            object : VarArgFunction() {
                override fun invoke(args: Varargs): Varargs = create.invoke(args.subargs(2)!!)
            },
        )
        meta.set("__metatable", LuaValue.FALSE)
        item.setmetatable(meta)
        globals.set("item", item)
    }
}
