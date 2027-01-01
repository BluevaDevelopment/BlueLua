package net.blueva.lua

import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.runtime.Outcome
import net.blueva.lua.runtime.Projects
import net.blueva.lua.runtime.Runtime as ScriptRuntime
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player
import java.io.File

/** `/bluelua`: managing scripts from the game or the console. */
class PluginCommand(private val app: BlueLua, private val runtime: ScriptRuntime) : TabExecutor {
    private class Sub(val usage: String, val description: String, val run: (CommandSender, List<String>) -> Unit)

    private val subs = linkedMapOf(
        "help" to Sub("help", Messages.helpDescription, ::help),
        "status" to Sub("status", Messages.statusDescription, ::status),
        "list" to Sub("list", Messages.listDescription, ::list),
        "info" to Sub("info <name>", Messages.infoDescription, ::info),
        "reload" to Sub("reload [name|all|settings]", Messages.reloadDescription, ::reload),
        "enable" to Sub("enable <name>", Messages.enableDescription, ::enable),
        "disable" to Sub("disable <name>", Messages.disableDescription, ::disable),
        "check" to Sub("check [name]", Messages.checkDescription, ::check),
        "run" to Sub("run <code>", Messages.runDescription, ::run),
        "new" to Sub("new <name> [script|project]", Messages.newDescription, ::create),
        "errors" to Sub("errors [name]", Messages.errorsDescription, ::errors),
        "profile" to Sub("profile [name]", Messages.profileDescription, ::profile),
        "watch" to Sub("watch <on|off>", Messages.watchDescription, ::watch),
    )

    private fun allowed(sender: CommandSender, sub: String) =
        sender.hasPermission("bluelua.command.$sub") || sender.hasPermission("bluelua.admin")

    private fun send(sender: CommandSender, text: String) = sender.sendMessage(Text.legacy(Messages.PREFIX + text))

    private fun line(sender: CommandSender, text: String) = sender.sendMessage(Text.legacy(text))

