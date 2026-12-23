import csv
import json
from pathlib import Path

root=Path(__file__).parent
def data(name):
    with (root/(name+'410.csv')).open() as f:
        return list(csv.DictReader(f))

results=data('results')
liquids=data('liquids')
for r in results:
    r['source']={}
    for q in liquids:
        if q['dish']==r['dish'] and q['condition']==r['condition'] and q['kind']=='free':
            k=q['source']
            r['source'][k]=r['source'].get(k,0)+int(q['mg'])
page="""<!doctype html><html lang="ja"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>冷めた料理を温め直す ｜ Cooking Engine α10</title>
<style>
body{margin:32px auto;background:#f6f3eb;color:#173933;font:16px/1.65 system-ui;max-width:900px;padding:0 4%}
header{font-weight:700;letter-spacing:.16em;font-size:12px;border-bottom:1px solid #bac7bd}
h1{font-size:clamp(24px,5vw,38px);margin-bottom:4px}h2{font-size:18px}
p,small{color:#48635c}section{background:white;padding:20px;border-radius:16px;margin-top:16px}
select,button{border:1px solid #b2c3ba;border-radius:8px;padding:7px;background:white;font:inherit;color:#18493f;max-width:100%}
button{cursor:pointer}button[aria-pressed=true]{background:#18493f;color:white}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(125px,1fr));gap:12px;margin:16px 0}
b{display:block;font-size:21px}table{font-size:14px;width:100%;text-align:right;border-collapse:collapse;white-space:nowrap}
td,th{padding:7px;border-bottom:1px solid #e6eae4}td:first-child,th:first-child{text-align:left}
.on{background:#e0eee8}.wrap{overflow:auto}.bar{height:16px;display:flex;border-radius:6px;overflow:hidden}strong{color:#a1431b}
</style><header>COOKING ENGINE　／　α10</header>
<h1>冷めた料理を温め直す</h1><p>料理と条件を選ぶと、内部と外側の温度、一口目の汁、皿全体の液体の由来を比較できます。</p>
<section><select id="dish" aria-label="料理"></select> <select id="cond" aria-label="条件"></select>
<div id="metric" class="grid"></div><h2>皿の中で移動できる水分と脂</h2>
<div class="bar" id="bar"></div><div id="legend" class="grid"></div>
<small>水分の由来は調理完了時に推定。脂は別集計。汁のピークは一口目の0.1秒あたりの最大量です。</small>
<div class="wrap"><table id="foods"></table></div>
<small>冷却は5℃の環境に30分。再加熱は冷却後。蒸し直しは100℃・5分、乾式は165℃・4分を基本に、各10分も比較。英語の形状条件は厚さを±35%変えた別試験です。調理指示には使えません。</small></section>
<section><h2>Java 調理負荷　／　1ティックの95パーセンタイル</h2>
<button id="small">食材 2 群</button> <button id="large">食材 8 群</button>
<div id="bench"></div><small>単一JVMの調理計算のみ。目盛の上限は50 ms。10 Hzでは交互に半数の鍋を処理しています。Minecraft本体と食事計算の負荷は除外しています。</small></section>
<script>
const [rows,perf]=PAYLOAD,$=x=>document.getElementById(x),d=$('dish'),c=$('cond')
const options=v=>v.map(x=>'<option>'+x+'</option>').join('')
d.innerHTML=options([...new Set(rows.map(x=>x.dish))])
function dishes(){return rows.filter(x=>x.dish===d.value)}
function change(){c.innerHTML=options(dishes().map(x=>x.condition));c.value=dishes()[0].condition;render()}
function tile(k,v){return '<div><small>'+k+'</small><b>'+v+'</b></div>'}
function render(){
 const list=dishes(),r=list.find(x=>x.condition===c.value)
 $('metric').innerHTML=tile('内層平均',r.core_C+' ℃')+tile('外層平均',r.outer_C+' ℃')+tile('一口目の汁',r.liquid_mg/1000+' g')+tile('汁のピーク',r.peak_mg/1000+' g')+tile('サクサク感指数',r.crisp)
 const total=Object.values(r.source).reduce((s,x)=>s+x,0),keys=Object.keys(r.source),names={meat:'肉',stock:'出汁',aspic:'煮こごり',other:'その他',fat:'脂',sauce:'調味液'},colors={meat:'#9c4831',stock:'#797caa',aspic:'#14644b',other:'#697274',fat:'#cc9031',sauce:'#96628f'}
 $('bar').innerHTML=keys.map(k=>'<i style="background:'+colors[k]+';width:'+100*r.source[k]/(total||1)+'%"></i>').join('')
 $('legend').innerHTML=keys.map(k=>tile('<span style="color:'+colors[k]+'">●</span> '+names[k],r.source[k]/1000+' g')).join('')
 $('foods').innerHTML='<tr><th>条件</th><th>内層 ℃</th><th>外層 ℃</th><th>汁 g/口</th><th>サクサク感</th><th>蒸発 g</th></tr>'+list.map(x=>'<tr class="'+(x===r?'on':'')+'"><td>'+[x.condition,x.core_C,x.outer_C,x.liquid_mg/1000,x.crisp,x.evap_mg/1000].join('</td><td>')+'</td></tr>').join('')
}
function bench(n){
 $('small').setAttribute('aria-pressed',n===2);$('large').setAttribute('aria-pressed',n===8)
 $('bench').innerHTML=perf.filter(x=>+x.solids===n).map(x=>'<div>'+x.vessels+' 器具　'+x.hz+' Hz　<strong>'+Number(x.p95_ms).toFixed(2)+' ms</strong></div><div class="bar" style="background:#eee"><i style="background:'+(x.hz==='20'?'#bd632d':'#14644b')+';width:'+Math.min(100,x.p95_ms*2)+'%"></i></div>').join('')
}
d.onchange=change;c.onchange=render;$('small').onclick=()=>bench(2);$('large').onclick=()=>bench(8);change();bench(8)
</script></html>"""
(root/'compare410.html').write_text(page.replace('PAYLOAD',json.dumps([results,data('bench')],ensure_ascii=False)))
