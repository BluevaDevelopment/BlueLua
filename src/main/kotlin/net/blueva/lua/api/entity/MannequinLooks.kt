package net.blueva.lua.api.entity

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.blueva.lua.api.Text
import net.blueva.lua.binding.fail
import net.blueva.lua.modern.Mannequins
import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.profile.PlayerProfile
import org.bukkit.profile.PlayerTextures
import java.net.URL
import java.util.Base64
import java.util.UUID

/** Skin and description of mannequins, which Paper and Spigot expose in different ways. */
@Suppress("DEPRECATION")
object MannequinLooks {
    private val paper by lazy {
        runCatching {
            Class.forName("org.bukkit.entity.Mannequin").getMethod("getProfile")
            Class.forName("io.papermc.paper.datacomponent.item.ResolvableProfile")
        }.isSuccess
    }
    private val spigot by lazy { runCatching { Spigot() }.getOrNull() }

    fun isMannequin(entity: Entity): Boolean = entity.type.name == "MANNEQUIN"

    fun texture(entity: Entity, value: String, signature: String?) =
        if (paper) Mannequins.texture(entity, value, signature) else spigot().texture(entity, value)

    fun texture(entity: Entity): Pair<String, String?>? =
        if (paper) Mannequins.texture(entity) else spigot().texture(entity)

    fun description(entity: Entity): String? =
        if (paper) Mannequins.description(entity)?.let(Text::fromComponent) else spigot().description(entity)

    fun description(entity: Entity, text: String?) =
        if (paper) Mannequins.description(entity, text?.let(Text::component)) else spigot().description(entity, text)

    private fun spigot(): Spigot = spigot ?: fail("changing mannequins is not supported on this server")

    /** By reflection: these methods are not in Paper's API. Spigot does not keep the signature. */
    private class Spigot {
        private val type = Class.forName("org.bukkit.entity.Mannequin")
        private val getProfile = type.getMethod("getPlayerProfile")
        private val setProfile = type.getMethod("setPlayerProfile", PlayerProfile::class.java)
        private val getDescription = type.getMethod("getDescription")
        private val setDescription = type.getMethod("setDescription", String::class.java)
        private val isHidden = type.getMethod("isHideDescription")
        private val setHidden = type.getMethod("setHideDescription", Boolean::class.javaPrimitiveType)

        fun texture(entity: Entity, value: String) {
            val (url, slim) = decode(value) ?: fail("the 'value' of this skin is not valid")
            val profile = Bukkit.createPlayerProfile(UUID.randomUUID(), "")
            val textures = profile.textures
            textures.setSkin(url, if (slim) PlayerTextures.SkinModel.SLIM else PlayerTextures.SkinModel.CLASSIC)
            profile.setTextures(textures)
            setProfile.invoke(entity, profile)
        }

        fun texture(entity: Entity): Pair<String, String?>? {
            val textures = (getProfile.invoke(entity) as PlayerProfile?)?.textures ?: return null
            val url = textures.skin ?: return null
            return encode(url, textures.skinModel == PlayerTextures.SkinModel.SLIM) to null
        }

        fun description(entity: Entity): String? =
            if (isHidden.invoke(entity) as Boolean) null
            else (getDescription.invoke(entity) as String?)?.let(Text::fromLegacy)

        fun description(entity: Entity, text: String?) {
            setDescription.invoke(entity, text?.let(Text::legacy))
            setHidden.invoke(entity, text == null)
        }
    }

    /** Address and whether the arms are slim, or null if this is not a skin. */
    internal fun decode(value: String): Pair<URL, Boolean>? = runCatching {
        val json = JsonParser().parse(String(Base64.getDecoder().decode(value))).asJsonObject
        val skin = json.getAsJsonObject("textures").getAsJsonObject("SKIN")
        URL(skin.get("url").asString) to (skin.getAsJsonObject("metadata")?.get("model")?.asString == "slim")
    }.getOrNull()

    internal fun encode(url: URL, slim: Boolean): String {
        val skin = JsonObject().apply {
            addProperty("url", url.toString())
            if (slim) add("metadata", JsonObject().apply { addProperty("model", "slim") })
        }
        val textures = JsonObject().apply { add("textures", JsonObject().apply { add("SKIN", skin) }) }
        return Base64.getEncoder().encodeToString(textures.toString().toByteArray())
    }
}
