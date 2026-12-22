"""Offline cooking and first-bite explorer."""
import csv
import json
from pathlib import Path

root=Path(__file__).parent

def load(name):
    with (root/(name+'409.csv')).open() as f:
        return list(csv.DictReader(f))

rows=load('results')
samples=load('curves')
for r in rows:
    r['points']=[[round(float(s[k]),4) for k in ['released_mg','force_N','C','saliva_mg','salt_pct','signal','resistance']]
                 for s in samples if (s['dish'],s['variant'])==(r['dish'],r['variant'])]
page="""<!doctype html><html lang="ja"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>小籠包の一口 ｜ Cooking Engine α9</title>
<style>
*{box-sizing:border-box}body{max-width:940px;margin:auto;padding:36px 4%;background:#f6f3ea;color:#203935;font:16px/1.7 system-ui}
header,article,.split{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}
header{border-bottom:1px solid #b2bdb0;letter-spacing:2px;font-size:12px;font-weight:700}
h1{font-size:clamp(26px,5vw,42px);line-height:1.35;margin:22px 0 6px;letter-spacing:.02em}
h2{font-size:19px;margin:0 0 10px}small,p{color:#536960}small{font-size:13px}
section{background:white;padding:clamp(14px,3vw,28px);border-radius:17px;margin:18px 0}
select,button{font:inherit;color:#164d45;background:white;border:1px solid #abc0b5;border-radius:9px;padding:6px 12px}
button{cursor:pointer;background:#164d45;color:white}strong{color:#ae4619}input{width:100%;accent-color:#b85220}svg{width:100%;display:block}
article div{flex:1;min-width:110px}b{display:block;font-size:22px;line-height:1.4;font-variant-numeric:tabular-nums}label{font-size:14px}
#meter{height:12px;border-radius:8px;background:#eee9de;margin:12px 0;overflow:hidden}#fill{height:100%;background:#d46e31}
#stamp{color:#ab441b;font-weight:700}p{margin:8px 0}#stats{margin:10px 0}#detail{font-size:14px}
</style>
<header><span>COOKING ENGINE　/　α9</span><span>調理物理実験　09</span></header>
<h1>皮を噛むと、いつ汁が出る？</h1>
<p>蒸している間の変化と、食べ始めてからの変化を、別々の時間軸で追えます。</p>
<section><h2>01　蒸し調理 ｜ 標準の小籠包 8個分</h2>
<article id="cook"></article><div id="meter"><div id="fill"></div></div>
<input id="heat" type="range" min="0" max="11" value="5" aria-label="加熱の観測点">
<small>60〜360秒の12観測点。橙色は融解率。具の内部平均温度から計算しています。</small></section>
<section><div class="split"><h2>02　一口目の放出量</h2><select id="case" aria-label="比較条件"></select></div>
<p id="summary"></p>
<div class="split"><small>緑　噛む力（相対）　<strong>橙　0.1秒ごとの汁量（相対）</strong></small><button id="jump">ピークを見る</button></div>
<svg id="chart" viewBox="0 0 700 150" role="img" aria-label="力と液体放出の時間変化"></svg>
<input id="time" type="range" min="0" value="4" aria-label="口に入れてからの時間">
<div class="split"><span id="stamp"></span><small id="end"></small></div>
<article id="stats"></article><p id="detail"></p>
<small>各線は条件ごとに最大値を揃えています。量の比較には数値を使ってください。汁量は煮こごり・対照の水に由来する推定値です。餃子とカツ丼にはこの追跡対象を加えていません。</small></section>
<small>研究試作　／　加熱途中の条件も含む仮想試験です。破断時刻・流出量・香り・嚥下の推定は実物で未検証です。</small>
<script>
const [steam,data]=PAYLOAD, $=id=>document.getElementById(id), heat=$('heat'),pick=$('case'),time=$('time')
const tile=(k,v)=>'<div><small>'+k+'</small><b>'+v+'</b></div>',gram=n=>(n/1000).toFixed(3)+' g'
function cook(){
 const x=steam[+heat.value]
 $('cook').innerHTML=tile('経過',x.sec+' 秒')+tile('内部平均',x.mean_C+' ℃')+tile('融解率',(+x.melt*100).toFixed(1)+' %')+tile('融けた水分',gram(x.liquid_mg))
 $('fill').style.width=(100*x.melt)+'%'
}
pick.innerHTML=data.map((r,i)=>'<option value="'+i+'">'+r.dish+'　'+r.variant+'</option>').join('')
function draw(){
 const r=data[+pick.value], a=r.points,i=+time.value,p=a[i]
 let diff=a.map((x,j)=>x[0]-(j?a[j-1][0]:0))
 function line(v,c){
  const max=Math.max(.001,...v)
  return '<polyline fill="none" stroke="'+c+'" stroke-width="2" points="'+v.map((x,j)=>(700*j/(v.length-1))+','+(144-138*x/max)).join(' ')+'"/>'
 }
 const x=700*i/(a.length-1)
 $('chart').innerHTML=line(a.map(z=>z[1]),'#569989')+line(diff,'#d35c20')+'<path stroke="#212d29" stroke-dasharray="4 3" d="M'+x+' 0v150"/>'
 $('stamp').textContent=(i/10).toFixed(1)+' 秒'
 $('end').textContent='嚥下判定 '+r.swallow_s+' 秒'
 $('stats').innerHTML=tile('噛む力',p[1].toFixed(1)+' N')+tile('直近 0.1 秒',gram(diff[i]))+tile('累計放出',gram(p[0]))+tile('食塊温度',p[2].toFixed(1)+' ℃')
 $('detail').textContent='唾液 '+p[3]+' mg　推定塩分 '+p[4].toFixed(3)+' %　香り指標 '+p[5].toFixed(3)+'　抵抗指標 '+p[6].toFixed(3)
}
function select(){
 const r=data[+pick.value]
 $('summary').textContent=({bite:r.rupture_s+' 秒で皮が破断',lift:'つまんだ時点で破断',cooking:'加熱中に破断',unwrapped:'包みなし'})[r.event]+'　口に入る前にこぼれた水 '+gram(r.spilled_water_mg)+'　剥がれた衣の残量 '+gram(r.flakes_mg)
 time.max=r.points.length-1
 time.value=Math.round(10*r.peak_s)
 draw()
}
heat.oninput=cook;time.oninput=draw;pick.onchange=select;$('jump').onclick=select;cook();select()
</script></html>"""
(root/'compare409.html').write_text(page.replace('PAYLOAD',json.dumps([load('steam'),rows],ensure_ascii=False,separators=(',',':'))))
