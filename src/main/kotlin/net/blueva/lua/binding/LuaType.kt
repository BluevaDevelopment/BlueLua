package net.blueva.lua.binding

import net.blueva.luak.DirectFunction
import net.blueva.luak.DirectSetter
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaUserdata
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs

/** Every namespace and type of the script API, used for editor stubs and the stability snapshot. */
object ApiRegistry {
    val types = sortedMapOf<String, LuaType<*>>()
    val namespaces = sortedMapOf<String, Namespace>()
    val globals = sortedMapOf<String, String>()
}

private class Field<T>(val type: String, val get: (T) -> Any?, val set: ((T, Args) -> Unit)?)

/** A handle type: fields with a dot, methods with a colon, unknown names are errors. */
class LuaType<T : Any>(
    val name: String,
    private val parent: LuaType<in T>? = null,
    private val valid: ((T) -> Boolean)? = null,
) {
    // Inside Lua function objects `name` means their own name.
    private val typeLabel = name
    private val fields = LinkedHashMap<String, Field<T>>()
    private val methods = LinkedHashMap<String, Pair<String, LuaValue>>()
    private val alwaysReadable = HashSet<String>()
    private var lookup: ((T, LuaValue) -> LuaValue?)? = null
    private var describe: (T) -> String = { name }
    private var equality: ((T, T) -> Boolean)? = null
    private val operators = LinkedHashMap<String, LuaValue>()

    val metatable: LuaTable by lazy { build() }

    init {
        ApiRegistry.types[name] = this
    }

    fun field(name: String, type: String, set: ((T, Args) -> Unit)? = null, stale: Boolean = false, get: (T) -> Any?) {
        fields[name] = Field(type, get, set)
        if (stale) alwaysReadable.add(name)
    }

    /** Body receives the arguments after self, numbered from 1. */
    fun method(method: String, signature: String, body: (T, Args) -> Any?) {
        val label = "$name:$method"
        methods[method] = signature to HostFunction(label) { args -> body(self(args, label), args.afterSelf(label)) }
    }

    fun suspendMethod(method: String, signature: String, body: suspend (T, Args) -> Any?) {
        val label = "$name:$method"
        methods[method] =
            signature to SuspendFunction(label) { args -> body(self(args, label), args.afterSelf(label)) }
    }

    fun index(handler: (T, LuaValue) -> LuaValue?) {
        lookup = handler
    }

    fun string(handler: (T) -> String) {
        describe = handler
    }

    fun equality(handler: (T, T) -> Boolean) {
        equality = handler
    }

    fun operator(metamethod: String, function: LuaValue) {
        operators[metamethod] = function
    }

    /** Writes a field from Kotlin, with the same checks as from Lua. */
    fun assign(target: T, field: String, value: LuaValue) {
        val setter = fields.getValue(field).set ?: fail("$typeLabel.$field is read only")
        setter(target, Args(value, "$typeLabel.$field"))
    }

    fun wrap(value: T): LuaUserdata = LuaValue.userdataOf(Handle(value, this), metatable)

    @Suppress("UNCHECKED_CAST")
    fun unwrap(value: LuaValue): T? {
        val handle = (value as? LuaUserdata)?.touserdata() as? Handle<*> ?: return null
        var type: LuaType<*>? = handle.type
        while (type != null) {
            if (type === this) return handle.value as T
            type = type.parent
        }
        return null
    }

    fun check(args: Args, index: Int): T {
        val value = unwrap(args.value(index)) ?: args.bad(index, name)
        ensure(value)
        return value
    }

    private fun ensure(value: T) {
        if (valid?.invoke(value) == false) fail("this $name is no longer valid")
    }

    private fun self(args: Args, label: String): T {
        val value = unwrap(args.value(1)) ?: fail("'$label' must be called with ':'")
        ensure(value)
        return value
    }

    private fun allFields(): Map<String, Field<T>> {
        val result = LinkedHashMap<String, Field<T>>()
        @Suppress("UNCHECKED_CAST")
        parent?.let { result.putAll(it.allFields() as Map<String, Field<T>>) }
        result.putAll(fields)
        return result
    }

    private fun allMethods(): Map<String, Pair<String, LuaValue>> {
        val result = LinkedHashMap<String, Pair<String, LuaValue>>()
        parent?.let { result.putAll(it.allMethods()) }
        result.putAll(methods)
        return result
    }

    private fun build(): LuaTable {
        val fields = allFields()
        val methods = allMethods().mapValues { it.value.second }
        val readable = HashSet<String>().also { set ->
            var type: LuaType<*>? = this
            while (type != null) {
                set.addAll(type.alwaysReadable)
                type = type.parent
            }
        }
        val table = LuaTable()
        table.set("__index", object : DirectFunction() {
            override fun call(self0: LuaValue?, key0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!;
                val value = unwrap(self) ?: fail("bad self for $typeLabel")
                if (key.type() == LuaValue.TSTRING) {
                    val field = key.tojstring()
                    if (field == "valid") return lua(valid?.invoke(value) != false)
                    methods[field]?.let { return it }
                    fields[field]?.let {
                        if (field !in readable) ensure(value)
                        return toLua(it.get(value))
                    }
                }
                lookup?.invoke(value, key) ?: fail("$typeLabel has no field '${key.tojstring()}'")
            }
        })
        table.set("__newindex", object : DirectSetter() {
            override fun call(self0: LuaValue?, key0: LuaValue?, new0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!; val new = new0!!;
                val value = unwrap(self) ?: fail("bad self for $typeLabel")
                val field = fields[key.tojstring()] ?: fail("$typeLabel has no field '${key.tojstring()}'")
                val setter = field.set ?: fail("$typeLabel.${key.tojstring()} is read only")
                ensure(value)
                setter(value, Args(new, "$typeLabel.${key.tojstring()}"))
                NIL
            }
        })
        table.set("__tostring", HostFunction("$name:__tostring") { args -> describe(unwrap(args.value(1))!!) })
        table.set("__eq", HostFunction("$name:__eq") { args ->
            val left = unwrap(args.value(1))
            val right = unwrap(args.value(2))
            left != null && right != null && (equality?.invoke(left, right) ?: (left == right))
        })
        table.set("__name", lua(name))
        table.set("__metatable", lua(name))
        var type: LuaType<*>? = this
        val inherited = ArrayList<LuaType<*>>()
        while (type != null) {
            inherited.add(type)
            type = type.parent
        }
        for (level in inherited.asReversed()) level.operators.forEach { table.set(it.key, it.value) }
        return table
    }

    fun describeApi(): List<String> =
        allFields().map { "field ${it.key} ${it.value.type}${if (it.value.set != null) " rw" else ""}" } +
            allMethods().map { "method ${it.key}${it.value.first}" }

    fun parentName(): String? = parent?.name
}

