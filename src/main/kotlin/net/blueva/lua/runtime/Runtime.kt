package net.blueva.lua.runtime

import net.blueva.lua.Messages
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.binding.varargs
import net.blueva.luak.Globals
import net.blueva.luak.LuaError
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.io.File
import java.util.concurrent.locks.ReentrantLock

/** Adds API entries to the globals of a new script. */
fun interface ApiModule {
    fun install(script: Script, globals: Globals)
}

class Outcome(val ok: Boolean, val message: String = "")

class Runtime(val host: Host) {
    /** One lock for every state: scripts call each other, and finer locks could deadlock. */
    val lock = ReentrantLock()
    val errors = ErrorLog()
    val profiler = Profiler()
    val events = EventBus(this)
    val stores = Stores(host.dataFolder)
    val modules = ArrayList<ApiModule>()

    private val scripts = LinkedHashMap<String, Script>()
    private val failures = sortedMapOf<String, String>()
    private val disabledFile = File(host.folder, "disabled.txt")
    private val disabled = sortedSetOf<String>()
    private val order = HashMap<String, Int>()
    var serverReady = false
        private set

    /** Called after a script closes, to refresh anything derived from registrations. */
    var changed: () -> Unit = {}

    init {
        if (disabledFile.isFile) disabled.addAll(disabledFile.readLines().filter { it.isNotBlank() })
    }

    fun active(name: String): Script? = scripts[name]
    fun loaded(): List<Script> = scripts.values.toList()
    fun failures(): Map<String, String> = failures.toMap()
    fun disabled(): Set<String> = disabled.toSet()

    fun names(): List<String> = (scripts.keys + failures.keys + disabled).distinct().sorted()

    fun report(script: Script?, context: String, message: String) = report(script?.name ?: "-", context, message)

    fun report(script: String, context: String, message: String) {
        if (errors.add(script, context, message)) host.logger.warning("[$script] $context: $message")
    }

    private fun <T> locked(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }

    fun loadAll() = locked {
        val (units, broken) = discover()
        val (ordered, cycles) = Projects.order(units)
        // Deleted since the last load. A broken one is not: it keeps its running version.
        for (name in scripts.keys.toList().asReversed()) if (name !in units && name !in broken) unload(name, "reload")
        order.clear()
        ordered.forEachIndexed { index, unit -> order[unit.name] = index }
        failures.clear()
        for ((name, reason) in broken + cycles) fail(name, reason)
        for (unit in ordered) if (unit.name !in disabled) load(unit, "reload")
        changed()
    }

    private fun discover() = Projects.discover(host.scriptsFolder, host.projectsFolder)

    private fun fail(name: String, reason: String) {
        failures[name] = reason
        errors.clear(name)
        report(name, "load", reason)
    }

    fun unloadAll(reason: String) = locked {
        for (script in scripts.values.toList().asReversed()) unload(script.name, reason)
        stores.flush { name, error -> report(name, "store", error.message ?: error.toString()) }
    }

    fun ready() = locked {
        serverReady = true
        for (script in scripts.values.toList()) internal(script, "server.ready")
    }

    /** Loads or reloads one script. A failed reload keeps the running version. */
    fun reload(name: String): Outcome = locked {
        val (units, broken) = discover()
        broken[name]?.let {
            fail(name, it)
            return@locked Outcome(false, it)
        }
        val unit = units[name]
        if (unit == null) {
            if (name !in scripts && name !in failures) return@locked Outcome(false, Messages.noScript(name))
            unload(name, "reload")
            failures.remove(name)
            changed()
            return@locked Outcome(true, Messages.removed)
        }
        if (name in disabled) return@locked Outcome(false, Messages.scriptDisabled(name))
        Projects.order(units).second[name]?.let {
            fail(name, it)
            return@locked Outcome(false, it)
        }
        order.putIfAbsent(name, order.size)
        val outcome = load(unit, "reload")
        changed()
        outcome
    }

    private fun load(unit: Unit_, reason: String): Outcome {
        val missing = unit.meta.depends.firstOrNull { it !in scripts }
        if (missing != null) {
            val message = "needs '$missing', which is not loaded"
            fail(unit.name, message)
            return Outcome(false, message)
        }
        val script = Script(this, unit.name, unit.project, unit.source, unit.meta, order[unit.name] ?: order.size)
        val previous = scripts[unit.name]
        errors.clear(unit.name)
        try {
            prepare(script, unit)
        } catch (error: Exception) {
            script.close()
            val message = error.message ?: error.toString()
            failures[unit.name] = message
            report(unit.name, "load", message)
            return Outcome(false, if (previous != null) Messages.keptPrevious(message) else message)
        }
        if (previous != null) unload(unit.name, reason)
        failures.remove(unit.name)
        scripts[unit.name] = script
        script.loading = false
        script.activate()
        internal(script, "script.load")
        if (serverReady) internal(script, "server.ready")
        return Outcome(true)
    }

