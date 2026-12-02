package me.awabi2048.mwmplaceholder;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OptionalMwmTest {
    @Test void absentMwmPublishesActualNameAndServerMsptWithoutInventingOwnerOrBalances() {
        UUID player = UUID.randomUUID();
        var values = new PlaceholderValues("18.2", Map.of(player, new PlaceholderValues.PlayerValues(
                WorldFallback.name("lobby_world", false), "", "N/A", "N/A", "N/A")));
        assertEquals("lobby_world", values.resolve(player, "world_name"));
        assertEquals("18.2", values.resolve(player, "server_mspt"));
        assertEquals("N/A", values.resolve(player, "world_mspt"));
        assertEquals("", values.resolve(player, "world_owner"));
        assertEquals("N/A", values.resolve(player, "player_world_point"));
        assertEquals("N/A", values.resolve(player, "player_world_slot"));
    }

    @Test void incompatibleEnabledMwmDoesNotMasqueradeAsUnmanagedWorld() {
        assertEquals("", WorldFallback.name("lobby_world", true));
    }

    @Test void pluginDescriptorAllowsBootWithoutMwmAndKeepsPapiRequired() throws Exception {
        try (var resource = getClass().getResourceAsStream("/plugin.yml")) {
            assertNotNull(resource);
            String descriptor = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(descriptor.contains("depend: [PlaceholderAPI]"));
            assertTrue(descriptor.contains("softdepend: [MyWorldManager, BungeeTabListPlus]"));
            assertFalse(descriptor.contains("depend: [MyWorldManager, PlaceholderAPI]"));
            assertTrue(descriptor.contains("api-version: '1.21.11'"));
        }
    }
}
