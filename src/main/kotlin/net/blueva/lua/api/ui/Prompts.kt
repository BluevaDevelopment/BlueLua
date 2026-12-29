package net.blueva.lua.api.ui

import net.blueva.foundation.menus.bedrock.Bedrock
import net.blueva.foundation.menus.bedrock.CustomForm
import net.blueva.foundation.menus.bedrock.Forms
import net.blueva.foundation.menus.bedrock.ModalForm
import net.blueva.foundation.menus.bedrock.SimpleForm
import net.blueva.foundation.menus.dialogs.Dialog
import net.blueva.foundation.menus.dialogs.DialogAction
import net.blueva.foundation.menus.dialogs.DialogButton
import net.blueva.foundation.menus.dialogs.DialogInput
import net.blueva.foundation.menus.dialogs.DialogResponse
import net.blueva.foundation.menus.dialogs.Dialogs
import net.blueva.lua.api.Text
import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.list
import net.blueva.lua.binding.lua
import net.blueva.lua.binding.mapTable
import net.blueva.lua.binding.strings
import net.blueva.lua.runtime.Script
import net.blueva.luak.LuaFunction
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

private fun tables(value: LuaTable?): List<LuaTable> =
    value?.list().orEmpty().map { it as? LuaTable ?: fail("expected a list of tables") }

/** Bedrock answers a dropdown with its index from 0; scripts get the text, as in dialogs. */
internal fun formValues(answers: Map<String, Any?>, dropdowns: Map<String, List<String>>): Map<String, Any?> =
    answers.filterValues { it != null }.mapValues { (id, value) ->
        val choices = dropdowns[id] ?: return@mapValues value
        value.toString().toDoubleOrNull()?.let { choices.getOrNull(it.toInt()) } ?: value
    }

/** Bedrock forms and Java dialogs, added to the Player type. */
class Prompts(private val plugin: Plugin) {
    init {
        Players.playerType.method("form", "(options: table): boolean") { ref, args -> form(ref.live(), args) }
        Players.playerType.method("dialog", "(options: table): boolean") { ref, args -> dialog(ref.live(), args) }
    }

    private fun answer(script: Script, handler: LuaFunction?, player: Player, vararg values: Any?) {
        if (handler == null || script.closed || !plugin.isEnabled) return
        net.blueva.foundation.scheduler.Scheduler.runAtEntity(plugin, player, Runnable {
            invoke(script, handler, "form", player, Players.wrap(player), *values)
        })
    }

    private fun form(player: Player, args: Args): Boolean {
        val script = Script.current()
        val options = Options(
            args.table(1), "Player:form",
            setOf("title", "content", "buttons", "inputs", "yes", "no", "on_submit", "on_close"),
        )
        if (!Bedrock.isBedrockPlayer(player)) return false
        val title = Text.legacy(options.string("title", "")!!)
        val content = Text.legacy(options.string("content", "")!!)
        val closed = options.function("on_close")
        val submit = options.function("on_submit")
        val inputs = options.table("inputs")
        val yes = options.table("yes")
        val form = if (inputs != null) {
            val builder = CustomForm.builder().title(title)
            if (content.isNotEmpty()) builder.label(content)
            val dropdowns = HashMap<String, List<String>>()
            for (input in tables(inputs)) formInput(builder, input, dropdowns)
            builder.onSubmit { who, response ->
                answer(script, submit, who, mapTable(formValues(response.asMap(), dropdowns)))
            }
            builder.onClosed { answer(script, closed, it) }
            builder.build()
        } else if (yes != null) {
            val first = Options(yes, "yes button", setOf("text", "on_click"))
            val second = Options(options.table("no"), "no button", setOf("text", "on_click"))
            val firstClick = first.function("on_click")
            val secondClick = second.function("on_click")
            ModalForm.builder().title(title).content(content)
                .first(Text.legacy(first.string("text", "Yes")!!)) { answer(script, firstClick, it) }
                .second(Text.legacy(second.string("text", "No")!!)) { answer(script, secondClick, it) }
                .onClosed { answer(script, closed, it) }
                .build()
        } else {
            val builder = SimpleForm.builder().title(title).content(content)
            for (button in tables(options.table("buttons"))) {
                val entry = Options(button, "form button", setOf("text", "on_click"))
                val click = entry.function("on_click")
                builder.button(Text.legacy(entry.string("text", "")!!)) { answer(script, click, it) }
            }
            builder.onClosed { answer(script, closed, it) }
            builder.build()
        }
        return Forms.send(plugin, player, form)
    }

