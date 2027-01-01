package net.blueva.lua.api

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer

/** MiniMessage rendering. Returns plain strings, never Adventure objects, so it also works on Spigot. */
object Text {
    private val mini = MiniMessage.miniMessage()
    private val section = LegacyComponentSerializer.builder()
        .character('\u00a7').hexColors().useUnusualXRepeatedCharacterHexFormat().build()
    private val ampersand = LegacyComponentSerializer.builder()
        .character('&').hexColors().useUnusualXRepeatedCharacterHexFormat().build()
    private val gson = GsonComponentSerializer.gson()
    private val plainText = PlainTextComponentSerializer.plainText()

    fun component(text: String): Component =
        mini.deserialize(if ('\u00a7' in text) mini.serialize(section.deserialize(text)) else text)

    fun fromComponent(text: Component): String = mini.serialize(text)

    fun legacy(text: String): String = section.serialize(component(text))

    fun json(text: String): String = gson.serialize(component(text))

    fun plain(text: String): String = plainText.serialize(component(text))

    fun fromLegacy(text: String): String = mini.serialize(section.deserialize(text))

    fun fromAmpersand(text: String): String = mini.serialize(ampersand.deserialize(text))

    fun escape(text: String): String = mini.escapeTags(text)
}
