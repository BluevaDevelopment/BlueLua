package net.blueva.lua.modern

import com.destroystokyo.paper.profile.ProfileProperty
import io.papermc.paper.datacomponent.item.ResolvableProfile
import net.kyori.adventure.text.Component
import org.bukkit.entity.Entity
import org.bukkit.entity.Mannequin

/** Mannequins, since 1.21.9 and only with Paper's API. */
object Mannequins {
    fun isMannequin(entity: Entity): Boolean = entity is Mannequin

    fun texture(entity: Entity, value: String, signature: String?) {
        (entity as Mannequin).profile =
            ResolvableProfile.resolvableProfile().addProperty(ProfileProperty("textures", value, signature)).build()
    }

    fun texture(entity: Entity): Pair<String, String?>? = (entity as Mannequin).profile.properties()
        .firstOrNull { it.name == "textures" }?.let { it.value to it.signature }

    fun description(entity: Entity): Component? = (entity as Mannequin).description

    fun description(entity: Entity, text: Component?) {
        (entity as Mannequin).description = text
    }
}
