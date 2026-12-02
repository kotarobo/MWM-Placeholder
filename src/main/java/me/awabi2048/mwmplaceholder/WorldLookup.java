package me.awabi2048.mwmplaceholder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pure identity policy. No Bukkit UUID is ever used as an MWM registration UUID. */
final class WorldLookup {
    enum Status {
        NORMAL("正常"), NAME_FALLBACK("名前による代替取得"), UNREGISTERED("未登録"),
        CONFLICT("競合"), API_UNAVAILABLE("MWM API利用不可");
        final String label;
        Status(String label) { this.label = label; }
    }

    record Registration(UUID id, String name, String key, String customName, String source, UUID owner) {
        boolean matchesName(String actualName) {
            // sourceWorld is a creation source/template, never evidence of runtime identity.
            int colon = key.indexOf(':');
            String folder = colon < 0 ? key : key.substring(colon + 1);
            return actualName.equals(folder) || actualName.equals(customName);
        }
    }

    interface Repository {
        Registration byKey(String key) throws ReflectiveOperationException;
        Registration byName(String name) throws ReflectiveOperationException;
        List<Registration> all() throws ReflectiveOperationException;
        boolean available(UUID id) throws ReflectiveOperationException;
    }

    record Result(String actualName, String actualKey, Registration keyHit, Registration nameHit,
                  boolean keyChecked, boolean nameChecked, List<Registration> candidates,
                  Status status, String reason, Registration selected) {
        Result { candidates = List.copyOf(candidates); }
    }

    static Result resolve(String name, String key, Repository repository) {
        Registration keyHit = null;
        Registration nameHit = null;
        boolean keyChecked = false;
        boolean nameChecked = false;
        List<Registration> candidates = new ArrayList<>();
        try {
            keyHit = repository.byKey(key);
            keyChecked = true;
            // Also check on a key hit: otherwise conflicting name registrations are hidden.
            nameHit = repository.byName(name);
            nameChecked = true;
            List<Registration> all = repository.all();
            for (Registration registration : all) {
                if (key.equals(registration.key()) || registration.matchesName(name)) candidates.add(registration);
            }
            if (keyHit != null) candidates.add(keyHit);
            if (nameHit != null) candidates.add(nameHit);
            candidates = new ArrayList<>(candidates.stream().distinct().toList());
            Map<UUID, Registration> identities = new LinkedHashMap<>();
            for (Registration candidate : candidates) {
                Registration previous = identities.putIfAbsent(candidate.id(), candidate);
                if (previous != null && !previous.equals(candidate)) {
                    return result(name, key, keyHit, nameHit, candidates, Status.CONFLICT,
                            "同一管理UUIDの登録内容が検索経路間で一致しません", null);
                }
            }
            if (identities.size() > 1) {
                return result(name, key, keyHit, nameHit, candidates, Status.CONFLICT,
                        "キー・実名に対応する登録が複数あります", null);
            }
            Registration selected = keyHit != null ? keyHit : nameHit;
            if (selected == null) {
                return result(name, key, keyHit, nameHit, candidates, Status.UNREGISTERED,
                        candidates.isEmpty() ? "公開APIの両検索に登録がありません。隔離・未読込はMWM側でも確認してください"
                                : "候補はありますが公開APIの検索で認識されません。MWM側の登録・読込・検索仕様を確認してください", null);
            }
            if (all.stream().noneMatch(selected::equals)) {
                return result(name, key, keyHit, nameHit, candidates, Status.CONFLICT,
                        "検索結果がfindAllの有効登録に存在しません。古い名前キャッシュの可能性があります", null);
            }
            // MWM may return an alias/name fallback from byKey as well. A key API
            // hit is not evidence that the stored key equals the runtime key.
            boolean exactKeyMatch = keyHit != null && key.equals(selected.key());
            boolean confirmedNameMatch = nameHit != null && nameHit.id().equals(selected.id())
                    && selected.matchesName(name);
            if (!exactKeyMatch && !confirmedNameMatch) {
                return result(name, key, keyHit, nameHit, candidates, Status.CONFLICT,
                        "検索候補が実キー・実名を示していることを確認できません", null);
            }
            if (!repository.available(selected.id())) {
                return result(name, key, keyHit, nameHit, candidates, Status.UNREGISTERED,
                        "MWMの登録状態がAVAILABLEではありません。隔離等の状態を迂回しません", null);
            }
            return result(name, key, keyHit, nameHit, candidates,
                    exactKeyMatch ? Status.NORMAL : Status.NAME_FALLBACK,
                    exactKeyMatch ? "実ワールドキーで一致" : "実ワールド名・管理UUIDから有効な登録を一意に確認。保存キーは修復していません", selected);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            if (keyHit != null && !candidates.contains(keyHit)) candidates.add(keyHit);
            if (nameHit != null && !candidates.contains(nameHit)) candidates.add(nameHit);
            return new Result(name, key, keyHit, nameHit, keyChecked, nameChecked, candidates,
                    Status.API_UNAVAILABLE, error.getClass().getSimpleName() + ": " + error.getMessage(), null);
        }
    }

    private static Result result(String name, String key, Registration keyHit, Registration nameHit,
                                 List<Registration> candidates, Status status, String reason, Registration selected) {
        return new Result(name, key, keyHit, nameHit, true, true, candidates, status, reason, selected);
    }
}
