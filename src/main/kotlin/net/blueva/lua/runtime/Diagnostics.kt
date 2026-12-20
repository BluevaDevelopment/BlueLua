package net.blueva.lua.runtime

import java.util.concurrent.ConcurrentHashMap

class ScriptError(val time: Long, val script: String, val context: String, val message: String) {
    var count = 1
}

class ErrorLog(private val capacity: Int = 100) {
    private val errors = ArrayDeque<ScriptError>()

    /** Returns true the first time an error is seen, so repeats do not flood the console. */
    @Synchronized
    fun add(script: String, context: String, message: String): Boolean {
        val existing = errors.firstOrNull { it.script == script && it.message == message }
        if (existing != null) {
            existing.count++
            return existing.count % 1000 == 0
        }
        errors.addFirst(ScriptError(System.currentTimeMillis(), script, context, message))
        while (errors.size > capacity) errors.removeLast()
        return true
    }

    @Synchronized
    fun recent(script: String? = null): List<ScriptError> = errors.filter { script == null || it.script == script }

    @Synchronized
    fun clear(script: String) {
        errors.removeAll { it.script == script }
    }
}

class Timing {
    var calls = 0L
    var total = 0L
    var max = 0L
}

class Profiler {
    private val timings = ConcurrentHashMap<Pair<String, String>, Timing>()

    /** Only grows, unlike the per script totals that go away on unload. */
    val spent = java.util.concurrent.atomic.AtomicLong()

    fun record(script: String, label: String, nanos: Long) {
        spent.addAndGet(nanos)
        val timing = timings.getOrPut(script to label) { Timing() }
        timing.calls++
        timing.total += nanos
        if (nanos > timing.max) timing.max = nanos
    }

    fun top(script: String?, limit: Int): List<Pair<Pair<String, String>, Timing>> = timings.entries
        .filter { script == null || it.key.first == script }
        .sortedByDescending { it.value.total }
        .take(limit)
        .map { it.key to it.value }

    fun total(script: String? = null): Long =
        timings.entries.filter { script == null || it.key.first == script }.sumOf { it.value.total }

    fun clear(script: String) {
        timings.keys.removeIf { it.first == script }
    }
}
