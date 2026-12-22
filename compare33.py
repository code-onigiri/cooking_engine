"""Offline side-by-side material profiles from the live renderer."""
import json
from kitchen import engine, run

root=engine.ROOT
rows=list(run((root/'trials33.txt').read_text()))
for row in rows:
    if 'bite' in row:
        row['end']=row.pop('bite')[-41]
page=(root/'lab28.html').read_text()
html=page[:page.index('<main>')]+"""
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,500px),1fr));gap:15px;margin-top:18px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}h3{margin:0;font-size:17px}article>details:last-child{display:none}section{margin-top:14px}main>div>div{min-width:0}</style>
<main><h2>切り口を鍋に当てると、肉の内側はどう変わる？</h2>
<p>鶏肉140 g・油10 g・塩1 g。75秒加熱した厚さ14 mmの肉を中央で開き、さらに30秒加熱。切った後は同じ厚さの2枚を一組として計算します。</p>
<button onclick="show(0)">切る直前と直後</button> <button onclick="show(1)">断面の上下</button>
<button onclick="show(2)">切らずに焼いた場合</button>
<section id="info"></section><div id="results"></div>
<small>数値はモデル出力です。0 mg は1 mg未満の移動がまだ記録されていない場合も含みます。食品の安全判定には使えません。文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。</small>
</main><script>
"""+page[page.index('const $='):page.index('let foods,')]+page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)','end.end')
html+='const rows='+json.dumps(rows,ensure_ascii=False,allow_nan=False)+'''
const labels=['','そのまま','切り口を上に','切り口を下に'];
function show(i){
 const groups=[[2,2],[2,3],[1,3]][i].map(n=>rows.filter(r=>r.trial===n));
 const notes=['厚さを半分にしても、元の中心は同じ温度のまま新しい切り口になります。','左端が切り口、右端が元の表面です。肉汁と蒸気は別々に追跡します。','そのままの肉は中心から表面、切った肉は切り口から元の表面を表示します。'];
 $('info').textContent=notes[i];
 $('results').replaceChildren(...groups.map((trial,j)=>{
 const outer=document.createElement('div'),title=document.createElement('h3'),box=render(trial);
 title.textContent=i===0?['75秒・切る直前','75秒・切った直後'][j]:labels[trial[0].trial];
 if(i===0){const steps=box.querySelector('select');steps.selectedIndex=trial.length-3+j;steps.onchange({target:steps});}
 const menu=box.querySelector('.metric');
 menu.value='temperature';menu.onchange();
 outer.append(title,box);return outer;
 }));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
}
show(0)
</script></html>'''
(root/'compare33.html').write_text(html)
