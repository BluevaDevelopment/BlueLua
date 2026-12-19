package net.blueva.lua.api.data

import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.runtime.Json
import net.blueva.lua.runtime.Script
import net.blueva.luak.LuaValue
import org.bukkit.NamespacedKey
import org.bukkit.block.Block
import org.bukkit.block.TileState
import org.bukkit.entity.Entity
import org.bukkit.persistence.PersistentDataContainer
import org.bukkit.persistence.PersistentDataType

/** Values that travel with an entity or block, private to each script. */
class PersistentData private constructor(
    private val open: () -> PersistentDataContainer,
    private val prefix: String,
    private val saved: () -> Unit,
) {
    private fun key(script: Script) = NamespacedKey("bluelua", "${prefix}${script.name}")

    private fun read(): com.google.gson.JsonObject {
        val text = open().get(key(Script.current()), PersistentDataType.STRING) ?: return com.google.gson.JsonObject()
        return Json.parse(text).asJsonObject
    }

    private fun write(name: String, value: LuaValue) {
        if (name.length > 128) fail("data keys are limited to 128 characters")
        val data = read()
        if (value.isnil()) data.remove(name) else data.add(name, Json.encodeValue(value))
        val container = open()
        if (data.size() == 0) {
            container.remove(key(Script.current()))
        } else {
            container.set(key(Script.current()), PersistentDataType.STRING, Json.write(data))
        }
        saved()
    }

    companion object {
        val type = LuaType<PersistentData>("PersistentData").apply {
            method("get", "(key: string, default?: any): any") { d, a ->
                val value = Json.decodeValue(d.read().get(a.string(1)))
                if (value.isnil()) a.value(2) else value
            }
            method("set", "(key: string, value: any)") { d, a -> d.write(a.string(1), a.value(2)) }
            method("delete", "(key: string): boolean") { d, a ->
                val key = a.string(1)
                val existed = d.read().has(key)
                d.write(key, NIL)
                existed
            }
            method("increment", "(key: string, by?: number): number") { d, a ->
                val key = a.string(1)
                val current = Json.decodeValue(d.read().get(key))
                if (!current.isnil() && current.type() != LuaValue.TNUMBER) fail("'$key' is not a number")
                val next = (if (current.isnil()) 0.0 else current.todouble()) + a.optNumber(2, 1.0)
                val value = if (next == Math.floor(next)) lua(next.toLong()) else lua(next)
                d.write(key, value)
                value
            }
        }

        fun ofEntity(entity: Entity) = type.wrap(PersistentData({ entity.persistentDataContainer }, "") {})

        /** Blocks without their own storage keep it in the chunk, keyed by position. */
        fun ofBlock(block: Block): Any {
            val state = block.state
            return if (state is TileState) {
                type.wrap(PersistentData({ state.persistentDataContainer }, "") { state.update() })
            } else {
                val prefix = "block.${block.x}.${block.y}.${block.z}."
                type.wrap(PersistentData({ block.chunk.persistentDataContainer }, prefix) {})
            }
        }
    }
}
