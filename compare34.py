"""Offline side-by-side material profiles from the live renderer."""
import json
from kitchen import engine, run

root=engine.ROOT
rows=list(run((root/'trials33.txt').read_text()+'---\n'+(root/'trials34.txt').read_text()))
for row in rows:
    if 'bite' in row:
        row['end']=row.pop('bite')[-41]
page=(root/'lab28.html').read_text()
html=page[:page.index('<main>')]+"""
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,500px),1fr));gap:15px;margin-top:18px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}h3{margin:0;font-size:17px}article>details:last-child{display:none}section{margin-top:14px}main>div>div{min-width:0}</style>
<main><h2>厚みの変化で焼き上がりはどう変わる？</h2>
<p>鶏肉140 g、油10 g、塩1 g。75秒焼いてからさらに30秒加熱。厚み固定と、質量に応じて全方向に均等に伸縮するモデルを比較します。どちらも鍋との接触面積は変化します。</p>
<button onclick="show(0)">断面を下に</button> <button onclick="show(1)">断面を上に</button> <button onclick="show(2)">切らない</button>
<section id="info"></section><div id="results"></div>
<small>数値はモデル出力です。0 mg は1 mg未満の移動がまだ記録されていない場合も含みます。食品の安全判定には使えません。文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。</small>
</main><script>
"""+page[page.index('const $='):page.index('let foods,')]+page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)','end.end')
html+='const rows='+json.dumps(rows,ensure_ascii=False,allow_nan=False)+'''
function show(i){
 const groups=[[3,6],[2,5],[1,4]][i].map(n=>rows.filter(r=>r.trial===n));
 const [a,b]=groups.map(g=>g.at(-1).parts[1]);
 $('info').textContent='加熱後の厚み '+a.mm.toFixed(2)+' → '+b.mm.toFixed(2)+' mm　中心温度 '+a.core_C.toFixed(2)+' → '+b.core_C.toFixed(2)+' ℃'+(b.cut?'　断面流出 '+a.cut.drip_mg+' → '+b.cut.drip_mg+' mg':'');
 $('results').replaceChildren(...groups.map((trial,j)=>{
 const outer=document.createElement('div'),title=document.createElement('h3'),box=render(trial);
 title.textContent=['厚み固定 · v3.3','等方伸縮 · v3.4'][j];
 const menu=box.querySelector('.metric');
 menu.value='temperature';menu.onchange();
 outer.append(title,box);return outer;
 }));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
}
show(0)
</script></html>'''
(root/'compare34.html').write_text(html)
