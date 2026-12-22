# cooking_engine v2.6

調理と食べる過程を追う Minecraft 向け研究試作。Python の官能評価層と、従来の Java 21 調理・口内物理エンジンを収録。Mod 本体、食品安全や嚥下の医療用モデルではありません。

## 動かす

Python 3.10 以上の標準ライブラリだけで、保存した14条件を再計算できます。

```sh
python3 cooking_engine.py
python3 compare.py
python3 -m unittest -v
```

生成される results.csv と compare26.html を開いてください。比較画面の破線は咀嚼終了の時刻です。材料・加熱条件から再計算するには JDK 21 と POSIX sh を用意します。

```sh
python3 cooking_engine.py demo.mouth -o custom.csv
JAVA_TEST=1 python3 -m unittest -v
```

demo.csv は demo.mouth を物理エンジンに通した中間出力。compare.py は既定の demo.csv を読みます。Java は試食する部分を集計し、Python は食材の状態から味の強さの目安、破断、内部水分、残香を計算します。通常の .ops、.taste と .mouth も physics/forge24.sh から実行可能。LAB_DETAIL=true で Python 用の列を追加します。LAB_FRACTURE=0 の対照条件では旧46条件、1,863時点の通常出力が v2.4 とバイト単位で一致しました。

### 操作例

```text
@rice
add main rice 100 3 37
add surface salt 0.6 0 37
chew main,surface 6.2 1.2 30 1.5 1
```

add は容器名・素材ID・g・厚みmm・℃。0mmは均一相。chew は食べる部分、一口g、回/秒、終了上限秒、唾液g/分、酵素倍率。食器の中身は消費しません。ゲームでは一口ごとにこれらの引数を操作させる想定はありません。

## v2.6　衣と内部の破砕を分ける

