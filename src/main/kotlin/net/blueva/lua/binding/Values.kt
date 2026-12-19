package net.blueva.lua.binding

import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs

val NIL: LuaValue = LuaValue.NIL
val TRUE: LuaValue = LuaValue.TRUE
val FALSE: LuaValue = LuaValue.FALSE
val NONE: Varargs = LuaValue.NONE!!

fun lua(value: String): LuaValue = LuaValue.valueOf(value)
fun lua(value: Int): LuaValue = LuaValue.valueOf(value)
fun lua(value: Long): LuaValue = LuaValue.valueOf(value.toDouble()).let {
    if (value in Int.MIN_VALUE..Int.MAX_VALUE) LuaValue.valueOf(value.toInt()) else it
}
fun lua(value: Double): LuaValue = LuaValue.valueOf(value)
fun lua(value: Boolean): LuaValue = if (value) TRUE else FALSE

fun varargs(vararg values: Any?): Varargs =
    LuaValue.varargsOf(Array<LuaValue?>(values.size) { toLua(values[it]) })

fun listTable(values: Iterable<Any?>): LuaTable {
    val table = LuaTable()
    var index = 1
    for (value in values) table.set(index++, toLua(value))
    return table
}

fun mapTable(values: Map<*, *>): LuaTable {
    val table = LuaTable()
    for ((key, value) in values) table.set(toLua(key), toLua(value))
    return table
}

/** Converts a host value into its script form, wrapping handles. */
fun toLua(value: Any?): LuaValue = when (value) {
    null, Unit -> NIL
    is LuaValue -> value
    is String -> lua(value)
    is Int -> lua(value)
    is Long -> lua(value)
    is Double -> lua(value)
    is Float -> lua(value.toDouble())
    is Short -> lua(value.toInt())
    is Byte -> lua(value.toInt())
    is Boolean -> lua(value)
    is Enum<*> -> lua(value.name.lowercase())
    is java.util.UUID -> lua(value.toString())
    is Iterable<*> -> listTable(value)
    is Array<*> -> listTable(value.asList())
    is Map<*, *> -> mapTable(value)
    else -> Wrappers.wrap(value)
}

/** Handle types register themselves here so that any host object can be returned. */
object Wrappers {
    private val wrappers = ArrayList<Pair<Class<*>, (Any) -> LuaValue>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> register(type: Class<T>, wrapper: (T) -> LuaValue) {
        wrappers.add(type to wrapper as (Any) -> LuaValue)
    }

    fun wrap(value: Any): LuaValue {
        for ((type, wrapper) in wrappers) {
            if (type.isInstance(value)) return wrapper(value)
        }
        return lua(value.toString())
    }
}
