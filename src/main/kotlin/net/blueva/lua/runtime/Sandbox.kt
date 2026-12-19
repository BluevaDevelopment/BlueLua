package net.blueva.lua.runtime

import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.lua
import net.blueva.luak.Budget
import net.blueva.luak.Globals
import net.blueva.luak.LoadState
import net.blueva.luak.LuaTable
import net.blueva.luak.compiler.LuaC
import net.blueva.luak.lib.BaseLib
import net.blueva.luak.lib.CoroutineLib
import net.blueva.luak.lib.MathLib
import net.blueva.luak.lib.OsLib
import net.blueva.luak.lib.PackageLib
import net.blueva.luak.lib.StringLib
import net.blueva.luak.lib.TableLib
import net.blueva.luak.lib.Utf8Lib
import net.blueva.luak.lib.jvm.LuajavaLib

object Sandbox {
    private val removed = listOf("load", "loadfile", "dofile", "package", "io", "debug")
    private val osKept = listOf("time", "date", "clock", "difftime")

    // Luak has one string metatable per process: built here from an unreachable table and sealed.
    init {
        Globals().apply {
            load(BaseLib())
            load(PackageLib())
            load(StringLib())
        }
        lua("").getmetatable()!!.set("__metatable", lua("string"))
    }

    fun create(limits: Limits, javaAccess: Boolean): Globals {
        val globals = Globals()
        globals.load(BaseLib())
        globals.load(PackageLib())
        globals.load(TableLib())
        globals.load(StringLib())
        globals.load(CoroutineLib())
        globals.load(MathLib())
        globals.load(Utf8Lib())
        globals.load(OsLib())
        LoadState.install(globals)
        LuaC.install(globals)
        globals.textonly = true
        if (javaAccess) globals.load(LuajavaLib())
        for (name in removed) globals.set(name, NIL)
        val os = globals.get("os")!!
        val safe = LuaTable()
        for (name in osKept) safe.set(name, os.get(name)!!)
        globals.set("os", safe)
        globals.set("_VERSION", lua("Lua 5.5"))
        globals.budget = Budget().apply { instructions = limits.instructions }
        globals.memoryceiling = limits.memory
        return globals
    }
}
