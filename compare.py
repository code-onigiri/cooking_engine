from cooking_engine import ROOT,simulate
from pathlib import Path
import json
groups={}
for r in simulate((ROOT/'demo.csv').read_text()):
    groups.setdefault(r['trial'],[]).append(r)
page="""<!doctype html><html lang="ja"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cooking Engine 2.5 | 一口の時間軸</title>
<style>
body{font:16px/1.6 system-ui;background:#faf7ef;color:#193c36;max-width:920px;margin:auto;padding:4vw}
select,button{background:white;color:inherit;padding:9px;border:1px solid #c4ccc3;font-size:15px;border-radius:9px}
header{display:flex;gap:10px;flex-wrap:wrap;align-items:center}select,input{flex:1;min-width:110px}main{display:grid;grid-template-columns:1fr 1fr;gap:12px}article{padding:12px;background:white;border-radius:14px}svg{width:100%}small{color:#666}h1{margin:4px 0 12px}footer{font-size:14px}input{accent-color:#006b65}@media(max-width:620px){main{grid-template-columns:1fr}}</style>
<small>COOKING ENGINE　/　2.5</small><h1>最初の一噛みから余韻まで</h1>
<header><select aria-label="条件" id="case"></select><button id="play">再生</button><input aria-label="経過時間" type="range" min="0" value="2" id="time"><b id="sec"></b></header>
<p id="state"></p><main id="plots"></main>
<footer>破線は自動判定または指定した終了時刻。青緑は咀嚼中、茶色は終了後20秒の残香モデル。すべて試算値。未校正の香りは相対量、衣は未破断分の指標、肉汁は水分の放出推定です。味覚は単独の水溶液の研究から計算した参考値で、範囲外と未測定は空欄です。嚥下時刻はゲーム向けの仮定です。</footer>
<script>
const d=DATA, names=['とんかつ・揚げて100秒後','とんかつ・400秒後','とんかつ・長めに揚げる','とんかつ・短めに揚げる','レモン飲料','MSGと食塩水','白飯','パンとジャム・速い','パンとジャム・遅い','調温チョコ','焼きパン','昆布と鶏の汁','塩むすび・表面','塩むすび・混ぜ込み'];
const $=x=>document.getElementById(x),s=$('case'),t=$('time'),b=$('play');
s.innerHTML=Object.keys(d).map((k,i)=>'<option value="'+k+'">'+names[i]+'</option>').join('');
let timer;
function draw(){
let r=d[s.value],last=r.length-41;t.max=r.length-1;
let p=r[+t.value],x=v=>45+310*v/r.at(-1).sec;
$('sec').textContent=p.sec+' 秒';
$('state').textContent=(p.stage=='after'?'余韻':'口内処理')+'　／　'+(r[last].stage=='auto'?'自動終了':'設定時間で終了')+' '+r[last].sec+' 秒';
$('plots').innerHTML=Object.entries({crisp:'衣のサクサク指標',juice_g:'放出した内部水分 g',signal:'香気信号',adapted_proxy:'順応後の香気信号',maltose:'麦芽糖 mg/100g',salt_pct:'放出塩分 %',resistance:'噛み応え指標',spring:'弾力指標',sweet:'ショ糖による甘味',salty:'食塩による塩味',bitter:'カフェインによる苦味',sour:'クエン酸による酸味',umami:'添加MSGによるうま味',euc:'うま味等価濃度 g/100g',C:'食塊温度 ℃'}).filter(([k])=>r.some(z=>z[k])).map(([k,label])=>{
let mx=Math.max(...r.map(z=>z[k]||0)),y=v=>128-108*v/mx;
let path=(arr,col)=>'<path fill="none" stroke="'+col+'" stroke-width="2.5" d="'+arr.map((z,i)=>z[k]==null?'':(i&&arr[i-1][k]!=null?'L':'M')+x(z.sec)+' '+y(z[k])).join(' ')+'"/>';
return '<article>'+label+'　<b>'+(p[k]==null?'—':Number(p[k].toPrecision(4)))+'</b><svg viewBox="0 0 370 152"><g font-size="11" fill="#50635f"><text x="1" y="19">'+Number(mx.toPrecision(2))+'</text><text x="36" y="147">0 s</text><text x="325" y="147">'+r.at(-1).sec+' s</text></g><path stroke="#ddd" d="M45 128H355M45 20H355"/><path stroke="#906040" stroke-dasharray="4 3" d="M'+x(r[last].sec)+' 10V128"/>'+path(r.slice(0,last+1),'#077b72')+path(r.slice(last+1),'#bd5426')+'<path stroke="#555" d="M'+x(p.sec)+' 10V128"/></svg></article>'}).join('')}
function stop(){clearInterval(timer);timer=null;b.textContent='再生'}
b.onclick=()=>{if(timer)return stop();if(+t.value>=+t.max)t.value=0;b.textContent='停止';timer=setInterval(()=>{t.value=+t.value+1;draw();if(+t.value>=+t.max)stop()},500)}
s.onchange=()=>{stop();t.value=0;draw()};t.oninput=draw;draw()
</script></html>"""
Path('compare25.html').write_text(page.replace('DATA',json.dumps(groups,separators=(',',':'))))
