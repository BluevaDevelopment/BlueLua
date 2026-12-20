package net.blueva.lua;

import net.blueva.foundation.dependencies.Dependencies;
import org.bukkit.plugin.java.JavaPlugin;

/** Java on purpose: it downloads Kotlin, so nothing here may need it. */
public final class BlueLuaPlugin extends JavaPlugin {
    private boolean librariesLoaded;
    private BlueLua blueLua;

    @Override
    public void onLoad() {
        Dependencies.loader(getDataFolder().toPath(), getClassLoader(), getLogger())
                .loadAll(RuntimeLibraries.all());
        librariesLoaded = true;
    }

    @Override
    public void onEnable() {
        if (!librariesLoaded) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        blueLua = new BlueLua(this);
        blueLua.enable();
    }

    @Override
    public void onDisable() {
        if (blueLua != null) {
            blueLua.disable();
        }
    }
}
