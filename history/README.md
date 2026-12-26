# 料理エンジンの開発記録

[初期構想と操作方針](cooking_mod_design_v0.1.md) ・ [バットでの選択とアク取り](cooking_ui_v1.4.md) ・ [現行の説明](../README.md) ・ [配布ファイル照合表](inventory.csv)

料理名を指定せず、食材と操作から何が起きるかを調べるプロジェクト。初期の設計書には未実装の案も含まれる。各版の数値や仮説は当時のもの。

## 目的別の入口

- 鍋から一口までの追跡は [α11](../research411.md)、[カレーの再利用](../research415.md)、[容器の再開](../research416.md) を参照。
- 衣の食感は [吸液](../research424.md)、[二度揚げ](../research425.md)、[断面](../profile426.svg)、[カツ丼の咀嚼](../chew427.csv) の順に読める。
- 食材間の比較は [38品](../results428.csv)、[保水・吸油の仮定](../research429.md)、[交差検証](../cross429.csv) を参照。校正用の測定と検証用の測定を区別する。
- α29 の保水・輸送テストはルートから `python -m unittest test_transport429` で実行。全版の互換性を保証する試験ではない。

## 初期試作

ZIP は当時の配布物そのもの。版ごとに別のフォルダへ展開し、同梱の README を参照。比較画面は HTML をローカルで開く。

| 版 | 主題 | 資料 |
|---|---|---|
| [v0.1](cooking_lab_v0.1.zip) | 最初の調理実験 | [説明](v0.1.md) |
| [v0.2](cooking_lab_v0.2.zip) | 卵炒飯の比較実験 | [説明](v0.2.md) |
| [v0.3](cooking_lab_v0.3.zip) | 調理結果と食べた人の好みを分ける | [説明](v0.3.md) |
| [v0.4](cooking_lab_v0.4.zip) | 料理名を渡さない実験 | [説明](v0.4.md) |
| [v0.5](cooking_lab_v0.5.zip) | 肉の内部と鍋内の物質移動 | [説明](v0.5.md) |
| [v0.6](cooking_lab_v0.6.zip) | 自由な再調理と味の移動 | [説明](v0.6.md) |
| [v0.7](cooking_lab_v0.7.zip) | 微細構造から鍋底まで | [説明](v0.7.md) |
| [v0.8](cooking_lab_v0.8.zip) | 組織と調味成分の移動 | [説明](v0.8.md) |
| [v0.9](cooking_lab_v0.9.zip) | 加熱履歴と組織変化 | [説明](v0.9.md) |
| [v1.0](cooking_lab_v1.0.zip) | 米を炊いて、冷やして、炒める | [説明](v1.0.md) |
| [v1.1](cooking_lab_v1.1.zip) | 炒飯の接触、付着と香り | [説明](v1.1.md) |
| [v1.2](cooking_lab_v1.2.zip) | 一鍋の中のばらつき | [説明](v1.2.md) |
| [v1.3](cooking_lab_v1.3.zip) | 付着・被覆・結合 | [説明](v1.3.md) |
| [v1.4](cooking_lab_v1.4.zip) | 多層構造と組織破壊 | [説明](v1.4.md) |
| [v1.5](cooking_lab_v1.5.zip) | バットとアク取り網 | [説明](v1.5.md) |
| [v1.6](cooking_lab_v1.6.zip) | 分離・乳化・ろ過 | [説明](v1.6.md) |
| [v1.7](cooking_lab_v1.7.zip) | 泡・流動・相反転 | [説明](v1.7.md) |
| [v1.8](cooking_lab_v1.8.zip) | 気泡の形成・合一・破泡・固定 | [説明](v1.8.md) |
| [v1.9](cooking_lab_v1.9.zip) | 小麦生地の粘弾性と成形 | [説明](v1.9.md) |
| [v2.0](cooking_lab_v2.0.zip) | 工程をつなぐJava生地エンジン | [説明](v2.0.md) |
| [v2.1](cooking_lab_v2.1.zip) | 食材と操作から組み立てる料理物理エンジン | [説明](v2.1.md) |
| [v2.2](cooking_lab_v2.2.zip) | 結晶、酸凝固、衣の破壊 | [説明](v2.2.md) |
| [v2.3](cooking_lab_v2.3.zip) | 物理状態からひと口の評価へ | [説明](v2.3.md) |
| [v2.4](cooking_lab_v2.4.zip) | 噛むうちに変わる一口 | [説明](v2.4.md) |

