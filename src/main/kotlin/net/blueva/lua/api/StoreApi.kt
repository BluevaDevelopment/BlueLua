package net.blueva.lua.api

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.toLua
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Store
import net.blueva.luak.Globals
import net.blueva.luak.LuaValue

/** A named section of a script's store. */
class Section(val script: String, val section: String)

class StoreApi(private val runtime: Runtime) : ApiModule {
    private fun store(script: String): Store = runtime.stores.of(script)

    /** `player.data` and `entity.data` style access to one section. */
    val dataType = LuaType<Section>("Data").apply {
        method("get", "(key: string, default?: any): any") { s, a -> get(s, a) }
        method("set", "(key: string, value: any)") { s, a -> store(s.script).set(s.section, a.string(1), a.value(2)) }
        method("delete", "(key: string): boolean") { s, a -> delete(s, a) }
        method("increment", "(key: string, by?: number): number") { s, a -> increment(s, a) }
    }

    private val mapType = LuaType<Section>("Map").apply {
        method("get", "(key: string, default?: any): any") { s, a -> get(s, a) }
        method("set", "(key: string, value: any)") { s, a -> store(s.script).set(s.section, a.string(1), a.value(2)) }
        method("delete", "(key: string): boolean") { s, a -> delete(s, a) }
        method("increment", "(key: string, by?: number): number") { s, a -> increment(s, a) }
        method("keys", "(): string[]") { s, _ -> store(s.script).keys(s.section) }
        method("size", "(): integer") { s, _ -> store(s.script).keys(s.section).size }
        method("clear", "()") { s, _ -> store(s.script).clear(s.section) }
        method("top", "(limit: integer, ascending?: boolean): { key: string, value: number }[]") { s, a -> top(s, a) }
    }

    fun playerData(script: String, player: java.util.UUID): Any = dataType.wrap(Section(script, "player:$player"))

    private val namespace = Namespace("store").apply {
        function("get", "(key: string, default?: any): any") { get(root(), it) }
        function("set", "(key: string, value: any)") { store(root().script).set("", it.string(1), it.value(2)) }
        function("delete", "(key: string): boolean") { delete(root(), it) }
        function("increment", "(key: string, by?: number): number") { increment(root(), it) }
        function("keys", "(): string[]") { store(root().script).keys("") }
        function("map", "(name: string): Map") { mapType.wrap(Section(root().script, "map:" + it.string(1))) }
        suspending("flush", "()") {
            val store = store(root().script)
            Execution.await("store.flush", { store.flush() }, { })
        }
    }

    private fun root() = Section(Script.current().name, "")

    private fun get(section: Section, args: Args): LuaValue {
        val value = store(section.script).get(section.section, args.string(1))
        return if (value.isnil()) args.value(2) else value
    }

    private fun delete(section: Section, args: Args): Boolean {
        val store = store(section.script)
        val key = args.string(1)
        val existed = !store.get(section.section, key).isnil()
        store.set(section.section, key, NIL)
        return existed
    }

    private fun increment(section: Section, args: Args): LuaValue =
        store(section.script).increment(section.section, args.string(1), args.optNumber(2, 1.0))

    private fun top(section: Section, args: Args): Any {
        val limit = args.int(1)
        val ascending = args.optBoolean(2, false)
        val store = store(section.script)
        val entries = store.keys(section.section)
            .map { it to store.get(section.section, it) }
            .filter { it.second.type() == LuaValue.TNUMBER }
        val sorted = if (ascending) entries.sortedBy { it.second.todouble() } else entries.sortedByDescending { it.second.todouble() }
        return toLua(sorted.take(limit.coerceAtLeast(0)).map { mapOf("key" to it.first, "value" to it.second) })
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("store", namespace.table())
    }
}
