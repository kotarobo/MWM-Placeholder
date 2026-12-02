package me.awabi2048.mwmplaceholder;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Immutable values; safe to read from asynchronous PlaceholderAPI consumers. */
record PlaceholderValues(String serverMspt, Map<UUID, PlayerValues> players) {
    static final String UNAVAILABLE = "N/A";
    static final PlaceholderValues EMPTY = new PlaceholderValues(UNAVAILABLE, Map.of());

    PlaceholderValues { players = Map.copyOf(players); }

    String resolve(UUID player, String parameter) {
        String key = parameter.toLowerCase(Locale.ROOT);
        if (key.equals("server_mspt")) return serverMspt;
        PlayerValues values = player == null ? null : players.get(player);
        return switch (key) {
            case "world_name" -> values == null ? "" : values.worldName();
            case "world_owner" -> values == null ? "" : values.worldOwner();
            case "world_mspt" -> values == null ? UNAVAILABLE : values.worldMspt();
            case "player_world_point" -> values == null ? UNAVAILABLE : values.points();
            case "player_world_slot" -> values == null ? UNAVAILABLE : values.slots();
            default -> null;
        };
    }

    static String mspt(Number value) {
        if (value == null || !Double.isFinite(value.doubleValue()) || value.doubleValue() < 0) return UNAVAILABLE;
        return String.format(Locale.ROOT, "%.1f", value.doubleValue());
    }

    record PlayerValues(String worldName, String worldOwner, String worldMspt, String points, String slots) {}
}
