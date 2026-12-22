"""Generate the standalone comparison from the same stage output as the lab."""
import json
from kitchen import engine, run

root = engine.ROOT
rows = list(run((root/'trials30.txt').read_text(), pieces=True))
for row in rows:
    if 'bite' in row:
        row['end'] = row.pop('bite')[-41]
page = (root/'lab28.html').read_text()
html = page[:page.index('<main>')] + """
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,490px),1fr));gap:14px;margin-top:18px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}a{color:#15568a}section{margin:12px 0}h3{margin:0;font-size:17px}article>div[style*="overflow"],article>details{display:none}</style>
<main><h2>中心まで熱が届く時間を比べる</h2>
<p>男爵いもを使った実験と、成分から熱物性を推定したモデルの比較。グラフは計算値で、論文との比較点は中心が90℃に達した時間です。</p>
<button onclick="show(0)">直径の影響</button> <button onclick="show(1)">加熱媒体</button>
<button onclick="show(2)">層数と精度</button> <button onclick="show(3)">鶏肉の余熱</button>
<section id="info"></section><div id="results"></div>
<small><a href="https://www.jstage.jst.go.jp/article/nskkk/53/9/53_9_451/_article/-char/ja/">五月女ほか（2006）Table 1</a>。各媒体5回の平均。150 g・初期8.5℃を仮定し、熱伝達率は同論文を使用。水分の出入りは含みません。食品の安全判定には使えません。</small></main>
<script>
""" + page[page.index('const $='):page.index('let foods,')] + page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)', 'end.end')
html += 'const rows='+json.dumps(rows, ensure_ascii=False, allow_nan=False)+'''
const names=['熱水・等体積球','過熱水蒸気・等体積球','アクアガス・等体積球','鶏肉・厚さ24 mm','熱水・直径60 mmを指定','熱水・2層','熱水・64層'];
const notes=['150 gから求めた等体積球と、論文中の半径範囲の上端を比べます。直径60 mmは感度試験で、実測された平均直径ではありません。','媒体の有効温度は論文の熱伝達モデルに合わせて100℃と仮定。表示順は熱水・過熱水蒸気・アクアガスです。','材料と直径を固定し、2・16・64層を比較。16層と64層の差は約3秒です。','95℃で10分加熱し、20℃で5分放置。工程メニューで加熱直後と放置後を切り替えられます。実測比較のない計算例です。'];
function show(i){
 $('info').textContent=notes[i];
 $('results').replaceChildren(...[[1,5],[1,2,3],[6,1,7],[4]][i].map(n=>{
 const trial=rows.filter(r=>r.trial===n),box=render(trial),outer=document.createElement('div'),title=document.createElement('h3');
 const obs=[29.85,29.08,29.10,null,29.85,29.85,29.85][n-1];
 const diff=trial.at(-1).parts[0].thermal.t90_s/60-obs;
 title.textContent=names[n-1]+(obs?'　実測 '+obs.toFixed(2)+'分　差 '+(diff>=0?'+':'')+fmt(diff,2)+'分':'');
 outer.append(title,box);return outer;
 }));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
}
show(0)
</script></html>'''
(root/'compare30.html').write_text(html)