    private fun safe(text: String) = Text.escape(text)

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val name = args.getOrNull(0)?.lowercase() ?: "help"
        val sub = subs[name]
        when {
            sub == null -> send(sender, Messages.unknownSubcommand(label))
            !allowed(sender, name) -> send(sender, Messages.noPermission)
            else -> sub.run(sender, args.drop(1))
        }
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        val options = when (args.size) {
            1 -> subs.keys.filter { allowed(sender, it) }
            2 -> {
                val sub = args[0].lowercase()
                if (!allowed(sender, sub)) return emptyList()
                when (sub) {
                    "reload" -> runtime.names() + listOf("all", "settings")
                    "check" -> runtime.names() + "all"
                    "info", "errors", "profile", "disable" -> runtime.names()
                    "enable" -> runtime.disabled().toList()
                    "watch" -> listOf("on", "off")
                    else -> emptyList()
                }
            }
            3 -> if (args[0].equals("new", true)) listOf("script", "project") else emptyList()
            else -> emptyList()
        }
        return options.filter { it.startsWith(args.last(), ignoreCase = true) }
    }

    private fun help(sender: CommandSender, args: List<String>) {
        send(sender, Messages.commandList)
        subs.filterKeys { allowed(sender, it) }.values.forEach {
            line(sender, "<aqua>/bl ${safe(it.usage)}</aqua> <gray>${it.description}")
        }
    }

    private fun status(sender: CommandSender, args: List<String>) {
        send(sender, Messages.version(app.plugin.description.version, Projects.API_LEVEL))
        line(sender, Messages.counts(runtime.loaded().size, runtime.failures().size, runtime.disabled().size))
        line(sender, Messages.registrations(runtime.loaded().sumOf { it.registrationCount }))
        line(sender, Messages.scriptTime(millis(runtime.profiler.spent.get()), millis(app.nanosPerTick)))
        val jvm = Runtime.getRuntime()
        val used = (jvm.totalMemory() - jvm.freeMemory()) / 1_048_576
        line(sender, Messages.memory(used, jvm.maxMemory() / 1_048_576))
        line(sender, Messages.watching(app.watching))
    }

    private fun list(sender: CommandSender, args: List<String>) {
        if (runtime.names().isEmpty()) return send(sender, Messages.noScripts)
        send(sender, Messages.scriptList)
        for (name in runtime.names()) {
            val state = when {
                name in runtime.disabled() -> Messages.stateDisabled
                name in runtime.failures() -> Messages.stateFailed
                else -> Messages.stateLoaded
            }
            val kind = runtime.active(name)?.let { if (it.project) Messages.projectTag else "" } ?: ""
            line(sender, "<white>$name</white> $state$kind")
        }
    }

    private fun info(sender: CommandSender, args: List<String>) {
        val name = args.firstOrNull() ?: return usage(sender, "info")
        val script = runtime.active(name)
        val failure = runtime.failures()[name]
        if (script == null) {
            return when {
                name in runtime.disabled() -> send(sender, Messages.isDisabled(name))
                failure != null -> send(sender, Messages.failed(name, safe(failure)))
                else -> send(sender, Messages.unknownScript)
            }
        }
        send(sender, "<white>${script.name}</white> ${safe(script.meta.version)}")
        if (script.meta.description.isNotEmpty()) line(sender, "<gray>${safe(script.meta.description)}")
        line(sender, Messages.kind(script.project, script.meta.api))
        line(sender, Messages.usageOf(script.registrationCount, millis(runtime.profiler.total(name))))
        if (script.meta.depends.isNotEmpty()) line(sender, Messages.needs(script.meta.depends.joinToString()))
        for ((title, kind) in listOf(Messages.commandList to "command", "Events" to "event", "Tasks" to "task")) {
            val found = script.labels(kind).groupingBy { it }.eachCount()
            if (found.isEmpty()) continue
            val text = found.entries.joinToString { (label, count) -> if (count > 1) "$label x$count" else label }
            line(sender, Messages.entry(title, safe(text)))
        }
        val dependents = runtime.dependents(name)
        if (dependents.isNotEmpty()) line(sender, Messages.usedBy(dependents.joinToString()))
        if (failure != null) line(sender, Messages.lastReload(safe(failure)))
    }

    private fun usage(sender: CommandSender, sub: String) = send(sender, Messages.usage(safe("bl " + subs[sub]!!.usage)))

    private fun report(sender: CommandSender, outcome: Outcome, success: String) {
        if (outcome.ok) {
            send(sender, "<green>$success" + if (outcome.message.isNotEmpty()) " <gray>(${safe(outcome.message)})" else "")
        } else {
            send(sender, "<red>${safe(outcome.message)}")
        }
    }

    private fun reload(sender: CommandSender, args: List<String>) {
        when (val target = args.firstOrNull() ?: "all") {
            "settings" -> {
                app.loadSettings()
                send(sender, Messages.configReloaded)
            }
            "all" -> {
                val start = System.nanoTime()
                runtime.loadAll()
                val failed = runtime.failures()
                send(sender, Messages.reloadedAll(runtime.loaded().size, millis(System.nanoTime() - start)))
                failed.forEach { (name, reason) -> line(sender, "<red>$name: ${safe(reason)}") }
            }
            else -> report(sender, runtime.reload(target), Messages.reloaded(target))
        }
    }

    private fun enable(sender: CommandSender, args: List<String>) {
        val name = args.firstOrNull() ?: return usage(sender, "enable")
        report(sender, runtime.enable(name), Messages.enabled(safe(name)))
    }

    private fun disable(sender: CommandSender, args: List<String>) {
        val name = args.firstOrNull() ?: return usage(sender, "disable")
        val dependents = runtime.dependents(name)
        report(sender, runtime.disable(name), Messages.disabled(safe(name)))
        if (dependents.isNotEmpty()) line(sender, Messages.stillDepending(dependents.joinToString()))
    }

    private fun check(sender: CommandSender, args: List<String>) {
        val only = args.firstOrNull()?.takeUnless { it == "all" }
        val problems = runtime.check(only)
        val warnings = runtime.warnings(only)
        if (problems.isEmpty()) send(sender, Messages.noProblems) else send(sender, Messages.problemsFound)
        problems.forEach { (name, reason) -> line(sender, "<white>$name</white> <red>${safe(reason)}") }
        if (warnings.isEmpty()) return
        send(sender, Messages.warningsFound)
        for ((name, list) in warnings) list.forEach { line(sender, "<white>$name</white> <yellow>${safe(it)}") }
    }

    private fun run(sender: CommandSender, args: List<String>) {
        if (args.isEmpty()) return usage(sender, "run")
        val outcome = runtime.evaluate(
            args.joinToString(" "),
            { globals -> if (sender is Player) globals.set("player", Players.wrap(sender)) },
            { send(sender, "<gray>${safe(it)}") },
        )
        if (!outcome.ok) send(sender, "<red>${safe(outcome.message)}")
    }

    private fun create(sender: CommandSender, args: List<String>) {
        val name = args.firstOrNull() ?: return usage(sender, "new")
        if (!Projects.validName(name)) return send(sender, Messages.badName)
        val project = when (args.getOrNull(1)?.lowercase()) {
            null, "script" -> false
            "project" -> true
            else -> return usage(sender, "new")
        }
        val script = File(runtime.host.scriptsFolder, "$name.lua")
        val folder = File(runtime.host.projectsFolder, name)
        if (script.exists() || folder.exists()) return send(sender, Messages.nameTaken)
        val template = "command(\"$name\", function(ctx)\n    ctx:reply(\"<green>Hello from $name!\")\nend)\n"
        if (project) {
            folder.mkdirs()
            File(folder, "project.yml").writeText("api: ${Projects.API_LEVEL}\nversion: \"1.0\"\ndescription: \"\"\nmain: main.lua\n")
            File(folder, "main.lua").writeText(template)
        } else {
            script.parentFile.mkdirs()
            script.writeText("--! api ${Projects.API_LEVEL}\n$template")
        }
        report(sender, runtime.reload(name), Messages.created(name))
    }

    private fun errors(sender: CommandSender, args: List<String>) {
        val errors = runtime.errors.recent(args.firstOrNull()).take(10)
        if (errors.isEmpty()) return send(sender, Messages.noErrors)
        send(sender, Messages.recentErrors)
        for (error in errors) {
            val count = if (error.count > 1) " <dark_gray>x${error.count}" else ""
            line(sender, "<white>${error.script}</white> <gray>${safe(error.context)}</gray>$count")
            line(sender, "  <red>${safe(error.message)}")
        }
    }

    private fun profile(sender: CommandSender, args: List<String>) {
        val top = runtime.profiler.top(args.firstOrNull(), 10)
        if (top.isEmpty()) return send(sender, Messages.nothingMeasured)
        send(sender, Messages.profileTitle)
        for ((key, timing) in top) {
            line(
                sender,
                "<white>${key.first}</white> <gray>${safe(key.second)}</gray> <aqua>${millis(timing.total)}</aqua> " +
                    "<dark_gray>${timing.calls} calls, max ${millis(timing.max)}",
            )
        }
    }

    private fun watch(sender: CommandSender, args: List<String>) {
        when (args.firstOrNull()?.lowercase()) {
            "on" -> app.watch(true)
            "off" -> app.watch(false)
            else -> return usage(sender, "watch")
        }
        send(sender, Messages.watchingNow(app.watching))
    }

    private fun millis(nanos: Long): String = "%.2f ms".format(java.util.Locale.ROOT, nanos / 1_000_000.0)
}
