package net.blueva.lua.api.service

import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player

class EconomyApi : ApiModule {
    private val economy = Namespace("economy").apply {
        function("balance", "(player: Player|OfflinePlayer): number") { economy(it, "getBalance", null) as Double }
        function("has", "(player: Player|OfflinePlayer, amount: number): boolean") { economy(it, "has", amount(it)) as Boolean }
        function("give", "(player: Player|OfflinePlayer, amount: number): boolean") { success(economy(it, "depositPlayer", amount(it))) }
        function("take", "(player: Player|OfflinePlayer, amount: number): boolean") { success(economy(it, "withdrawPlayer", amount(it))) }
        function("format", "(amount: number): string") {
            val (type, provider) = service("net.milkbowl.vault.economy.Economy", "Vault")
            type.getMethod("format", java.lang.Double.TYPE).invoke(provider, it.number(1)) as String
        }
    }

    private fun amount(args: Args): Double {
        val amount = args.number(2)
        if (amount < 0) args.invalid(2, "amount cannot be negative")
        return amount
    }

    private fun offline(args: Args): OfflinePlayer {
        val value = args.value(1)
        Players.playerType.unwrap(value)?.let { return it.live() }
        return Players.offlineType.unwrap(value) ?: args.bad(1, "Player")
    }

    private fun economy(args: Args, method: String, amount: Double?): Any {
        val (type, provider) = service("net.milkbowl.vault.economy.Economy", "Vault")
        val player = offline(args)
        return if (amount == null) {
            type.getMethod(method, OfflinePlayer::class.java).invoke(provider, player)
        } else {
            type.getMethod(method, OfflinePlayer::class.java, java.lang.Double.TYPE).invoke(provider, player, amount)
        }
    }

    private fun success(response: Any): Boolean = response.javaClass.getMethod("transactionSuccess").invoke(response) as Boolean

    override fun install(script: Script, globals: Globals) {
        globals.set("economy", economy.table())
    }
}
