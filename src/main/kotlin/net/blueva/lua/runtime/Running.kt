package net.blueva.lua.runtime

/** What this thread is running. One record per thread, so entering Lua writes fields instead of thread locals. */
internal class Running {
    var script: Script? = null
    var execution: Execution? = null

    companion object {
        private val perThread = ThreadLocal.withInitial { Running() }

        fun get(): Running = perThread.get()
    }
}
