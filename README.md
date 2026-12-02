# MWM-Placeholder

MyWorldManagerの値をPlaceholderAPI対応プラグインから参照する、サーバー内専用の連携プラグインです。CC-System・MWM本体の変更は不要です。

## 導入

1. Paper 1.21.11以降を対象とします。プラグインのクラス形式はJava 21です。実際のJava要件は利用するPaper / Chiyogami・MWMの要件に従ってください（MWM 26系等ではJava 25が必要です）。Foliaは対象外です。
2. サーバーにPlaceholderAPIを導入します。MyWorldManagerは任意です。MWMを使う場合はCC-SystemなどMWM自身の依存プラグインも必要です。
3. 旧版JARを外し、`MWM-Placeholder-1.3.2.jar` を通常の `plugins/` に配置してサーバーを再起動します。旧版と新版を同時に置かないでください。
4. `/papi parse me %mwm_server_mspt%` で確認します。

eCloudへの申請・公開一覧への掲載・アカウント登録・`/papi ecloud download` は不要です。
プラグインが起動時にサーバー内のPlaceholderAPIへ `mwm` Expansionを自動登録します。
JARを `plugins/PlaceholderAPI/expansions/` へ置く必要はありません。
同じ `mwm` 識別子を使う別のExpansionとは併用できません。登録に失敗した場合はログを出して停止します。
`/papi reload` 後も登録を維持し、無効化時には登録解除します。

## プレースホルダー

| 名前 | 値 |
| --- | --- |
| `%mwm_world_name%` | 表示対象プレイヤーが今いるマイワールドの表示名 |
| `%mwm_world_owner%` | そのマイワールドの所有者名（名前不明時はUUID） |
| `%mwm_player_world_point%` | 表示対象プレイヤーの保有ワールドポイント。整数 |
| `%mwm_player_world_slot%` | 表示対象プレイヤーの解放済みワールドスロット総数。整数。空き枠数ではありません |
| `%mwm_world_mspt%` | 今いるマイワールドの処理時間。ms、数値のみ、小数1桁 |
| `%mwm_server_mspt%` | サーバー全体のtick処理時間。ms、数値のみ、小数1桁 |

## MWM未導入サーバーでの動作（1.3.0以降）

MWMがない、または起動時から無効な場合も、このプラグインとPlaceholderAPIだけで起動します。Paper 1.21.11以降を対象とします。

| 項目 | MWMなしでの値 | BungeeTabListPlus書式 |
| --- | --- | --- |
| ワールド表示名 | Bukkitの実ワールド名（`World.getName()`） | `${viewer mwm_world_name}` |
| ワールドMSPT | 計測連携がないため `N/A` | `${viewer mwm_world_mspt}` |
| サーバーMSPT | Paperの平均tick処理時間。小数1桁 | `${viewer mwm_server_mspt}` |
| 所有者名 | 空文字 | `${viewer mwm_world_owner}` |
| ポイント・スロット | `N/A` | 既存の各書式 |

MWMなしの場合はChiyogamiであってもPaper APIのサーバーMSPTを使用します。
ワールドMSPTの既存のChiyogami計測はMWM経由です。MWM未導入環境向けの独立したワールド計測は実装していません。
計測不能なワールドMSPTをサーバーMSPTや `0` で代用しません。
MWMが有効な場合は従来の登録表示名・競合判定・未登録時の空文字を維持します。
有効なMWMとの連携初期化に失敗した場合もPAPI・サーバーMSPTは動作を続けますが、ワールド表示名は取得不能として空文字にします。
MWMを追加・再有効化する場合はサーバーを再起動してください。実行中のプラグイン再ロードによる依存関係の差し替えは対象外です。

例: `サーバー負荷: %mwm_server_mspt% ms` → `サーバー負荷: 12.3 ms`。

## BungeeTabListPlusから他サーバーのMSPTを表示

1.2.0では、PlaceholderAPIのプレイヤー変数に加え、BungeeTabListPlusのサーバー変数 `mwm_server_mspt` を登録します。
取得対象のバックエンドサーバーにMWM-Placeholderと `BungeeTabListPlus_BukkitBridge` を導入し、再起動してください。
1.3.0以降は取得対象にMyWorldManagerがなくても利用できます。PlaceholderAPIは必須です。閲覧者がいる別のバックエンドへ、表示のためだけに本JARを追加する必要はありません。
プロキシ側には通常どおりBungeeTabListPlusを導入します。プロキシ側へ本JARを配置しないでください。

