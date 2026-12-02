package me.awabi2048.mwmplaceholder;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.List;
import java.util.ArrayList;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

/**
 * All MWM version coupling lives here. Uses public methods only, with no private-field
 * access and no bundled MWM classes. Call only on the Bukkit main thread.
 */
final class MwmAdapter {
    private final Plugin plugin;
    private final Class<?> api;
    private final Method repositoryGetter;
    private final Method statsGetter;
    private final ClassLoader loader;

    MwmAdapter(Plugin plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        loader = plugin.getClass().getClassLoader();
        api = loader.loadClass("me.awabi2048.myworldmanager.api.MyWorldManagerApi");
        repositoryGetter = api.getMethod("getWorldRepository");
        statsGetter = plugin.getClass().getMethod("getPlayerStatsRepository");
        // Fail early on an incompatible MWM instead of publishing bogus zero balances.
        loader.loadClass("me.awabi2048.myworldmanager.api.service.ApiWorldRepository")
                .getMethod("findByWorldKey", String.class);
        Class<?> stats = loader.loadClass("me.awabi2048.myworldmanager.model.PlayerStats");
        stats.getMethod("getWorldPoint");
        stats.getMethod("getUnlockedWorldSlot");
    }

    WorldLookup.Repository worlds() {
        // One repository handle and findAll snapshot per refresh, never across refreshes.
        return new WorldLookup.Repository() {
            private Object repository;
            private List<WorldLookup.Registration> all;

            private Object invoke(String method, Class<?>[] types, Object... args) throws ReflectiveOperationException {
                if (!plugin.isEnabled()) throw new IllegalStateException("MyWorldManager is disabled");
                if (repository == null) repository = repositoryGetter.invoke(null);
                if (repository == null) throw new IllegalStateException("MWM world repository is unavailable");
                return loader.loadClass("me.awabi2048.myworldmanager.api.service.ApiWorldRepository")
                        .getMethod(method, types).invoke(repository, args);
            }

            @Override public WorldLookup.Registration byKey(String key) throws ReflectiveOperationException {
                return registration(invoke("findByWorldKey", new Class<?>[]{String.class}, key));
            }
            @Override public WorldLookup.Registration byName(String name) throws ReflectiveOperationException {
                return registration(invoke("findByWorldName", new Class<?>[]{String.class}, name));
            }
            @Override public List<WorldLookup.Registration> all() throws ReflectiveOperationException {
                if (all == null) {
                    List<WorldLookup.Registration> result = new ArrayList<>();
                    for (Object data : (Iterable<?>) invoke("findAll", new Class<?>[0])) result.add(registration(data));
                    all = List.copyOf(result);
                }
                return all;
            }
            @Override public boolean available(UUID id) throws ReflectiveOperationException {
                return "AVAILABLE".equals(String.valueOf(invoke("stateOf", new Class<?>[]{UUID.class}, id)));
            }
        };
    }

    private static WorldLookup.Registration registration(Object data) throws ReflectiveOperationException {
        if (data == null) return null;
        return new WorldLookup.Registration((UUID) call(data, "getUuid"), (String) call(data, "getName"),
                (String) call(data, "getWorldKey"), (String) call(data, "getCustomWorldName"),
                (String) call(data, "getSourceWorld"), (UUID) call(data, "getOwner"));
    }

    Balance balance(UUID player) throws ReflectiveOperationException {
        Object repository = statsGetter.invoke(plugin);
        Object stats = repository.getClass().getMethod("findByUuid", UUID.class).invoke(repository, player);
        return new Balance(((Number) call(stats, "getWorldPoint")).intValue(),
                ((Number) call(stats, "getUnlockedWorldSlot")).intValue());
    }

    boolean chiyogamiActive() throws ReflectiveOperationException {
        Class<?> util = loader.loadClass("me.awabi2048.myworldmanager.util.ChiyogamiUtil");
        return (boolean) util.getMethod("isChiyogamiActive").invoke(util.getField("INSTANCE").get(null));
    }

    Number worldMspt(World world) throws ReflectiveOperationException {
        Class<?> util = loader.loadClass("me.awabi2048.myworldmanager.util.ChiyogamiUtil");
        return (Number) util.getMethod("getWorldMspt", World.class).invoke(util.getField("INSTANCE").get(null), world);
    }

    Number serverMspt() throws ReflectiveOperationException {
        // Avoid MWM's TPS-derived fallback: TPS cannot determine actual processing time.
        Class<?> monitor = loader.loadClass("world.chiyogami.chiyogamilib.monitor.PerformanceMonitor");
        Number nanos = (Number) monitor.getMethod("getFullServerTickNanoTime").invoke(null);
        return nanos == null ? null : nanos.doubleValue() / 1_000_000.0;
    }

    private static Object call(Object object, String method) throws ReflectiveOperationException {
        return object.getClass().getMethod(method).invoke(object);
    }

    record Balance(int points, int slots) {}
}
