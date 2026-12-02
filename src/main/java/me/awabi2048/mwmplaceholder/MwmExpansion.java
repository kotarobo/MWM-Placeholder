package me.awabi2048.mwmplaceholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

final class MwmExpansion extends PlaceholderExpansion {
    private final MwmPlaceholderPlugin plugin;

    MwmExpansion(MwmPlaceholderPlugin plugin) { this.plugin = plugin; }

    @Override public String getIdentifier() { return "mwm"; }
    @Override public String getAuthor() { return "MWM-Placeholder"; }
    @Override public String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override public String onRequest(OfflinePlayer player, String params) {
        return plugin.values().resolve(player == null ? null : player.getUniqueId(), params);
    }
}
