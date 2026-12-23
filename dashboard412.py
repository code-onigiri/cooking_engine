"""Generate a self-contained cross-section inspector."""
import csv
import json
from pathlib import Path

data={}
for d,v,side,e,i,*values,p in list(csv.reader(open('bites412.csv',encoding='utf8')))[1:]:
    key=d+'　'+v+('（酵素あり）' if e=='1' else '')
    data.setdefault(key,{}).setdefault(side,[]).append([*map(int,values[:-1]),round(float(values[-1]),4)])
source="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>噛む位置とひと口の違い</title><style>
body{font:16px/1.6 system-ui;max-width:830px;margin:5vh auto;background:#f6f4ed;color:#193331;padding:0 14px}
section{padding:20px;background:white;border-radius:14px;margin:18px 0}
input,select{font:inherit;padding:6px;max-width:100%;box-sizing:border-box}input,table{width:100%}
td{text-align:right;font-variant-numeric:tabular-nums}th{text-align:left;font-weight:500}
tr>*{padding:5px;border-bottom:1px solid #eee}small{color:#50655e}
svg{width:100%;height:auto}h2{font-size:18px;margin:0 0 10px}h1{font-size:27px}
</style><small>COOKING ENGINE　/　α12　計算結果</small>
<h1>どこから食べると、何が変わる？</h1>
<select aria-label=料理 id=d></select>
<section><h2 id=title></h2><input id=b type=range aria-label=口数 min=1 value=1>
<table id=table></table><small>単位は mg。液量はこぼれる前、食品成分はこぼれた分を引いた後。変性量はコラーゲン区分を除く。</small></section>
<section><select id=m aria-label=比較する量></select><div id=plot></div>
<small>横軸は食べる順番。各食材層の内部を表面側、中心側、断面全体から取り分けた計算です。実物の三次元断面とは異なります。</small></section>
<script>
const data=DATA,el=id=>document.getElementById(id),d=el('d'),b=el('b'),m=el('m');
const labels=['食品','水','塩','糖','液量','変性タンパク質','糊化デンプン','咀嚼後の塩分 (%)'];
const names={surface:'表面',center:'中心',slice:'断面全体'},colors=['#bc5624','#14716b','#5663b2'];
const opts=items=>items.map((v,i)=>'<option value="'+i+'">'+v+'</option>').join('');
d.innerHTML=opts(Object.keys(data));m.innerHTML=opts(labels);m.value=4;
function draw(){
 const x=Object.values(data)[d.value],sides=Object.keys(names).filter(k=>x[k]),n=x.slice.length;
 b.max=n;const i=Number(b.value)-1;
 el('title').textContent=(i+1)+' / '+n+' 口目';
 el('table').innerHTML='<tr><th>取り方</th>'+sides.map((k,j)=>'<td style="color:'+colors[j]+'">'+names[k]+'</td>').join('')+'</tr>'+
 labels.map((l,h)=>'<tr><th>'+l+'</th>'+sides.map(k=>'<td>'+x[k][i][h].toLocaleString('ja-JP',{maximumFractionDigits:4})+'</td>').join('')+'</tr>').join('');
 const peak=Math.max(...sides.flatMap(k=>x[k].map(a=>a[m.value]))),X=j=>55+620*j/Math.max(1,n-1);
 el('plot').innerHTML='<svg viewBox="0 0 700 230"><text x="2" y="23">'+peak+'</text><text x="4" y="204">0</text><path stroke="#ddd" d="M55 20V200H675 M'+X(i)+' 10V200"/>'+
 sides.map((k,j)=>'<polyline fill="none" stroke-width="3" stroke="'+colors[j]+'" points="'+x[k].map((r,h)=>X(h)+','+(200-180*r[m.value]/(peak||1))).join(' ')+'"/>').join('')+'</svg>';
}
d.onchange=()=>{b.value=1;draw()};m.onchange=b.oninput=draw;draw();
</script></html>"""
Path('compare412.html').write_text(source.replace('=DATA,','='+json.dumps(data,ensure_ascii=False,separators=(',',':'))+','),encoding='utf8')