/** Boxes a value together with its type, so two types over one host class stay distinct. */
class Handle<T : Any>(val value: T, val type: LuaType<T>) : Described {
    override val typeName: String get() = type.name
    override fun equals(other: Any?): Boolean = other is Handle<*> && other.value == value
    override fun hashCode(): Int = value.hashCode()
}

class Namespace(val name: String) {
    private val functions = LinkedHashMap<String, Pair<String, LuaValue>>()

    init {
        ApiRegistry.namespaces[name] = this
    }

    fun function(function: String, signature: String, body: (Args) -> Any?) {
        functions[function] = signature to HostFunction("$name.$function", body)
    }

    fun suspending(function: String, signature: String, body: suspend (Args) -> Any?) {
        functions[function] = signature to SuspendFunction("$name.$function", body)
    }

    /** A fresh table per script, so a script overwriting an entry only affects itself. */
    fun table(): LuaTable {
        val table = LuaTable()
        for ((key, value) in functions) table.set(key, value.second)
        return table
    }

    fun describeApi(): List<String> = functions.map { "function ${it.key}${it.value.first}" }
}

/** A function installed directly in the script globals. */
class Global(val name: String, val function: LuaValue) {
    companion object {
        val all = LinkedHashMap<String, Global>()

        fun add(name: String, signature: String, body: (Args) -> Any?) {
            ApiRegistry.globals[name] = signature
            all[name] = Global(name, HostFunction(name, body))
        }

        fun suspending(name: String, signature: String, body: suspend (Args) -> Any?) {
            ApiRegistry.globals[name] = signature
            all[name] = Global(name, SuspendFunction(name, body))
        }
    }
}

fun Varargs.first(): LuaValue = arg1()