## Git 管理開始後

各版のリンクはその時点のソース、試験、結果を含む固定スナップショット。v2.5〜α16 は配布 ZIP 29本の全ファイルを同じ相対パスで照合した。ZIP の圧縮情報や空ディレクトリは再現対象外。α17〜α29 は Git 履歴から収録。単独配布の [v2.5](compare25.html) と [v2.6](compare26.html) の比較画面も保存した。

| 版 | 変更内容 | 資料 |
|---|---|---|
| [v2.5](https://github.com/code-onigiri/cooking_engine/tree/683d61aec39a0e8d8180deca33d7ac94eefed834) | connect oral mechanics, taste, aroma and panel validation | [ノート](https://github.com/code-onigiri/cooking_engine/blob/683d61aec39a0e8d8180deca33d7ac94eefed834/README.md) |
| [v2.6](https://github.com/code-onigiri/cooking_engine/tree/7af57f914a7cdac27bdb5d14eb961e95996762d8) | model crust and core fragmentation separately and compare oral trajectories | [ノート](https://github.com/code-onigiri/cooking_engine/blob/7af57f914a7cdac27bdb5d14eb961e95996762d8/README.md) |
| [v2.7](https://github.com/code-onigiri/cooking_engine/tree/dd70395ca5b73e8a58db03431517416cf7cf3266) | add MEXT foods, single-vessel experiments and explainable process classification | [ノート](https://github.com/code-onigiri/cooking_engine/blob/dd70395ca5b73e8a58db03431517416cf7cf3266/README.md) |
| [v2.8](https://github.com/code-onigiri/cooking_engine/tree/ae8f17c13822d18501e9bf40324a622533c5e909) | track solid groups and shared liquid, compare cooking steps in a local lab | [ノート](https://github.com/code-onigiri/cooking_engine/blob/ae8f17c13822d18501e9bf40324a622533c5e909/README.md) |
| [v2.9](https://github.com/code-onigiri/cooking_engine/tree/5b4f2db73558eed7d43357927d1ead86044cb8e9) | integrate power-driven cookware, evaporation, pan diagnostics and load trials | [ノート](https://github.com/code-onigiri/cooking_engine/blob/5b4f2db73558eed7d43357927d1ead86044cb8e9/README.md) |
| [v3.0](https://github.com/code-onigiri/cooking_engine/tree/17ca44d9c97362ea7187c4ac46cdb28a7f98783e) | add layered thermal solver, experimental validation and optional batch compaction | [ノート](https://github.com/code-onigiri/cooking_engine/blob/17ca44d9c97362ea7187c4ac46cdb28a7f98783e/README.md) |
| [v3.1](https://github.com/code-onigiri/cooking_engine/tree/011cbaa6c65ff85b1cd4128cd83d178824d07659) | couple pan heat and internal profiles with mass, enthalpy and segmentation checks | [ノート](https://github.com/code-onigiri/cooking_engine/blob/011cbaa6c65ff85b1cd4128cd83d178824d07659/README.md) |
| [v3.2](https://github.com/code-onigiri/cooking_engine/tree/0657efc91de27b9972338cb581747ae8249b3182) | couple per-layer component transport, reactions and thermal balances | [ノート](https://github.com/code-onigiri/cooking_engine/blob/0657efc91de27b9972338cb581747ae8249b3182/README.md) |
| [v3.3](https://github.com/code-onigiri/cooking_engine/tree/928550e73f803aabf729f5b7d55e3a8c51201586) | expose preserved mid-plane layers and account for heat, drip and vapor after slicing | [ノート](https://github.com/code-onigiri/cooking_engine/blob/928550e73f803aabf729f5b7d55e3a8c51201586/README.md) |
| [v3.4](https://github.com/code-onigiri/cooking_engine/tree/df3c81a3f58c31fcaf9d8a540282f069d15122dd) | couple meat mass to thickness, footprint and layer transport | [ノート](https://github.com/code-onigiri/cooking_engine/blob/df3c81a3f58c31fcaf9d8a540282f069d15122dd/README.md) |
| [v3.5](https://github.com/code-onigiri/cooking_engine/tree/627c11ef05559533e5999191ebd3d2cd53e59306) | couple fiber strain and salt retention, benchmark thermal yield against published data | [ノート](https://github.com/code-onigiri/cooking_engine/blob/627c11ef05559533e5999191ebd3d2cd53e59306/research35.md) |
| [v3.6](https://github.com/code-onigiri/cooking_engine/tree/5b67403877a4859e768852e0355122e24ea5761d) | couple tissue water retention, load and reversible liquid exchange | [ノート](https://github.com/code-onigiri/cooking_engine/blob/5b67403877a4859e768852e0355122e24ea5761d/research36.md) |
| [v3.7](https://github.com/code-onigiri/cooking_engine/tree/eff9d4e8b3960b0578d81d23bfecce5c63d16516) | couple solute advection, root diffusivity and extraction with audited flavor markers | [ノート](https://github.com/code-onigiri/cooking_engine/blob/eff9d4e8b3960b0578d81d23bfecce5c63d16516/research37.md) |
| [v4.0-alpha](https://github.com/code-onigiri/cooking_engine/tree/17dd00d56be757e0ac0e8675e2dcbf2b0e201406) | reconcile pan, serving and oral models across 38 dishes | [ノート](https://github.com/code-onigiri/cooking_engine/blob/17dd00d56be757e0ac0e8675e2dcbf2b0e201406/research40.md) |
| [v4.0-alpha2](https://github.com/code-onigiri/cooking_engine/tree/806d5f1c34ff57d31c819b879d08ed79d223861d) | model overlap and wok toss contact, compare rice moisture and regress 38 dishes | [ノート](https://github.com/code-onigiri/cooking_engine/blob/806d5f1c34ff57d31c819b879d08ed79d223861d/research402.md) |
| [v4.0-alpha3](https://github.com/code-onigiri/cooking_engine/tree/2826dfcc84758b567b2ca418064b9d7f0153050c) | integrate heat delivery, steam retention, matrix moisture and contact renewal; regress 38 dishes | [ノート](https://github.com/code-onigiri/cooking_engine/blob/2826dfcc84758b567b2ca418064b9d7f0153050c/research403.md) |
| [v4.0-alpha4](https://github.com/code-onigiri/cooking_engine/tree/e2ae2b26e94eddc3e563b269b1a569e2dc23a1fb) | radial pan heat, interstitial vapour, calibration and 38 meal regressions | [ノート](https://github.com/code-onigiri/cooking_engine/blob/e2ae2b26e94eddc3e563b269b1a569e2dc23a1fb/research404.md) |
| [v4.0-alpha5](https://github.com/code-onigiri/cooking_engine/tree/c5787c6dd5c5b6536bd071414b2d7066f33d7143) | local food groups and contact limits, 38 paired meal trials and Java tick benchmarks | [ノート](https://github.com/code-onigiri/cooking_engine/blob/c5787c6dd5c5b6536bd071414b2d7066f33d7143/research405.md) |
| [v4.0-alpha6](https://github.com/code-onigiri/cooking_engine/tree/4af761df16b9221b7bcaee51978de4b48bacd127) | automatic cohorts, surface regrouping, water transfer and condensation; audit 38 dishes | [ノート](https://github.com/code-onigiri/cooking_engine/blob/4af761df16b9221b7bcaee51978de4b48bacd127/research406.md) |
| [v4.0-alpha7](https://github.com/code-onigiri/cooking_engine/tree/08d03bb9354bb27ceaf9a34067ed7e6d62a52970) | layered food contacts, bonding, separation, structural identification and 27 paired experiments | [ノート](https://github.com/code-onigiri/cooking_engine/blob/08d03bb9354bb27ceaf9a34067ed7e6d62a52970/research407.md) |
| [v4.0-alpha8](https://github.com/code-onigiri/cooking_engine/tree/e4bec3bd06a2463d5deb3a65b7130dff4f1c0cbf) | model wrappers, infiltration, seam failure and layered bites | [ノート](https://github.com/code-onigiri/cooking_engine/blob/e4bec3bd06a2463d5deb3a65b7130dff4f1c0cbf/research408.md) |
| [v4.0-alpha9](https://github.com/code-onigiri/cooking_engine/tree/d1b45bc24f9d1b6184ac5982acf52cfac26c3b9a) | integrate steam, gelatin, pressure, local grip and per-bite sensory response | [ノート](https://github.com/code-onigiri/cooking_engine/blob/d1b45bc24f9d1b6184ac5982acf52cfac26c3b9a/research409.md) |
| [v4.0-alpha10](https://github.com/code-onigiri/cooking_engine/tree/641a3c3f598155dc8483ea0e1270d55db74b9e6f) | track plated liquids, angular heat, cooling and reheating, Java sensory and tick scheduling | [ノート](https://github.com/code-onigiri/cooking_engine/blob/641a3c3f598155dc8483ea0e1270d55db74b9e6f/README.md) |
| [v4.0-alpha11](https://github.com/code-onigiri/cooking_engine/tree/4fb7d5de31e5961efd59b53d53d0dfd318157b9f) | source-resolved transfers, unified inventories, empirical transport and bolus accounting | [ノート](https://github.com/code-onigiri/cooking_engine/blob/4fb7d5de31e5961efd59b53d53d0dfd318157b9f/README.md) |
| [v4.0-alpha12](https://github.com/code-onigiri/cooking_engine/tree/99840c73b5db6dcfb0792b7535bdb919ffc344a4) | radial serving, reaction ledger and time validation | [ノート](https://github.com/code-onigiri/cooking_engine/blob/99840c73b5db6dcfb0792b7535bdb919ffc344a4/README.md) |
| [v4.0-alpha13](https://github.com/code-onigiri/cooking_engine/tree/71a8ac174827990c71a4652ae6931fc79cddbe4f) | cell-level water retention, pan integration and external comparison | [ノート](https://github.com/code-onigiri/cooking_engine/blob/71a8ac174827990c71a4652ae6931fc79cddbe4f/README.md) |
| [v4.0-alpha14](https://github.com/code-onigiri/cooking_engine/tree/8daa6cc0315f127b74d37573ea2f52fe74c7871d) | couple tissue extraction to broth, gel, reheating and bite provenance | [ノート](https://github.com/code-onigiri/cooking_engine/blob/8daa6cc0315f127b74d37573ea2f52fe74c7871d/README.md) |
| [v4.0-alpha15](https://github.com/code-onigiri/cooking_engine/tree/e479e67c409b988f9788778533ff9984197a3c34) | preserve cooked cell graphs across serving and frying, validate pastry and benchmark scheduling | [ノート](https://github.com/code-onigiri/cooking_engine/blob/e479e67c409b988f9788778533ff9984197a3c34/README.md) |
| [v4.0-alpha16](https://github.com/code-onigiri/cooking_engine/tree/ca98df16bd5bb12b5f8fc78031742c3b3d3e45f1) | restartable vessel heating, dough expansion and spatial serving | [ノート](https://github.com/code-onigiri/cooking_engine/blob/ca98df16bd5bb12b5f8fc78031742c3b3d3e45f1/README.md) |
| [v4.0-alpha17](https://github.com/code-onigiri/cooking_engine/tree/519aedd8bdb9a7bcb1949b169f3be23d02505f19) | couple voxel occupancy to heat and moisture transport | [ノート](https://github.com/code-onigiri/cooking_engine/blob/519aedd8bdb9a7bcb1949b169f3be23d02505f19/README.md) |
| [v4.0-alpha18](https://github.com/code-onigiri/cooking_engine/tree/58926973629a9de49f47c20674e61a194eb1964f) | conserve split contact transport and track pocket vapor | [ノート](https://github.com/code-onigiri/cooking_engine/blob/58926973629a9de49f47c20674e61a194eb1964f/README.md) |
| [v4.0-alpha19](https://github.com/code-onigiri/cooking_engine/tree/9f0f5c11f3d760912d27ae967cbe6ea654e1dbbd) | couple cavity evaporation, condensation and latent heat | [ノート](https://github.com/code-onigiri/cooking_engine/blob/9f0f5c11f3d760912d27ae967cbe6ea654e1dbbd/README.md) |
| [v4.0-alpha20](https://github.com/code-onigiri/cooking_engine/tree/3b8ceb46ad76c52d0e8112578d2c537748925ce1) | microgram cavity partition, thermal ledger and restart | [ノート](https://github.com/code-onigiri/cooking_engine/blob/3b8ceb46ad76c52d0e8112578d2c537748925ce1/README.md) |
| [v4.0-alpha21](https://github.com/code-onigiri/cooking_engine/tree/b31cc874577363998d5ee7357c04c9392af2307c) | compositional cooking workflows, reaction history and gas size feedback | [ノート](https://github.com/code-onigiri/cooking_engine/blob/b31cc874577363998d5ee7357c04c9392af2307c/README.md) |
| [v4.0-alpha22](https://github.com/code-onigiri/cooking_engine/tree/b48a8d193a45c91516324dc51d24de4818617c43) | reshape parcels, track cavity rupture and integrate ice melting | [ノート](https://github.com/code-onigiri/cooking_engine/blob/b48a8d193a45c91516324dc51d24de4818617c43/README.md) |
| [v4.0-alpha23](https://github.com/code-onigiri/cooking_engine/tree/9e809708ee324bdf361dba05383be50604f2c288) | layered melting, shared mechanical response and oral fragmentation | [ノート](https://github.com/code-onigiri/cooking_engine/blob/9e809708ee324bdf361dba05383be50604f2c288/README.md) |
| [v4.0-alpha24](https://github.com/code-onigiri/cooking_engine/tree/185317cf567fe50b956f808efb59bd851478742b) | track surface films, drainage, absorption and oral softening | [ノート](https://github.com/code-onigiri/cooking_engine/blob/185317cf567fe50b956f808efb59bd851478742b/README.md) |
| [v4.0-alpha25](https://github.com/code-onigiri/cooking_engine/tree/16acf211d29c06763a112bc216f115df4cbfbd4a) | porous frying, selective diffusion and double fry tests | [ノート](https://github.com/code-onigiri/cooking_engine/blob/16acf211d29c06763a112bc216f115df4cbfbd4a/README.md) |
| [v4.0-alpha26](https://github.com/code-onigiri/cooking_engine/tree/b742b09302e5a891e514e97360ead768283d5452) | layered capillary transport, deformation and fracture probes | [ノート](https://github.com/code-onigiri/cooking_engine/blob/b742b09302e5a891e514e97360ead768283d5452/README.md) |
| [v4.0-alpha27](https://github.com/code-onigiri/cooking_engine/tree/afa8e9fe831d4fa81cb40387f8c4e392d87a6abc) | transient cooking contacts and progressive oral fracture | [ノート](https://github.com/code-onigiri/cooking_engine/blob/afa8e9fe831d4fa81cb40387f8c4e392d87a6abc/README.md) |
| [v4.0-alpha28](https://github.com/code-onigiri/cooking_engine/tree/bca5b2dec1a98e7a0b8271e05bebc0852e6877f5) | cross-food energy checks, starch retention and external benchmarks | [ノート](https://github.com/code-onigiri/cooking_engine/blob/bca5b2dec1a98e7a0b8271e05bebc0852e6877f5/README.md) |
| [v4.0-alpha29](https://github.com/code-onigiri/cooking_engine/tree/af84ace2a9d146af30507b99000828547ef9778c) | shared water retention, oil drainage and held-out species checks | [ノート](https://github.com/code-onigiri/cooking_engine/blob/af84ace2a9d146af30507b99000828547ef9778c/README.md) |
