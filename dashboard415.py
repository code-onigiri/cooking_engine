"""Portable curry bread ledger and dough data comparison."""
import csv,json
from pathlib import Path
root=Path(__file__).parent
def rows(k):
    with (root/(k+'415.csv')).open(encoding='utf8') as stream:return list(csv.DictReader(stream))
cases=rows('results')
for table in ['cells','bites','origins']:
    records=rows(table)
    for x in cases:
        x[table]=[{k:v for k,v in r.items() if k!='case'} for r in records if r['case']==x['case']]
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>カレーパン実験室</title>
<style>
body{max-width:870px;margin:4vh auto;padding:0 15px;background:#f6f1e8;color:#322819;font:16px/1.6 system-ui}
h1{font-size:28px;margin:.4em 0}h2{font-size:19px;margin:0 0 10px}small{color:#65563f}
section,details{padding:18px;border-radius:16px;background:white;margin:16px 0;overflow:auto}
select{font:inherit;padding:6px;max-width:100%}input{display:block;width:100%;accent-color:#a34214}
table{border-collapse:collapse;width:100%;font-variant-numeric:tabular-nums;text-align:right}
td,th{border-bottom:1px solid #eee;padding:5px 2px}td:first-child,th:first-child{text-align:left}
summary{cursor:pointer;font-weight:bold}b{color:#964206}.strip{display:flex;gap:2px;height:38px;margin:4px 0}
.strip i{flex:1;border-radius:3px}#legend{background:linear-gradient(90deg,#fff3c5,#a32b10);height:7px}
@media(max-width:500px){table{font-size:12px}section{padding:12px}}
</style><small>COOKING ENGINE　/　α15　シミュレーション</small>
<h1>鍋のカレーがパンになるまで</h1>
<label>条件　<select id=d></select></label>
<section><h2>カレー38 gを生地で包む</h2><div id=summary></div></section>
<section><h2>内部セルの温度</h2><small>左が中心、右が表面。具材ごとの厚さ方向の計算です。色の範囲は0〜160℃。</small>
<div id=legend></div><div id=heat></div><p id=focus></p>
<small>セルにカーソルを合わせるかタップすると、温度と質量が表示されます。</small></section>
<section><h2 id=title></h2><input type=range aria-label=何口目 id=i min=1 max=8 value=1><div id=bite></div>
<small>端の一口は具が少なくなる形状を仮定。中身は元のカレーのセルに残る質量です。</small></section>
<details><summary>投入元別の収支（mg）</summary><div id=ledger></div><small>残りには鍋の余り、揚げ油、蒸発、流出を含みます。</small></details>
<details><summary>実測比較　ドーナツ生地の水分率と油分率（%）</summary>
<p>180℃は係数調整用、190・200℃は比較用。具入りパンの実測データは含みません。</p><div id=ref></div></details>
<script>
const cases=CASES,ref=REF,$=k=>document.getElementById(k),d=$('d'),i=$('i');
const table=(heads,rs)=>'<table><tr>'+heads.map(x=>'<th>'+x+'</th>').join('')+'</tr>'+rs.map(r=>'<tr>'+r.map(x=>'<td>'+x+'</td>').join('')+'</tr>').join('')+'</table>';
const g=x=>(x/1000).toFixed(3);
d.innerHTML=cases.map((x,j)=>'<option value="'+j+'">'+x.case+'</option>').join('');
function bite(){
 let b=cases[d.value].bites[i.value-1];
 $('title').textContent=i.value+' / 8 口目';
 $('bite').innerHTML=table(['食品 g','中身 g','脂質 g','塩 mg','唾液 mg'],[[g(b.food),g(b.core),g(b.fat),b.salt,b.saliva]]);
}
function draw(){
 let x=cases[d.value];
 $('summary').innerHTML='冷却 '+x.cool/60+'分　油温 '+x.temp+'℃　揚げ '+x.seconds+'秒　休ませ '+x.rest+'秒<br><b>完成 '+g(x.food)+' g</b>　吸油 '+g(x.oil)+' g　蒸発 '+g(x.vapor)+' g　漏れ '+g(x.leak)+' g';
 $('ledger').innerHTML=table(['由来','投入','残り','食塊','差'],x.origins.map(o=>[o.origin,o.input_mg,o.remaining_mg,o.bolus_mg,o.error_mg]));
 let groups={main:'ソース',p1:'牛肉',p2:'玉ねぎ',p4:'じゃがいも',dough:'生地',egg:'卵',crumb:'パン粉'};
 $('heat').innerHTML=Object.entries(groups).map(([k,v])=>{
 const q=x.cells.filter(c=>c.cell.split('/')[0]===k);
 return q.length?v+'　'+Number(q[0].after_C).toFixed(1)+'℃<div class=strip>'+q.map(c=>'<i data-key="'+c.cell+'" style="background:color-mix(in srgb,#a32b10 '+Math.min(100,Math.max(0,+c.after_C/1.6))+'%,#fff3c5)"></i>').join('')+'</div>':'';
 }).join('');
 $('focus').textContent='';
 document.querySelectorAll('[data-key]').forEach(e=>e.onmouseenter=e.onclick=()=>{
 let c=x.cells.find(y=>y.cell===e.dataset.key);
 $('focus').textContent=c.cell+'　'+c.before_C+' → '+c.after_C+'℃　'+c.before_mg+' → '+c.after_mg+' mg';
 });
 bite();
}
$('ref').innerHTML=table(['℃','秒','実測水分','予測水分','実測油分','予測油分'],ref.map(x=>[x.temp,x.seconds,x.obs_water,x.water,x.obs_fat,x.fat]));
d.onchange=draw;i.oninput=bite;draw();
</script></html>"""
(root/'compare415.html').write_text(html.replace('=CASES,','= '+json.dumps(cases,ensure_ascii=False,separators=(',',':'))+',').replace('=REF,','= '+json.dumps(rows('validation'))+','),encoding='utf8')
