import csv
import json
from pathlib import Path

root=Path(__file__).parent
def read(name):
    with (root/name).open() as f:
        return list(csv.DictReader(f))

data=read('results408.csv')
events=read('bites408.csv')
for row in data:
    row['events']=[[int(e['water_mg']),int(e['salt_mg'])] for e in events
                   if (e['dish'],e['variant'])==(row['dish'],row['variant'])]
page="""<!doctype html><html lang="ja"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>包む・浸す・噛む ｜ Cooking Engine α8</title>
<style>
body{margin:4vw auto;padding:0 5vw;max-width:900px;background:#f7f4ea;color:#183931;font:16px/1.7 system-ui}
small,label{color:#52675b} h1{font-size:clamp(26px,5vw,45px);letter-spacing:.04em;margin:8px 0}
select,button{font:inherit;padding:6px 14px;border:1px solid #9aa89e;border-radius:10px;background:white;color:inherit}
section{padding:20px;border-radius:18px;background:white;margin:20px 0} input{width:100%;accent-color:#176353}
.bar{display:flex;height:25px;border-radius:5px;overflow:hidden;margin-bottom:8px}
i{background:#377a68} i+i{background:#de7439} i+i+i{background:#d5b46e}
table{width:100%;font-size:14px;text-align:right;border-collapse:collapse}td,th{padding:7px 3px;border-bottom:1px solid #d9dad2}td:first-child,th:first-child{text-align:left}
.on{background:#d5e7da}h2{font-size:18px;margin:4px 0}strong{color:#aa4715}
</style><small>COOKING ENGINE　/　4.0 α8　・　17 CONDITIONS</small>
<h1>包む・浸す・噛む</h1>
<select aria-label="料理" id="dish"><option>小籠包<option>餃子<option>カツ丼</select>
<select aria-label="条件" id="variant"></select>
<section><h2>調理後の断面</h2><div id="summary"></div><div style="overflow:auto"><table id="grid"></table></div></section>
<section><h2 id="title"></h2><input aria-label="一口目から最後まで" type="range" min="1" value="1" id="bite">
<p>緑　接触　・　<strong>橙　破断</strong>　・　黄　粉砕</p><div id="bars"></div>
<small>棒の長さは各成分の一口内の配分。数値は左から順に mg。破断は口内で噛む段階を表します。</small></section>
<p id="ledger"></p><small>研究用の試算。圧力・漏れ・浸透・口内の放出配分は未校正。漏水と吸水は各経路の累計で、鍋残りや最終含水量とは異なります。小籠包は浅い湯で加熱しています。</small>
<script>
const data=DATA408, el=id=>document.getElementById(id), d=el('dish'),v=el('variant'),b=el('bite')
function rows(){return data.filter(x=>x.dish===d.value)}
function refresh(){
 v.innerHTML=rows().map(x=>'<option>'+x.variant+'</option>').join('')
 v.value='標準'
 select()
}
function select(){b.value=1;show()}
function show(){
 const r=rows().find(x=>x.variant===v.value), fried=d.value==='カツ丼'
 b.max=r.bites
 el('summary').textContent='具の中心 '+r.core_C+' ℃　・　一口目 '+r.first_layers+' 層　・　'+(fried?'卵液から衣へ':'圧力指標の最大値 '+r.peak_kPa+' kPa')
 el('grid').innerHTML='<tr><th>条件</th><th>被覆率</th><th>'+(fried?'吸水 g':'漏水 g')+'</th><th>'+(fried?'一口目':'調理中')+'</th></tr>'+rows().map(x=>'<tr class="'+(x===r?'on':'')+'"><td>'+x.variant+'</td><td>'+(100*x.coverage).toFixed(1)+'%</td><td>'+((fried?x.wick_mg:x.leak_mg)/1000).toFixed(2)+'</td><td>'+(fried?x.first_layers+' 層':+x.broken?'破断':'維持')+'</td></tr>').join('')
 el('title').textContent=b.value+' 口目 / '+r.bites+' 口'
 el('bars').innerHTML=['水分','塩'].map((k,i)=>{
 const a=r.events.slice(3*b.value-3,3*b.value).map(x=>x[i]),sum=a.reduce((s,n)=>s+n,0)
 return k+'　'+a.join(' ／ ')+' mg<div class="bar">'+a.map(n=>'<i style="width:'+100*n/(sum||1)+'%"></i>').join('')+'</div>'
 }).join('')
 el('ledger').textContent='食べた量 '+r.eaten_mg/1000+' g　鍋残り '+r.pan_mg/1000+' g　蒸気 '+r.vapor_mg/1000+' g　収支差 '+r.error_mg+' mg'
}
d.onchange=refresh;v.onchange=select;b.oninput=show;refresh()
</script></html>"""
(root/'compare408.html').write_text(page.replace('DATA408',json.dumps(data,ensure_ascii=False,separators=(',',':'))))