プロキシ設定のサーバー名が `myworld` の場合、BungeeTabListPlusのタブリスト設定で次のように指定します。

```yaml
components:
  - {text: "&eマイワールドサーバーMSPT: &f${server:myworld mwm_server_mspt} ms"}
```

`myworld` は表示名ではなく、BungeeCordの `servers` に登録したサーバー名へ置き換えてください。

| BTLP書式 | 参照先 |
| --- | --- |
| `${server:myworld mwm_server_mspt}` | 指定したサーバー。閲覧者が他サーバーにいても利用可能 |
| `${viewer server mwm_server_mspt}` | 閲覧者が今いるサーバー |
| `${player server mwm_server_mspt}` | プレイヤー行の対象プレイヤーがいるサーバー |
| `${server mwm_server_mspt}` | `!players_by_server` の `serverHeader` における対象サーバー |
| `${viewer mwm_server_mspt}` | 既存のPlaceholderAPI経由の値。閲覧者が今いるサーバー |

サーバー変数はBTLP専用の連携です。PAPIにサーバー名を付けた `%mwm_server_myworld_mspt%` などの項目を追加したものではありません。
対象サーバーのローカルのMSPTキャッシュをBukkitBridgeがプロキシへ中継します。プレイヤー情報・ワールド情報・ファイルをBTLPの非同期コールバックから取得しません。
接続者がいる対象サーバーをサポートします。BukkitBridgeの通信は対象サーバーの接続プレイヤーを必要とし、無人・切断・停止時の最新値は保証できません。
その場合、表示は空欄や中継側の保持値になる可能性があります。この表示だけでオンライン状態を判断しないでください。
ローカル計測は20 tick更新ですが、他サーバーへの反映にはBukkitBridgeの同期・BTLPの表示更新による遅延も加わります。

起動ログに `Registered BTLP server variable mwm_server_mspt` が出れば登録完了です。
BukkitBridge未導入時はこの連携だけを省略し、通常のPAPI連携は動作します。
API互換性等によりBTLP連携の登録に失敗した場合は警告を出し、PAPI連携は維持します。
BukkitBridgeのプラグイン名は `BungeeTabListPlus` です。API `3.6.7` をprovided依存としてコンパイルし、APIクラスを本JARへ同梱していません。

確認は、取得対象サーバーにプレイヤーを1人接続させ、別サーバーの閲覧者のタブリストで指定先のMSPTが出ることを確かめてください。

MSPTは1 tickの処理時間であり、通信のping、TPS、停止時間そのものではありません。
通常の20 TPSでは1 tickあたり50msが目安ですが、Chiyogamiの並列処理ではサーバー全体とワールド単位の値の意味を区別してください。
TPSからMSPTへの推定変換は行いません。`%mwm_world_tps%` は提供しません。

## 更新・対象外の値

- 同期タスクで20 tickごとに取得し、不変スナップショットを公開します。通常は約1秒、サーバーが遅いとそれ以上になります。
- 表示先プラグインの更新間隔も別途設定してください。ワールド移動・残高変更も次の取得時に反映します。
- PlaceholderAPIのコールバックではMWMやワールドへのアクセス・ファイル読み込みを行わず、非同期の表示先からもキャッシュを参照できます。
- プレイヤー項目はオンラインプレイヤーが対象です。ログインから最初の取得まで、およびオフライン・対象プレイヤー未指定の場合、表示名・所有者は空文字、それ以外は `N/A` です。
- MWMが有効な環境のマイワールド外では表示名・所有者は空文字、ワールドMSPTは `N/A` です。ポイントとスロットは通常どおり取得します。MWMなしの環境は上記の実ワールド名への代替表示になります。
- サーバーMSPTはプレイヤーの指定なしでも利用できます。
- 未知の項目は `null` を返すため、PlaceholderAPI上では元のプレースホルダーが残ります。
- ワールドMSPTはChiyogamiのMWM計測処理を使用し、取得できない場合は `N/A` です。サーバー全体の値で代用しません。
- サーバーMSPTはChiyogamiLibの `getFullServerTickNanoTime()` を優先します。利用不可の場合はPaperの `getAverageTickTime()` を使います。両者の集計期間は各実装に従い、このプラグイン独自の1秒平均ではありません。
- 取得失敗・無効な数値は `N/A` とし、処理の種類ごとに一度だけ警告ログを出します。

