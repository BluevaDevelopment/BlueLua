package net.blueva.lua.runtime

import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.binding.varargs
import net.blueva.luak.LuaClosure
import net.blueva.luak.LuaError
import net.blueva.luak.LuaThread
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs

/** What a suspended coroutine is waiting for. */
sealed class Suspension {
    class Sleep(val ticks: Long) : Suspension()

    /** [fetch] runs off the server thread; [convert] turns its result into a value back on it. */
    class Await(val fetch: () -> Any?, val convert: (Any?) -> Any?) : Suspension()
}

/** One handler, command or task run, as a coroutine that may wait. */
class Execution(
    val script: Script,
    private var function: LuaValue,
    val subject: Subject,
    private val label: String,
) {
    // Only made if the function cannot run without one.
    private val thread by lazy(LazyThreadSafetyMode.NONE) { LuaThread(script.globals, function) }

    /** Called the first time it suspends, when the event that started it is about to end. */
    var onSuspend: (() -> Unit)? = null
    var onDone: ((ok: Boolean, result: Varargs) -> Unit)? = null
    var finished = false
        private set
    private var cancelled = false
    private var pending: Cancellable? = null
    private var registration: Registration? = null

    fun start(args: Varargs): Varargs? = resume(args, first = true)

    fun cancel() {
        if (finished) return
        cancelled = true
        pending?.cancel()
        complete(false, LuaValue.NONE!!)
    }

    private fun resume(args: Varargs, first: Boolean = false): Varargs? {
        if (finished || cancelled || script.closed) return null
        return script.enter {
            val running = Running.get()
            val previous = running.execution
            running.execution = this
            val started = System.nanoTime()
            try {
                if (first) begin(args) else step(args)
            } finally {
                script.runtime.profiler.record(script.name, label, System.nanoTime() - started)
                running.execution = previous
            }
        }
    }

    /** Handlers that never wait or call out, the usual filter, finish here with no coroutine. */
    private fun begin(args: Varargs): Varargs? {
        val closure = function as? LuaClosure
        if (closure == null || args.narg() > 1) return step(args)
        val outcome = try {
            closure.startDirect(args.arg1())
        } catch (error: LuaError) {
            // What a coroutine would have answered with.
            val message = error.messageObject?.tojstring() ?: error.message ?: error.toString()
            script.runtime.report(script, label, message)
            complete(false, varargs(message))
            return null
        }
        return when (outcome) {
            null -> step(args)
            is LuaClosure.Rest -> {
                function = outcome
                step(LuaValue.NONE!!)
            }
            else -> (outcome as Varargs).also { complete(true, it) }
        }
    }

    private fun step(args: Varargs): Varargs? {
        val result = try {
            thread.resume(args)
        } catch (error: StackOverflowError) {
            varargs(false, "stack overflow")
        }
        if (!result.arg1().toboolean()) {
            script.runtime.report(script, label, result.arg(2).tojstring())
            complete(false, result.subargs(2)!!)
            return null
        }
        if (thread.status != "suspended") {
            val values = result.subargs(2)!!
            complete(true, values)
            return values
        }
        val suspension = result.arg(2).touserdata() as? Suspension
        if (suspension == null) {
            script.runtime.report(script, label, "coroutine.yield cannot be used outside your own coroutines")
            complete(false, LuaValue.NONE!!)
            return null
        }
        schedule(suspension)
        return null
    }

    private fun schedule(suspension: Suspension) {
        onSuspend?.let {
            onSuspend = null
            it()
        }
        if (registration == null) registration = script.register { cancel() }
        val scheduler = script.runtime.host.scheduler
        when (suspension) {
            is Suspension.Sleep -> pending = scheduler.later(subject, suspension.ticks.coerceAtLeast(1)) {
                if (scheduler.alive(subject)) resume(LuaValue.NONE!!) else cancel()
            }
            is Suspension.Await -> scheduler.async {
                val outcome = runCatching { suspension.fetch() }
                pending = scheduler.later(subject, 1) {
                    if (!scheduler.alive(subject)) return@later cancel()
                    if (script.closed || cancelled) return@later
                    val values = script.enter {
                        outcome.fold(
                            { varargs(true, suspension.convert(it)) },
                            { varargs(false, lua(it.message ?: it.toString())) },
                        )
                    }
                    resume(values)
                }
            }
        }
    }

    private fun complete(ok: Boolean, result: Varargs) {
        if (finished) return
        finished = true
        val done = registration
        registration = null
        if (!cancelled) done?.remove()
        onDone?.invoke(ok, result)
    }

    companion object {
        /** Suspends the running coroutine and returns what it is resumed with. */
        suspend fun suspend(what: Suspension, function: String): Varargs {
            val execution = Running.get().execution
            val script = Script.current()
            if (execution == null || execution.script !== script || script.loading) {
                fail("'$function' cannot wait here")
            }
            if (script.globals.running !== execution.thread) {
                fail("'$function' cannot be called inside your own coroutine")
            }
            return script.globals.yieldSuspend(LuaValue.userdataOf(what))
        }

        suspend fun <T> await(function: String, fetch: () -> T, convert: (T) -> Any?): LuaValue {
            @Suppress("UNCHECKED_CAST")
            val result = suspend(Suspension.Await(fetch) { convert(it as T) }, function)
            if (!result.arg1().toboolean()) throw LuaError("$function: ${result.arg(2).tojstring()}")
            return result.arg(2)
        }
    }
}
