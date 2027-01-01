package net.blueva.lua.api.entity

import net.blueva.foundation.players.PlayerView
import net.blueva.lua.api.world.Keys
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Material
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/** What a single player sees that the others do not. Started when a script first needs it. */
class Views(private val plugin: Plugin) {
    private val started = lazy { runCatching { PlayerView.create(plugin) } }
    private val view by started

    private fun required(): PlayerView =
        view.getOrElse { fail("showing other blocks to one player is not supported on this server") }

    fun replaceBlocks(player: Player, table: LuaTable) {
        val blocks = LinkedHashMap<Material, Material>()
        for ((from, to) in table.entries()) blocks[block(from)] = block(to)
        if (blocks.keys.any { it.isAir }) fail("air cannot be replaced")
        required()
        Overrides.set(player, "blocks", blocks, { emptyMap<Material, Material>() }, ::apply)
    }

    fun restoreBlocks(player: Player) = Overrides.clear(player, "blocks")

    private fun block(value: LuaValue): Material {
        if (value.type() != LuaValue.TSTRING) fail("blocks look like { stone = \"dirt\" }")
        val material = Keys.material(value.tojstring())
        if (!material.isBlock) fail("'${value.tojstring()}' is not a block")
        return material
    }

    private fun apply(player: Entity, blocks: Any?) {
        @Suppress("UNCHECKED_CAST")
        required().replaceBlocks(player as Player, blocks as Map<Material, Material>)
    }

    /** False when this server cannot keep a hidden player in the tab list. */
    fun hideListed(viewer: Player, hidden: Player): Boolean {
        val view = view.getOrNull()?.takeIf { it.canHideListed() } ?: return false
        view.hideListed(viewer, hidden)
        return true
    }

    fun show(viewer: Player, hidden: Player) {
        if (started.isInitialized()) view.getOrNull()?.show(viewer, hidden)
        viewer.showPlayer(plugin, hidden)
    }

    fun close() {
        if (started.isInitialized()) view.getOrNull()?.close()
    }
}
