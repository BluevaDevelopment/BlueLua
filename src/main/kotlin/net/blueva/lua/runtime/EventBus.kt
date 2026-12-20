package net.blueva.lua.runtime

import net.blueva.lua.binding.varargs
import net.blueva.luak.LuaFunction
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class Priority { LOWEST, LOW, NORMAL, HIGH, HIGHEST, MONITOR }

class Subscription(
    val script: Script,
    val name: String,
    val priority: Priority,
    val ignoreCancelled: Boolean,
    val failClosed: Boolean,
    val once: Boolean,
    val filter: (Any) -> Boolean,
    val handler: LuaFunction,
) {
    internal val sequence = counter.incrementAndGet()
    lateinit var registration: Registration

    private companion object {
        val counter = AtomicLong()
    }
}

/** Ordered handler lists: by priority, then script load order, then registration order. */
class EventBus(private val runtime: Runtime) {
    private val handlers = ConcurrentHashMap<String, List<Subscription>>()
    private val order = compareBy<Subscription>({ it.priority }, { it.script.order }, { it.sequence })

    /** Told when a name starts or stops having handlers at a priority, to (un)register the server listener. */
    var listening: ((name: String, priority: Priority, wanted: Boolean) -> Unit)? = null

    @Synchronized
    fun add(subscription: Subscription) {
        val list = handlers[subscription.name].orEmpty()
        handlers[subscription.name] = (list + subscription).sortedWith(order)
        if (list.none { it.priority == subscription.priority }) {
            listening?.invoke(subscription.name, subscription.priority, true)
        }
    }

    @Synchronized
    fun remove(subscription: Subscription) {
        val list = handlers[subscription.name] ?: return
        val left = list - subscription
        if (left.isEmpty()) handlers.remove(subscription.name) else handlers[subscription.name] = left
        if (left.none { it.priority == subscription.priority }) {
            listening?.invoke(subscription.name, subscription.priority, false)
        }
    }

    fun handlers(name: String): List<Subscription> = handlers[name].orEmpty()

    /** Runs the handlers of [spec] for [source]. A null priority means all of them. */
    fun dispatch(spec: EventSpec, source: Any, priority: Priority? = null, only: Script? = null, subject: () -> Subject) {
        val list = handlers[spec.name] ?: return
        val running = Running.get()
        val level = running.eventDepth
        var resolved: Subject? = null
        for (subscription in list) {
            if (priority != null && subscription.priority != priority) continue
            val script = subscription.script
            if ((only != null && script !== only) || script.closed || !subscription.registration.active) continue
            if (subscription.ignoreCancelled && spec.cancellable && spec.isCancelled(source)) continue
            if (level >= runtime.host.limits.eventDepth) {
                runtime.report(script, "on ${spec.name}", "events are nested too deeply, a handler is probably firing itself")
                return
            }
            val matches = try {
                subscription.filter(source)
            } catch (error: Exception) {
                runtime.report(script, "on ${spec.name}", "filter failed: ${error.message}")
                false
            }
            if (!matches) continue
            if (subscription.once) subscription.registration.remove()
            val event = EventObject(spec, source, subscription.priority == Priority.MONITOR)
            val where = resolved ?: subject().also { resolved = it }
            val execution = Execution(script, subscription.handler, where, "on ${spec.name}")
            execution.onSuspend = event::freeze
            execution.onDone = { ok, _ ->
                if (!ok && subscription.failClosed && spec.cancellable && !event.frozen) spec.setCancelled(source, true)
            }
            running.eventDepth = level + 1
            try {
                execution.start(script.enter { varargs(event.lua()) })
            } finally {
                running.eventDepth = level
            }
        }
    }
}
