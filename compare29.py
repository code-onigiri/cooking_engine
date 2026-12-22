"""Generate an offline pan comparison using the live lab renderer."""
import json
from kitchen import engine, run

root = engine.ROOT
rows = list(run((root/'trials29.txt').read_text(), pieces=True))
for row in rows:
    if 'bite' in row:
        row['end'] = row.pop('bite')[-41]
page = (root/'lab28.html').read_text()
html = page[:page.index('<main>')] + """
<style>main{display:block;max-width:1180px}#results{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,490px),1fr));gap:12px;margin-top:20px}button{margin:12px 3px 0 0}button[aria-pressed=true]{background:#163e37;color:white}td,th{padding:7px 4px;font-size:13px}</style>
<main><h2>鍋の材質・火力・混ぜ方で、炒めご飯はどう変わる？</h2>
<p>同じ材料312.5 g、予熱185℃、鍋1.2 kg、直径26 cm、加熱75秒。グラフの点は記録した範囲での最低温度です。</p>
<button onclick="show(0)">全条件</button><button onclick="show(1)">材質を比較</button><button onclick="show(2)">火力を比較</button><button onclick="show(3)">攪拌を比較</button>
<div id="results"></div>
<small>fire の数値は秒、実効W、攪拌率です。温度はシミュレーション値で、食品安全の判定には使えません。焦げ指数は累積指標です。文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。熱物性の出典と仮定は README に記載。</small></main>
<script>
""" + page[page.index('const $='):page.index('let foods,')] + page[
    page.index('function chart'):page.index('async function run')].replace('end.bite.at(-41)', 'end.end')
html += 'const rows='+json.dumps(rows, ensure_ascii=False, allow_nan=False)+'''
function show(i){
 const groups={};
 for(let r of rows)if(!i||r.trial===1||r.trial===i+1)(groups[r.trial]??=[]).push(r);
 $('results').replaceChildren(...Object.values(groups).map(render));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
}
show(0)
</script></html>'''
(root/'compare29.html').write_text(html)
