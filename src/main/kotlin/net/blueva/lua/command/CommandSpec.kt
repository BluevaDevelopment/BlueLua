package net.blueva.lua.command

import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.list
import net.blueva.lua.binding.strings
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue

class CommandSpec(
    val path: String,
    val description: String,
    val usage: String?,
    val aliases: List<String>,
    val permission: String?,
    val permissionMessage: String?,
    val playersOnly: Boolean,
    val cooldown: Double,
    val cooldownMessage: String?,
    val args: List<Argument>?,
    val sub: Map<String, CommandSpec>,
    val run: LuaFunction?,
    val override: Boolean,
) {
    /** How the profiler and errors name this command. */
    val label: String = "command /$path"

    fun usageLine(label: String): String {
        usage?.let { return it.removePrefix("/") }
        val words = StringBuilder(label)
        if (sub.isNotEmpty() && args == null) words.append(" <").append(sub.keys.joinToString("|")).append(">")
        args.orEmpty().forEach {
            val name = if (it.choices.isEmpty()) it.name else it.choices.joinToString("|")
            words.append(if (it.optional) " [$name]" else " <$name>")
        }
        return words.toString()
    }

    companion object {
        private val keys = setOf(
            "description", "usage", "aliases", "permission", "permission_message", "players_only", "cooldown",
            "cooldown_message", "args", "sub", "run", "override",
        )

        fun parse(path: String, table: LuaTable?, handler: LuaFunction?, parent: CommandSpec? = null): CommandSpec {
            val options = Options(table, "command '$path'", keys)
            val args = options.table("args")?.list()?.mapIndexed { index, value -> argument(path, index, value) }
            args?.let { validate(path, it) }
            val run = handler ?: options.function("run")
            val spec = CommandSpec(
                path,
                options.string("description", "")!!,
                options.string("usage"),
                options.strings("aliases").orEmpty().map { it.lowercase() },
                options.string("permission") ?: parent?.permission,
                options.string("permission_message") ?: parent?.permissionMessage,
                options.boolean("players_only", parent?.playersOnly ?: false),
                options.duration("cooldown", 0.0),
                options.string("cooldown_message"),
                args,
                emptyMap(),
                run,
                options.boolean("override", false),
            )
            val children = options.table("sub")?.entries()?.associate { (key, value) ->
                val name = key.tojstring().lowercase()
                val child = value as? LuaTable ?: fail("sub command '$name' of '$path' must be a table")
                name to parse("$path $name", child, null, spec)
            }.orEmpty()
            if (run == null && children.isEmpty()) fail("command '$path' has nothing to run")
            return spec.withSub(children.toSortedMap())
        }

        private fun CommandSpec.withSub(children: Map<String, CommandSpec>) = CommandSpec(
            path, description, usage, aliases, permission, permissionMessage, playersOnly, cooldown, cooldownMessage,
            args, children, run, override,
        )

        private fun argument(path: String, index: Int, value: LuaValue): Argument {
            val table = value as? LuaTable ?: fail("argument ${index + 1} of '$path' must be a table")
            val rest = LuaTable()
            for ((key, item) in table.entries()) {
                if (key.type() == LuaValue.TSTRING) rest.set(key, item)
            }
            val options = Options(rest, "argument of '$path'", setOf("optional", "default", "min", "max", "suggest"))
            val name = table.get(1)!!.takeIf { !it.isnil() }?.tojstring() ?: fail("argument ${index + 1} of '$path' needs a name")
            val type = table.get(2)!!
            val choices = if (type is LuaTable) type.strings() else emptyList()
            val typeName = if (choices.isNotEmpty()) "" else if (type.isnil()) "string" else type.tojstring()
            if (choices.isEmpty() && typeName !in Arguments.types) fail("unknown argument type '$typeName' in '$path'")
            val default = options.value("default")
            return Argument(
                name, typeName, choices,
                options.boolean("optional", false) || !default.isnil(),
                default,
                options.number("min", -Double.MAX_VALUE),
                options.number("max", Double.MAX_VALUE),
                options.function("suggest"),
            )
        }

        private fun validate(path: String, args: List<Argument>) {
            var optional = false
            args.forEachIndexed { index, argument ->
                if (optional && !argument.optional) fail("in '$path', required arguments must come before optional ones")
                optional = optional || argument.optional
                if (argument.type == "text" && index != args.lastIndex) fail("in '$path', a text argument must be last")
            }
        }
    }
}
