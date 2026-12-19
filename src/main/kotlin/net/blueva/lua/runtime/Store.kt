package net.blueva.lua.runtime

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Lua values to JSON and back, shared by storage and the json namespace. */
object Json {
    private val gson = GsonBuilder().serializeNulls().disableHtmlEscaping().create()
    private val pretty = GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create()

    fun encodeValue(value: LuaValue, depth: Int = 0): JsonElement {
        if (depth > 32) fail("table is nested too deeply or contains itself")
        return when (value.type()) {
            LuaValue.TNIL -> JsonNull.INSTANCE
            LuaValue.TBOOLEAN -> JsonPrimitive(value.toboolean())
            LuaValue.TNUMBER -> {
                val number = value.todouble()
                if (number.isNaN() || number.isInfinite()) fail("cannot store a number that is not finite")
                if (value.isinttype()) JsonPrimitive(value.tolong()) else JsonPrimitive(number)
            }
            LuaValue.TSTRING -> JsonPrimitive(value.tojstring())
            LuaValue.TTABLE -> encodeTable(value as LuaTable, depth)
            else -> fail("cannot store a ${value.typename()}")
        }
    }

    private fun encodeTable(table: LuaTable, depth: Int): JsonElement {
        val entries = table.entries()
        val size = table.rawlen()
        if (size > 0 && entries.size == size) {
            val array = JsonArray()
            for (index in 1..size) array.add(encodeValue(table.get(index)!!, depth + 1))
            return array
        }
        val result = JsonObject()
        for ((key, value) in entries) {
            if (key.type() != LuaValue.TSTRING) fail("tables must be lists or have only string keys")
            result.add(key.tojstring(), encodeValue(value, depth + 1))
        }
        return result
    }

    fun decodeValue(element: JsonElement?): LuaValue {
        if (element == null || element.isJsonNull) return NIL
        if (element.isJsonPrimitive) {
            val primitive = element.asJsonPrimitive
            if (primitive.isBoolean) return lua(primitive.asBoolean)
            if (primitive.isString) return lua(primitive.asString)
            val text = primitive.asString
            val whole = text.toLongOrNull()
            return if (whole != null) lua(whole) else lua(primitive.asDouble)
        }
        val table = LuaTable()
        if (element.isJsonArray) {
            element.asJsonArray.forEachIndexed { index, item -> table.set(index + 1, decodeValue(item)) }
        } else {
            for ((key, item) in element.asJsonObject.entrySet()) table.set(key, decodeValue(item))
        }
        return table
    }

    fun encode(value: LuaValue, indent: Boolean = false): String =
        (if (indent) pretty else gson).toJson(encodeValue(value))

    fun parse(text: String): JsonElement = JsonParser.parseString(text)

    fun write(element: JsonElement): String = gson.toJson(element)
}

/** A persistent map of JSON values. Reads and writes are memory only; [flush] writes the file. */
class Store(private val file: File) {
    private val root: JsonObject
    private var dirty = false
    private val writeLock = Any()

    init {
        root = if (file.isFile) {
            try {
                Json.parse(file.readText()).asJsonObject
            } catch (error: Exception) {
                val backup = File(file.path + ".broken")
                file.copyTo(backup, overwrite = true)
                JsonObject()
            }
        } else {
            JsonObject()
        }
    }

    @Synchronized
    fun get(section: String, key: String): LuaValue = Json.decodeValue(root.getAsJsonObject(section)?.get(key))

    @Synchronized
    fun set(section: String, key: String, value: LuaValue) {
        if (key.length > 128) fail("store keys are limited to 128 characters")
        if (value.isnil()) {
            val target = root.getAsJsonObject(section) ?: return
            if (target.remove(key) != null) dirty = true
            if (target.size() == 0) root.remove(section)
            return
        }
        val encoded = Json.encodeValue(value)
        val target = root.getAsJsonObject(section) ?: JsonObject().also { root.add(section, it) }
        target.add(key, encoded)
        dirty = true
    }

    @Synchronized
    fun increment(section: String, key: String, by: Double): LuaValue {
        val current = get(section, key)
        if (!current.isnil() && current.type() != LuaValue.TNUMBER) fail("'$key' is not a number")
        val next = (if (current.isnil()) 0.0 else current.todouble()) + by
        val value = if (next == Math.floor(next) && Math.abs(next) < 9e15) lua(next.toLong()) else lua(next)
        set(section, key, value)
        return value
    }

    @Synchronized
    fun keys(section: String): List<String> = root.getAsJsonObject(section)?.keySet()?.toList().orEmpty()

    @Synchronized
    fun clear(section: String) {
        if (root.remove(section) != null) dirty = true
    }

    fun flush() {
        synchronized(writeLock) {
            val text = synchronized(this) {
                if (!dirty) return
                dirty = false
                Json.write(root)
            }
            try {
                file.parentFile.mkdirs()
                val temporary = File(file.path + ".tmp")
                temporary.writeText(text)
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (error: Exception) {
                synchronized(this) { dirty = true }
                throw error
            }
        }
    }
}

/** One Store per script name, so it outlives reloads. */
class Stores(private val dataFolder: File) {
    private val stores = HashMap<String, Store>()

    @Synchronized
    fun of(name: String): Store = stores.getOrPut(name) { Store(File(File(dataFolder, name), "store.json")) }

    fun flush(onError: (String, Exception) -> Unit) {
        val open = synchronized(this) { stores.toMap() }
        for ((name, store) in open) {
            try {
                store.flush()
            } catch (error: Exception) {
                onError(name, error)
            }
        }
    }
}
