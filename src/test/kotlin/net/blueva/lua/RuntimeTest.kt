package net.blueva.lua

import net.blueva.lua.runtime.Limits
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RuntimeTest {
    @Test
    fun loadsAndRunsLifecycleEvents() {
        val h = Harness()
        h.script("a", """print("main") on("script.load", function() print("loaded") end) on("script.unload", function(e) print("bye " .. e.reason) end)""")
        h.load()
        h.runtime.unload("a", "disable")
        assertEquals(listOf("main", "loaded", "bye disable"), h.prints())
    }

    @Test
    fun reloadingEverythingUnloadsDeletedScripts() {
        val h = Harness()
        h.script("gone", """on("test.go", function() print("still here") end) on("script.unload", function() print("bye") end)""")
        h.load()
        java.io.File(h.folder, "scripts/gone.lua").delete()
        h.load()
        h.eval("""events.emit("test.go")""")
        assertEquals(listOf("bye"), h.prints())
    }

    @Test
    fun handlersReportTheSameErrorWithOrWithoutACoroutine() {
        val h = Harness()
        // The call to tostring keeps the second one off the direct path.
        h.script("a", """
            on("test.go", function() local t = {} return t.a.b end)
            on("test.other", function() tostring(1) local t = {} return t.a.b end)
        """.trimIndent())
        h.load()
        h.eval("""events.emit("test.go")""")
        h.eval("""events.emit("test.other")""")
        val messages = h.runtime.errors.recent("a").map { it.message.substringAfter(": ") }
        assertEquals(2, h.runtime.errors.recent("a").size)
        assertEquals(1, messages.toSet().size, messages.toString())
    }

    @Test
    fun aHandlerThatStartsDirectlyCanStillWaitInAMetamethod() {
        val h = Harness()
        h.script("a", """
            local proxy = setmetatable({}, { __index = function() wait("1t") return "late" end })
            on("test.go", function() local v = proxy.x print(v) end)
        """.trimIndent())
        h.load()
        h.eval("""events.emit("test.go")""")
        assertEquals(emptyList(), h.prints())
        h.scheduler.advance(1)
        assertEquals(listOf("late"), h.prints())
    }

    @Test
    fun waitSuspendsAndResumes() {
        val h = Harness()
        h.script("a", """on("test.go", function() print("before") wait("1s") print("after") end)""")
        h.load()
        h.eval("""events.emit("test.go")""")
        assertEquals(listOf("before"), h.prints())
        h.scheduler.advance(19)
        assertEquals(listOf("before"), h.prints())
        h.scheduler.advance(1)
        assertEquals(listOf("before", "after"), h.prints())
    }

    @Test
    fun waitInsideNumericForAndPcall() {
        val h = Harness()
        h.script("a", """on("test.go", function() for i = 1, 3 do pcall(function() wait(0) print(i) end) end end)""")
        h.load()
        h.eval("""events.emit("test.go")""")
        h.scheduler.advance(5)
        assertEquals(listOf("1", "2", "3"), h.prints())
    }

    @Test
    fun waitIsRefusedWhereItCannotWork() {
        val h = Harness()
        h.script("main", "wait(1)")
        h.script("own", """on("test.go", function() coroutine.wrap(function() wait(1) end)() end)""")
        h.load()
        assertContains(h.runtime.failures().getValue("main"), "cannot wait here")
        h.eval("""events.emit("test.go")""")
        assertContains(h.runtime.errors.recent("own").single().message, "your own coroutine")
    }

    @Test
    fun reloadCancelsPendingWork() {
        val h = Harness()
        h.script("a", """on("script.load", function() wait(1) print("old") end) task.every(1, function() print("tick") end)""")
        h.load()
        h.script("a", """print("new")""")
        assertTrue(h.runtime.reload("a").ok)
        h.scheduler.advance(100)
        assertEquals(listOf("new"), h.prints())
        assertEquals(0, h.scheduler.pending)
    }

    @Test
    fun failedReloadKeepsTheOldVersion() {
        val h = Harness()
        h.script("a", """on("test.go", function() print("v1") end)""")
        h.load()
        h.script("a", """on("test.go", function() print("v2") end) error("boom")""")
        assertFalse(h.runtime.reload("a").ok)
        h.eval("""events.emit("test.go")""")
        h.script("a", "this is not lua")
        assertFalse(h.runtime.reload("a").ok)
        h.eval("""events.emit("test.go")""")
        assertEquals(listOf("v1", "v1"), h.prints())
    }

    @Test
    fun customEventsFollowPriorityAndCancel() {
        val h = Harness()
        h.script(
            "a",
            """
            on("test.go", { priority = "high" }, function(e) print("never") end)
            on("test.go", { priority = "monitor", ignore_cancelled = false }, function(e) print("monitor " .. tostring(e.cancelled)) end)
            on("test.go", function(e) e.result = e.data.n * 2 e:cancel() end)
            """,
        )
        h.load()
        assertEquals("true 14", h.eval("""local r = events.emit("test.go", { n = 7 }) return tostring(r.cancelled) .. " " .. r.result"""))
        assertEquals(listOf("monitor true"), h.prints())
    }

    @Test
    fun eventIsFrozenAfterWait() {
        val h = Harness()
        h.script("a", """on("test.go", function(e) wait(0) print(e.data) e:cancel() end)""")
        h.load()
        h.eval("""events.emit("test.go", "kept")""")
        h.scheduler.advance(2)
        assertEquals(listOf("kept"), h.prints())
        assertContains(h.runtime.errors.recent("a").single().message, "cannot cancel after wait")
    }

    @Test
    fun onceAndOff() {
        val h = Harness()
        h.script("a", """once("test.go", function() print("once") end) local s = on("test.go", function() print("on") end) on("test.off", function() s:off() end)""")
        h.load()
        h.eval("""events.emit("test.go") events.emit("test.go") events.emit("test.off") events.emit("test.go")""")
        assertEquals(listOf("once", "on", "on"), h.prints())
    }

    @Test
    fun unknownNamesAndOptionsAreLoadErrors() {
        val h = Harness()
        h.script("event", """on("player.jion", function() end)""")
        h.script("option", """on("test.go", { prio = "low" }, function() end)""")
        h.load()
        assertContains(h.runtime.failures().getValue("event"), "no event called")
        assertContains(h.runtime.failures().getValue("option"), "unknown option 'prio'")
    }

    @Test
    fun projectsShareOnlyWhatTheyExport() {
        val h = Harness()
        h.project(
            "economy", "",
            "main.lua" to """local u = require("lib.util") secret = 1
                export({ balance = function(n) return u.double(n) end, info = { coins = "gold" },
                  list = function() return { 1, 2 } end, apply = function(t, f) t[1] = 9 return f(5) end })""",
            "lib/util.lua" to "return { double = function(n) return n * 2 end }",
        )
        h.project(
            "shop", "depends: [economy]",
            "main.lua" to """local e = use("economy")
                on("test.go", function()
                  local t = { 1 }
                  print(e.balance(4), e.info.coins, #e.list(), e.apply(t, function(x) return x + 1 end), t[1], secret)
                end)""",
        )
        h.load()
        h.eval("""events.emit("test.go")""")
        assertEquals(listOf("8\tgold\t2\t6\t1\tnil"), h.prints())
        h.project("economy", "", "main.lua" to """export({ balance = function(n) return n * 3 end, info = { coins = "iron" },
            list = function() return {} end, apply = function() return 0 end })""")
        assertTrue(h.runtime.reload("economy").ok)
        h.eval("""events.emit("test.go")""")
        assertEquals("12\tiron\t0\t0\t1\tnil", h.prints().last())
    }

    @Test
    fun anAbsentOptionalProjectIsNil() {
        val h = Harness()
        h.project("shop", "optional: [ranks]", "main.lua" to """print(use("ranks"))""")
        h.load()
        assertEquals(emptyMap(), h.runtime.failures())
        assertEquals(listOf("nil"), h.prints())
    }

    @Test
    fun missingDependenciesAndCyclesAreReported() {
        val h = Harness()
        h.project("a", "depends: [b]", "main.lua" to "")
        h.project("b", "depends: [a]", "main.lua" to "")
        h.project("c", "depends: [nothing]", "main.lua" to "")
        h.load()
        assertContains(h.runtime.failures().getValue("a"), "cycle")
        assertContains(h.runtime.failures().getValue("c"), "needs 'nothing'")
    }

    @Test
    fun sandboxHidesDangerousLibraries() {
        val h = Harness()
        assertEquals("nil nil nil nil nil nil", h.eval("return tostring(io) .. ' ' .. tostring(load) .. ' ' .. tostring(debug) .. ' ' .. tostring(os.execute) .. ' ' .. tostring(luajava) .. ' ' .. tostring(dofile)"))
    }

    @Test
    fun oneScriptCannotChangeAnothersStringMethods() {
        val h = Harness()
        h.script("a", """pcall(function() string.shout = function(s) return s:upper() end end)
            pcall(function() getmetatable("").__index.poison = 1 end)""")
        h.load()
        assertEquals("nil nil", h.eval("return tostring(('x').shout) .. ' ' .. tostring(('x').poison)"))
    }

    @Test
    fun endlessLoopsAreStopped() {
        val h = Harness(Limits(instructions = 100_000))
        h.script("a", """on("test.go", function() while true do pcall(function() while true do end end) end end)""")
        h.script("b", "while true do end")
        h.load()
        assertContains(h.runtime.failures().getValue("b"), "budget")
        h.eval("""events.emit("test.go")""")
        assertContains(h.runtime.errors.recent("a").single().message, "budget")
        assertEquals("2", h.eval("return 1 + 1"))
    }

    @Test
    fun budgetIsPerResumption() {
        val h = Harness(Limits(instructions = 100_000, memory = 4_000_000))
        h.script("a", """on("test.go", function() for i = 1, 20 do local t = {} for j = 1, 2000 do t[j] = j end wait(0) end print("done") end)""")
        h.load()
        h.eval("""events.emit("test.go")""")
        h.scheduler.advance(30)
        assertEquals(listOf("done"), h.prints())
    }

    @Test
    fun recursiveEventsStop() {
        val h = Harness()
        h.script("a", """on("test.go", function() events.emit("test.go") end)""")
        h.load()
        h.eval("""events.emit("test.go")""")
        assertContains(h.runtime.errors.recent("a").first().message, "nested too deeply")
    }

    @Test
    fun storeSurvivesRestarts() {
        val h = Harness()
        h.script("a", """store.set("n", (store.get("n") or 0) + 1) store.map("m"):increment("x", 5) store.set("t", { a = { 1, 2 } })
            print(store.get("n"), store.map("m"):get("x"), store.get("t").a[2], store.map("m"):top(1)[1].key)""")
        h.load()
        h.runtime.unloadAll("shutdown")
        h.load()
        assertEquals(listOf("1\t5\t2\tx", "2\t10\t2\tx"), h.prints())
        assertTrue(File(h.folder, "data/a/store.json").isFile)
    }

    @Test
    fun disabledScriptsStayDisabled() {
        val h = Harness()
        h.script("a", """print("hi")""")
        h.load()
        assertTrue(h.runtime.disable("a").ok)
        h.load()
        assertEquals(1, h.prints().size)
        assertTrue(h.runtime.enable("a").ok)
        assertEquals(2, h.prints().size)
    }

    @Test
    fun checkDoesNotRun() {
        val h = Harness()
        h.script("good", """print("ran")""")
        h.script("bad", "local =")
        assertEquals(setOf("bad"), h.runtime.check(null).keys)
        assertTrue(h.prints().isEmpty())
    }

    @Test
    fun repeatingTasks() {
        val h = Harness()
        h.script("a", """task.every("2t", { times = 3 }, function(self) print(self.runs) end)""")
        h.load()
        h.scheduler.advance(30)
        assertEquals(listOf("1", "2", "3"), h.prints())
        assertEquals(0, h.scheduler.pending)
    }

    @Test
    fun runCanWait() {
        val h = Harness()
        h.eval("""print("a") wait(0) print("b")""")
        h.scheduler.advance(3)
        assertEquals(listOf("a", "b"), h.prints())
    }
}
