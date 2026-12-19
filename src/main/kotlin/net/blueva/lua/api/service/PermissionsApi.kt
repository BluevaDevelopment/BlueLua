package net.blueva.lua.api.service

import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.entity.Player

class PermissionsApi : ApiModule {
    private val permissions = Namespace("permissions").apply {
        function("add", "(player: Player, node: string): boolean") { permission(it, "playerAdd") }
        function("remove", "(player: Player, node: string): boolean") { permission(it, "playerRemove") }
        function("group_add", "(player: Player, group: string): boolean") { permission(it, "playerAddGroup") }
        function("group_remove", "(player: Player, group: string): boolean") { permission(it, "playerRemoveGroup") }
        function("groups", "(player: Player): string[]") {
            val (type, provider) = service("net.milkbowl.vault.permission.Permission", "Vault")
            (type.getMethod("getPlayerGroups", Player::class.java).invoke(provider, Players.player(it, 1)) as Array<*>).toList()
        }
    }

    private fun permission(args: Args, method: String): Any {
        val (type, provider) = service("net.milkbowl.vault.permission.Permission", "Vault")
        return type.getMethod(method, Player::class.java, String::class.java)
            .invoke(provider, Players.player(args, 1), args.string(2))
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("permissions", permissions.table())
    }
}
