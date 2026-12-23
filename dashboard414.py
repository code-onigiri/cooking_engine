"""Offline ledger viewer, including the actual simulated bite sequence."""
import csv
from pathlib import Path
root=Path(__file__).parent
def rows(name):
    return list(csv.DictReader((root/name).open(encoding='utf8')))
data=rows('results414.csv')
bites=rows('bites414.csv')
names=['60℃・2時間','60℃・8時間','60℃・20時間','80℃・2時間','80℃・8時間','80℃・20時間',
       '90℃・2時間','90℃・8時間','90℃・20時間','冷却3分','蒸し60秒','皮に隙間','脂身と玉ねぎ入り','水4倍','厚さ3倍','水だけ']
out="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width, initial-scale=1">
<title>煮汁の行き先 α14</title><style>
body{font:16px/1.65 system-ui;background:#f6f3ea;color:#173a35;margin:5vh auto;padding:0 14px;max-width:800px}
section{background:white;padding:18px;border-radius:16px;margin:16px 0}
h1{font-size:26px}h2{font-size:18px;margin:0}select{font:inherit;padding:6px}
.bar{display:flex;height:18px;overflow:hidden;border-radius:7px;background:#eee}
table{width:100%;text-align:right;font-variant-numeric:tabular-nums}td,th{padding:4px 0;border-bottom:1px solid #eee}
small{color:#506964}em{font-style:normal;color:#ac4b28}strong{color:#147065}
</style><small>COOKING ENGINE　/　α14　シミュレーション</small>
<h1>牛すじから小籠包の一口まで</h1><label>条件　<select onchange="show(this.value)">"""
for i,name in enumerate(names):
    out+=f'<option value="{i}" {"selected" if i==7 else ""}>{name}</option>'
out+='</select></label><p>基本条件は90℃で8時間、冷却1時間、蒸し6分。牛すじは仮想組成。表示量は計算値です。</p>'
for i,r in enumerate(data):
    g=lambda k:int(r[k])
    x=g('in_broth')
    y=g('taken')
    z=g('eaten')
    visible='' if i==7 else 'hidden'
    out+=f"""<article {visible}><section><h2>牛すじ由来のタンパク質（mg）</h2>
    <p>可溶化の推定量 {r['soluble']}　→　煮汁へ {x}　→　30 gに取り分け {y}</p>
    <div class=bar><div style="width:{100*z/max(1,x)}%;background:#147065"></div>
    <div style="width:{100*(y-z)/max(1,x)}%;background:#c26436"></div></div>
    <p><strong>食べた {z}</strong>　<em>こぼれ {y-z}</em>　鍋に残った煮汁中 {x-y}</p>
    <small>冷却後の固まり具合 {float(r['gel_frac']):.1%}　蒸した後の液状割合 {float(r['melt']):.1%}</small></section>
    <section><h2>一口ごとの記録（mg）</h2><table><tr><th>口目</th><th>牛すじ由来<br>タンパク質</th><th>流動可能な水</th><th>こぼれた水</th></tr>"""
    for b in bites:
        if b['case']==r['case']:
            out+='<tr>'+''.join('<td>'+b[k]+'</td>' for k in ('bite','tendon_mg','liquid_mg','spill_water'))+'</tr>'
    out+='</table><small>タンパク質は摂取分、水は全由来の流出前の量とこぼれた量です。</small></section></article>'
out+='<script>function show(i){document.querySelectorAll("article").forEach((a,j)=>a.hidden=j!=i)}</script></html>'
(root/'compare414.html').write_text(out,encoding='utf8')
