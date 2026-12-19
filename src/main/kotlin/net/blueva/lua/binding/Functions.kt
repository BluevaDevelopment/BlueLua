package net.blueva.lua.binding

import net.blueva.luak.LuaError
import net.blueva.luak.Varargs
import net.blueva.luak.lib.VarArgFunction

private inline fun guarded(name: String, block: () -> Varargs): Varargs = try {
    block()
} catch (error: LuaError) {
    throw error
} catch (error: StackOverflowError) {
    throw error
} catch (error: Exception) {
    throw LuaError("$name: ${error.message ?: error.javaClass.simpleName}")
}

class HostFunction(private val label: String, private val body: (Args) -> Any?) : VarArgFunction() {
    override fun invoke(args: Varargs): Varargs = guarded(label) { result(body(Args(args, label))) }

    override fun tojstring(): String = "function: $label"
}

/** A function that may suspend the calling coroutine. */
class SuspendFunction(private val label: String, private val body: suspend (Args) -> Any?) : VarArgFunction() {
    override fun invoke(args: Varargs): Varargs = throw LuaError("'$label' cannot wait here")

    override suspend fun invokeSuspend(args: Varargs): Varargs = try {
        result(body(Args(args, label)))
    } catch (error: LuaError) {
        throw error
    } catch (error: Exception) {
        throw LuaError("$label: ${error.message ?: error.javaClass.simpleName}")
    }

    override fun tojstring(): String = "function: $label"
}

internal fun result(value: Any?): Varargs = when (value) {
    Unit -> NONE
    is Varargs -> value
    else -> toLua(value)
}
