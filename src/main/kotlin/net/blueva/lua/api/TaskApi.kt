package net.blueva.lua.api

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.varargs
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Cancellable
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Registration
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Subject
import net.blueva.lua.runtime.Suspension
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaUserdata
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** Turns a script value (entity, location, block) into the thread it belongs to. */
fun interface SubjectResolver {
    fun subject(value: LuaValue): Subject?
}

class ScriptTask(val script: Script) {
    lateinit var registration: Registration
    var pending: Cancellable? = null
    var running: Execution? = null
    var runs = 0
    var failures = 0
}

class TaskApi(private val runtime: Runtime, private val resolver: SubjectResolver) : ApiModule {
    private val counts = HashMap<Script, Int>()

    private val taskType = LuaType<ScriptTask>("Task").apply {
        method("cancel", "()") { task, _ -> task.registration.remove() }
        field("active", "boolean") { it.registration.active }
        field("runs", "integer") { it.runs }
    }

    private val tasks = Namespace("task").apply {
        function("next_tick", "(fn: function, ...: any): Task") { once(1, Subject.Global, it, 1) }
        function("after", "(delay: duration, fn: function, ...: any): Task") {
            once(Durations.ticks(it.duration(1)), Subject.Global, it, 2)
        }
        function("every", "(interval: duration, options?: table, fn: function): Task") { every(it) }
        function("cron", "(expression: string, fn: function): Task") { cron(it) }
        function("sync", "(subject?: Entity|Location|Block, fn: function, ...: any): Task") { sync(it) }
        function("spawn", "(fn: function, ...: any): Task") { spawn(it) }
    }

    init {
        Global.suspending("wait", "(duration: duration)") { args ->
            val ticks = Durations.ticks(args.duration(1)).coerceAtLeast(1)
            Execution.suspend(Suspension.Sleep(ticks), "wait")
            Unit
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("task", tasks.table())
    }

    private fun create(kind: String, start: (ScriptTask) -> Unit): ScriptTask {
        val script = Script.current()
        val count = counts.getOrDefault(script, 0)
        if (count >= runtime.host.limits.tasks) fail("too many pending tasks (limit ${runtime.host.limits.tasks})")
        counts[script] = count + 1
        val task = ScriptTask(script)
        task.registration = script.register(
            { start(task) },
            {
                task.pending?.cancel()
                task.running?.cancel()
                val left = counts.getOrDefault(script, 1) - 1
                if (left <= 0) counts.remove(script) else counts[script] = left
            },
        )
        task.registration.label = "task:$kind"
        return task
    }

    private fun run(task: ScriptTask, function: LuaFunction, subject: Subject, args: Varargs, repeating: Boolean) {
        val execution = Execution(task.script, function, subject, "task")
        task.running = execution
        execution.onDone = { ok, _ ->
            task.running = null
            task.failures = if (ok) 0 else task.failures + 1
            if (!repeating) {
                task.registration.remove()
            } else if (task.failures >= 10) {
                runtime.report(task.script, "task", "cancelled after failing 10 times in a row")
                task.registration.remove()
            }
        }
        task.runs++
        execution.start(args)
    }

    private fun once(ticks: Long, subject: Subject, args: Args, functionIndex: Int): LuaValue {
        val function = args.function(functionIndex)
        val rest = args.rest(functionIndex + 1)
        val task = create("after") { task ->
            val scheduler = runtime.host.scheduler
            task.pending = scheduler.later(subject, ticks.coerceAtLeast(1)) {
                if (scheduler.alive(subject)) run(task, function, subject, rest, false) else task.registration.remove()
            }
        }
        return taskType.wrap(task)
    }

    private fun every(args: Args): LuaValue {
        val interval = Durations.ticks(args.duration(1)).coerceAtLeast(1)
        val table = if (args.value(2) is net.blueva.luak.LuaTable) args.table(2) else null
        val function = args.function(if (table != null) 3 else 2)
        val options = Options(table, "task.every", setOf("delay", "times"))
        val delay = if (options.has("delay")) Durations.ticks(options.duration("delay", 0.0)) else interval
        val times = options.int("times", 0)
        val task = create("every ${Durations.format(interval / 20.0)}") { task -> repeat(task, delay.coerceAtLeast(1), interval, times, function, taskType.wrap(task)) }
        return taskType.wrap(task)
    }

    private fun repeat(task: ScriptTask, delay: Long, interval: Long, times: Int, fn: LuaFunction, self: LuaValue) {
        task.pending = runtime.host.scheduler.later(Subject.Global, delay) {
            if (!task.registration.active) return@later
            // A run that is still waiting makes this one be skipped.
            val busy = task.running != null
            val last = times > 0 && task.runs + (if (busy) 0 else 1) >= times
            if (!last) repeat(task, interval, interval, times, fn, self)
            if (!busy) run(task, fn, Subject.Global, self, !last)
        }
    }

    private fun cron(args: Args): LuaValue {
        val schedule = Cron.parse(args.string(1)) ?: args.invalid(1, "not a five field cron expression")
        val function = args.function(2)
        val task = create("cron ${args.string(1)}") { task -> next(task, schedule, function, ZonedDateTime.now()) }
        return taskType.wrap(task)
    }

    private fun next(task: ScriptTask, cron: Cron, function: LuaFunction, after: ZonedDateTime) {
        val time = cron.next(after) ?: return
        val millis = ChronoUnit.MILLIS.between(ZonedDateTime.now(), time).coerceAtLeast(0)
        task.pending = runtime.host.scheduler.later(Subject.Global, (millis / 50 + 1)) {
            if (!task.registration.active) return@later
            next(task, cron, function, time)
            if (task.running == null) run(task, function, Subject.Global, varargs(), true)
        }
    }

    private fun sync(args: Args): LuaValue {
        val first = args.value(1)
        if (first is LuaFunction) return once(1, Subject.Global, args, 1)
        val subject = (first as? LuaUserdata)?.let { resolver.subject(it) } ?: args.bad(1, "Entity, Location or Block")
        return once(1, subject, args, 2)
    }

    private fun spawn(args: Args): LuaValue {
        val function = args.function(1)
        val rest = args.rest(2)
        val script = Script.current()
        if (script.loading) fail("task.spawn cannot run while loading, use task.next_tick")
        val task = create("spawn") { }
        run(task, function, Subject.Global, rest, false)
        return taskType.wrap(task)
    }
}
