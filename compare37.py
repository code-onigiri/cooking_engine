"""Regenerate the offline comparison and cumulative marker ledgers."""
from statistics import mean
from kitchen import run,engine
from validate35 import save

root=engine.ROOT
refs={1:[11.3,12.9,10.9],2:[8.5,7.8,7.6]}
names=['昆布の抽出・26℃','昆布の抽出・60℃','大根・放冷','大根・加熱継続',
       '鶏肉・加圧と解除','豚ロース・しょうゆ煮','生米・移流あり','生米・従来版',
       '豆腐と黒こしょう・油なし','豆腐と黒こしょう・油20 g']
rows=[]
elapsed={}
for r in run((root/'trials37.txt').read_text()):
    if r['action'][0]!='fire':
        continue
    i=r['trial']
    elapsed[i]=elapsed.get(i,0)+int(r['action'][1])
    bath,p=r['parts']
    c=p['cells'][0]['mg']
    ref=refs[i][[900,1800,3600].index(elapsed[i])] if i in refs else None
    out=dict(trial=i,time_s=elapsed[i],food=p['inputs'][0],bath_C=bath['shell_C'],
             salt_mg=p['salt_mg'],sugar_mg=p['core_mg']['sugar']+p['shell_mg']['sugar'],
             center_salt_pct=100*c['salt']/sum(c.values()),bath_pepper=bath['pepper'],
             food_pepper=p['pepper'],bath_glu_mg=bath['umami_mg']['glu'],ref_glu_mg=ref,
             bath_imp_mg=bath['umami_mg']['imp'],bath_gmp_mg=bath['umami_mg']['gmp'],
             incoming=p['water36']['incoming'],outgoing=p['water36']['outgoing'],
             residual_J=r['pan']['residual_J'])
    out.update({k:p.get('flow37',{}).get(k) for k in
        ('salt_in','salt_out','sugar_in','sugar_out','glu_in','glu_out','gelatin')})
    rows.append(out)
save('transport37.csv',rows)
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>煮汁と食材 ｜ Cooking Engine 3.7</title>
<style>
body{font:16px/1.7 system-ui;background:#f5f3eb;color:#143d37;max-width:940px;margin:4vw auto;padding:0 4vw;font-variant-numeric:tabular-nums}
h1{font-size:clamp(26px,5vw,44px);margin:0}small{color:#526663}
section{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(365px,100%),1fr));gap:14px;margin:20px 0}
article{background:white;border-radius:16px;padding:16px}h2{font-size:18px;margin:0 0 10px}
p{margin:8px 0}i{display:block;height:8px;border-radius:4px;background:#21796f;margin:4px 0}
i+b{display:block;height:8px;border-radius:4px;background:#c96132;margin-bottom:10px}
summary{cursor:pointer}strong{color:#a54925}hr{border:0;border-top:1px solid #eee}
</style><body><small>COOKING ENGINE　 /　 3.7　　 物質移動</small>
<h1>煮汁と食材、味はどちらへ動く？</h1>
<p>昆布1 gと水50 gを使った試算。緑は資料の測定値、<strong>橙は計算値</strong>。グルタミン酸の目盛は共通で0〜17 mgです。60℃の抽出量を過大評価しました。</p><section>"""
for i,name in enumerate(names,1):
    data=[r for r in rows if r['trial']==i]
    if i==3:
        html+='</section><h2>操作の比較 ｜ 以下はシミュレーション</h2>累計時間を表示。塩と糖は固形食材内の総量、移流は表面を水と一緒に通過した累計です。<section>'
    html+=f'<article><h2>{i:02d}　{name}</h2>'
    for r in data:
        t=r['time_s']//60
        if i<3:
            a,b=r['ref_glu_mg'],r['bath_glu_mg']
            html+=f'<p>{t}分　実測 {a:.1f} ／ <strong>推定 {b:.2f} mg</strong></p><i style="width:{100*a/17}%"></i><b style="width:{100*b/17}%"></b>'
            continue
        html+=f"""<hr>{t}分　液温 {r['bath_C']:.1f}℃<p>食材内　塩 {r['salt_mg']:.0f} mg　糖 {r['sugar_mg']:.0f} mg</p>"""
        if i in (3,4):
            html+=f"<strong>中心層の塩分 {r['center_salt_pct']:.3f}%</strong>"
        if i in (9,10):
            html+=f"<strong>こしょう指標の液相側の割合 {r['bath_pepper']/(r['food_pepper']+r['bath_pepper']):.1%}</strong>"
        if i in (5,6):
            html+=f"<p>煮汁中のGlu {r['bath_glu_mg']:.2f} mg ／ IMP {r['bath_imp_mg']:.2f} mg</p>"
        if i==6:
            html+=f"ゼラチン相当の推定溶出 {r['gelatin']:.0f} mg"
        if i!=8:
            html+=f"""<details open><summary>水流で移動した量（mg）</summary>
            液 → 食材　塩 {r['salt_in']:.0f}　糖 {r['sugar_in']:.0f}<br>食材 → 液　塩 {r['salt_out']:.0f}　糖 {r['sugar_out']:.0f}</details>"""
    if i<3:
        mae=mean(abs(x['bath_glu_mg']-x['ref_glu_mg']) for x in data)
        html+=f'<small>平均絶対誤差 {mae:.2f} mg</small>'
        print(name,mae)
    html+='</article>'
html+='</section><small>香りの指標は相対量です。<a href="https://github.com/code-onigiri/cooking_engine/blob/main/research37.md">試験条件と出典</a></small></body></html>'
(root/'compare37.html').write_text(html)
