package me.awabi2048.mwmplaceholder;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlaceholderValuesTest {
    @Test void routesAllValuesAndRejectsRemovedTypoAlias() {
        UUID id = UUID.randomUUID();
        var values = new PlaceholderValues("12.3", Map.of(id,
                new PlaceholderValues.PlayerValues("My world", "Owner", "4.5", "100", "3")));
        assertEquals("12.3", values.resolve(null, "server_mspt"));
        assertNull(values.resolve(null, "server_mstp"));
        assertEquals("My world", values.resolve(id, "world_name"));
        assertEquals("Owner", values.resolve(id, "world_owner"));
        assertEquals("4.5", values.resolve(id, "world_mspt"));
        assertEquals("100", values.resolve(id, "player_world_point"));
        assertEquals("3", values.resolve(id, "PLAYER_WORLD_SLOT"));
        assertNull(values.resolve(id, "unknown"));
        assertNull(values.resolve(id, "world_tps"));
    }

    @Test void missingContextIsNotAZeroBalance() {
        assertEquals("", PlaceholderValues.EMPTY.resolve(null, "world_name"));
        assertEquals("", PlaceholderValues.EMPTY.resolve(UUID.randomUUID(), "world_owner"));
        assertEquals("N/A", PlaceholderValues.EMPTY.resolve(null, "world_mspt"));
        assertEquals("N/A", PlaceholderValues.EMPTY.resolve(null, "player_world_point"));
        assertEquals("N/A", PlaceholderValues.EMPTY.resolve(UUID.randomUUID(), "player_world_slot"));
    }

    @Test void formatsRealMeasurementsWithoutLocaleOrInvalidNumbers() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("12.3", PlaceholderValues.mspt(12.34));
            assertEquals("0.0", PlaceholderValues.mspt(0));
            for (Number invalid : new Number[]{null, -1, Double.NaN, Double.POSITIVE_INFINITY})
                assertEquals("N/A", PlaceholderValues.mspt(invalid));
        } finally { Locale.setDefault(previous); }
    }

    @Test void snapshotCannotBeMutatedByProducer() {
        UUID id = UUID.randomUUID();
        var players = new HashMap<UUID, PlaceholderValues.PlayerValues>();
        var values = new PlaceholderValues("1.0", players);
        players.put(id, new PlaceholderValues.PlayerValues("x", "y", "1.0", "1", "1"));
        assertEquals("", values.resolve(id, "world_name"));
        assertThrows(UnsupportedOperationException.class, () -> values.players().clear());
    }
}
