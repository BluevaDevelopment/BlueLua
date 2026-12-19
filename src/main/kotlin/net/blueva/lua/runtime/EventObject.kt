package net.blueva.lua.runtime

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.HostFunction
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.toLua
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import net.blueva.luak.lib.ThreeArgFunction
import net.blueva.luak.lib.TwoArgFunction

class EventField(val type: String, val get: (Any) -> Any?, val set: ((Any, Args) -> Unit)? = null)

class EventMethod(val signature: String, val body: (Any, Args) -> Any?)

/** The script-facing shape of one event name. */
class EventSpec(
    val name: String,
    val cancellable: Boolean,
    val fields: Map<String, EventField>,
    val methods: Map<String, EventMethod> = emptyMap(),
    val isCancelled: (Any) -> Boolean = { false },
    val setCancelled: (Any, Boolean) -> Unit = { _, _ -> },
)

/** What one handler sees. After its first wait the values stay, and nothing can be changed. */
class EventObject(val spec: EventSpec, private val source: Any, private val monitor: Boolean) {
    private var snapshot: Map<String, LuaValue>? = null
    private var cancelledAtFreeze = false
    val frozen: Boolean get() = snapshot != null

    val cancelled: Boolean get() = if (frozen) cancelledAtFreeze else spec.isCancelled(source)

    fun freeze() {
        if (frozen) return
        cancelledAtFreeze = spec.isCancelled(source)
        snapshot = spec.fields.mapValues { toLua(it.value.get(source)) }
    }

    private fun mutable(what: String) {
        if (frozen) fail("cannot $what after wait: the event '${spec.name}' is over")
        if (monitor) fail("cannot $what from a monitor handler")
    }

    private fun cancel(value: Boolean) {
        if (!spec.cancellable) fail("the event '${spec.name}' cannot be cancelled")
        mutable("cancel")
        spec.setCancelled(source, value)
    }

    private fun get(key: String): LuaValue {
        when (key) {
            "name" -> return toLua(spec.name)
            "cancelled" -> return toLua(cancelled)
            "cancel" -> return cancelFunction
        }
        spec.fields[key]?.let { field -> return snapshot?.getValue(key) ?: toLua(field.get(source)) }
        spec.methods[key]?.let { method ->
            return HostFunction("event:$key") { args ->
                mutable("call $key")
                method.body(source, Args(args.rest(2), "event:$key"))
            }
        }
        fail("the event '${spec.name}' has no field '$key'")
    }

    private fun set(key: String, value: LuaValue) {
        if (key == "cancelled") {
            cancel(value.toboolean())
            return
        }
        val field = spec.fields[key] ?: fail("the event '${spec.name}' has no field '$key'")
        val setter = field.set ?: fail("event.$key is read only")
        mutable("change $key")
        setter(source, Args(value, "event.$key"))
    }

    fun lua(): LuaValue = LuaValue.userdataOf(this, metatable)

    companion object {
        private val cancelFunction = HostFunction("event:cancel") { args ->
            args.handle<EventObject>(1, "Event").cancel(true)
            Unit
        }

        private val metatable: LuaTable by lazy {
            val table = LuaTable()
            table.set("__index", object : TwoArgFunction() {
                override fun call(self0: LuaValue?, key0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!; (self.touserdata() as EventObject).get(key.tojstring()) }
            })
            table.set("__newindex", object : ThreeArgFunction() {
                override fun call(self0: LuaValue?, key0: LuaValue?, value0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!; val value = value0!!;
                    (self.touserdata() as EventObject).set(key.tojstring(), value)
                    NIL
                }
            })
            table.set("__name", net.blueva.lua.binding.lua("Event"))
            table.set("__metatable", net.blueva.lua.binding.lua("Event"))
            table
        }

        init {
            LuaType<EventObject>("Event")
        }
    }
}
