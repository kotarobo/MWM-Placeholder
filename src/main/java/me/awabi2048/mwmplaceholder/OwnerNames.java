package me.awabi2048.mwmplaceholder;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** Main-thread cache, including negative lookups. Never performs network requests. */
final class OwnerNames {
    private static final long TTL = Duration.ofMinutes(5).toNanos();
    private final Map<UUID, Entry> entries = new HashMap<>();
    private final Function<UUID, String> knownName;
    private final LongSupplier clock;

    OwnerNames(Function<UUID, String> knownName, LongSupplier clock) {
        this.knownName = knownName;
        this.clock = clock;
    }

    String name(UUID owner) {
        long now = clock.getAsLong();
        Entry entry = entries.get(owner);
        if (entry == null || now - entry.created() >= TTL) {
            String name = knownName.apply(owner);
            entry = new Entry(name == null || name.isBlank() ? null : name, now);
            entries.put(owner, entry);
        }
        return entry.name();
    }

    void remember(UUID owner, String name) { entries.put(owner, new Entry(name, clock.getAsLong())); }
    void prune() {
        long now = clock.getAsLong();
        entries.values().removeIf(entry -> now - entry.created() >= TTL);
    }
    void clear() { entries.clear(); }
    static String display(UUID owner, String name) { return name == null ? owner.toString() : name; }
    private record Entry(String name, long created) {}
}
