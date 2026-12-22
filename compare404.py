import csv,json
from pathlib import Path
root=Path(__file__).resolve().parent
def rows(name):
    with (root/name).open() as f:
        return list(csv.DictReader(f))
data=rows('results404.csv')
assert len(data)==38 and all(r['end']=='auto' for r in data)
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>鍋底の温度分布 | Cooking Engine</title>
<style>
body{margin:4vw auto;width:92%;max-width:950px;color:#183e3c;background:#f6f5ee;font:16px/1.65 system-ui;font-variant-numeric:tabular-nums}
section{background:white;border-radius:18px;padding:20px;margin:18px 0}select{padding:10px;font:inherit;width:100%;color:inherit;border:1px solid #83aba4;border-radius:8px}
header{display:flex;align-items:center;justify-content:space-around;flex-wrap:wrap;gap:20px;margin-top:20px}
#pan{width:min(68vw,270px);aspect-ratio:1;border:8px solid #233e42;border-radius:50%}
b{font-size:1.4em}small{color:#476361}div.scroll{overflow:auto;max-height:440px}
table{width:100%;background:white;border-collapse:collapse;white-space:nowrap}td,th{padding:7px;text-align:right;border-bottom:1px solid #ddd}td:first-child,th:first-child{text-align:left}tr:hover{background:#ffefcd}th{position:sticky;top:0;background:#173e38;color:white}button{background:none;color:#13564e;text-decoration:underline;border:none;cursor:pointer;font:inherit}
</style>
<small>COOKING ENGINE　4.0 α4</small><h1>鍋のどこが熱くなるか</h1>
<p>同じ材料・同じ火力で、鍋底の3領域に7%、78%、15%ずつ入熱した試算。色は調理終了時の鍋温度で、食品温度は右側の数値。差はα3比。</p>
<section><select id="pick" aria-label="料理を選択"></select><header><div id="pan"></div><div id="info"></div></header></section>
<h2>38品の変化</h2>蒸発量の変化が大きい順。料理名を押すと上の図に表示。
<div class="scroll"><table><thead><tr><th>料理<th>料理 ℃<th>温度差 ℃<th>蒸発 g<th>増減 g<th>指標合格</thead><tbody id="body"></tbody></table></div>
<h2>空鍋の校正と確認</h2><p>炭素鋼で入熱配分を調整。中央温度は各材質で測定値に固定して換算した。アルミの外周で14.34℃高く予測しており、絶対温度の精度は未確定。</p>
<div class="scroll"><table><thead><tr><th>材質<th>位置<th>実測 ℃<th>推定 ℃<th>差 ℃</thead><tbody id="fit"></tbody></table></div>
<script>
const data=DATA, fit=FIT, by=id=>document.getElementById(id),pick=by('pick');
const color=t=>'hsl('+Math.max(0,55-t*.21)+' 85% '+Math.max(35,96-t*.22)+'%)';
function show(i){
 pick.value=i;const r=data[i],a=[r.centre_C,r.mid_C,r.rim_C];
 by('pan').style.background='radial-gradient(circle closest-side,'+color(a[0])+' 33.33%,'+color(a[1])+' 33.33% 66.67%,'+color(a[2])+' 66.67%)';
 by('info').innerHTML='<b>'+r.name+'</b><p>'+a.map((v,j)=>['中央','中間','外周'][j]+'　'+(+v).toFixed(1)+' ℃').join('<br>')+'</p>食品　'+r.food_C+' ℃<br>蒸発量　'+r.vapor_mg/1000+' g<br>前版との差　'+r.delta_mg/1000+' g';
}
data.forEach((r,i)=>pick.add(new Option(r.name,i)));pick.onchange=()=>show(+pick.value);
for(const r of [...data].sort((a,b)=>Math.abs(b.delta_mg)-Math.abs(a.delta_mg))){
 const tr=by('body').insertRow(),btn=document.createElement('button');btn.textContent=r.name;
 btn.onclick=()=>{show(data.indexOf(r));pick.scrollIntoView()};tr.insertCell().append(btn);
 for(const v of [r.food_C,r.delta_C,r.vapor_mg/1000,r.delta_mg/1000,r.passed==='True'?'○':'×'])tr.insertCell().textContent=v;
}
for(const r of fit){const tr=by('fit').insertRow();for(const v of [r.group==='fit'?'炭素鋼':'アルミ',r.site==='middle'?'中間':'外周',r.observed_C,r.predicted_C,r.error_C])tr.insertCell().textContent=v}
show(0);
</script></html>"""
(root/'compare404.html').write_text(html.replace('DATA',json.dumps(data)).replace('FIT',json.dumps(rows('calibration404.csv'))))
