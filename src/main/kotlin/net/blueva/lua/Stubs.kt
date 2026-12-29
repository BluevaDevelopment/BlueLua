package net.blueva.lua

import net.blueva.lua.binding.ApiRegistry
import net.blueva.lua.events.BukkitEvents

/** Builds the LuaLS definitions from what is actually registered, so they cannot drift from it. */
object Stubs {
    fun generate(events: BukkitEvents): String = buildString {
        appendLine("---@meta")
        appendLine("-- BlueLua API level 1. Point the Lua language server at this folder for completion.")
        appendLine()
        appendLine("---@alias duration number|string seconds, or text such as \"10t\", \"500ms\", \"5s\", \"2m\"")
        appendLine()
        for ((name, type) in ApiRegistry.types) {
            if (name == "Event") continue // written below, with its fields
            val parent = type.parentName()?.let { ": $it" } ?: ""
            appendLine("---@class $name$parent")
            val inherited = type.parentName()?.let { ApiRegistry.types[it]?.describeApi()?.toSet() }.orEmpty()
            for (line in type.describeApi().filter { it !in inherited }.sorted()) {
                val (kind, rest) = line.split(' ', limit = 2)
                if (kind == "field") {
                    appendLine("---@field ${rest.substringBefore(' ')} ${convert(rest.substringAfter(' ').removeSuffix(" rw"))}")
                } else {
                    val method = rest.substringBefore('(')
                    appendLine("---@field $method ${function(rest.removePrefix(method), name)}")
                }
            }
            appendLine()
        }
        for ((name, namespace) in ApiRegistry.namespaces) {
            appendLine("---@class bluelua.$name")
            for (line in namespace.describeApi().sorted()) {
                val rest = line.removePrefix("function ")
                val function = rest.substringBefore('(')
                appendLine("---@field $function ${function(rest.removePrefix(function), null)}")
            }
            appendLine("$name = {}")
            appendLine()
        }
        appendLine("---@type Server")
        appendLine("server = nil")
        appendLine()
        appendLine("---@class bluelua.item")
        appendLine("---@field deserialize fun(text: string): Item")
        appendLine("---@field head fun(name_or_texture: string): Item")
        appendLine("---@overload fun(key: string, options?: table): Item")
        appendLine("item = {}")
        appendLine()
        appendLine("---@class bluelua.script")
        appendLine("---@field name string")
        appendLine("---@field version string")
        appendLine("---@field api integer")
        appendLine("script = {}")
        appendLine()
        for ((name, signature) in ApiRegistry.globals.filterKeys { it != "on" && it != "once" }) {
            appendLine("---@type ${function(signature, null)}")
            appendLine("$name = nil")
            appendLine()
        }
        appendLine("---@class Subscription")
        appendLine("---@class Event")
        appendLine("---@field name string")
        appendLine("---@field cancelled boolean")
        appendLine()
        val names = events.names.mapNotNull { name -> events.definition(name)?.let { name to it } }
        for ((name, definition) in names) {
            appendLine("---@class Event.$name: Event")
            for ((field, value) in definition.spec.fields.toSortedMap()) appendLine("---@field $field ${convert(value.type)}")
            for ((method, value) in definition.spec.methods.toSortedMap()) {
                appendLine("---@field $method ${function(value.signature, "Event.$name")}")
            }
            appendLine()
        }
        for (global in listOf("on", "once")) {
            for ((name, _) in names) {
                appendLine("---@overload fun(name: \"$name\", options: table, handler: fun(event: Event.$name)): Subscription")
                appendLine("---@overload fun(name: \"$name\", handler: fun(event: Event.$name)): Subscription")
            }
            appendLine("---@param name string")
            appendLine("---@param options? table|function")
            appendLine("---@param handler? function")
            appendLine("---@return Subscription")
            appendLine("function $global(name, options, handler) end")
            appendLine()
        }
    }

    private fun convert(type: String): String = type.replace("function(", "fun(")

    /** Turns `(a: T): R` into `fun(self: S, a: T): R`. */
    private fun function(signature: String, self: String?): String {
        val text = convert(signature)
        val own = if (self == null) "" else "self: $self" + if (text.startsWith("()")) "" else ", "
        return "fun(" + own + text.removePrefix("(")
    }
}
