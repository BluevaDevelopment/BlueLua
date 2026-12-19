package net.blueva.lua.api

import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Json
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals

class JsonApi : ApiModule {
    private val json = Namespace("json").apply {
        function("encode", "(value: any, pretty?: boolean): string") { Json.encode(it.value(1), it.optBoolean(2, false)) }
        function("decode", "(text: string): any") { Json.decodeValue(Json.parse(it.string(1))) }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("json", json.table())
    }
}
