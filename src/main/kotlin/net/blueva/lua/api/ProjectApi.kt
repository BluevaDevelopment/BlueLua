package net.blueva.lua.api

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Global
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Runtime
import net.blueva.lua.runtime.Script
import net.blueva.lua.runtime.Transfer
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import net.blueva.luak.Varargs
import net.blueva.luak.lib.ThreeArgFunction
import net.blueva.luak.lib.TwoArgFunction
import net.blueva.luak.lib.VarArgFunction
import java.io.File

/** Modules inside a project, and the public surface between projects. */
class ProjectApi(private val runtime: Runtime) : ApiModule {
    private val project = Namespace("project").apply {
        function("loaded", "(name: string): boolean") { runtime.active(it.string(1)) != null }
    }
    private val loadingModule = LuaValue.valueOf("\u0000loading")

    init {
        Global.add("require", "(name: string): any") { require(it) }
        Global.add("export", "(members: table)") { export(it) }
        Global.add("use", "(name: string): table?") { use(it) }
        Global.add("print", "(...: any)") { args ->
            val text = (1..args.count).joinToString("\t") { args.value(it).tojstring() }
            runtime.host.logger.info("[${Script.current().name}] $text")
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("project", project.table())
        val info = LuaTable()
        info.set("name", lua(script.name))
        info.set("version", lua(script.meta.version))
        info.set("api", lua(script.meta.api))
        globals.set("script", info)
    }

    private fun require(args: Args): LuaValue {
        val script = Script.current()
        val name = args.string(1)
        if (!script.project) fail("require is only available inside a project")
        if (!name.matches(Regex("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)*"))) fail("invalid module name '$name'")
        val cached = script.modules[name]
        if (cached === loadingModule) fail("circular require: $name")
        if (cached != null) return cached
        val file = File(script.source, name.replace('.', '/') + ".lua")
        if (!file.isFile) fail("there is no module '$name' in this project")
        if (!file.canonicalPath.startsWith(script.source.canonicalPath + File.separator)) {
            fail("module '$name' is outside this project")
        }
        script.modules[name] = loadingModule
        var done = false
        try {
            val value = runtime.chunk(script, file).call()!!
            val result = if (value.isnil()) LuaValue.TRUE else value
            script.modules[name] = result
            done = true
            return result
        } finally {
            if (!done) script.modules.remove(name)
        }
    }

    private fun export(args: Args) {
        val script = Script.current()
        if (!script.project || !script.loading) fail("export can only be called while a project loads")
        if (script.exports != null) fail("export can only be called once")
        val table = args.table(1)
        if (table.entries().any { it.first.type() != LuaValue.TSTRING }) fail("exported names must be strings")
        script.exports = table
    }

    private fun use(args: Args): LuaValue {
        val script = Script.current()
        val name = args.string(1)
        if (name !in script.meta.depends && name !in script.meta.optional) {
            fail("add '$name' to depends or optional in project.yml before using it")
        }
        if (runtime.active(name) == null) {
            if (name in script.meta.optional) return NIL
            fail("project '$name' is not loaded")
        }
        return proxy(name, emptyList())
    }

    /** A read only view that looks the value up on every access, so it survives reloads. */
    private fun proxy(owner: String, path: List<String>): LuaTable {
        val table = LuaTable()
        val meta = LuaTable()
        meta.set("__index", object : TwoArgFunction() {
            override fun call(self0: LuaValue?, key0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!;
                val name = key.tojstring()
                val (target, value) = resolve(owner, path + name)
                return when {
                    value is LuaTable -> proxy(owner, path + name)
                    value is LuaFunction -> member(owner, path + name)
                    else -> Transfer.copy(value, target)
                }
            }
        })
        meta.set("__newindex", object : ThreeArgFunction() {
            override fun call(self0: LuaValue?, key0: LuaValue?, value0: LuaValue?): LuaValue? = run { val self = self0!!; val key = key0!!; val value = value0!!; fail("the exports of '$owner' are read only") }
        })
        meta.set("__metatable", lua("exports"))
        table.setmetatable(meta)
        return table
    }

    private fun resolve(owner: String, path: List<String>): Pair<Script, LuaValue> {
        val target = runtime.active(owner) ?: fail("project '$owner' is not loaded")
        var value: LuaValue = target.exports ?: fail("project '$owner' exports nothing")
        for (name in path) {
            if (value !is LuaTable) fail("project '$owner' no longer exports '${path.joinToString(".")}'")
            value = value.rawget(name)!!
        }
        return target to value
    }

    private fun member(owner: String, path: List<String>): LuaValue = object : VarArgFunction() {
        override fun invoke(args: Varargs): Varargs {
            val (target, value) = resolve(owner, path)
            if (value !is LuaFunction) fail("project '$owner' no longer exports '${path.joinToString(".")}'")
            return Transfer.call(target, value, args, Script.current())
        }
    }
}
