package net.blueva.lua.runtime

import net.blueva.luak.Budget
import net.blueva.luak.Globals
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.io.File
import java.util.concurrent.locks.ReentrantLock

class Meta(
    val api: Int = 1,
    val version: String = "",
    val description: String = "",
    val main: String = "main.lua",
    val depends: List<String> = emptyList(),
    val optional: List<String> = emptyList(),
)

/** One registration a script made, removed when the script unloads. */
class Registration internal constructor(
    private val script: Script,
    private var activate: (() -> Unit)?,
    private var dispose: (() -> Unit)?,
) {
    val active: Boolean get() = dispose != null

    /** `kind:detail`, for the registrations worth listing to a server owner. */
    var label: String? = null

    internal fun start() {
        val start = activate ?: return
        activate = null
        start()
    }

    fun remove() {
        val end = dispose ?: return
        dispose = null
        val pending = activate != null
        activate = null
        script.forget(this)
        if (!pending) end()
    }
}

/** A loose script or a project: an isolated Lua state and everything it registered. */
class Script(
    val runtime: Runtime,
    val name: String,
    val project: Boolean,
    /** The script file, or the project folder. */
    val source: File,
    val meta: Meta,
    val order: Int,
) {
    val dataFolder = File(runtime.host.dataFolder, name)
    lateinit var globals: Globals
    var exports: LuaTable? = null
    val modules = HashMap<String, LuaValue?>()
    var loading = true
        internal set
    var closed = false
        private set
    private var activated = false
    private val registrations = LinkedHashSet<Registration>()

    /** Named pieces other parts of the plugin hang on a script: its store, its commands. */
    val attachments = HashMap<String, Any>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> attachment(key: String, create: () -> T): T = attachments.getOrPut(key, create) as T

    /** Ties [dispose] to the script's life; [activate] waits until the load succeeds. */
    fun register(activate: () -> Unit = {}, dispose: () -> Unit): Registration {
        if (closed) net.blueva.lua.binding.fail("script '$name' is unloaded")
        val registration = Registration(this, activate, dispose)
        registrations.add(registration)
        if (activated) registration.start()
        return registration
    }

    internal fun forget(registration: Registration) {
        registrations.remove(registration)
    }

    fun activate() {
        activated = true
        for (registration in registrations.toList()) registration.start()
    }

    fun close() {
        if (closed) return
        closed = true
        for (registration in registrations.toList().asReversed()) {
            try {
                registration.remove()
            } catch (error: Exception) {
                runtime.report(this, "unload", error.message ?: error.toString())
            }
        }
        registrations.clear()
    }

    val registrationCount: Int get() = registrations.size

    fun labels(kind: String): List<String> =
        registrations.mapNotNull { it.label }.filter { it.startsWith("$kind:") }.map { it.substringAfter(':') }

    /** Runs [block] as this script; every entry into Lua goes through here. */
    fun <T> enter(block: () -> T): T {
        // Nested entries are the common case and only need the check, not another acquire.
        val held = runtime.lock.isHeldByCurrentThread
        if (!held) runtime.lock.lock()
        val running = Running.get()
        val previous = running.script
        running.script = this
        try {
            if (previous !== this) refill()
            return block()
        } finally {
            running.script = previous
            if (!held) runtime.lock.unlock()
        }
    }

    private fun refill() {
        val budget: Budget = globals.budget ?: return
        budget.refill()
        globals.startmemorycount()
    }

    companion object {
        fun current(): Script = Running.get().script ?: net.blueva.lua.binding.fail("no script is running")

        internal val lockFactory = { ReentrantLock() }
    }
}
