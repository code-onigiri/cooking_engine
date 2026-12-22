"""Standalone audit view, built from the same source as the local lab."""
import json
from kitchen import engine, run

root=engine.ROOT
rows=list(run((root/'trials31.txt').read_text()))
for row in rows:
    if 'bite' in row:
        row['end']=row.pop('bite')[-41]
page=(root/'lab28.html').read_text()
html=page[:page.index('<main>')]+"""
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,500px),1fr));gap:15px;margin-top:18px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}h3{margin:0;font-size:17px}article>details:last-child{display:none}section{margin-top:14px}main>div>div{min-width:0}</style>
<main><h2>加熱を区切っても、同じ料理になるか</h2>
<p>飯180 g・鶏肉70 g・卵50 g・油12 g・塩2 g。鉄鍋を185℃から実効1600 Wで75秒加熱。</p>
<button onclick="show(2)">加熱を分割</button> <button onclick="show(3)">米を分割</button>
<button onclick="show(4)">卵を後入れ</button> <button onclick="show(5)">旧二層と比較</button>
<section id="info"></section><div id="results"></div>
<small>表と曲線は試算です。各グラフは選択工程の区間を示します。塩分は食塩相当量。温度は食品安全の判定には使えません。文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。</small>
</main><script>
"""+page[page.index('const $='):page.index('let foods,')]+page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)','end.end')
html+='const rows='+json.dumps(rows,ensure_ascii=False,allow_nan=False)+'''
const labels=['','基準・75秒連続','35秒 ＋ 40秒','米90 g ＋ 90 g','35秒後に卵を投入','旧二層モデル'];
function show(i){
 const pair=[1,i].map(n=>rows.filter(r=>r.trial===n));
 const delta=fn=>fn(pair[1].at(-1))-fn(pair[0].at(-1));
 $('info').textContent='終了時の差（比較条件 − 基準）　蒸発 '+delta(x=>x.vapor_mg)+' mg　肉の中心 '+fmt(delta(x=>x.parts.find(p=>p.inputs[0]==='chicken').core_C),3)+' ℃　米の被覆 '+fmt(delta(x=>x.parts.find(p=>p.inputs[0]==='rice').coat)*100,2)+' ポイント';
 if(i===3)$('info').textContent+='。加熱前に同じ米を合算して計算します。';
 if(i===5)$('info').textContent+='。旧モデルの中心表示は内部平均です。内部平均同士の差は '+fmt(delta(x=>x.parts.find(p=>p.inputs[0]==='chicken').core_mean_C),3)+' ℃です。';
 $('results').replaceChildren(...pair.map(trial=>{
 const outer=document.createElement('div'),title=document.createElement('h3');
 title.textContent=labels[trial[0].trial];
 outer.append(title,render(trial));return outer;
 }));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n+2));
}
show(2)
</script></html>'''
(root/'compare31.html').write_text(html)
