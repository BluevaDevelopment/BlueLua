package net.blueva.lua.binding

import net.blueva.luak.LuaError
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaUserdata
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs

fun fail(message: String): Nothing = throw LuaError(message)

fun LuaValue.describe(): String = when {
    this is LuaUserdata -> (touserdata() as? Described)?.typeName ?: "userdata"
    else -> typename() ?: "value"
}

/** Implemented by handles so error messages can name them. */
interface Described {
    val typeName: String
}

/** Arguments of one host function call, 1-based as the script wrote them. */
class Args(private val source: Varargs, private val function: String, private val offset: Int = 0) {
    /** The same call seen without its first argument, without copying anything. */
    fun afterSelf(label: String): Args = Args(source, label, offset + 1)

    val count: Int get() = maxOf(source.narg() - offset, 0)

    fun value(index: Int): LuaValue = source.arg(index + offset)

    fun has(index: Int): Boolean = !value(index).isnil()

    fun bad(index: Int, expected: String): Nothing =
        fail("bad argument #$index to '$function' ($expected expected, got ${value(index).describe()})")

    fun invalid(index: Int, reason: String): Nothing = fail("bad argument #$index to '$function' ($reason)")

    fun string(index: Int): String {
        val value = value(index)
        if (value.type() == LuaValue.TSTRING || value.type() == LuaValue.TNUMBER) return value.tojstring()
        bad(index, "string")
    }

    fun optString(index: Int): String? = if (has(index)) string(index) else null

    fun number(index: Int): Double {
        val value = value(index)
        if (value.type() != LuaValue.TNUMBER) bad(index, "number")
        val number = value.todouble()
        if (number.isNaN() || number.isInfinite()) invalid(index, "number must be finite")
        return number
    }

    fun optNumber(index: Int, default: Double): Double = if (has(index)) number(index) else default

    fun int(index: Int): Int {
        val number = number(index)
        if (number != Math.floor(number) || number < Int.MIN_VALUE || number > Int.MAX_VALUE) bad(index, "integer")
        return number.toInt()
    }

    fun optInt(index: Int, default: Int): Int = if (has(index)) int(index) else default

    fun boolean(index: Int): Boolean {
        val value = value(index)
        if (value.type() != LuaValue.TBOOLEAN) bad(index, "boolean")
        return value.toboolean()
    }

    fun optBoolean(index: Int, default: Boolean): Boolean = if (has(index)) boolean(index) else default

    fun function(index: Int): LuaFunction = value(index) as? LuaFunction ?: bad(index, "function")

    fun optFunction(index: Int): LuaFunction? = if (has(index)) function(index) else null

    fun table(index: Int): LuaTable = value(index) as? LuaTable ?: bad(index, "table")

    fun optTable(index: Int): LuaTable? = if (has(index)) table(index) else null

    inline fun <reified T : Any> handle(index: Int, name: String): T =
        (value(index) as? LuaUserdata)?.touserdata() as? T ?: bad(index, name)

    fun rest(from: Int): Varargs = source.subargs(from + offset)!!
}

/** An option table whose keys are all known, so new ones can be added later without ambiguity. */
class Options(private val table: LuaTable?, private val context: String, allowed: Set<String>) {
    init {
        if (table != null) {
            var key: LuaValue = NIL
            while (true) {
                val entry = table.next(key)!!
                key = entry.arg1()
                if (key.isnil()) break
                if (key.type() != LuaValue.TSTRING || key.tojstring() !in allowed) {
                    fail("unknown option '${key.tojstring()}' in $context (allowed: ${allowed.sorted().joinToString()})")
                }
            }
        }
    }

    fun value(key: String): LuaValue = table?.get(key) ?: NIL

    fun has(key: String): Boolean = !value(key).isnil()

    private fun bad(key: String, expected: String): Nothing =
        fail("option '$key' in $context must be $expected, got ${value(key).describe()}")

    fun string(key: String, default: String? = null): String? {
        val value = value(key)
        if (value.isnil()) return default
        if (value.type() != LuaValue.TSTRING && value.type() != LuaValue.TNUMBER) bad(key, "a string")
        return value.tojstring()
    }

    fun number(key: String, default: Double): Double {
        val value = value(key)
        if (value.isnil()) return default
        if (value.type() != LuaValue.TNUMBER) bad(key, "a number")
        return value.todouble()
    }

    fun int(key: String, default: Int): Int = number(key, default.toDouble()).toInt()

    fun boolean(key: String, default: Boolean): Boolean {
        val value = value(key)
        if (value.isnil()) return default
        if (value.type() != LuaValue.TBOOLEAN) bad(key, "a boolean")
        return value.toboolean()
    }

    fun function(key: String): LuaFunction? {
        val value = value(key)
        if (value.isnil()) return null
        return value as? LuaFunction ?: bad(key, "a function")
    }

    fun table(key: String): LuaTable? {
        val value = value(key)
        if (value.isnil()) return null
        return value as? LuaTable ?: bad(key, "a table")
    }

    /** A single string or a list of strings. */
    fun strings(key: String): List<String>? {
        val value = value(key)
        if (value.isnil()) return null
        if (value is LuaTable) return value.strings()
        return listOf(string(key)!!)
    }
}

fun LuaTable.list(): List<LuaValue> {
    val size = rawlen()
    return List(size) { get(it + 1)!! }
}

fun LuaTable.strings(): List<String> = list().map { it.tojstring() }

fun LuaTable.entries(): List<Pair<LuaValue, LuaValue>> {
    val result = ArrayList<Pair<LuaValue, LuaValue>>()
    var key: LuaValue = NIL
    while (true) {
        val entry = next(key)!!
        key = entry.arg1()
        if (key.isnil()) return result
        result.add(key to entry.arg(2))
    }
}
