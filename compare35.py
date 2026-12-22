"""Generate offline validation tables from fresh model runs."""
from html import escape
from statistics import mean
from validate35 import ROOT,evaluate,final,save

labels=dict(time_check='鶏むね肉 ｜ 1・2時間',pork_external='豚ロース ｜ 鶏の係数を転用',
            slow_check='豚ロース ｜ 長時間用の補正',US_contrast='米国の豚肉 ｜ 71℃と63℃の差',
            salt_check='鶏ひき肉 ｜ 塩分2・3%',salt_external_day='鶏ひき肉 ｜ 下塩3日後',
            fish_approx='魚 ｜ 27分後の中心温度（図の概数）',
            fit='係数の調整 ｜ 鶏',slow_fit='係数の調整 ｜ 豚',salt_fit='係数の調整 ｜ 塩',
            fat_sensitivity='脂身つきで再計算 ｜ 豚ロース',sensitivity='仮定を変えた再計算 ｜ 厚みと熱伝達率')
rows,*_=evaluate()
save('validation35.csv',rows)
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>実測との距離 ｜ Cooking Engine 3.5</title>
<style>
body{background:#f7f5ee;color:#193f39;margin:4vw auto;padding:0 4vw;max-width:920px;font:16px/1.65 system-ui;font-variant-numeric:tabular-nums}
h1{font-size:clamp(26px,5vw,42px);margin:.2em 0}h2{margin:1.6em 0 .3em}
details,article{background:white;border:1px solid #dddcd3;border-radius:12px;padding:14px;margin:12px 0}
summary{cursor:pointer;font-weight:650}small{color:#50625d}table{width:100%;border-collapse:collapse;font-size:14px}th,td{text-align:right;border-bottom:1px solid #eee;padding:7px 3px}td:first-child,th:first-child{text-align:left}td:last-child{color:#994723}b{color:#9a451e}i{display:block;height:4px;background:#20716b;margin:4px 0 0 auto}i.pred{background:#c76935}
@media(max-width:540px){table{font-size:12px}td:first-child{max-width:105px}details,article{padding:9px}}
</style><body><small>COOKING ENGINE　/　3.5　　 実測比較</small>
<h1>肉から出る水分を、どこまで読めたか</h1>
<p>重量減少率の実測と予測を条件ごとに比較します。誤差は予測から実測を引いた値です。緑が実測、<b>橙が予測</b>。温度は別集計です。</p>
<p>鶏の係数では豚の7条件をすべて過小評価。豚用の補正は10 mm、50〜60℃、12〜24時間に限定しています。研究間の差と食材の差は切り分けられていません。</p>"""
for g,label in labels.items():
    group=[r for r in rows if r['group']==g]
    unit='℃' if g=='fish_approx' else 'ポイント'
    scale=60 if g=='fish_approx' else 35
    if g=='fit':
        html+='<h2>調整と感度分析</h2><p>ここからの数値は独立した検証件数に含みません。</p>'
    mae=mean(abs(r['error']) for r in group)
    html+=f'<details {"open" if g in ("time_check","pork_external","slow_check") else ""}><summary>{label}</summary><small>{len(group)}条件　平均絶対誤差 {mae:.2f} {unit}</small><table><tr><th>条件</th><th>実測</th><th>予測</th><th>誤差</th></tr>'
    for r in group:
        html+=f'<tr><td>{escape(r["condition"])}</td>'
        for field,cls in [('observed','obs'),('predicted','pred')]:
            v=r[field]
            html+=f'<td>{v:.2f}<i class="{cls}" style="width:{100*v/scale:.2f}%"></i></td>'
        html+=f'<td>{r["error"]:+.2f}</td></tr>'
    html+='</table></details>'
html+='<h2>筋繊維の方向を変える</h2><p>以下は実測未検証の鍋モデルです。肉140 g、油10 g、塩1 g。75秒焼き、中央で開いて断面を下に30秒加熱。平行と垂直は鍋底に対する繊維の向きです。</p>'
src=(ROOT/'trials34.txt').read_text().split('---')[-1]
scripts=[src.replace('shrink',mode).replace('chicken',food) for food in ('chicken','beef','pork') for mode in ('shrink','plane','normal')]
(ROOT/'trials35.txt').write_text('\n---\n'.join(s.strip() for s in scripts)+'\n')
data=[]
for i,p in enumerate(final(scripts)):
    if i%3==0:
        html+='<article><strong>'+['鶏','牛','豚'][i//3]+'</strong><table><tr><th>設定</th><th>厚み mm</th><th>中心 ℃</th><th>断面流出 g</th></tr>'
    name=['等方・旧版','平行','垂直'][i%3]
    html+=f'<tr><td>{name}</td><td>{p["mm"]:.2f}</td><td>{p["core_C"]:.2f}</td><td>{p["cut"]["drip_mg"]/1000:.3f}</td></tr>'
    data.append(dict(food=p['inputs'][0],axis=['iso34','plane','normal'][i%3],mm=p['mm'],core_C=p['core_C'],drip_mg=p['cut']['drip_mg'],salt_mg=p['salt_mg']))
    if i%3==2:
        html+='</table></article>'
save('axes35.csv',data)
html+='<small>等方の旧版では塩による流出抑制も無効です。方向だけを比べるには平行と垂直を見てください。設定と出典は <a href="https://github.com/code-onigiri/cooking_engine/blob/main/research35.md">研究ノート</a>に記載。食品の安全判定には使えません。</small></body></html>'
(ROOT/'compare35.html').write_text(html)
