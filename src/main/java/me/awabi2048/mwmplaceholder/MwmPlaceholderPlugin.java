package me.awabi2048.mwmplaceholder;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class MwmPlaceholderPlugin extends JavaPlugin {
    private volatile PlaceholderValues values = PlaceholderValues.EMPTY;
    private final Set<String> warned = new HashSet<>();
    private MwmAdapter adapter;
    private Plugin mwm;
    private MwmExpansion expansion;
    private boolean registered;
    private BukkitTask refresh;
    private AutoCloseable btlpHook;
    private final OwnerNames owners = new OwnerNames(id -> Bukkit.getOfflinePlayer(id).getName(), System::nanoTime);

    @Override public void onEnable() {
        mwm = getServer().getPluginManager().getPlugin("MyWorldManager");
        if (mwm != null && mwm.isEnabled()) {
            try { adapter = new MwmAdapter(mwm); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                warn("MWM integration initialization", error);
            }
        } else {
            getLogger().info("MyWorldManager is absent or disabled; using Bukkit world names and Paper server MSPT.");
        }
        try {
            expansion = new MwmExpansion(this);
            if (!expansion.register()) throw new IllegalStateException("Could not register mwm expansion; check for an identifier conflict");
            registered = true;
            refreshValues();
            refresh = getServer().getScheduler().runTaskTimer(this, this::refreshValues, 20L, 20L);
            registerBtlpHook();
            getLogger().info("Registered local mwm placeholders (20-tick refresh). No eCloud registration is required.");
        } catch (RuntimeException | LinkageError error) {
            getLogger().log(Level.SEVERE, "Cannot initialize MWM-Placeholder", error);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    PlaceholderValues values() { return values; }

    private void registerBtlpHook() {
        if (!getServer().getPluginManager().isPluginEnabled("BungeeTabListPlus")) return;
        try {
            btlpHook = new BtlpMsptHook(this, () -> values.serverMspt());
            getLogger().info("Registered BTLP server variable mwm_server_mspt. Use ${server:<server-name> mwm_server_mspt}.");
        } catch (RuntimeException | LinkageError error) {
            // Optional integration failure must not take down the PAPI expansion.
            getLogger().log(Level.WARNING, "Cannot register BTLP server MSPT variable; PlaceholderAPI remains available", error);
        }
    }

    private void refreshValues() {
        boolean mwmEnabled = mwm != null && mwm.isEnabled();
        boolean mwmAvailable = mwmEnabled && adapter != null;
        boolean chiyogami = false;
        try { chiyogami = mwmAvailable && adapter.chiyogamiActive(); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError error) { warn("Chiyogami detection", error); }
        String serverMspt = PlaceholderValues.UNAVAILABLE;
        if (chiyogami) {
            try { serverMspt = PlaceholderValues.mspt(adapter.serverMspt()); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError error) { warn("Chiyogami server MSPT", error); }
        }
        if (serverMspt.equals(PlaceholderValues.UNAVAILABLE)) {
            serverMspt = PlaceholderValues.mspt(Bukkit.getAverageTickTime());
        }

        Map<UUID, PlaceholderValues.PlayerValues> players = new HashMap<>();
        Map<UUID, WorldValues> worlds = new HashMap<>();
        owners.prune();
        for (Player player : getServer().getOnlinePlayers()) owners.remember(player.getUniqueId(), player.getName());
        WorldLookup.Repository repository = mwmAvailable ? adapter.worlds() : null;
        for (Player player : getServer().getOnlinePlayers()) {
            final boolean active = chiyogami;
            WorldValues world = worlds.computeIfAbsent(player.getWorld().getUID(),
                    id -> readWorld(player.getWorld(), active, repository, mwmEnabled));
            String points = PlaceholderValues.UNAVAILABLE;
            String slots = PlaceholderValues.UNAVAILABLE;
            try {
                if (mwmAvailable) {
                    MwmAdapter.Balance balance = adapter.balance(player.getUniqueId());
                    points = Integer.toString(balance.points());
                    slots = Integer.toString(balance.slots());
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) { warn("player balance", error); }
            players.put(player.getUniqueId(), new PlaceholderValues.PlayerValues(
                    world.name(), world.owner(), world.mspt(), points, slots));
        }
        values = new PlaceholderValues(serverMspt, players);
    }

    private WorldValues readWorld(World world, boolean chiyogami, WorldLookup.Repository repository, boolean mwmEnabled) {
        if (repository == null) {
            // Do not mask an incompatible enabled MWM as a valid unmanaged world.
            return new WorldValues(WorldFallback.name(world.getName(), mwmEnabled), "", PlaceholderValues.UNAVAILABLE);
        }
        try {
            WorldLookup.Result lookup = WorldLookup.resolve(world.getName(), world.getKey().toString(), repository);
            WorldLookup.Registration info = lookup.selected();
            if (info == null) return new WorldValues("", "", PlaceholderValues.UNAVAILABLE);
            String owner = owners.name(info.owner());
            String mspt = PlaceholderValues.UNAVAILABLE;
            if (chiyogami) {
                try { mspt = PlaceholderValues.mspt(adapter.worldMspt(world)); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError error) { warn("world MSPT", error); }
            }
            return new WorldValues(info.name(), OwnerNames.display(info.owner(), owner), mspt);
        } catch (RuntimeException | LinkageError error) {
            warn("world metadata", error);
            return new WorldValues("", "", PlaceholderValues.UNAVAILABLE);
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("mwmplaceholder.admin")) {
            sender.sendMessage("このコマンドを使用する権限がありません。");
            return true;
        }
        if (args.length != 1 || !args[0].equalsIgnoreCase("diagnose")) {
            sender.sendMessage("使い方: /mwmplaceholder diagnose（対象ワールド内で実行）");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("対象ワールド内のプレイヤーが実行してください。");
            return true;
        }
        World world = player.getWorld();
        if (adapter == null || mwm == null || !mwm.isEnabled()) {
            boolean mwmEnabled = mwm != null && mwm.isEnabled();
            sender.sendMessage("MWM-Placeholder 診断");
            sender.sendMessage("実ワールド名: " + world.getName());
            sender.sendMessage("実ワールドキー: " + world.getKey());
            sender.sendMessage("判定: MWM API利用不可（" + (mwmEnabled ? "連携初期化失敗" : "MWM未導入／無効") + "）");
            sender.sendMessage("表示ワールド名: " + WorldFallback.name(world.getName(), mwmEnabled));
            sender.sendMessage("ワールドMSPT: N/A / サーバーMSPT: " + values.serverMspt());
            return true;
        }
        WorldLookup.Result result = WorldLookup.resolve(world.getName(), world.getKey().toString(), adapter.worlds());
        sender.sendMessage("MWM-Placeholder 診断");
        sender.sendMessage("実ワールド名: " + result.actualName());
        sender.sendMessage("実ワールドキー: " + result.actualKey());
        sender.sendMessage("キー検索: " + hit(result.keyChecked(), result.keyHit()));
        sender.sendMessage("名前検索: " + hit(result.nameChecked(), result.nameHit()));
        sender.sendMessage("判定: " + result.status().label);
        sender.sendMessage("理由: " + result.reason());
        sender.sendMessage("候補数: " + result.candidates().size());
        for (WorldLookup.Registration candidate : result.candidates()) {
            sender.sendMessage("MWM管理UUID: " + candidate.id());
            sender.sendMessage("登録表示名: " + candidate.name());
            sender.sendMessage("保存ワールドキー: " + candidate.key());
            sender.sendMessage("保存元ワールド名 (custom_world_name): " + candidate.customName());
            sender.sendMessage("作成元 (source_world): " + candidate.source());
            sender.sendMessage("オーナーUUID: " + candidate.owner());
            try {
                String owner = owners.name(candidate.owner());
                sender.sendMessage("オーナー名: " + (owner == null ? "未解決（表示はUUID）" : owner + "（解決済み）"));
            } catch (RuntimeException error) {
                sender.sendMessage("オーナー名: 取得不能 (" + error.getClass().getSimpleName() + ")");
            }
        }
        sender.sendMessage("読取診断のみです。ロード・生成・移行・保存キーの修正は行いません。");
        return true;
    }

    private static String hit(boolean checked, WorldLookup.Registration registration) {
        return !checked ? "利用不可／未実行" : registration == null ? "該当なし" : "成功 " + registration.id();
    }

    private void warn(String operation, Throwable error) {
        if (warned.add(operation)) getLogger().log(Level.WARNING, "Cannot read " + operation + "; unavailable values will be returned", error);
    }

    @Override public void onDisable() {
        if (refresh != null) refresh.cancel();
        if (btlpHook != null) {
            try { btlpHook.close(); }
            catch (Exception | LinkageError error) { warn("BTLP unregister", error); }
            btlpHook = null;
        }
        if (registered && expansion != null) expansion.unregister();
        registered = false;
        values = PlaceholderValues.EMPTY;
        owners.clear();
    }

    private record WorldValues(String name, String owner, String mspt) {}
}
