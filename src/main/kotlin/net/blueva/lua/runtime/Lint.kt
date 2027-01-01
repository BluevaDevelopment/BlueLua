package net.blueva.lua.runtime

import net.blueva.lua.Messages
import net.blueva.luak.Lua
import net.blueva.luak.LuaValue
import net.blueva.luak.Prototype

/** Likely mistakes that compile fine, found by reading the bytecode. */
internal class Lint(private val known: Set<String>, private val meta: Meta) {
    private class Access(val name: String, val where: String)

    private val reads = ArrayList<Access>()
    private val uses = ArrayList<Access>()
    private val written = HashSet<String>()

    fun add(file: String, prototype: Prototype) {
        val code = prototype.code ?: return
        for ((at, instruction) in code.withIndex()) {
            val where = "$file:${prototype.lineinfo?.getOrNull(at) ?: prototype.linedefined}"
            when (Lua.GET_OPCODE(instruction)) {
                Lua.OP_GETTABUP -> if (prototype.isGlobals(Lua.GETARG_B(instruction))) {
                    val name = prototype.constant(Lua.GETARG_C(instruction)) ?: continue
                    reads.add(Access(name, where))
                    if (name == "use") prototype.literalAfter(at)?.let { uses.add(Access(it, where)) }
                }
                Lua.OP_SETTABUP -> if (prototype.isGlobals(Lua.GETARG_A(instruction))) {
                    prototype.constant(Lua.GETARG_B(instruction))?.let(written::add)
                }
            }
        }
        prototype.p?.forEach { if (it != null) add(file, it) }
    }

    fun warnings(): List<String> {
        val globals = reads.filter { it.name !in known && it.name !in written }
            .map { Messages.unknownGlobal(it.where, it.name) }
        val undeclared = uses.filter { it.name !in meta.depends && it.name !in meta.optional }
            .map { Messages.undeclaredUse(it.where, it.name) }
        return (globals + undeclared).distinct()
    }

    private fun Prototype.isGlobals(upvalue: Int) = upvalues?.getOrNull(upvalue)?.name?.tojstring() == "_ENV"

    private fun Prototype.constant(operand: Int): String? =
        if (Lua.ISK(operand)) text(Lua.INDEXK(operand)) else null

    private fun Prototype.text(index: Int): String? =
        k?.getOrNull(index)?.takeIf { it.type() == LuaValue.TSTRING }?.tojstring()

    /** The text in `name("text")`, when the call is written exactly like that. */
    private fun Prototype.literalAfter(at: Int): String? {
        val load = code!!.getOrNull(at + 1) ?: return null
        val call = code!!.getOrNull(at + 2) ?: return null
        val register = Lua.GETARG_A(code!![at])
        if (Lua.GET_OPCODE(load) != Lua.OP_LOADK || Lua.GETARG_A(load) != register + 1) return null
        if (Lua.GET_OPCODE(call) != Lua.OP_CALL && Lua.GET_OPCODE(call) != Lua.OP_TAILCALL) return null
        return if (Lua.GETARG_A(call) == register) text(Lua.GETARG_Bx(load)) else null
    }
}