## MWMとの互換性

ソース確認対象: `awabi2048/NewMyWorldManager` master、バージョン `26.1112.1`（2026-11-30確認）。
CC-System側には変更・追加の依存関係を設けていません。

ワールド情報は公開API `MyWorldManagerApi.getWorldRepository()` を利用します。
実ワールドキーで `findByWorldKey(...)`、実ワールド名で `findByWorldName(...)` を検索します。
キーで取得できた場合も名前検索を照合し、両者が異なる登録を返す場合は競合として表示しません。
単一結果APIの背後の重複を検出するため、`findAll()` の有効登録一覧でもキー・実名の候補を照合します（一覧取得は更新周期ごとに1回）。
保存キーの完全一致がなければ名前検索の結果を照合し、保存キーの名前部分または `custom_world_name` が実ワールド名と一致し、管理UUID・有効な登録・候補の一意性を確認できる場合に限り「名前による代替取得」として採用します。
1.3.1ではキー検索API自体が補完検索で登録を返す場合にも対応しています。例えば実キー `minecraft:overworld`、保存キー `minecraft:world`、実名 `world` のとき、両検索が同じ有効なスポーン広場を返せば名前による代替取得になります。
キー検索の成功だけで保存キーの完全一致を仮定しません。キー・名前検索が別登録を示す場合、候補が複数ある場合、実名を確認できない場合、隔離された登録は引き続き採用しません。再変換・YAML変更は不要で、この修正が保存キーを書き換えることもありません。
`source_world` や表示名の一致だけでは同一ワールドと判断しません。`custom_world_name` の有無や `source_world: CONVERT` を理由に除外もしません。
MWM管理UUIDとBukkitのUUIDは同一視しません。BukkitのUUIDは同じ更新周期内の実ワールドの重複取得防止にのみ使います。
`stateOf` が `AVAILABLE` の登録だけを採用し、`findAll()` にない検索結果（解除後の古い名前キャッシュなど）も採用しません。
MWMが移行待ち・不正データとして公開一覧から除外した登録を、YAMLなどから復活させる処理はありません。
名前検索でも認識されない場合、一覧に候補があっても採用せず、MWM側の登録・読込・検索仕様の確認が必要な旨を診断へ表示します。
ワールド検索結果は更新周期を越えて保持しません。登録・解除・再読込は次の20 tick更新に反映します。
オーナー名はオンラインプレイヤーの名前とBukkitが保持するオフラインの名前を利用し、外部ネットワーク照会を行いません。
既知名・未解決の両方を最大5分キャッシュし、オンラインになったオーナーの名前は次の更新で反映します。
名前未解決時は従来どおりオーナーUUIDの文字列を返します。閲覧プレイヤー名で代用しません。

## 診断コマンド

対象ワールド内で、OPまたは `mwmplaceholder.admin` 権限を持つプレイヤーが実行します。

```text
/mwmplaceholder diagnose
```

実ワールド名・実キー、キー検索と名前検索それぞれの成否と管理UUID、候補数、候補の表示名・保存キー・`custom_world_name`・`source_world`・オーナーUUID・名前解決状況を表示します。
判定は「正常／名前による代替取得／未登録／競合／MWM API利用不可」です。
診断はその場で公開APIを再照会します。プレースホルダー側は次の定期更新で反映します。
未登録・競合や代替取得について通常の更新ログは出しません。API失敗の詳細は診断で確認できます。
診断・通常取得のいずれもワールドのロード・生成・移行・登録データの保存・保存キーの書き換えは行いません。
代替取得の成功は、保存データの不一致の修復を意味しません。

## ポイント・スロットの取得

