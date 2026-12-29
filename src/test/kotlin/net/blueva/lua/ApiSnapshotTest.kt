package net.blueva.lua

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.blueva.lua.api.data.PersistentData
import net.blueva.lua.api.entity.Entities
import net.blueva.lua.api.entity.PlayerExtensions
import net.blueva.lua.api.entity.Players
import net.blueva.lua.api.item.Inventories
import net.blueva.lua.api.item.Items
import net.blueva.lua.api.service.ChannelsApi
import net.blueva.lua.api.service.ConfigApi
import net.blueva.lua.api.service.DbApi
import net.blueva.lua.api.service.EconomyApi
import net.blueva.lua.api.service.FilesApi
import net.blueva.lua.api.service.HttpApi
import net.blueva.lua.api.service.PermissionsApi
import net.blueva.lua.api.service.PlaceholdersApi
import net.blueva.lua.api.service.ServerApi
import net.blueva.lua.api.ui.BossbarsApi
import net.blueva.lua.api.ui.DisplayTracker
import net.blueva.lua.api.ui.HologramsApi
import net.blueva.lua.api.ui.Menus
import net.blueva.lua.api.ui.NpcsApi
import net.blueva.lua.api.ui.Prompts
import net.blueva.lua.api.ui.RecipesApi
import net.blueva.lua.api.ui.RegionsApi
import net.blueva.lua.api.ui.SidebarsApi
import net.blueva.lua.api.ui.TablistApi
import net.blueva.lua.api.world.Blocks
import net.blueva.lua.api.world.Constructors
import net.blueva.lua.api.world.Position
import net.blueva.lua.api.world.Worlds
import net.blueva.lua.command.CommandRegistry
import net.blueva.lua.command.CommandsApi
import net.blueva.lua.events.BukkitEvents
import net.blueva.lua.runtime.EventObject
import org.bukkit.plugin.Plugin
import java.io.File
import java.lang.reflect.Proxy

/** The released script API. After adding to it, run with -Dbluelua.updateStubs=true. */
class ApiSnapshotTest {
    private val file = File("src/main/resources/bluelua.d.lua")

    @Test
    fun `stubs match the registered API`() {
        val harness = Harness()
        run {
            val plugin = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Plugin::class.java)) { _, _, _ -> null } as Plugin
            val events = BukkitEvents()
            val extensions = object : PlayerExtensions {
                override fun open(player: org.bukkit.entity.Player, args: net.blueva.lua.binding.Args) = false
                override fun data(uuid: java.util.UUID): Any = uuid
                override fun placeholder(player: org.bukkit.entity.Player, text: String) = text
            }
            listOf<Any>(Entities, Items, Inventories, Blocks, Position, Worlds, PersistentData, EventObject)
            Players(plugin, harness.runtime, extensions)
            Prompts(plugin)
            Menus(plugin)
            SidebarsApi(plugin)
            BossbarsApi()
            TablistApi()
            HologramsApi(plugin, DisplayTracker(plugin))
            NpcsApi(plugin, DisplayTracker(plugin))
            RegionsApi()
            RecipesApi()
            Constructors()
            DbApi { it.dataFolder }
            HttpApi()
            FilesApi { it.dataFolder }
            ConfigApi { it.dataFolder }
            ServerApi()
            EconomyApi()
            PermissionsApi()
            PlaceholdersApi(plugin, harness.runtime)
            ChannelsApi(plugin)
            CommandsApi(harness.runtime, CommandRegistry(plugin))

            val generated = Stubs.generate(events)
            if (System.getProperty("bluelua.updateStubs") == "true" || !file.exists()) file.writeText(generated)
            assertEquals(file.readText(), generated)
        }
    }

    @Test
    fun `level 1 keeps everything it was frozen with`() {
        // level1.d.lua is never regenerated: additions are free, anything missing or retyped is a break.
        val frozen = File("src/test/resources/level1.d.lua")
        val missing = declarations(frozen) - declarations(file)
        assertTrue(missing.isEmpty(), "removed or changed in level 1:\n" + missing.joinToString("\n"))
    }

    private fun declarations(stubs: File): Set<String> =
        stubs.readText().split("\n\n").flatMap { block ->
            val lines = block.lines().filter { it.isNotBlank() && it != "---@meta" && !it.startsWith("-- ") }
            val owner = lines.firstOrNull { it.startsWith("---@class ") }.orEmpty()
            lines.flatMap(::splitOptions).map { "$owner $it" }
        }.toSet()

    /** One entry per optional key, so a new option is an addition and a new required one is a break. */
    private fun splitOptions(line: String): List<String> {
        val optional = mutableListOf<String>()
        val base = Regex("""\{ ([^{}]*) }""").replace(line) { match ->
            val (free, required) = match.groupValues[1].split(", ").partition { Regex("""^\w+\?: """).containsMatchIn(it) }
            optional += free
            "{ ${required.joinToString()} }"
        }
        return listOf(base) + optional.map { "$base $it" }
    }
}
