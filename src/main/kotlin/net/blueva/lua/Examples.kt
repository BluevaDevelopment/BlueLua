package net.blueva.lua

import java.io.File

/** The example projects a new server starts with. */
object Examples {
    val files = mapOf(
        "coinshop" to listOf(
            "project.yml", "settings.yml", "main.lua", "settings.lua", "wallet.lua",
            "commands/coins.lua", "menus/shop.lua", "events/mining.lua",
        ),
        "ranks" to listOf("project.yml", "settings.yml", "main.lua"),
    )

    fun copyTo(projects: File) {
        for ((project, paths) in files) {
            for (path in paths) {
                val target = File(projects, "$project/$path")
                if (target.exists()) continue
                target.parentFile.mkdirs()
                javaClass.getResourceAsStream("/projects/$project/$path")!!.use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
            }
        }
    }
}
