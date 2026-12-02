package me.awabi2048.mwmplaceholder;

import codecrafter47.bungeetablistplus.api.bukkit.BungeeTabListPlusBukkitAPI;
import codecrafter47.bungeetablistplus.api.bukkit.ServerVariable;
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;

/** Loaded only when the optional BukkitBridge plugin is enabled. */
final class BtlpMsptHook implements AutoCloseable {
    private final ServerVariable variable;
    private boolean registered;

    BtlpMsptHook(Plugin plugin, Supplier<String> snapshot) {
        variable = new ServerVariable("mwm_server_mspt") {
            // BTLP may invoke this concurrently off-thread. Only read the published snapshot.
            @Override public String getReplacement() { return snapshot.get(); }
        };
        BungeeTabListPlusBukkitAPI.registerVariable(plugin, variable);
        registered = true;
    }

    @Override public void close() {
        if (registered) {
            BungeeTabListPlusBukkitAPI.unregisterVariable(variable);
            registered = false;
        }
    }
}
