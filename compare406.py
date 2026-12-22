"""Offline phase ledger and cohort comparisons."""
import csv,json
from pathlib import Path
from html import escape
root=Path(__file__).resolve().parent
def read(name):
    with (root/name).open() as f:
        return list(csv.DictReader(f))

def table(names,rows):
    def row(v):
        return '<tr>'+''.join('<td>'+escape(str(i))+'</td>' for i in v)+'</tr>'
    return '<div class="scroll"><table><thead>'+row(names.split())+'</thead><tbody>'+''.join(map(row,rows))+'</tbody></table></div>'

dishes=read('results406.csv')
cases=read('cycle406.csv')
assert len(dishes)==38 and len(cases)==11
for d in dishes:
    assert float(d['emitted_mg'])-float(d['condensed_mg'])==float(d['vapor_mg'])
    assert d['passed']=='True' and d['end']=='auto'
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>水の行き先 | Cooking Engine α6</title><style>
body{max-width:960px;width:92%;margin:4vw auto 10vh;color:#183e3c;background:#f6f5ee;font:16px/1.65 system-ui;font-variant-numeric:tabular-nums}
section{padding:20px;border-radius:16px;background:white}select{font:inherit;width:100%;padding:9px;color:inherit;border-radius:6px}#cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(195px,1fr));gap:10px;margin:18px 0}article{background:#e9f4f1;padding:12px;border-radius:10px}article:nth-child(-n+3){background:#f9ecda}b{font-size:1.45em}
.scroll{overflow:auto;max-height:430px}table{width:100%;white-space:nowrap;border-collapse:collapse;background:white}td{padding:8px;text-align:right;border-bottom:1px solid #ddd}td:first-child{text-align:left}thead{position:sticky;top:0;background:#194a45;color:white}tbody tr:hover{background:#faebd7}small{color:#50675e}h2{margin-top:1.8em}
</style><small>COOKING ENGINE　4.0 α6</small><h1>鍋の水はどこへ行く？</h1>
<p>38品を選んで、蒸発と凝縮、食材を出入りした水量を比較。すべてシミュレーションの累計値。</p>
<section><select id="dish" aria-label="料理を選択"></select><div id="cards"></div><div id="comment"></div></section>
<p>正味蒸発は総蒸発から凝縮を引いた量。鍋の上に残る水蒸気を含む。下段は内部の移動量で、重量損失に加算しない。液体との移動は組織の表面を通る水に限定。</p>
<script>
const meals=DATA,by=id=>document.getElementById(id),pick=by('dish');
meals.forEach((r,i)=>pick.add(new Option(r.name,i)));
function show(i){
 const r=meals[i];
 const values=[['総蒸発','emitted_mg'],['凝縮','condensed_mg'],['正味蒸発','vapor_mg'],['液体から固体へ','liquid_in_mg'],['固体から液体へ','liquid_out_mg'],['再結合した群の間','bridge_mg']];
 by('cards').innerHTML=values.map(([label,key])=>'<article>'+label+'<br><b>'+(r[key]/1000).toFixed(3)+'</b> g</article>').join('');
 by('comment').textContent='分割 '+Number(r.families)+' 回 ｜ 再結合 '+Number(r.joined)+' 回 ｜ 凝縮で戻った熱 '+Number(r.returned_J).toFixed(2)+' J';
}
pick.onchange=()=>show(+pick.value);show(0);
</script>
<h2>米180 gの投入と攪拌</h2><p>油12 g、正味1,600 W、100秒。水分率は各群全体の湿量基準。途中から攪拌する条件は最初の60秒が静置。</p>""".replace('DATA',json.dumps(dishes,ensure_ascii=False))
html+=table('条件 最低% 最高% 再結合回数 群間移動g 正味蒸発g',[(n,r['wet_min'],r['wet_max'],int(float(r['joined'])),float(r['bridge_mg'])/1000,float(r['net_vapor_mg'])/1000) for n,r in zip(['一括＋攪拌','3回連続＋攪拌','静置','途中から攪拌','10秒後に残りを投入','鍋振り'],cases[:6],strict=True)])
html+='<h2>じゃがいもの初温と凝縮</h2><p>加熱した水180 gにじゃがいも100 gを加えて45秒。水蒸気のうち固体に戻った量を表示。</p>'
html+=table('初温℃ 凝縮mg 戻った熱J 正味蒸発g',[(r['case'][5:],r['dew_solid_mg'],round(float(r['returned_J']),2),float(r['net_vapor_mg'])/1000) for r in cases[6:9]])
html+='<h2>38品の回帰</h2><p>正味蒸発の変化が大きい順。α5の標準配置と比較。分割と再結合は処理した投入バッチの数。</p>'
html+=table('料理 分割 再結合 群間移動mg 凝縮mg 正味蒸発g α5比g 食品℃',[(r['name'],*[int(float(r[k])) for k in ('families','joined','bridge_mg','condensed_mg')],float(r['vapor_mg'])/1000,float(r['delta_mg'])/1000,r['food_C']) for r in sorted(dishes,key=lambda r:-abs(float(r['delta_mg'])))])
(root/'compare406.html').write_text(html+'</html>')
