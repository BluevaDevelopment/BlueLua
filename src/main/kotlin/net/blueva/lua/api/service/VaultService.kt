package net.blueva.lua.api.service

import net.blueva.lua.binding.fail
import org.bukkit.Bukkit

/** Looks up a service of another plugin without a build dependency on it. */
internal fun service(className: String, plugin: String): Pair<Class<*>, Any> {
    val type = Bukkit.getPluginManager().getPlugin(plugin)?.let {
        runCatching { Class.forName(className, true, it.javaClass.classLoader) }.getOrNull()
    } ?: fail("this needs $plugin")
    val provider = Bukkit.getServicesManager().getRegistration(type)?.provider ?: fail("$plugin has no provider for this")
    return type to provider
}
