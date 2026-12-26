import csv,json
from pathlib import Path

root=Path(__file__).parent
def read(name):
    with (root/name).open() as f:return list(csv.DictReader(f))

(root/'compare416.html').write_text("""<!doctype html><html lang="ja"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>カレーを包む、載せる | α16</title>
<style>
body{max-width:980px;margin:4% auto;background:#f8f5ed;color:#302824;font:16px/1.65 system-ui;padding:0 4%}
small{letter-spacing:.1em;color:#86511a}h1{font-size:clamp(24px,5vw,44px);margin:.25em 0}
section{display:grid;grid-template-columns:repeat(auto-fit,minmax(285px,1fr));gap:18px}
article{background:white;padding:20px;border-radius:16px}select{font:inherit;font-weight:bold;padding:8px;width:100%;background:#fffaf0;border:1px solid #b8a997;border-radius:7px}
.chart{display:flex;align-items:end;height:190px;gap:5px;border-bottom:1px solid #888;margin-top:18px}
.bar{flex:1;text-align:center;font-size:12px}.bar div{background:#edc589}.bar div+div{background:#a74722}
dl{display:grid;grid-template-columns:auto auto}dd{text-align:right;font-variant-numeric:tabular-nums}p{max-width:46em}
</style><small>COOKING ENGINE　/　4.0 α16</small><h1>カレーを包む、載せる</h1>
<p>同じ鍋から38 gずつ取り分け、左端から8口に分けて食べます。条件を切り替えると、一口ごとの具の量を比較できます。</p>
<b style="color:#a74722">■ カレー層</b>　<b style="color:#ad7220">■ 生地層</b>　数字はカレー層の重さ（g）<section></section>
<p>4口目で保存し、残りを復元。全条件で縦軸は共通です。層を移動した水や糖は移動先に含みます。温度は加熱後120秒時点の計算値です。</p>
<p>「浅い傷」と「左寄り＋浅い傷」を比べると、同じ傷でも具に届くかどうかで漏れ方が変わります。亀裂の進み方と漏出量は未校正です。</p>
<script>const rows=ROWS,bites=BITES;
for(let index of [0,1]){
 let panel=document.createElement('article');document.querySelector('section').append(panel);
 let s=document.createElement('select'),detail=document.createElement('div');panel.append(s,detail);
 s.setAttribute('aria-label','比較条件 '+(index+1));
 rows.forEach(r=>s.add(new Option(r.case)));s.selectedIndex=index;
 s.onchange=()=>{
 let r=rows[s.selectedIndex],g=n=>(n/1000).toFixed(2)+' g';
 detail.innerHTML='<div class="chart">'+bites.filter(b=>b.case===r.case).map(b=>
 '<div class="bar">'+(b.core_mg/1000).toFixed(1)+'<div style="height:'+(b.food_mg-b.core_mg)/100+'px"></div><div style="height:'+b.core_mg/100+'px"></div></div>').join('')+'</div><dl>'+
 Object.entries({'最初の4口の具':g(r.first_half_core_mg),'仕上がり':g(r.mass_mg),'蒸発':g(r.vapor_mg),'吸油':g(r.oil_mg),'漏出':g(r.leak_mg),'具と生地の境界':r.interface_C+' ℃','発酵時の体積比':(+r.volume).toFixed(2)+' 倍','投入元別の最大誤差':r.origin_error_mg+' mg'}).map(([k,v])=>'<dt>'+k+'</dt><dd>'+v+'</dd>').join('')+'</dl>';
 };s.onchange();
}</script></html>""".replace('ROWS',json.dumps(read('results416.csv'),ensure_ascii=False)).replace('BITES',json.dumps(read('bites416.csv'),ensure_ascii=False)))
