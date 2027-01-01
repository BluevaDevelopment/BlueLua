package net.blueva.lua.api

import com.google.gson.JsonObject
import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Json
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.configuration.file.YamlConfiguration

class YamlApi : ApiModule {
    private val yaml = Namespace("yaml").apply {
        function("encode", "(value: table): string") { Yaml.encode(it.table(1)) }
        function("decode", "(text: string): table") { Yaml.decode(it.string(1)) }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("yaml", yaml.table())
    }
}

object Yaml {
    fun encode(table: net.blueva.luak.LuaTable): String {
        val yaml = YamlConfiguration()
        val root = Json.encodeValue(table)
        if (!root.isJsonObject) net.blueva.lua.binding.fail("yaml.encode needs a table with string keys")
        for ((key, value) in root.asJsonObject.entrySet()) yaml.set(key, plain(value))
        return yaml.saveToString()
    }

    /** [text] with the values of [table]. Comments and keys that did not change stay as they were. */
    fun update(text: String, table: net.blueva.luak.LuaTable): String {
        val root = Json.encodeValue(table)
        if (!root.isJsonObject) return encode(table)
        val yaml = YamlConfiguration()
        try {
            yaml.loadFromString(text)
        } catch (error: InvalidConfigurationException) {
            return encode(table)
        }
        sync(yaml, root.asJsonObject)
        return yaml.saveToString()
    }

    private fun sync(section: ConfigurationSection, values: JsonObject) {
        for (key in section.getKeys(false)) if (!values.has(key)) section.set(key, null)
        for ((key, value) in values.entrySet()) {
            val inner = section.getConfigurationSection(key)
            if (inner != null && value.isJsonObject) {
                sync(inner, value.asJsonObject)
            } else if (!section.contains(key) || !same(normalize(section.get(key)), plain(value))) {
                section.set(key, plain(value))
            }
        }
    }

    private fun same(a: Any?, b: Any?): Boolean = when {
        a is Number && b is Number -> a.toDouble() == b.toDouble()
        a is List<*> && b is List<*> -> a.size == b.size && a.indices.all { same(a[it], b[it]) }
        a is Map<*, *> && b is Map<*, *> -> a.keys == b.keys && a.keys.all { same(a[it], b[it]) }
        else -> a == b
    }

    fun decode(text: String): net.blueva.luak.LuaValue {
        val yaml = YamlConfiguration()
        yaml.loadFromString(text)
        return net.blueva.lua.binding.toLua(normalize(yaml))
    }

    private fun normalize(value: Any?): Any? = when (value) {
        is org.bukkit.configuration.ConfigurationSection ->
            value.getKeys(false).associateWith { normalize(value.get(it)) }
        is Map<*, *> -> value.entries.associate { it.key to normalize(it.value) }
        is List<*> -> value.map { normalize(it) }
        else -> value
    }

    private fun plain(element: com.google.gson.JsonElement): Any? = when {
        element.isJsonNull -> null
        element.isJsonObject -> element.asJsonObject.entrySet().associate { it.key to plain(it.value) }
        element.isJsonArray -> element.asJsonArray.map { plain(it) }
        element.asJsonPrimitive.isBoolean -> element.asBoolean
        element.asJsonPrimitive.isString -> element.asString
        else -> element.asString.toLongOrNull() ?: element.asDouble
    }
}