前版では初期厚みが同じなら粒子面積が同じ速さで減少し、衣が割れた後の差が消えていました。今回は各固形物を外層のうち衣が形成された分と残りに分け、別の速さで壊します。[肉の性状と咀嚼を調べたヒト試験](https://pubmed.ncbi.nlm.nih.gov/34486121/) は食感により咀嚼回数・時間が変わるという定性的な参考です。以下の係数や差の向きは同試験から推定したものではありません。

- 各固形物の衣比率 f は外層質量比 × 衣形成度。乾いた衣の壊れやすさ C と湿った衣の抵抗 T は試食開始時の crisp() と toughness() を0〜1に制限した値。
- 衣の破砕速度倍率 R = (1 + g C) / (1 + g T)。係数 g は仮説の強さ。0で従来と同じ、既定は0.5。湿った衣のほうが壊れにくいという仮定を検討するための式です。
- n回相当の咀嚼後の残存比は (1−f) exp(−kn) + f exp(−kRn)。k = ln(9/2.2) / 30.3 は前版の白飯由来。各部分の初期厚みの二乗に残存比を掛けて固形質量で加重平均。破砕率は内部の塩や味成分の放出にも使用します。液体は面積平均から除外します。
- results.csv の blocked は各時点に未達の条件。size は粒子面積、moisture は湿潤、crust は衣、first_chew は最初の咀嚼、scripted は面積のない試料です。limit は実験の時間上限なので、自動終了した時刻と区別してください。

### 係数を変えたときの自動終了時刻（秒）

|とんかつの条件|0（旧版）|0.25|0.5|1|
|---|---:|---:|---:|---:|
|加熱240秒、放置100秒|36|35.5|35|34.5|
|加熱240秒、放置400秒|36|40|44|45秒で未達|
|加熱360秒、放置100秒|36|34.5|34|33|
|加熱150秒、放置100秒|36|39.5|43|45秒で未達|

すべての条件で最後まで残った制約は粒子面積です。差が出ることは確認できましたが、現実の時間差の証明にはなりません。白飯は全設定で25.25秒。厚みをそのまま一口の大きさに使うため、大きなパンの咀嚼時間には引き続き過大評価のおそれがあります。

```sh
python3 cooking_engine.py demo.mouth --fracture 0 -o control.csv
python3 sweep.py
python3 compare.py
node smoke.js
```

sweep.py は14条件と4係数の組合せを sensitivity.csv に保存。比較画面は同梱の demo.csv と sensitivity.csv を読み、2条件の時間軸と縦軸を共有します。独自レシピの結果は CLI の CSV で確認できます。smoke.js はNode上の簡易DOMで14×14組の描画処理を検査します。

## 共通モデル

- 味覚は[単一溶質の官能評価](https://pmc.ncbi.nlm.nih.gov/articles/PMC5390504/)の5種各3点に対する対数濃度補間。密度1kg/L相当でショ糖、塩、クエン酸、カフェイン、添加MSG一水和物を換算。濃度0の出力は0、非ゼロの範囲外は空欄。麦芽糖や天然のうま味は別列。[混合による抑制](https://pubmed.ncbi.nlm.nih.gov/?term=Taste+mixture+interactions+suppression+additivity+predominance+sweetness)の可能性はフラグのみ。知覚閾値や辛味・清涼感・渋味の定量モデルは未導入。
- 反応香は褐変の累積値とタンパク質からピラジンの仮想生成量を計算。脂質量による保持、破砕による放出、鼻側からの排出、順応を近似。香りの総信号は任意単位。[東坡肉の香気分析](https://www.mdpi.com/2304-8158/14/7/1084)を参考にしたが、個別生成収率は未測定。oav 関数には同じ単位と媒体の実測濃度・閾値が必要。仮想生成量を実測OAVに変換していない。
- 噛み始めの衣の破断は v2.4 を継承。内部水分、タンパク質、変性率と咀嚼回数から一部が放出される量を推定。水は新たに足さない。噛み応えと弾力は粒子面積・軟化・糊化・湿潤の相対指標。粘弾性や肉汁の実測値ではない。
- [白飯の研究](https://pmc.ncbi.nlm.nih.gov/articles/PMC8646128/)の嚥下時平均面積2.2mm²を暫定的な基準に採用。咀嚼1回以上、湿潤比0.08以上、衣指標0.15未満が揃った最初の出力時点で auto。条件未達や液体は limit。後者は嚥下を観測したという意味を持たない。Pythonが集計を打ち切る仕組みで、Javaの事前計算自体は上限まで行う。
- [残香の研究](https://doi.org/10.1088/1752-7155/10/3/036005)を踏まえて終了後20秒も追跡。残留率8%、半減期6秒、順応時定数8秒は実験用仮定。--half-life と --partition で感度を調べられる。嚥下直後の呼気による急上昇はまだ含まない。

### とんかつの比較

豚肉120g、粉10g、卵20g、パン粉25gを使い、付着量は調理モデルで決定。180℃設定の油で240秒加熱して4mmに切った計算例。100秒放置では衣指標が開始0.722から1秒後0.101へ、内部水分の累積放出量は1秒0.015g、5秒0.252g、10秒0.375g。400秒放置では開始時の衣指標が0。v2.6の終了時刻は上表の通り。実際の調理指示や試食結果ではない。

## 試食データと検証

```sh
python3 -m pip install -r requirements-research.txt
python3 research.py
```

research.py のみ外部データをダウンロードし、チェックサムを確認します。上流が変更された場合は停止。生の回答は .cache/ 内に限り、配布物に含めません。分析では製品別に平均を取り、1製品を丸ごと除外して残りだけで標準化とリッジ回帰を実行。正則化係数1、切片は罰則外。各製品の重みは均等です。

|対象|有効な総合評価|製品数|平均だけのMAE|回帰MAE|
|---|---:|---:|---:|---:|
|ニンジン 1〜7|1,233|12|0.2914|0.0952|
|揚げモッツァレラ 1〜9|1,284|8|0.3601|0.5705|

[デンマークのニンジン](https://rdrr.io/cran/lmerTest/man/carrots.html)は甘味、苦味、歯応えの官能平均を説明変数に使用。103人、総合評価の欠損3件を除外。同じ消費者集団の評定なので未知の個人への予測試験ではありません。[Sensometric Society](https://sensometric.org/datasets) の Fried Mozarella Cheese Sticks は161人、説明変数は別表の衣のサクサク感、硬さ、水分放出、塩味。出典 Meullenet, Xiong & Findlay (2007), Multivariate and Probabilistic Analyses of Sensory Science Problems, Wiley-Blackwell。製品ごとの尺度が違うので表の誤差は同一行内で比較してください。

panel_estimate('carrot', Sweetness=3.4, Bitter=2.3, Crisp=3.4) は当該調査の製品平均尺度を受け取ります。範囲外と、平均基準に負けたモッツァレラは None。物理指標と官能尺度を対応付ける同一試料がないため、この回帰をゲームの総合点に使用していません。2,517件は回答件数。独立した製品数は20です。

旧版の主要な校正資料は[米の糖化](https://www.sciencedirect.com/science/article/pii/S2590157525002743)、[ジャムの鼻側香気](https://pmc.ncbi.nlm.nih.gov/articles/PMC10979429/)、[うま味成分](https://jn.nutrition.org/article/S0022-3166(22)14010-1/fulltext)、[ショ糖・チョコの図からの概読値](https://repository.nottingham.ac.uk/server/api/core/bitstreams/2c302b82-958a-42a7-88ba-e393c2817fdc/content#page=79)。成分表には近似素材を含みます。
