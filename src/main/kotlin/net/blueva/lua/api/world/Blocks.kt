package net.blueva.lua.api.world

import net.blueva.lua.api.data.PersistentData
import net.blueva.lua.api.item.Items
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.mapTable
import org.bukkit.Bukkit
import org.bukkit.block.Block
import org.bukkit.block.data.BlockData
import org.bukkit.inventory.InventoryHolder

object Blocks {
    val blockType = LuaType<Block>("Block")

    fun wrap(block: Block) = blockType.wrap(block)

    private fun state(data: BlockData): Map<String, Any> {
        val text = data.asString
        if ('[' !in text) return emptyMap()
        return text.substringAfter('[').removeSuffix("]").split(',').associate {
            val value = it.substringAfter('=')
            it.substringBefore('=') to (value.toIntOrNull() ?: value.toBooleanStrictOrNull() ?: value)
        }
    }

    init {
        blockType.field("type", "string", { b, a -> b.type = Keys.material(a.string(1)).also { if (!it.isBlock) a.invalid(1, "not a block") } }) {
            Keys.of(it.type)
        }
        blockType.field("state", "table", { b, a ->
            val wanted = LinkedHashMap<String, String>()
            state(b.blockData).forEach { wanted[it.key] = it.value.toString() }
            for ((key, value) in a.table(1).entries()) {
                val name = key.tojstring()
                if (name !in wanted) fail("${Keys.of(b.type)} has no state '$name'")
                wanted[name] = value.tojstring()
            }
            val text = b.type.key.toString() +
                if (wanted.isEmpty()) "" else wanted.entries.joinToString(",", "[", "]") { "${it.key}=${it.value}" }
            b.blockData = try {
                Bukkit.createBlockData(text)
            } catch (error: IllegalArgumentException) {
                fail("invalid block state")
            }
        }) { mapTable(state(it.blockData)) }
        blockType.field("x", "integer") { it.x }
        blockType.field("y", "integer") { it.y }
        blockType.field("z", "integer") { it.z }
        blockType.field("world", "World") { it.world }
        blockType.field("location", "Location") { Position.wrap(it.location) }
        blockType.field("light", "integer") { it.lightLevel.toInt() }
        blockType.field("biome", "string", { b, a -> b.biome = Keys.biome(a.string(1)) }) { (it.biome as org.bukkit.Keyed).key.key } // an enum only on older servers
        blockType.field("solid", "boolean") { it.type.isSolid }
        blockType.field("inventory", "Inventory?") { (it.state as? InventoryHolder)?.let { holder -> Items.wrap(holder.inventory) } }
        blockType.field("data", "Data") { PersistentData.ofBlock(it) }
        blockType.field("sign_lines", "string[]?", { b, a ->
            val sign = b.state as? org.bukkit.block.Sign ?: fail("this block is not a sign")
            val lines = a.table(1)
            for (index in 0 until 4) {
                val line = lines.get(index + 1)!!
                sign.setLine(index, if (line.isnil()) "" else net.blueva.lua.api.Text.legacy(line.tojstring()))
            }
            sign.update()
        }) { block ->
            (block.state as? org.bukkit.block.Sign)?.lines?.map { net.blueva.lua.api.Text.fromLegacy(it) }
        }
        blockType.method("relative", "(face: string, distance?: integer): Block") { b, a ->
            wrap(b.getRelative(Keys.face(a.string(1)), a.optInt(2, 1)))
        }
        blockType.method("break_naturally", "(tool?: Item|string): boolean") { b, a ->
            if (a.has(1)) b.breakNaturally(Items.item(a, 1)) else b.breakNaturally()
        }
        blockType.method("drops", "(tool?: Item|string): Item[]") { b, a ->
            val drops = if (a.has(1)) b.getDrops(Items.item(a, 1)) else b.drops
            drops.map { Items.wrap(it) }
        }
        blockType.string { "Block(${Keys.of(it.type)}, ${it.x}, ${it.y}, ${it.z})" }
    }
}
