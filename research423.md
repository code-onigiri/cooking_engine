# α23　局所融解と食感の共有

Java 21、Python。実行順は以下の通り。

```sh
python layers423.py
python trial423.py
python rheology423.py
JAVA_TEST=1 python -m unittest test_texture423 test_shape422 test_workflow421 test_phase420 test_phase419 test_mesh418 test_spatial417 test_parcel415 test_vessel416
python regression407.py
```

## 層数の選択

高脂肪アイス50 g、厚さ12 mmを1〜16層の平板と仮定し、粉、卵、パン粉を重ねた。境界温度180℃、時間刻み0.05秒と0.25秒で40条件。layers423.csv の center と rim は両端のセル温度。異なる分割でセル中心の位置が違うため、bands423.csv では共通の内外各3 mmを幾何学的に平均した。profiles423.csv の深さは衣とアイスの境界から内向き。

|秒|8層 内側 ℃|8層 外側 ℃|8層 氷 g|16層 氷 g|
|---|---:|---:|---:|---:|
|15|-18.00|-7.57|23.04|23.11|
|45|-17.86|16.26|19.38|19.52|
|90|-16.59|49.03|15.00|14.98|
|180|-10.68|67.41|8.37|8.63|

0.05秒刻み。45秒の外側は4層6.36℃、8層16.26℃、16層19.55℃。層数が少ないと融解境界の移動を十分に捉えられない。16層も数値参照で実測ではない。外周の液体は流出しない。調理手順や安全判断には使用しない。

bench423.csv はJavaの64個、1000回の後半500回。stride 4では毎回16個だけを4倍刻みで更新。4層分散は高速だが通常の0.05秒刻みとは異なる。描画・通信・食事・実際のMinecraftは測っていない。8層を評価用の候補とし、既存の既定値は変更していない。

## 物性と操作

texture423.response は由来別成分の質量割合、温度、氷の比率、タンパク質の変性、糊化、軟化、損傷から相対的な硬さと流動パラメータを返す。load は各セルに同じ荷重を仮定し残留厚み、不可逆損傷、熱接触を更新。完全な応力場は解かない。伸ばす操作は厚さ換算のみ。練る操作の接触強化は次回加熱に影響する。損傷をシリアライズし粉砕時に質量平均する。相変化の温度参照は物性評価に使用し、チョコレートの潜熱や結晶多形の履歴を熱計算へは返さない。

eat(mechanics=True) で同じ硬さを一口の質量で重み付けし、噛む力と抵抗の比から細片化を進める。塩分放出の計算はPythonとJavaで照合。20条件各8口。bites423.csv は第4口の記録。押す、伸ばす、練る、噛むの比較は12 Nで加工後、26 Nピークの咀嚼。既存モードは保持。氷の口内融解や実際の嚥下時間の予測は対象外。

## 実測との関係

- [アイス押込み試験](https://patentimages.storage.googleapis.com/c5/09/2b/758c9e0e0fba46/AU733352B2.pdf#page=18) は−18℃、直径15 mmの球、2 mm押込みで試料により約15・18・47 N。18 Nを氷質量比0.51付近の硬さの目安に使った。咀嚼力への変換、二乗則、損傷係数は仮定。
- [モッツァレラ](https://www.sciencedirect.com/science/article/pii/S0958694607000143) の40℃付近の流動化と[チョコレートDSC](https://www.tainstruments.com/applications-notes/optimizing-chocolate-quality-through-cocoa-butter-polymorphism-analysis-by-dsc-ta507/) のV型33.1℃を軟化曲線の中心にした。[牛ゼラチンの総説](https://ift.onlinelibrary.wiley.com/doi/full/10.1111/1541-4337.12967)の6.67%試料のゲル化21.80℃、融解29.47℃を豚由来成分へ仮転用。冷却方向は明示指定。曲線幅と力は未校正。materials423.csv に温度走査、heated423.csv に卵と小麦粉懸濁液の加熱結果を記録。
- [モデルケチャップの流動測定](https://pmc.ncbi.nlm.nih.gov/articles/PMC12408873/) のTP、MS 1.5%、SU 30%の降伏応力、整合係数、指数を使い、せん断速度10/sの見かけ粘度を再計算。差は0.47〜3.41%。公表した係数の再計算であり独立検証ではない。通常のケチャップは別途[乳業ハンドブック](https://asutp.org/Tetra_Pak/Dairy-Processing-Handbook-Tetrapak.pdf#page=48)の降伏応力14 Paを採用。pour423.csv は厚さ2 mm、幅20 mmの一様膜の近似で未校正。流出後の由来別収支を確認した。
