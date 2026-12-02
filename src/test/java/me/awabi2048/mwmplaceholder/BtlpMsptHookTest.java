package me.awabi2048.mwmplaceholder;

import static org.junit.jupiter.api.Assertions.*;
import codecrafter47.bungeetablistplus.api.bukkit.BungeeTabListPlusBukkitAPI;
import codecrafter47.bungeetablistplus.api.bukkit.ServerVariable;
import codecrafter47.bungeetablistplus.api.bukkit.Variable;
import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

class BtlpMsptHookTest {
    @Test void registersServerVariableReadsLatestSnapshotOffThreadAndUnregistersOnce() throws Exception {
        Field field = BungeeTabListPlusBukkitAPI.class.getDeclaredField("instance");
        field.setAccessible(true);
        Object previous = field.get(null);
        FakeApi api = new FakeApi();
        field.set(null, api);
        try {
            AtomicReference<String> measurement = new AtomicReference<>("12.3");
            try (var hook = new BtlpMsptHook(null, measurement::get)) {
                assertEquals("mwm_server_mspt", api.registered.getName());
                assertEquals("12.3", CompletableFuture.supplyAsync(api.registered::getReplacement).get());
                measurement.set("45.6");
                assertEquals("45.6", CompletableFuture.supplyAsync(api.registered::getReplacement).get());
                measurement.set("N/A");
                assertEquals("N/A", api.registered.getReplacement());
                hook.close();
            }
            assertEquals(1, api.unregistered);
        } finally { field.set(null, previous); }
    }

    @Test void registrationFailureIsSurfacedToOptionalHookCaller() throws Exception {
        Field field = BungeeTabListPlusBukkitAPI.class.getDeclaredField("instance");
        field.setAccessible(true);
        Object previous = field.get(null);
        field.set(null, null);
        try { assertThrows(IllegalStateException.class, () -> new BtlpMsptHook(null, () -> "1.0")); }
        finally { field.set(null, previous); }
    }

    private static final class FakeApi extends BungeeTabListPlusBukkitAPI {
        ServerVariable registered;
        int unregistered;
        @Override protected void registerVariable0(Plugin plugin, ServerVariable variable) { registered = variable; }
        @Override protected void unregisterVariable0(ServerVariable variable) {
            assertSame(registered, variable);
            unregistered++;
        }
        @Override protected void registerVariable0(Plugin plugin, Variable variable) { fail("Player variable must not be registered"); }
        @Override protected void unregisterVariable0(Variable variable) { fail("Unexpected player variable"); }
        @Override protected void unregisterVariables0(Plugin plugin) { fail("Other variables must not be removed"); }
    }
}
