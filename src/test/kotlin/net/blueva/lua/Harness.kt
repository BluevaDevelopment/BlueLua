package net.blueva.lua

import net.blueva.lua.api.EventsApi
import net.blueva.lua.api.JsonApi
import net.blueva.lua.api.LogApi
import net.blueva.lua.api.ProjectApi
import net.blueva.lua.api.StoreApi
import net.blueva.lua.api.SubjectResolver
import net.blueva.lua.api.TaskApi
import net.blueva.lua.api.TextApi
import net.blueva.lua.api.TimeApi
import net.blueva.lua.api.YamlApi
import net.blueva.lua.runtime.Cancellable
import net.blueva.lua.runtime.EventCatalog
import net.blueva.lua.runtime.Host
import net.blueva.lua.runtime.Limits
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Subject
import net.blueva.lua.runtime.TaskScheduler
import java.io.File
import java.nio.file.Files
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger

/** Runs delayed work only when the test advances time. */
class FakeScheduler : TaskScheduler {
    private class Job(val at: Long, val run: () -> Unit) {
        var cancelled = false
    }

    private val jobs = ArrayList<Job>()
    private var now = 0L

    override fun later(subject: Subject, ticks: Long, run: () -> Unit): Cancellable {
        val job = Job(now + ticks, run)
        jobs.add(job)
        return Cancellable { job.cancelled = true }
    }

    override fun async(run: () -> Unit) = run()

    override fun alive(subject: Subject): Boolean = true

    fun advance(ticks: Long) {
        repeat(ticks.toInt()) {
            now++
            val due = jobs.filter { it.at <= now }
            jobs.removeAll(due.toSet())
            due.filter { !it.cancelled }.forEach { it.run() }
        }
    }

    val pending: Int get() = jobs.count { !it.cancelled }
}

class Harness(limits: Limits = Limits()) {
    val folder: File = Files.createTempDirectory("bluelua").toFile()
    val scheduler = FakeScheduler()
    val output = ArrayList<String>()
    private val logger = Logger.getAnonymousLogger().apply {
        useParentHandlers = false
        addHandler(object : Handler() {
            override fun publish(record: LogRecord) {
                if (record.level == java.util.logging.Level.INFO) output.add(record.message)
            }

            override fun flush() {}
            override fun close() {}
        })
    }
    val runtime = Runtime(Host(folder, logger, scheduler, limits)).also { runtime ->
        runtime.modules.addAll(
            listOf(
                EventsApi(runtime, EventCatalog.Empty),
                ProjectApi(runtime),
                LogApi(runtime),
                TaskApi(runtime, SubjectResolver { null }),
                StoreApi(runtime),
                TextApi(),
                TimeApi(),
                JsonApi(),
                YamlApi(),
            ),
        )
    }

    fun script(name: String, code: String) {
        File(folder, "scripts").mkdirs()
        File(folder, "scripts/$name.lua").writeText(code)
    }

    fun project(name: String, yaml: String = "", vararg files: Pair<String, String>) {
        val root = File(folder, "projects/$name")
        root.mkdirs()
        File(root, "project.yml").writeText(yaml)
        for ((path, code) in files) File(root, path).apply { parentFile.mkdirs() }.writeText(code)
    }

    fun load() = runtime.loadAll()

    /** Lines printed by scripts, without their prefix. */
    fun prints(): List<String> = output.filter { it.startsWith("[") }.map { it.substringAfter("] ") }

    fun eval(code: String): String {
        var result = ""
        val outcome = runtime.evaluate(code, {}) { result = it }
        return if (outcome.ok) result else "ERROR " + outcome.message
    }
}
