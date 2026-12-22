"""Offline side-by-side material profiles from the live renderer."""
import json
from kitchen import engine, run

root=engine.ROOT
rows=list(run((root/'trials32.txt').read_text()))
for row in rows:
    if 'bite' in row:
        row['end']=row.pop('bite')[-41]
page=(root/'lab28.html').read_text()
html=page[:page.index('<main>')]+"""
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,500px),1fr));gap:15px;margin-top:18px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}h3{margin:0;font-size:17px}article>details:last-child{display:none}section{margin-top:14px}main>div>div{min-width:0}</style>
<main><h2>表面から中心まで、塩はどこに残るか</h2>
<p>棒の高さは選択した値、幅は層の厚さです。右端の30%は鍋や液相に触れる外層です。</p>
<button onclick="show(0)">塩を入れる時刻</button> <button onclick="show(1)">分割加熱の検査</button>
<button onclick="show(2)">炒めご飯の肉</button> <button onclick="show(3)">じゃがいもの糊化</button>
<section id="info"></section><div id="results"></div>
<small>数値はモデル出力です。0 mg は1 mg未満の移動がまだ記録されていない場合も含みます。食品の安全判定には使えません。文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。</small>
</main><script>
"""+page[page.index('const $='):page.index('let foods,')]+page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)','end.end')
html+='const rows='+json.dumps(rows,ensure_ascii=False,allow_nan=False)+'''
const labels=['','最初から塩を入れる・5分＋5分','5分後に塩を入れる','最初から塩を入れる・10分連続','炒めご飯・75秒','じゃがいも・90秒'];
function show(i){
 const groups=[[1,2],[1,3],[4],[5]][i].map(n=>rows.filter(r=>r.trial===n));
 const notes=['水300 g・鶏肉100 g・塩6 gを計10分加熱。肉の内部15層に残る塩分は '+groups.map(t=>t.at(-1).parts[1].core_mg.salt+' mg').join(' と ')+'。','材料と火力を固定し、加熱指示の区切りだけを変えました。','米と鶏肉を同じ鍋で加熱。食材ごとにタンパク質の変性を確認できます。','じゃがいも150 gと油14 gを使用。表面と中心の糊化率を比較できます。'];
 $('info').textContent=notes[i];
 $('results').replaceChildren(...groups.map(trial=>{
 const outer=document.createElement('div'),title=document.createElement('h3'),box=render(trial);
 title.textContent=labels[trial[0].trial];
 const menu=box.querySelector('.metric');
 menu.value=['salt','salt','den','gel'][i];menu.onchange();
 outer.append(title,box);return outer;
 }));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
}
show(0)
</script></html>'''
(root/'compare32.html').write_text(html)
