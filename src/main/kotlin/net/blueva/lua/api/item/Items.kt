package net.blueva.lua.api.item

import net.blueva.lua.api.Text
import net.blueva.lua.api.world.Keys
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.NIL
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.listTable
import net.blueva.lua.binding.mapTable
import net.blueva.lua.binding.strings
import net.blueva.lua.runtime.Json
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.util.io.BukkitObjectInputStream
import org.bukkit.util.io.BukkitObjectOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.Base64
import java.util.UUID

object Items {
    val itemType = LuaType<ItemStack>("Item")
    private val dataKey = NamespacedKey("bluelua", "data")
    private val glintKey = NamespacedKey("bluelua", "glint")
    private val optionKeys = setOf(
        "amount", "name", "lore", "enchants", "flags", "unbreakable", "model", "damage", "data", "glint",
    )

    fun wrap(item: ItemStack): LuaValue = itemType.wrap(item.clone())

    fun wrapOrNil(item: ItemStack?): LuaValue = if (item == null || item.type.isAir) NIL else wrap(item)

    fun wrap(inventory: Inventory): LuaValue = Inventories.wrap(inventory)

    /** An Item or a material key, as a fresh stack. */
    fun item(args: Args, index: Int): ItemStack {
        itemType.unwrap(args.value(index))?.let { return it.clone() }
        if (args.value(index).type() != LuaValue.TSTRING) args.bad(index, "Item or material")
        return create(args.string(index), null)
    }

    /** True when a key was given, so matching ignores metadata. */
    fun isKey(args: Args, index: Int): Boolean = args.value(index).type() == LuaValue.TSTRING

    fun optItem(args: Args, index: Int): ItemStack? = if (args.has(index)) item(args, index) else null

    fun create(key: String, table: LuaTable?): ItemStack {
        val item = if (key.count { it == ':' } == 1 && !key.startsWith("minecraft:")) {
            custom(key.substringBefore(':'), key.substringAfter(':'))
        } else {
            val material = Keys.material(key)
            if (!material.isItem || material.isAir) fail("'$key' cannot be an item")
            ItemStack(material)
        }
        val options = Options(table, "item('$key')", optionKeys)
        if (options.has("amount")) setAmount(item, options.int("amount", 1))
        options.string("name")?.let { edit(item) { meta -> meta.setDisplayName(Text.legacy(it)) } }
        options.strings("lore")?.let { lines -> edit(item) { meta -> meta.lore = lines.map(Text::legacy) } }
        options.table("enchants")?.let { setEnchants(item, it) }
        options.strings("flags")?.let { setFlags(item, it) }
        if (options.has("unbreakable")) {
            val value = options.boolean("unbreakable", false)
            edit(item) { it.isUnbreakable = value }
        }
        if (options.has("model")) {
            val model = options.int("model", 0)
            edit(item) { it.setCustomModelData(model) }
        }
        if (options.has("damage")) setDamage(item, options.int("damage", 0))
        options.table("data")?.let { setData(item, it) }
        if (options.has("glint")) setGlint(item, options.boolean("glint", false))
        return item
    }

    private fun custom(provider: String, id: String): ItemStack {
        val item = try {
            when (provider) {
                "itemsadder" -> {
                    val type = Class.forName("dev.lone.itemsadder.api.CustomStack")
                    val stack = type.getMethod("getInstance", String::class.java).invoke(null, id)
                    stack?.let { type.getMethod("getItemStack").invoke(it) as ItemStack }
                }
                "oraxen", "nexo" -> {
                    val name = if (provider == "oraxen") "io.th0rgal.oraxen.api.OraxenItems" else "com.nexomc.nexo.api.NexoItems"
                    val method = if (provider == "oraxen") "getItemById" else "itemFromId"
                    val builder = Class.forName(name).getMethod(method, String::class.java).invoke(null, id)
                    builder?.let { it.javaClass.getMethod("build").invoke(it) as ItemStack }
                }
                else -> fail("unknown item provider '$provider'")
            }
        } catch (error: ClassNotFoundException) {
            fail("$provider is not installed")
        }
        return item?.clone() ?: fail("$provider has no item '$id'")
    }

    fun head(owner: String): ItemStack {
        val item = ItemStack(Material.PLAYER_HEAD)
        val meta = item.itemMeta as SkullMeta
        if (owner.length <= 16) {
            @Suppress("DEPRECATION")
            meta.owningPlayer = Bukkit.getOfflinePlayer(owner)
        } else {
            val url = if (owner.startsWith("http")) {
                owner
            } else {
                val json = runCatching { String(Base64.getDecoder().decode(owner)) }.getOrElse { fail("invalid head texture") }
                Regex("\"url\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1) ?: fail("invalid head texture")
            }
            if (!url.startsWith("http://textures.minecraft.net/") && !url.startsWith("https://textures.minecraft.net/")) {
                fail("head textures must come from textures.minecraft.net")
            }
            val profile = Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(url.toByteArray()), "head")
            val textures = profile.textures
            textures.skin = URL(url)
            profile.setTextures(textures)
            meta.ownerProfile = profile
        }
        item.itemMeta = meta
        return item
    }