    private fun formInput(builder: CustomForm.Builder, table: LuaTable, dropdowns: MutableMap<String, List<String>>) {
        val options = Options(table, "form input", setOf("id", "type", "label", "default", "min", "max", "step", "options", "placeholder"))
        val id = options.string("id") ?: fail("every input needs an id")
        val label = Text.legacy(options.string("label", id)!!)
        when (val type = options.string("type", "text")) {
            "text" -> builder.input(id, label, options.string("placeholder", "")!!, options.string("default", "")!!)
            "toggle" -> builder.toggle(id, label, options.boolean("default", false))
            "slider" -> {
                val min = options.number("min", 0.0).toFloat()
                builder.slider(
                    id, label, min, options.number("max", 100.0).toFloat(),
                    options.number("step", 1.0).toFloat(), options.number("default", min.toDouble()).toFloat(),
                )
            }
            "dropdown" -> {
                val choices = options.strings("options") ?: fail("a dropdown needs options")
                dropdowns[id] = choices
                builder.dropdown(id, label, choices, choices.indexOf(options.string("default")).coerceAtLeast(0))
            }
            else -> fail("unknown input type '$type'")
        }
    }

    private fun dialog(player: Player, args: Args): Boolean {
        val script = Script.current()
        val options = Options(
            args.table(1), "Player:dialog",
            setOf("title", "body", "inputs", "buttons", "yes", "no", "columns", "can_close"),
        )
        if (!Dialogs.supported()) return false
        val title = Text.legacy(options.string("title", "")!!)
        val yes = options.table("yes")
        val buttons = tables(options.table("buttons"))
        val builder = when {
            yes != null -> Dialog.confirmation(title)
            buttons.isNotEmpty() -> Dialog.multiAction(title)
            else -> Dialog.notice(title)
        }
        options.strings("body")?.let { lines -> builder.body(lines.map(Text::legacy)) }
        val inputs = tables(options.table("inputs")).map { dialogInput(builder, it) }
        fun button(table: LuaTable, fallback: String): DialogButton {
            val entry = Options(table, "dialog button", setOf("text", "on_click"))
            val click = entry.function("on_click")
            val text = Text.legacy(entry.string("text", fallback)!!)
            if (click == null) return DialogButton.of(text)
            return DialogButton.of(text, DialogAction.callback { who, response -> answer(script, click, who, values(inputs, response)) })
        }
        if (yes != null) {
            builder.yes(button(yes, "Yes"))
            options.table("no")?.let { builder.no(button(it, "No")) }
        } else {
            buttons.forEach { builder.button(button(it, "OK")) }
        }
        builder.columns(options.int("columns", 2))
        builder.canCloseWithEscape(options.boolean("can_close", true))
        return Dialogs.trySend(plugin, player, builder.build())
    }

    private fun dialogInput(builder: Dialog.Builder, table: LuaTable): Pair<String, String> {
        val options = Options(table, "dialog input", setOf("id", "type", "label", "default", "min", "max", "step", "options"))
        val id = options.string("id") ?: fail("every input needs an id")
        val label = Text.legacy(options.string("label", id)!!)
        val type = options.string("type", "text")!!
        builder.input(
            when (type) {
                "text" -> DialogInput.text(id, label, options.string("default", "")!!)
                "toggle" -> DialogInput.bool(id, label, options.boolean("default", false))
                "slider" -> {
                    val min = options.number("min", 0.0).toFloat()
                    DialogInput.numberRange(
                        id, label, min, options.number("max", 100.0).toFloat(),
                        options.number("default", min.toDouble()).toFloat(), options.number("step", 1.0).toFloat(),
                    )
                }
                "dropdown" -> {
                    val choices = options.strings("options") ?: fail("a dropdown needs options")
                    DialogInput.singleOption(id, label, *choices.toTypedArray())
                }
                else -> fail("unknown input type '$type'")
            },
        )
        return id to type
    }

    private fun values(inputs: List<Pair<String, String>>, response: DialogResponse): LuaValue {
        val table = LuaTable()
        for ((id, type) in inputs) {
            if (!response.has(id)) continue
            when (type) {
                "toggle" -> table.set(id, lua(response.getBoolean(id)))
                "slider" -> table.set(id, lua(response.getDouble(id)))
                else -> table.set(id, lua(response.getString(id) ?: ""))
            }
        }
        return table
    }
}
