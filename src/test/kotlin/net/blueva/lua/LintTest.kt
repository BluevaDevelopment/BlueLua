package net.blueva.lua

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LintTest {
    @Test
    fun `unknown globals and undeclared projects are reported with their line`() {
        val harness = Harness()
        harness.project(
            "game", "depends: [arena]",
            "main.lua" to "local a = use(\"arena\")\nlocal s = use(\"scoreboard\")\nevents.emit(\"x\")\nplayres.all()",
        )
        assertEquals(
            listOf(
                "projects/game/main.lua:4: unknown global 'playres'",
                "projects/game/main.lua:2: 'scoreboard' is not in depends or optional of project.yml",
            ),
            harness.runtime.warnings("game").getValue("game"),
        )
    }

    @Test
    fun `globals a project defines in any file are known`() {
        val harness = Harness()
        harness.project(
            "game", "",
            "main.lua" to "require(\"other\")\nlocal function f() return shared, string.format, math.pi end\nprint(f())",
            "other.lua" to "function shared() end\nlocal name = \"x\"\nprint(name, script.name)",
        )
        assertTrue(harness.runtime.warnings(null).isEmpty())
    }
}
