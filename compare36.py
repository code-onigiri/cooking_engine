"""Create a self-contained water-balance report from the Java run."""
from kitchen import engine,run
from validate35 import save

root=engine.ROOT
names=['豆腐を押す','鶏肉を押す','玉ねぎ・水','玉ねぎ・食塩5 g＋水100 g',
       '生米・23 W','鶏肉・切断再加熱','生米・加熱なし','豆腐・無荷重']
rows=[]
for r in run((root/'trials36.txt').read_text()):
    if r['action'][0]!='fire':
        continue
    p=r['parts'][-1]
    rows.append(dict(trial=r['trial'],seconds=r['action'][1],food=p['inputs'][0],
                     mass_mg=p['mass_mg'],water_mg=p['water_mg'],salt_mg=p['salt_mg'],
                     core_C=p['core_C'],bath_C=r['parts'][0]['shell_C'] if len(r['parts'])>1 else None,
                     residual_J=r['pan']['residual_J'],**p['water36']))
save('balance36.csv',rows)
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>水の行方 ｜ Cooking Engine 3.6</title>
<style>
body{font:16px/1.65 system-ui;background:#f6f4eb;color:#173b3e;max-width:900px;margin:4vw auto;padding:0 5vw;font-variant-numeric:tabular-nums}
h1{margin:4px 0;font-size:clamp(26px,5vw,44px)}small{color:#496663}
article{background:white;border-radius:14px;padding:16px;margin:12px 0}h2{font-size:19px;margin:0}
section{border-top:1px solid #ddd;margin-top:12px;padding:12px 0 0}
div{display:flex;height:15px;border-radius:5px;overflow:hidden;margin:10px 0}
i:first-child{background:#223d62}i:nth-child(2){background:#429486}i:last-child{background:#eda247}
summary{cursor:pointer;color:#366059}span{color:#a64721}strong{color:#236f66}
</style><body><small>COOKING ENGINE　/　3.6　　 水分移動の試験</small>
<h1>押し出した水は、どれだけ戻る？</h1>
<p>棒は食材内の水を100%とした構成比。左から紺が結合水、緑が固定化水、橙が自由水です。数値はモデル推定で、実測の水分区分ではありません。</p>
<p>各行の時間はその工程の長さ。吸水・排水は開始時からの累計で蒸発と被覆は含みません。豆腐と鶏肉は100 gを押してから、出た液に触れたまま荷重を解除します。</p>"""
for n,name in enumerate(names,1):
    html+=f'<article><h2>{n:02d}　{name}</h2>'
    for r in rows:
        if r['trial']!=n:
            continue
        v=[r[k]/1000 for k in ('bound','held','free')]
        html+=f"""<section><b>{r['seconds']:g} 秒　{r['kPa']:g} kPa　水分 {sum(v):.3f} g</b>
        <br><strong>吸水 {r['incoming']/1000:.3f} g</strong>　<span>排水 {r['outgoing']/1000:.3f} g</span><div>"""
        html+=''.join(f'<i style="width:{100*x/sum(v)}%"></i>' for x in v)
        html+=f"""</div><small>結合 {v[0]:.3f}　固定化 {v[1]:.3f}　自由 {v[2]:.3f} g</small>
        <details><summary>食材の状態</summary>質量 {r['mass_mg']/1000:.3f} g　塩 {r['salt_mg']:.0f} mg　中心 {r['core_C']:.2f}℃"""
        if r['myosin']:
            html+=f"<br>変性指標　ミオシン {r['myosin']:.1%}　筋形質・コラーゲン群 {r['collagen_group']:.1%}　アクチン {r['actin']:.1%}"
        html+='</details></section>'
    html+='</article>'
html+='<small>生米は40分と、その後20分の2工程です。鶏肉の切断再加熱は140 g、75秒後に切断して30秒加熱。<a href="https://github.com/code-onigiri/cooking_engine/blob/main/research36.md">研究ノート</a></small></body></html>'
(root/'compare36.html').write_text(html)
