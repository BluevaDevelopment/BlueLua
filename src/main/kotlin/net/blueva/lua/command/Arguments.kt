package net.blueva.lua.command

import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.world.Keys
import net.blueva.lua.api.world.Position
import net.blueva.lua.binding.Durations
import net.blueva.lua.binding.listTable
import net.blueva.lua.binding.lua
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.command.CommandSender
import org.bukkit.entity.Entity
import org.bukkit.entity.Player

class Argument(
    val name: String,
    val type: String,
    val choices: List<String>,
    val optional: Boolean,
    val default: LuaValue,
    val min: Double,
    val max: Double,
    val suggest: LuaFunction?,
)

class BadArgument(val argument: String, val reason: String) : RuntimeException()

object Arguments {
    val types = setOf(
        "string", "text", "integer", "number", "boolean", "player", "players", "offline_player", "world", "material",
        "entity_type", "sound", "location", "duration",
    )

    /** Splits keeping quoted phrases together. */
    fun split(line: List<String>): List<String> {
        val result = ArrayList<String>()
        var quoted: StringBuilder? = null
        for (word in line) {
            val current = quoted
            if (current != null) {
                current.append(' ').append(word)
                if (word.endsWith("\"")) {
                    result.add(current.substring(0, current.length - 1))
                    quoted = null
                }
            } else if (word.startsWith("\"")) {
                if (word.length > 1 && word.endsWith("\"")) {
                    result.add(word.substring(1, word.length - 1))
                } else {
                    quoted = StringBuilder(word.substring(1))
                }
            } else if (word.isNotEmpty()) {
                result.add(word)
            }
        }
        quoted?.let { result.add(it.toString()) }
        return result
    }

    /** Reads one argument starting at [index], returning its value and the next index. */
    fun parse(argument: Argument, words: List<String>, raw: List<String>, index: Int, sender: CommandSender): Pair<LuaValue, Int> {
        fun bad(reason: String): Nothing = throw BadArgument(argument.name, reason)
        val word = words[index]
        fun checked(number: Double): Double {
            if (number.isNaN() || number.isInfinite()) bad("not a number")
            if (number < argument.min) bad("must be at least ${trim(argument.min)}")
            if (number > argument.max) bad("must be at most ${trim(argument.max)}")
            return number
        }
        var used = 1
        val value: LuaValue = when (argument.type) {
            "string" -> lua(word)
            "text" -> {
                used = words.size - index
                lua(words.subList(index, words.size).joinToString(" "))
            }
            "integer" -> lua(checked((word.toLongOrNull() ?: bad("expected a whole number")).toDouble()).toLong())
            "number" -> lua(checked(word.toDoubleOrNull() ?: bad("expected a number")))
            "boolean" -> lua(
                when (word.lowercase()) {
                    "true", "on", "yes" -> true
                    "false", "off", "no" -> false
                    else -> bad("expected yes or no")
                },
            )
            "player" -> Players.wrap(Bukkit.getPlayerExact(word) ?: bad("'$word' is not online"))
            "players" -> listTable(select(word, sender).map { Players.wrap(it) })
            "offline_player" -> lua(word)
            "world" -> net.blueva.lua.binding.toLua(Bukkit.getWorld(word) ?: bad("there is no world '$word'"))
            "material" -> if (Keys.isMaterial(word)) lua(word.lowercase().removePrefix("minecraft:")) else bad("unknown material")
            "entity_type" -> if (Keys.isEntityType(word)) lua(word.lowercase().removePrefix("minecraft:")) else bad("unknown entity")
            "sound" -> lua(word.lowercase().removePrefix("minecraft:"))
            "duration" -> lua(Durations.parse(word) ?: word.toDoubleOrNull()?.takeIf { it >= 0 } ?: bad("expected a time like 10s or 5m"))
            "location" -> {
                used = 3
                if (index + 3 > words.size) bad("expected x y z")
                val base = (sender as? Player)?.location
                fun coordinate(text: String, origin: Double?): Double {
                    if (!text.startsWith("~")) return text.toDoubleOrNull() ?: bad("expected coordinates")
                    val relative = origin ?: bad("~ needs a player")
                    return relative + if (text == "~") 0.0 else text.drop(1).toDoubleOrNull() ?: bad("expected coordinates")
                }
                val world = base?.world ?: Bukkit.getWorlds().first()
                Position.wrap(
                    Location(
                        world,
                        coordinate(words[index], base?.x),
                        coordinate(words[index + 1], base?.y),
                        coordinate(words[index + 2], base?.z),
                    ),
                )
            }
            else -> lua(argument.choices.firstOrNull { it.equals(word, true) } ?: bad("expected ${argument.choices.joinToString(", ")}"))
        }
        return value to index + used
    }

    private fun trim(value: Double) = if (value == Math.floor(value)) value.toLong().toString() else value.toString()

    private fun select(word: String, sender: CommandSender): List<Player> {
        if (!word.startsWith("@")) return listOf(Bukkit.getPlayerExact(word) ?: throw BadArgument("player", "'$word' is not online"))
        if (!sender.hasPermission("minecraft.command.selector")) throw BadArgument("player", "selectors are not allowed for you")
        val found: List<Entity> = try {
            Bukkit.selectEntities(sender, word)
        } catch (error: IllegalArgumentException) {
            throw BadArgument("player", "invalid selector")
        }
        return found.filterIsInstance<Player>().ifEmpty { throw BadArgument("player", "nobody matched") }
    }

    fun complete(argument: Argument): List<String> = when (argument.type) {
        "player", "players", "offline_player" -> Bukkit.getOnlinePlayers().map { it.name }
        "boolean" -> listOf("true", "false")
        "world" -> Bukkit.getWorlds().map { it.name }
        "material" -> org.bukkit.Material.values().filter { !it.name.startsWith("LEGACY_") }.map { it.key.key }
        "entity_type" -> Keys.entityTypeNames()
        "location" -> listOf("~")
        "duration" -> listOf("10s", "1m", "1h")
        "" -> argument.choices
        else -> emptyList()
    }
}
