package me.awabi2048.mwmplaceholder;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorldLookupTest {
    private static final UUID OWNER = UUID.randomUUID();

    private WorldLookup.Registration data(String key, String custom, String source) {
        return new WorldLookup.Registration(UUID.randomUUID(), "スポーン広場", key, custom, source, OWNER);
    }
    private WorldLookup.Result resolve(WorldLookup.Registration keyHit, WorldLookup.Registration nameHit,
                                       List<WorldLookup.Registration> all) {
        return WorldLookup.resolve("world", "server:world", new Repo(keyHit, nameHit, all, true));
    }

    @Test void ordinaryWorldUsesKeyAndKeepsDisplayNameAndOwner() {
        var registration = data("minecraft:my_world.123", null, "template");
        var result = WorldLookup.resolve("my_world.123", registration.key(),
                new Repo(registration, registration, List.of(registration), true));
        assertEquals(WorldLookup.Status.NORMAL, result.status());
        assertEquals("スポーン広場", result.selected().name());
        assertEquals(OWNER, result.selected().owner());
    }

    @Test void convertedWorldWithOldNamespaceUsesNameWithoutRepairingKey() {
        var registration = data("minecraft:world", "world", "CONVERT");
        var result = resolve(null, registration, List.of(registration));
        assertEquals(WorldLookup.Status.NAME_FALLBACK, result.status());
        assertEquals("minecraft:world", result.selected().key());
    }

    @Test void spawnWorldAliasFromBothApisUsesNameFallback() {
        var registration = new WorldLookup.Registration(
                UUID.randomUUID(),
                "スポーン広場", "minecraft:world", "world", "CONVERT", OWNER);
        var result = WorldLookup.resolve("world", "minecraft:overworld",
                new Repo(registration, registration, List.of(registration), true));
        assertEquals(WorldLookup.Status.NAME_FALLBACK, result.status());
        assertEquals(1, result.candidates().size());
        assertEquals(registration, result.selected());
        assertEquals("スポーン広場", result.selected().name());
        assertEquals(OWNER, result.selected().owner());
        assertEquals("minecraft:world", result.selected().key());
    }

    @Test void aliasKeyStillRejectsDifferentNameRegistration() {
        var a = data("minecraft:world", "world", "CONVERT");
        var b = data("other:world", "world", "CONVERT");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(a, b, List.of(a, b)).status());
    }

    @Test void aliasKeyWithoutNameConfirmationIsNotTrusted() {
        var registration = data("minecraft:world", "world", "CONVERT");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(registration, null, List.of(registration)).status());
    }

    @Test void aliasKeyAndNameMustAlsoMatchActualWorldName() {
        var registration = data("minecraft:other", "other", "CONVERT");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(registration, registration, List.of(registration)).status());
    }

    @Test void aliasKeyDoesNotBypassQuarantine() {
        var registration = data("minecraft:world", "world", "CONVERT");
        var result = WorldLookup.resolve("world", "minecraft:overworld",
                new Repo(registration, registration, List.of(registration), false));
        assertEquals(WorldLookup.Status.UNREGISTERED, result.status());
        assertNull(result.selected());
    }

    @Test void oldKeyPathCanUseExplicitCustomWorldName() {
        var registration = data("minecraft:old_folder", "world", "CONVERT");
        assertEquals(WorldLookup.Status.NAME_FALLBACK, resolve(null, registration, List.of(registration)).status());
    }

    @Test void keyAndNameResolvingDifferentRegistrationsIsConflict() {
        var a = data("server:world", null, "template");
        var b = data("minecraft:world", "world", "CONVERT");
        var result = resolve(a, b, List.of(a, b));
        assertEquals(WorldLookup.Status.CONFLICT, result.status());
        assertNull(result.selected());
        assertEquals(2, result.candidates().size());
    }

    @Test void duplicateKeyIsDetectedEvenWhenBothApisReturnFirst() {
        var a = data("server:world", "world", "CONVERT");
        var b = data("server:world", "world", "CONVERT");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(a, a, List.of(a, b)).status());
    }

    @Test void duplicateNamesAreDetectedEvenWhenNameCacheHidesOne() {
        var a = data("minecraft:world", "world", "CONVERT");
        var b = data("another:world", "world", "CONVERT");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(null, a, List.of(a, b)).status());
    }

    @Test void sameUuidButInconsistentLookupMetadataIsConflict() {
        var a = data("server:world", "world", "CONVERT");
        var b = new WorldLookup.Registration(a.id(), "別の表示名", a.key(), a.customName(), a.source(), a.owner());
        assertEquals(WorldLookup.Status.CONFLICT, resolve(a, b, List.of(a)).status());
    }

    @Test void sourceTemplateAndDisplayNameDoNotProveRuntimeIdentity() {
        var registration = data("minecraft:other", null, "world");
        assertEquals(WorldLookup.Status.CONFLICT, resolve(null, registration, List.of(registration)).status());
    }

    @Test void unregisteredWorldReturnsNoSelection() {
        var result = resolve(null, null, List.of());
        assertEquals(WorldLookup.Status.UNREGISTERED, result.status());
        assertNull(result.selected());
    }

    @Test void listCandidateDoesNotBypassPublicNameLookup() {
        var registration = data("minecraft:world", "world", "CONVERT");
        var result = resolve(null, null, List.of(registration));
        assertEquals(WorldLookup.Status.UNREGISTERED, result.status());
        assertTrue(result.reason().contains("MWM側"));
    }

    @Test void staleNameCacheAfterUnregisterCannotResurrectRegistration() {
        var registration = data("minecraft:world", "world", "CONVERT");
        var result = resolve(null, registration, List.of());
        assertEquals(WorldLookup.Status.CONFLICT, result.status());
        assertNull(result.selected());
    }

    @Test void quarantinedStateIsNotOverridden() {
        var registration = data("minecraft:world", "world", "CONVERT");
        var result = WorldLookup.resolve("world", "server:world", new Repo(null, registration, List.of(registration), false));
        assertEquals(WorldLookup.Status.UNREGISTERED, result.status());
        assertNull(result.selected());
    }

    @Test void apiFailureRetainsPartialSearchForDiagnosis() {
        var registration = data("server:world", null, "CONVERT");
        WorldLookup.Repository repository = new Repo(registration, null, List.of(registration), true) {
            @Override public WorldLookup.Registration byName(String name) throws ReflectiveOperationException {
                throw new NoSuchMethodException("findByWorldName");
            }
        };
        var result = WorldLookup.resolve("world", "server:world", repository);
        assertEquals(WorldLookup.Status.API_UNAVAILABLE, result.status());
        assertTrue(result.keyChecked());
        assertFalse(result.nameChecked());
        assertEquals(registration, result.keyHit());
        assertNull(result.selected());
    }

    @Test void reloadAndUnregisterAreVisibleOnNextResolution() {
        var old = data("minecraft:world", "world", "CONVERT");
        assertEquals(old, resolve(null, old, List.of(old)).selected());
        var updated = new WorldLookup.Registration(old.id(), "新しい名前", old.key(), old.customName(), old.source(), UUID.randomUUID());
        assertEquals(updated, resolve(null, updated, List.of(updated)).selected());
        assertNull(resolve(null, null, List.of()).selected());
    }

    private static class Repo implements WorldLookup.Repository {
        final WorldLookup.Registration keyHit, nameHit;
        final List<WorldLookup.Registration> all;
        final boolean available;
        Repo(WorldLookup.Registration keyHit, WorldLookup.Registration nameHit, List<WorldLookup.Registration> all, boolean available) {
            this.keyHit = keyHit; this.nameHit = nameHit; this.all = all; this.available = available;
        }
        public WorldLookup.Registration byKey(String key) throws ReflectiveOperationException { return keyHit; }
        public WorldLookup.Registration byName(String name) throws ReflectiveOperationException { return nameHit; }
        public List<WorldLookup.Registration> all() { return all; }
        public boolean available(UUID id) { return available; }
    }
}
