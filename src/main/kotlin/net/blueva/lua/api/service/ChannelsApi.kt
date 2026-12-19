package net.blueva.lua.api.service

import net.blueva.lua.api.entity.Players
import net.blueva.lua.binding.Args
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.fail
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaFunction
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.messaging.PluginMessageListener

class ChannelsApi(private val plugin: Plugin) : ApiModule, PluginMessageListener {
    private val channels = HashMap<String, LinkedHashSet<Pair<Script, LuaFunction>>>()

    private val channelNamespace = Namespace("channels").apply {
        function("on", "(name: string, handler: function(player: Player, data: string))") { listen(it) }
        function("send", "(player: Player, name: string, data: string)") { args ->
            val name = channel(args.string(2))
            outgoing(name)
            Players.player(args, 1).sendPluginMessage(plugin, name, args.string(3).toByteArray())
        }
    }

    private fun channel(name: String): String {
        if (!name.matches(Regex("[a-z0-9_.-]+:[a-z0-9_./-]+"))) fail("channel names look like 'myserver:updates'")
        return name
    }

    private fun outgoing(name: String) {
        if (!Bukkit.getMessenger().isOutgoingChannelRegistered(plugin, name)) {
            Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, name)
        }
    }

    private fun listen(args: Args) {
        val script = Script.current()
        val name = channel(args.string(1))
        val entry = script to args.function(2)
        script.register(
            {
                val handlers = channels.getOrPut(name) {
                    Bukkit.getMessenger().registerIncomingPluginChannel(plugin, name, this)
                    LinkedHashSet()
                }
                handlers.add(entry)
            },
            {
                val handlers = channels[name] ?: return@register
                handlers.remove(entry)
                if (handlers.isEmpty()) {
                    channels.remove(name)
                    Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, name)
                }
            },
        )
    }

    override fun onPluginMessageReceived(channel: String, player: Player, message: ByteArray) {
        for ((script, handler) in channels[channel].orEmpty().toList()) {
            net.blueva.lua.api.ui.invoke(script, handler, "channel $channel", player, Players.wrap(player), String(message))
        }
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("channels", channelNamespace.table())
    }
}
