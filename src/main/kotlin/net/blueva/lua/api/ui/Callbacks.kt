package net.blueva.lua.api.ui

import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Subject
import net.blueva.lua.binding.varargs
import net.blueva.luak.LuaFunction
import org.bukkit.entity.Player

/** Runs a UI callback as its own coroutine, so it may wait. */
fun invoke(script: Script, function: LuaFunction, label: String, player: Player?, vararg values: Any?) {
    if (script.closed) return
    val subject = player?.let { Subject.OfEntity(it) } ?: Subject.Global
    val execution = Execution(script, function, subject, label)
    execution.start(script.enter { varargs(*values) })
}
