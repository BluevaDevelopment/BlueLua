package net.blueva.lua.runtime

import org.bukkit.Location
import org.bukkit.entity.Entity
import java.io.File
import java.util.logging.Logger

/** What a piece of script work belongs to, which decides the thread it runs on. */
sealed interface Subject {
    object Global : Subject
    class OfEntity(val entity: Entity) : Subject
    class OfLocation(val location: Location) : Subject
}

fun interface Cancellable {
    fun cancel()
}

interface TaskScheduler {
    fun later(subject: Subject, ticks: Long, run: () -> Unit): Cancellable
    fun async(run: () -> Unit)

    /** False when the subject is gone and its pending work should be dropped. */
    fun alive(subject: Subject): Boolean
}

class Limits(
    var instructions: Long = 10_000_000,
    var memory: Long = 128L * 1024 * 1024,
    var eventDepth: Int = 32,
    var tasks: Int = 10_000,
)

class Host(
    val folder: File,
    val logger: Logger,
    val scheduler: TaskScheduler,
    val limits: Limits = Limits(),
    var javaAccess: Boolean = false,
) {
    val scriptsFolder = File(folder, "scripts")
    val projectsFolder = File(folder, "projects")
    val dataFolder = File(folder, "data")
}
