"""Generate an offline inspector from the two provenance ledgers."""
import csv
import json
from pathlib import Path


def rows(name):
    with open(name + '411.csv', encoding='utf-8') as f:
        return list(csv.reader(f))[1:]


cases = {(d, v): [d + '　' + v, [], []] for d, v, *_ in rows('results')}
for d, v, *row in rows('origins'):
    cases[d, v][1].append(row)
for d, v, i, origin, *amounts in rows('bolus'):
    cases[d, v][2].append([int(i), origin, *map(int, amounts)])
data = json.dumps(list(cases.values()), ensure_ascii=False, separators=(',', ':'))
Path('compare411.html').write_text("""<!doctype html><html lang=ja><meta charset=utf-8>
<meta name=viewport content="width=device-width, initial-scale=1"><title>料理の物質収支 α11</title>
<style>
body{margin:5vh auto;padding:0 18px;max-width:800px;background:#f4f3ec;color:#142e31;font:16px/1.65 system-ui}
section{background:white;padding:20px;margin:16px 0;border-radius:14px}select,input{font:inherit;max-width:100%;padding:6px}
table,input{width:100%}td{text-align:right;font-variant-numeric:tabular-nums}th{text-align:left;font-weight:500}
#bar{display:flex;height:23px;border-radius:6px;overflow:hidden;margin:14px 0}small{color:#42655e}h2{margin:0 0 10px;font-size:19px}
</style><small>COOKING ENGINE　/　α11　計算例</small><h1>ひと口の中身を追う</h1>
<label>調理条件　<select id=d></select></label>
<section><h2>投入した成分の行き先</h2><select aria-label=投入元と成分 id=a></select>
<p id=total></p><div id=bar></div><table id=ledger></table><small>食べた量は唾液を加える前。香辛料は相対量、うま味成分は別集計です。</small></section>
<section><h2 id=title></h2><input aria-label=何口目 id=b type=range min=1 value=1>
<table id=mouth></table><small>咀嚼後の全投入元を表示。唾液を含み、糖にはデンプン分解分を含みます。</small></section>
<script>
const cases=DATA;
const el=id=>document.getElementById(id),d=el('d'),a=el('a'),b=el('b'),
names=['水','脂質','たんぱく質','デンプン','糖','塩','その他'],
labels=['食べた','鍋に残留','蒸気','排出','盛付後の蒸発','剥離','こぼれ'],
colors=['#157861','#44689c','#71bcca','#83909e','#997ec6','#cb922f','#d96637'],
num=x=>Number(x).toLocaleString('ja-JP',{maximumSignificantDigits:6}),
opt=(x,i)=>'<option value="'+i+'">'+x+'</option>';
let stocks,bites;
function show(){
 const [src,c,u,n,...vals]=stocks[a.value];
 el('total').textContent='投入 '+num(n)+' '+u+'　収支差 '+num(vals[7])+' '+u;
 el('bar').innerHTML=labels.map((x,i)=>'<div style="background:'+colors[i]+';width:'+100*vals[i]/n+'%"></div>').join('');
 el('ledger').innerHTML=labels.map((x,i)=>'<tr><th style="border-left:6px solid '+colors[i]+'">　'+x+'</th><td>'+num(vals[i])+' '+u+'</td></tr>').join('');
 const rows=bites.filter(r=>r[0]==b.value);
 el('title').textContent=b.value+' / '+b.max+' 口目　'+num(rows.flatMap(r=>r.slice(2)).reduce((x,y)=>x+y,0))+' mg';
 el('mouth').innerHTML=rows.map(([i,o,...v])=>'<tr><th>'+(o===src?'◆ ':'')+o+'</th><td>'+v.map((x,j)=>x?names[j]+' '+num(x)+' mg':'').filter(Boolean).join('　')+'</td></tr>').join('');
}
function change(){
 [,stocks,bites]=cases[d.value];
 a.innerHTML=stocks.map(([o,c],i)=>opt(o+' ／ '+c,i)).join('');
 a.value=0;b.max=Math.max(...bites.map(r=>r[0]));b.value=1;show();
}
d.innerHTML=cases.map(([x],i)=>opt(x,i)).join('');
d.onchange=change;a.onchange=b.oninput=show;change();
</script></html>""".replace('=DATA;', '=' + data + ';'), encoding='utf-8')
