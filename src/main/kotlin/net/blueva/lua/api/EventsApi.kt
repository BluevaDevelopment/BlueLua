package net.blueva.lua.api

import net.blueva.lua.Messages
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.toLua
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.EventCatalog
import net.blueva.lua.runtime.EventField
import net.blueva.lua.runtime.EventSpec
import net.blueva.lua.runtime.Priority
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Subject
import net.blueva.lua.runtime.Subscription
import net.blueva.lua.runtime.Transfer
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue

private class Custom(val source: Script, val data: LuaValue) {
    var cancelled = false
    var result: LuaValue = net.blueva.lua.binding.NIL
    var resultOwner: Script = source
    val copies = HashMap<Script, LuaValue>()
}

private val builtInSubjects = setOf(
    "script", "server", "player", "entity", "block", "inventory", "world", "chunk", "projectile", "vehicle",
    "item", "craft", "anvil", "furnace", "portal", "structure", "leaves",
)

private val optionKeys = setOf("priority", "ignore_cancelled", "world", "permission", "fail_closed")
private val filterKeys = setOf("block", "item", "entity", "action", "cause", "hand")

class EventsApi(private val runtime: Runtime, private val catalog: EventCatalog) : ApiModule {
    private val subscriptionType = LuaType<Subscription>("Subscription").apply {
        method("off", "()") { subscription, _ -> subscription.registration.remove() }
        field("active", "boolean") { it.registration.active }
    }

    private val events = Namespace("events").apply {
        function("emit", "(name: string, data?: any): { cancelled: boolean, result: any }") { emit(it) }
    }

    init {
        Global.add("on", "(name: string, options?: table, handler: function): Subscription") { subscribe(it, false) }
        Global.add("once", "(name: string, options?: table, handler: function): Subscription") { subscribe(it, true) }
    }

    override fun install(script: Script, globals: net.blueva.luak.Globals) {
        globals.set("events", events.table())
    }

    private fun subscribe(args: Args, once: Boolean): Any {
        val script = Script.current()
        val name = args.string(1)
        val table = if (args.value(2) is LuaTable) args.table(2) else null
        val handler = args.function(if (table != null) 3 else 2)

        val internal = name == "script.load" || name == "script.unload" || name == "server.ready"
        val info = catalog.info(name)
        val custom = !internal && info == null && !catalog.unsupported(name)
        if (custom && ('.' !in name || name.substringBefore('.') in builtInSubjects)) {
            fail("there is no event called '$name'")
        }

        val filters = info?.filters?.keys.orEmpty()
        val options = Options(table, "on('$name')", optionKeys + filters)
        val priorityName = options.string("priority", "normal")!!
        val priority = Priority.values().firstOrNull { it.name.lowercase() == priorityName }
            ?: fail("unknown priority '$priorityName'")

        val checks = ArrayList<(Any) -> Boolean>()
        options.strings("world")?.let { worlds ->
            val world = info?.world ?: fail("'$name' has no world to filter by")
            val wanted = worlds.toSet()
            checks.add { source -> world(source) in wanted }
        }
        options.string("permission")?.let { permission ->
            val permitted = info?.permitted ?: fail("'$name' has no player to check a permission on")
            checks.add { source -> permitted(source, permission) }
        }
        for (key in filterKeys) {
            if (key !in filters) continue
            val values = options.strings(key) ?: continue
            val wanted = values.map { it.removePrefix("minecraft:") }.toSet()
            wanted.firstOrNull { !catalog.validate(key, it) }?.let { fail("unknown $key '$it' in on('$name')") }
            val read = info!!.filters.getValue(key)
            checks.add { source -> read(source) in wanted }
        }
        if (catalog.unsupported(name)) {
            runtime.host.logger.warning(Messages.unsupportedEvent(script.name, name))
        }

        val subscription = Subscription(
            script, name, priority,
            options.boolean("ignore_cancelled", true),
            options.boolean("fail_closed", false),
            once,
            { source -> checks.all { it(source) } },
            handler,
        )
        subscription.registration = script.register(
            { runtime.events.add(subscription) },
            { runtime.events.remove(subscription) },
        )
        subscription.registration.label = "event:$name"
        return subscriptionType.wrap(subscription)
    }

    private fun emit(args: Args): Any {
        val script = Script.current()
        val name = args.string(1)
        if ('.' !in name || name.substringBefore('.') in builtInSubjects) {
            fail("custom event names look like 'shop.buy' and cannot start with a built-in subject")
        }
        val custom = Custom(script, Transfer.copy(args.value(2), script))
        val spec = EventSpec(
            name,
            cancellable = true,
            fields = mapOf(
                "data" to EventField("any", { source ->
                    val reader = Script.current()
                    custom.copies.getOrPut(reader) { Transfer.copy(custom.data, custom.source) }
                }),
                "source" to EventField("string", { custom.source.name }),
                "result" to EventField(
                    "any",
                    { Transfer.copy(custom.result, custom.resultOwner) },
                    { _, value ->
                        custom.resultOwner = Script.current()
                        custom.result = value.value(1)
                    },
                ),
            ),
            isCancelled = { custom.cancelled },
            setCancelled = { _, value -> custom.cancelled = value },
        )
        runtime.events.dispatch(spec, custom) { Subject.Global }
        return mapOf("cancelled" to custom.cancelled, "result" to toLua(Transfer.copy(custom.result, custom.resultOwner)))
    }
}
