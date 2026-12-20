package net.blueva.lua.command

import net.blueva.lua.Messages
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.listTable
import net.blueva.lua.binding.lua
import net.blueva.lua.binding.varargs
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Subject
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import net.md_5.bungee.chat.ComponentSerializer
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class Context(val sender: CommandSender, val label: String, val args: LuaTable, private val usageLine: () -> String) {
    val usage: String by lazy(LazyThreadSafetyMode.NONE, usageLine)
    var failed = false
}

private class ScriptCommand(val script: Script, val spec: CommandSpec, val command: Command)

private fun reply(sender: CommandSender, text: String) {
    if (sender is Player) sender.spigot().sendMessage(*ComponentSerializer.parse(Text.json(text)))
    else sender.sendMessage(Text.legacy(text))
}

class CommandsApi(private val runtime: Runtime, private val registry: CommandRegistry) : ApiModule {
    private val commands = HashMap<String, Script>()
    private val cooldowns = HashMap<String, Long>()
    private val reserved = setOf("bluelua", "bl", "lua")

    private val consoleType = LuaType<CommandSender>("Console").apply {
        field("name", "string") { it.name }
        method("send", "(text: string)") { sender, a -> reply(sender, a.string(1)) }
        method("has_permission", "(node: string): boolean") { sender, a -> sender.hasPermission(a.string(1)) }
    }

    private val contextType = LuaType<Context>("Context").apply {
        field("sender", "Player|Console") { sender(it.sender) }
        field("player", "Player?") { (it.sender as? Player)?.let(Players::wrap) }
        field("args", "table") { it.args }
        field("label", "string") { it.label }
        method("reply", "(text: string)") { context, a -> reply(context.sender, a.string(1)) }
        method("usage", "()") { context, _ -> reply(context.sender, Messages.usage(Text.escape(context.usage))) }
        method("fail", "(text?: string)") { context, a ->
            context.failed = true
            a.optString(1)?.let { reply(context.sender, it) }
        }
    }

    private val commandType = LuaType<net.blueva.lua.runtime.Registration>("Command").apply {
        method("remove", "()") { registration, _ -> registration.remove() }
    }

    init {
        Global.add("command", "(name: string, spec?: table, handler?: function(ctx: Context)): Command") { define(it) }
    }

    override fun install(script: Script, globals: Globals) {}

    private fun sender(sender: CommandSender): LuaValue =
        if (sender is Player) Players.wrap(sender) else consoleType.wrap(sender)

    private fun define(args: Args): Any {
        val script = Script.current()
        val name = args.string(1).lowercase()
        if (!name.matches(Regex("[^\\s:/]{1,48}"))) args.invalid(1, "invalid command name")
        val table = if (args.value(2) is LuaTable) args.table(2) else null
        val handler = if (table != null) args.optFunction(3) else args.function(2)
        val spec = CommandSpec.parse(name, table, handler)
        val names = listOf(name) + spec.aliases
        names.firstOrNull { it in reserved }?.let { fail("'$it' is reserved") }
        for (used in names) {
            val owner = commands[used]
            // The running version of this same script is allowed to be replaced.
            if (owner != null && owner !== script && (owner.name != script.name || !script.loading)) {
                fail("command '$used' is already declared by '${owner.name}'")
            }
        }
        val command = object : Command(name, spec.description, "/" + spec.usageLine(name), spec.aliases) {
            override fun execute(sender: CommandSender, label: String, words: Array<out String>): Boolean {
                dispatch(script, spec, sender, label, words.toList())
                return true
            }

            override fun tabComplete(sender: CommandSender, alias: String, words: Array<out String>): List<String> =
                complete(script, spec, sender, alias, words.toList())
        }
        spec.permission?.let { command.permission = it }
        command.permissionMessage = Text.legacy(spec.permissionMessage ?: Messages.noPermission)

        val registration = script.register(
            {
                names.forEach { commands[it] = script }
                if (!registry.register(command, spec.override)) {
                    runtime.host.logger.warning(Messages.commandTaken(script.name, name))
                }
            },
            {
                names.forEach { commands.remove(it, script) }
                registry.unregister(command)
            },
        )
        registration.label = "command:/$name"
        return commandType.wrap(registration)
    }

    private fun allowed(spec: CommandSpec, sender: CommandSender): Boolean =
        spec.permission == null || sender.hasPermission(spec.permission)

