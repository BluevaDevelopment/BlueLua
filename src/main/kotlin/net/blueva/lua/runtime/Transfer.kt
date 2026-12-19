package net.blueva.lua.runtime

import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaThread
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs
import net.blueva.luak.lib.VarArgFunction

/** Copies values between scripts: handles pass as they are and functions run as their owner. */
object Transfer {
    fun copy(value: LuaValue, from: Script, seen: MutableSet<LuaValue> = HashSet()): LuaValue = when {
        value is LuaTable -> {
            if (!seen.add(value)) fail("cannot pass a table that contains itself to another script")
            val copy = LuaTable()
            for ((key, item) in value.entries()) copy.set(copy(key, from, seen), copy(item, from, seen))
            seen.remove(value)
            copy
        }
        value is Foreign -> value
        value is LuaFunction -> Foreign(from, value)
        value is LuaThread -> fail("cannot pass a coroutine to another script")
        else -> value
    }

    fun copy(values: Varargs, from: Script): Varargs =
        LuaValue.varargsOf(Array<LuaValue?>(values.narg()) { copy(values.arg(it + 1), from) })

    /** Calls [function] inside [owner], on the caller's thread. */
    fun call(owner: Script, function: LuaValue, args: Varargs, caller: Script): Varargs {
        if (owner.closed) fail("script '${owner.name}' is not loaded")
        val passed = copy(args, caller)
        val result = owner.enter { function.invoke(passed) }
        return copy(result, owner)
    }

    private class Foreign(private val owner: Script, private val function: LuaFunction) : VarArgFunction() {
        override fun invoke(args: Varargs): Varargs = call(owner, function, args, Script.current())
    }
}
