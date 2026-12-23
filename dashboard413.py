from pathlib import Path
import csv
from statistics import mean

root=Path(__file__).parent
data=list(csv.DictReader((root/'validation413.csv').open()))
html="""<!doctype html><html lang=ja><meta charset=utf-8>
<meta name=viewport content="width=device-width, initial-scale=1">
<title>保水性実験 α13</title><style>
body{max-width:870px;margin:6vh auto;padding:0 15px;background:#f5f3eb;color:#163c39;font:16px/1.7 system-ui}
details{background:white;padding:14px;border-radius:12px;margin:12px 0}
summary{cursor:pointer;font-weight:bold}b{color:#137966}i{font-style:normal;color:#ad511f}
table{width:100%;font-variant-numeric:tabular-nums;border-collapse:collapse;text-align:right}
td,th{border-bottom:1px solid #eee;padding:5px 1px}small{color:#4d6560}
@media(max-width:550px){table{font-size:12px}}
</style><small>COOKING ENGINE　/　α13</small><h1>加熱で失う重量の予測</h1>
<p>各条件の実測値と推定値を加熱前の重量に対する割合（%）で表示。差は α13 − 実測（ポイント）。<br>
<b>緑は従来より誤差が小さい条件</b>、<i>茶は大きい条件</i>。＊は係数決定に使った行で、平均絶対誤差から除外。</p>"""
for food,mm,name in [('jp11127',25,'豚ロース・別研究'),('beef',25,'牛胸肉'),('chicken',25,'鶏むね肉'),('jp11127',10,'豚ロース')]:
    rows=[r for r in data if r['food']==food and int(r['mm'])==mm]
    old,new=[mean(abs(float(r[k])-float(r['observed'])) for r in rows if r['role']!='fit') for k in ('baseline','projected')]
    html+=f'<details {"open" if name.endswith("研究") else ""}><summary>{name}　{mm} mm ｜ 平均絶対誤差 {old:.2f} → {new:.2f}</summary><table><tr><th>℃</th><th>時間</th><th>実測</th><th>旧共通式</th><th>α13</th><th>差</th></tr>'
    for r in rows:
        x,y,z=map(float,[r[k] for k in ['observed','baseline','projected']])
        tag='span' if r['role']=='fit' else 'b' if abs(z-x)<abs(y-x) else 'i'
        html+=f"""<tr><td>{r['C']}</td><td>{r['h']}</td><td>{x:.2f}</td><td>{y:.2f}</td><td>{z:.2f}</td><td><{tag}>{'＊' if tag=='span' else ''}{z-x:+.2f}</{tag}></td></tr>"""
    html+='</table></details>'
html+='<small>旧共通式は鶏肉の係数を全食材に適用。α13は各食材の係数を使用。比較対象は密封加熱の推定値。フライパンでの蒸発や鍋への実流出は別試験です。</small></html>'
(root/'compare413.html').write_text(html,encoding='utf8')
