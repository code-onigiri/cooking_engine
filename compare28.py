"""Export the precomputed trials for offline viewing."""
import json
from kitchen import engine, run

root = engine.ROOT
rows = list(run((root/'trials28.txt').read_text(), pieces=True))
for r in rows:
    if 'bite' in r:
        r['end'] = r.pop('bite')[-41]
        print(r['trial'], r['title'], r['vapor_mg'],
              [(p['inputs'], round(p['coat']*100,1), round(p['core_C'],1)) for p in r['parts']])
html = (root/'lab28.html').read_text()
html = html[:html.index('<main>')] + """
<style>main{display:block;max-width:1000px}nav{margin:16px 0}button[aria-pressed=true]{background:#163e37;color:white}</style>
<main><h2>同じ材料で、卵を入れる順番を変える</h2>
<p>① 最初から卵を混ぜる　② 35秒後に卵を加える　③ 最初から卵を入れ、弱く混ぜる</p>
<small>試算値。工程を選ぶと各段階の温度や被覆を確認できます。自由入力は同梱の lab28.py で利用できます。</small>
<nav><button onclick="show(0)">炒飯の3条件</button> <button onclick="show(1)">ほかの3料理</button></nav>
<div id="results"></div><small>文部科学省「日本食品標準成分表（八訂）増補2023年」を加工。食品の安全判定には使えません。</small></main>
<script>
""" + html[html.index("const $="):html.index("let foods,")] + html[
    html.index('function render'):html.index('async function run')].replace('end.bite.at(-41)', 'end.end')
html += 'const rows='+json.dumps(rows, ensure_ascii=False, allow_nan=False)+'''
function show(i){
 const groups={};
 for(let r of rows)if(Math.floor((r.trial-1)/3)===i)(groups[r.trial]??=[]).push(r);
 $('results').replaceChildren(...Object.values(groups).map(render));
 document.querySelectorAll('button').forEach((b,n)=>b.setAttribute('aria-pressed',i===n));
 document.querySelector('h2').textContent=i?'鶏スープ・じゃがいものソテー・炒り卵':'同じ材料で、卵を入れる順番を変える';
 document.querySelector('main>p').hidden=!!i;
}
show(0)
</script></html>'''
(root/'compare28.html').write_text(html)