    fun serialize(item: ItemStack): String {
        val bytes = ByteArrayOutputStream()
        BukkitObjectOutputStream(bytes).use { it.writeObject(item) }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    fun deserialize(text: String): ItemStack = try {
        BukkitObjectInputStream(ByteArrayInputStream(Base64.getDecoder().decode(text))).use { it.readObject() as ItemStack }
    } catch (error: Exception) {
        fail("this is not a serialized item")
    }

    private fun edit(item: ItemStack, change: (ItemMeta) -> Unit) {
        val meta = item.itemMeta ?: fail("this item cannot be changed")
        change(meta)
        item.itemMeta = meta
    }

    private fun setAmount(item: ItemStack, amount: Int) {
        if (amount < 1 || amount > 127) fail("amount must be between 1 and 127")
        item.amount = amount
    }

    private fun setDamage(item: ItemStack, damage: Int) = edit(item) {
        (it as? Damageable ?: fail("this item has no durability")).damage = damage
    }

    private fun setEnchants(item: ItemStack, table: LuaTable) {
        val wanted = table.entries().map { Keys.enchantment(it.first.tojstring()) to it.second.toint() }
        edit(item) { meta ->
            meta.enchants.keys.toList().forEach { meta.removeEnchant(it) }
            for ((enchantment, level) in wanted) meta.addEnchant(enchantment, level, true)
        }
    }

    private fun setFlags(item: ItemStack, names: List<String>) {
        val flags = names.map { name ->
            ItemFlag.values().firstOrNull { it.name.equals(name, true) } ?: fail("unknown item flag '$name'")
        }
        edit(item) { meta ->
            meta.removeItemFlags(*ItemFlag.values())
            meta.addItemFlags(*flags.toTypedArray())
        }
    }

    private fun setData(item: ItemStack, value: LuaValue) = edit(item) {
        if (value.isnil()) {
            it.persistentDataContainer.remove(dataKey)
        } else {
            it.persistentDataContainer.set(dataKey, PersistentDataType.STRING, Json.encode(value))
        }
    }

    private fun setGlint(item: ItemStack, glint: Boolean) = edit(item) {
        if (glint) {
            if (!it.hasEnchants()) {
                it.addEnchant(Enchantment.DURABILITY, 1, true)
                it.addItemFlags(ItemFlag.HIDE_ENCHANTS)
                it.persistentDataContainer.set(glintKey, PersistentDataType.BYTE, 1)
            }
        } else if (it.persistentDataContainer.has(glintKey, PersistentDataType.BYTE)) {
            it.removeEnchant(Enchantment.DURABILITY)
            it.removeItemFlags(ItemFlag.HIDE_ENCHANTS)
            it.persistentDataContainer.remove(glintKey)
        }
    }

    init {
        itemType.field("type", "string", { i, a -> i.type = Keys.material(a.string(1)) }) { Keys.of(it.type) }
        itemType.field("amount", "integer", { i, a -> setAmount(i, a.int(1)) }) { it.amount }
        itemType.field("max_amount", "integer") { it.maxStackSize }
        itemType.field("max_damage", "integer") { it.type.maxDurability.toInt() }
        itemType.field("name", "string?", { i, a ->
            val name = a.optString(1)
            edit(i) { it.setDisplayName(name?.let(Text::legacy)) }
        }) { item -> item.itemMeta?.takeIf { it.hasDisplayName() }?.let { Text.fromLegacy(it.displayName) } }
        itemType.field("lore", "string[]", { i, a ->
            val lines = a.optTable(1)?.strings()
            edit(i) { it.lore = lines?.map(Text::legacy) }
        }) { item -> listTable(item.itemMeta?.lore?.map { Text.fromLegacy(it) }.orEmpty()) }
        itemType.field("enchants", "table", { i, a -> setEnchants(i, a.table(1)) }) { item ->
            mapTable(item.itemMeta?.enchants?.entries?.associate { it.key.key.key to it.value }.orEmpty())
        }
        itemType.field("flags", "string[]", { i, a -> setFlags(i, a.table(1).strings()) }) { item ->
            listTable(item.itemMeta?.itemFlags?.map { it.name.lowercase() }.orEmpty())
        }
        itemType.field("unbreakable", "boolean", { i, a ->
            val value = a.boolean(1)
            edit(i) { it.isUnbreakable = value }
        }) { it.itemMeta?.isUnbreakable == true }
        itemType.field("model", "integer?", { i, a ->
            val model = if (a.has(1)) a.int(1) else null
            edit(i) { it.setCustomModelData(model) }
        }) { item -> item.itemMeta?.takeIf { it.hasCustomModelData() }?.customModelData }
        itemType.field("damage", "integer", { i, a -> setDamage(i, a.int(1)) }) { (it.itemMeta as? Damageable)?.damage ?: 0 }
        itemType.field("glint", "boolean", { i, a -> setGlint(i, a.boolean(1)) }) {
            it.itemMeta?.hasEnchants() == true
        }
        itemType.field("data", "table?", { i, a -> setData(i, a.value(1)) }) { item ->
            item.itemMeta?.persistentDataContainer?.get(dataKey, PersistentDataType.STRING)
                ?.let { Json.decodeValue(Json.parse(it)) }
        }
        itemType.method("clone", "(): Item") { i, _ -> wrap(i) }
        itemType.method("matches", "(other: Item|string): boolean") { i, a ->
            if (isKey(a, 1)) i.type == Keys.material(a.string(1)) else i.isSimilar(item(a, 1))
        }
        itemType.method("serialize", "(): string") { i, _ -> serialize(i) }
        itemType.equality { a, b -> a == b }
        itemType.string { "Item(${Keys.of(it.type)} x${it.amount})" }
    }
}
