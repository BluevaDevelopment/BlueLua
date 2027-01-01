package net.blueva.lua

import kotlin.test.Test
import kotlin.test.assertEquals
import net.blueva.lua.api.Yaml
import net.blueva.lua.binding.lua
import net.blueva.luak.LuaTable

class YamlTest {
    private val text = """
        # Header

        # How many lives
        lives: 3
        arena:
          # In blocks
          size: 20 # both sides
          name: 'Main'
        old: true
    """.trimIndent() + "\n"

    @Test
    fun `updating keeps the comments and changes only what differs`() {
        val table = Yaml.decode(text) as LuaTable
        table.set("old", net.blueva.lua.binding.NIL)
        table.set("extra", lua("yes"))
        (table.get("arena") as LuaTable).set("size", lua(25))
        val updated = Yaml.update(text, table)
        for (comment in listOf("# Header", "# How many lives", "# In blocks", "# both sides")) {
            assertEquals(true, comment in updated, updated)
        }
        assertEquals(Yaml.encode(table).lines().toSet(), Yaml.encode(Yaml.decode(updated) as LuaTable).lines().toSet())
    }

    @Test
    fun `an empty or broken file is written from scratch`() {
        val table = LuaTable().apply { set("a", lua(1)) }
        assertEquals("a: 1\n", Yaml.update("", table))
        assertEquals("a: 1\n", Yaml.update("a: [", table))
    }
}