    private fun dispatch(script: Script, root: CommandSpec, sender: CommandSender, label: String, words: List<String>) {
        if (script.closed) return
        var spec = root
        var path = label
        var index = 0
        while (index < words.size) {
            val child = spec.sub[words[index].lowercase()] ?: break
            spec = child
            path += " " + words[index].lowercase()
            index++
        }
        if (!allowed(spec, sender)) return reply(sender, spec.permissionMessage ?: Messages.noPermission)
        if (spec.playersOnly && sender !is Player) return reply(sender, Messages.playersOnly)
        val run = spec.run ?: return wrongUsage(sender, spec, path)

        // Most commands have no cooldown, so the key is only built for those that do.
        val cooldownKey = if (spec.cooldown > 0) "${script.name}:${spec.path}:${(sender as? Player)?.uniqueId ?: sender.name}" else null
        if (cooldownKey != null) {
            val now = System.currentTimeMillis()
            val until = cooldowns[cooldownKey] ?: 0
            if (until > now) {
                val message = spec.cooldownMessage ?: Messages.cooldown
                return reply(sender, message.replace("{remaining}", Durations.format((until - now) / 1000.0)))
            }
        }

        // One entry for reading the arguments and running: the gate is re-entrant but not free.
        script.enter { run(script, spec, sender, label, path, words.drop(index), run, cooldownKey) }
    }

    private fun wrongUsage(sender: CommandSender, spec: CommandSpec, path: String) =
        reply(sender, Messages.usage(Text.escape(spec.usageLine(path))))

    private fun run(
        script: Script,
        spec: CommandSpec,
        sender: CommandSender,
        label: String,
        path: String,
        words: List<String>,
        handler: LuaFunction,
        cooldownKey: String?,
    ) {
        val values = try {
            read(spec, words, sender)
        } catch (error: BadArgument) {
            return reply(sender, Messages.badArgument(error.argument, Text.escape(error.reason)))
        } ?: return wrongUsage(sender, spec, path)

        val context = Context(sender, label, values) { spec.usageLine(path) }
        val subject = (sender as? Player)?.let { Subject.OfEntity(it) } ?: Subject.Global
        val execution = Execution(script, handler, subject, spec.label)
        // Held while the handler runs, so a slow one cannot be started twice.
        fun hold() {
            if (cooldownKey != null) cooldowns[cooldownKey] = System.currentTimeMillis() + (spec.cooldown * 1000).toLong()
        }
        hold()
        execution.onDone = { ok, result ->
            val rejected = ok && result.narg() > 0 && result.arg1().type() == LuaValue.TBOOLEAN && !result.arg1().toboolean()
            if (rejected) wrongUsage(sender, spec, path)
            if (!ok) reply(sender, Messages.commandError)
            if (!ok || rejected || context.failed) cooldownKey?.let { cooldowns.remove(it) } else hold()
        }
        execution.start(contextType.wrap(context))
    }

    /** Null when the words do not fit the declared arguments. */
    private fun read(spec: CommandSpec, raw: List<String>, sender: CommandSender): LuaTable? {
        val declared = spec.args ?: return listTable(raw.filter { it.isNotEmpty() })
        val words = Arguments.split(raw)
        val values = LuaTable()
        var index = 0
        for (argument in declared) {
            if (index >= words.size) {
                if (!argument.optional) return null
                values.set(argument.name, argument.default)
                continue
            }
            val (value, next) = Arguments.parse(argument, words, raw, index, sender)
            values.set(argument.name, value)
            index = next
        }
        return if (index < words.size) null else values
    }

    private fun complete(
        script: Script,
        root: CommandSpec,
        sender: CommandSender,
        label: String,
        words: List<String>,
    ): List<String> {
        if (script.closed || words.isEmpty()) return emptyList()
        var spec = root
        var index = 0
        while (index < words.size - 1) {
            val child = spec.sub[words[index].lowercase()] ?: break
            spec = child
            index++
        }
        if (!allowed(spec, sender)) return emptyList()
        val typed = words.last()
        val position = words.size - 1 - index
        val options = ArrayList<String>()
        if (position == 0) options.addAll(spec.sub.filterValues { allowed(it, sender) }.keys)
        val declared = spec.args.orEmpty()
        val argument = declared.getOrNull(position) ?: declared.lastOrNull()?.takeIf { it.type == "text" }
        if (argument != null) {
            val suggest = argument.suggest
            if (suggest == null) {
                options.addAll(Arguments.complete(argument))
            } else {
                options.addAll(suggestions(script, spec, sender, label, words.subList(index, words.size - 1), argument))
            }
        }
        return options.filter { it.startsWith(typed, ignoreCase = true) }.sorted().take(200)
    }

    private fun suggestions(
        script: Script,
        spec: CommandSpec,
        sender: CommandSender,
        label: String,
        words: List<String>,
        argument: Argument,
    ): List<String> = try {
        script.enter {
            val values = LuaTable()
            spec.args.orEmpty().zip(words).forEach { values.set(it.first.name, lua(it.second)) }
            val context = contextType.wrap(Context(sender, label, values) { spec.usageLine(label) })
            val result = argument.suggest!!.call(context)!!
            if (result is LuaTable) (1..result.rawlen()).map { result.get(it)!!.tojstring() } else emptyList()
        }
    } catch (error: Exception) {
        runtime.report(script, "suggest /${spec.path}", error.message ?: error.toString())
        emptyList()
    }
}