ポイントとスロットの専用読み取りAPIがないため、MWMの公開getter
`getPlayerStatsRepository().findByUuid(UUID)`、`getWorldPoint()`、`getUnlockedWorldSlot()` を参照します。
このリポジトリはMWMの内部実装に属し、安定した外部API契約ではありません。
オンラインプレイヤーの読み取りに限定しますが、MWM側のキャッシュがなければ既存の `findByUuid` はファイルを読み、未作成データの初期化保存を行う場合があります。
残高の加算・保存APIは呼びません。

これらの依存は `MwmAdapter` に集約し、MWMのClassLoaderを使って公開メソッドをリフレクションで呼びます。
非公開フィールドへのアクセスは行いません。MWMやChiyogamiLibをこのJARへ同梱しません。
将来MWMが専用の読み取りAPIを公開した場合は、アダプターをそのAPIへ置き換えられます。
MWMの更新時にはこのgetter・モデル・計測処理の互換性を再確認してください。

## ビルド

JDK 21以降、Maven 3.9以降でプロジェクトルートから実行（出力はJava 21互換）:

```sh
mvn clean verify
```

生成先: `target/MWM-Placeholder-1.3.2.jar`。
Paper API・PlaceholderAPI・BungeeTabListPlus APIはprovided依存です。実行時にはサーバー側のものを利用します。

1.3.2ではPaper 1.21.11 APIに対してコンパイルし、`plugin.yml` の最低API宣言も `1.21.11` に変更しました。
1.3.1までの `api-version: 26.1.2` はPaper 1.21.11では `Unsupported API version 26.1.2` として拒否されます。
この修正はJava 26上の古いPaper自身のリフレクション処理による `Unsupported class file major version 70` 警告の修正ではありません。別途、サーバー本体とJavaの互換性を確認してください。

## 確認手順

1. 起動ログで `Registered local mwm placeholders` を確認。
2. マイワールド内で `/papi parse me %mwm_world_name%` と `%mwm_world_owner%` を確認。
3. ポイント・解放済みスロットをMWM画面と比較し、変更から次の更新後に反映されることを確認。
4. マイワールド外へ移動し、ワールド項目の空文字・`N/A` を確認。
5. `%mwm_server_mspt%` が数値になることを確認。誤字の `%mwm_server_mstp%` は1.1.0で削除済みのため展開されません。
6. Chiyogami上でワールドMSPTをMWMの表示と比較。Paper上ではワールドMSPTが `N/A`、サーバーMSPTが数値になることを確認。
7. `/papi reload` 後も利用できること、使用する表示先プラグインで表示が更新されることを確認。

8. admin変換ワールド内で診断を実行し、実キーと保存キー、実名と名前検索の成否を確認。名前による代替取得時も表示名とオーナーが登録内容と一致することを確認。
9. 別の登録とのキー・実名の競合時には表示名・オーナーが空文字となり、診断が「競合」となることを確認。
10. MWMで登録解除・再読込した後、次の更新で表示が変わることを確認。隔離された登録をPlaceholder側から取得しないことを確認。
11. オフラインのオーナー名と未解決時のUUID表示を確認。繰り返し表示してもワールドのロード・保存やログ大量出力が発生しないことを確認。

自動テストは通常取得・admin変換の代替取得・重複キー/名前・検索結果の競合・登録解除/更新・隔離状態・API失敗、名前のキャッシュ、項目解決・誤字削除・対象外の値・数値形式・不変スナップショットを検証します。
BTLPサーバー変数の登録・解除・非同期からの最新スナップショット参照も、APIのテスト用実装で検証します。
MWMなしでの実ワールド名・サーバーMSPT・未取得項目、MWM有効時の失敗を実名で隠さないこと、プラグイン定義でMWMが任意依存になっていることも検証します。
実サーバーでのMWM連携・Chiyogami計測・表示先プラグインの動作確認は別途必要です。

参照:
- https://github.com/awabi2048/NewMyWorldManager
- https://github.com/bea4dev/ChiyogamiLib/tree/793983cef1
- https://wiki.placeholderapi.com/developers/creating-a-placeholderexpansion/
- https://github.com/CodeCrafter47/BungeeTabListPlus/blob/master/api-bukkit/src/main/java/codecrafter47/bungeetablistplus/api/bukkit/ServerVariable.java
- https://github.com/CodeCrafter47/BungeeTabListPlus/wiki/Placeholders