    private fun prepare(script: Script, unit: Unit_) {
        val globals = Sandbox.create(host.limits, host.javaAccess)
        script.globals = globals
        compile(globals, unit)
        for (module in modules) module.install(script, globals)
        for (global in Global.all.values) globals.set(global.name, global.function)
        val main = if (unit.project) File(unit.source, unit.meta.main) else unit.source
        if (!main.isFile) throw LoadError("${main.name} does not exist")
        script.enter {
            chunk(script, main).call()
        }
    }

    private fun compile(globals: Globals, unit: Unit_) {
        for (file in Projects.luaFiles(unit)) {
            globals.compile(file.readText(), "@" + chunkName(file))
        }
    }

    private fun chunkName(file: File): String = file.relativeTo(host.folder).invariantSeparatorsPath

    fun chunk(script: Script, file: File): LuaValue =
        script.globals.load(file.readText(), "@" + chunkName(file))!!

    /** Compiles without running. Returns one message per broken file. */
    fun check(name: String?): Map<String, String> = locked {
        val (units, broken) = discover()
        val result = sortedMapOf<String, String>()
        val globals = Sandbox.create(host.limits, false)
        for ((unitName, unit) in units) {
            if (name != null && unitName != name) continue
            try {
                compile(globals, unit)
            } catch (error: Exception) {
                result[unitName] = error.message ?: error.toString()
            }
        }
        for ((unitName, reason) in broken) if (name == null || unitName == name) result[unitName] = reason
        if (name != null && name !in units && name !in broken) result[name] = Messages.noScript(name)
        result
    }

    /** Likely mistakes in files that compile, by script. */
    fun warnings(name: String?): Map<String, List<String>> = locked {
        val known = globalNames()
        val globals = Sandbox.create(host.limits, false)
        val result = sortedMapOf<String, List<String>>()
        for ((unitName, unit) in discover().first) {
            if (name != null && unitName != name) continue
            val lint = Lint(known, unit.meta)
            val readable = runCatching {
                for (file in Projects.luaFiles(unit)) lint.add(chunkName(file), globals.compile(file.readText(), "@" + chunkName(file)))
            }.isSuccess
            if (readable) lint.warnings().takeIf { it.isNotEmpty() }?.let { result[unitName] = it }
        }
        result
    }

    private fun globalNames(): Set<String> {
        val script = Script(this, "check", false, host.folder, Meta(), Int.MAX_VALUE)
        val globals = Sandbox.create(host.limits, host.javaAccess)
        script.globals = globals
        for (module in modules) module.install(script, globals)
        script.close()
        return globals.entries().map { it.first.tojstring() }.toSet() + Global.all.keys
    }

    fun unload(name: String, reason: String) = locked {
        val script = scripts[name] ?: return@locked
        internal(script, "script.unload", mapOf("reason" to reason))
        scripts.remove(name)
        script.close()
        stores.of(name).runCatching { flush() }.onFailure { report(name, "store", it.message ?: it.toString()) }
        profiler.clear(name)
    }

    fun disable(name: String): Outcome = locked {
        if (name !in names() && name !in discover().first) return@locked Outcome(false, Messages.noScript(name))
        if (!disabled.add(name)) return@locked Outcome(false, Messages.alreadyDisabled(name))
        saveDisabled()
        unload(name, "disable")
        failures.remove(name)
        changed()
        Outcome(true)
    }

    fun enable(name: String): Outcome = locked {
        if (!disabled.remove(name)) return@locked Outcome(false, Messages.notDisabled(name))
        saveDisabled()
        reload(name)
    }

    private fun saveDisabled() {
        host.folder.mkdirs()
        disabledFile.writeText(disabled.joinToString("\n"))
    }

    fun dependents(name: String): List<String> =
        scripts.values.filter { name in it.meta.depends || name in it.meta.optional }.map { it.name }

    private fun internal(script: Script, name: String, values: Map<String, Any?> = emptyMap()) {
        val spec = EventSpec(name, false, values.mapValues { entry -> EventField("any", { entry.value }) })
        events.dispatch(spec, Unit, only = script) { Subject.Global }
    }

    /** Runs code in a throwaway state, for the run command. */
    fun evaluate(code: String, extra: (Globals) -> Unit, output: (String) -> Unit): Outcome = locked {
        val script = Script(this, "run", false, host.folder, Meta(), Int.MAX_VALUE)
        try {
            val globals = Sandbox.create(host.limits, host.javaAccess)
            script.globals = globals
            for (module in modules) module.install(script, globals)
            for (global in Global.all.values) globals.set(global.name, global.function)
            extra(globals)
            script.loading = false
            script.activate()
            val function = script.enter {
                runCatching { globals.load("return $code", "=run")!! }.getOrElse { globals.load(code, "=run")!! }
            }
            val execution = Execution(script, function, Subject.Global, "run")
            var failure: String? = null
            execution.onDone = { ok, result ->
                if (ok) {
                    if (result.narg() > 0) {
                        output((1..result.narg()).joinToString(", ") { result.arg(it).tojstring() })
                    }
                } else {
                    failure = result.arg1().tojstring()
                }
                // A run that waited has to release what it registered once it ends.
                script.close()
            }
            execution.start(varargs())
            Outcome(failure == null, failure ?: "")
        } catch (error: Exception) {
            script.close()
            Outcome(false, error.message ?: error.toString())
        }
    }
}
