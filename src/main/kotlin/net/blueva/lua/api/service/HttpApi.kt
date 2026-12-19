package net.blueva.lua.api.service

import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.duration
import net.blueva.lua.binding.entries
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.lua
import net.blueva.lua.binding.toLua
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class HttpApi : ApiModule {
    private val client by lazy {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build()
    }

    private val http = Namespace("http").apply {
        suspending("get", "(url: string, options?: { headers?: table, timeout?: duration }): { status: integer, body: string, headers: table }") {
            request("GET", it.string(1), null, it.optTable(2))
        }
        suspending("post", "(url: string, options?: { body?: string, headers?: table, timeout?: duration }): { status: integer, body: string, headers: table }") {
            request("POST", it.string(1), null, it.optTable(2))
        }
        suspending("request", "(method: string, url: string, options?: table): { status: integer, body: string, headers: table }") {
            request(it.string(1).uppercase(), it.string(2), null, it.optTable(3))
        }
    }

    private suspend fun request(method: String, url: String, body: String?, table: LuaTable?): LuaValue {
        val options = Options(table, "http", setOf("body", "headers", "timeout"))
        val uri = runCatching { URI.create(url) }.getOrNull()
        if (uri == null || uri.scheme !in setOf("http", "https")) fail("only http and https urls are allowed")
        val content = options.string("body") ?: body
        val builder = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofMillis((options.duration("timeout", 15.0) * 1000).toLong().coerceIn(100, 120_000)))
            .method(
                method,
                if (content == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(content),
            )
            .header("User-Agent", "BlueLua")
        options.table("headers")?.entries()?.forEach { builder.setHeader(it.first.tojstring(), it.second.tojstring()) }
        val request = builder.build()
        return Execution.await(
            "http",
            { client.send(request, HttpResponse.BodyHandlers.ofString()) },
            { response ->
                val headers = response.headers().map().mapValues { it.value.joinToString(", ") }
                val result = LuaTable()
                result.set("status", lua(response.statusCode()))
                result.set("body", lua(response.body()))
                result.set("headers", toLua(headers))
                result
            },
        )
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("http", http.table())
    }
}
