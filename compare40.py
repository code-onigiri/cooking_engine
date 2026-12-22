from pathlib import Path
from json import loads
root=Path(__file__).resolve().parent
data=(root/'results40.json').read_text()
assert len(loads(data))==38
html="""<!DOCTYPE html><html lang="ja"><meta charset="utf-8"><meta name=viewport content="width=device-width,initial-scale=1">
<title>鍋から一口まで ｜ Cooking Engine 4.0 α3</title>
<style>
*{box-sizing:border-box}body{background:#f7f5ee;color:#163d38;margin:0;font:15px/1.7 system-ui;font-variant-numeric:tabular-nums}
header{background:#143e38;color:white;padding:26px max(5vw,calc((100vw - 1090px)/2))}
header small{letter-spacing:2px;color:#c6dfca}h1,h2,p{margin:0}h1{font-size:clamp(25px,4vw,36px)}
main{margin:20px auto;width:91%;max-width:1090px;display:grid;grid-template-columns:260px 1fr;gap:18px}
section,aside{background:white;border:1px solid #dfdfd4;border-radius:14px;padding:18px;min-width:0}
aside{max-height:85vh;overflow:auto}button,select,input{font:inherit;color:inherit;width:100%;cursor:pointer}button{border:none;background:white;text-align:left;padding:8px;border-radius:7px}
button[aria-pressed=true]{background:#d9ecdf}button:hover{background:#eef4ed}select{padding:8px;background:white;border:1px solid #b6ccc0;border-radius:8px}
h2{font-size:23px}h3{font-size:16px;margin:18px 0 6px}small{color:#546961}b{color:#ac4b24}input{accent-color:#ad5023}
ul{display:grid;grid-template-columns:repeat(auto-fit,minmax(124px,1fr));list-style:none;padding:0;gap:8px}
li{background:#f3f5ef;padding:10px;border-radius:8px}strong{display:block;font-size:18px}
svg{display:block;width:100%;background:#f4f7f6;border-radius:8px}pre{background:#123b35;color:#fff;padding:12px;white-space:pre-wrap;font-size:13px}
details{margin-top:14px}summary{cursor:pointer}#pick{display:none}
@media(max-width:760px){aside{display:none}main{display:block}#pick{display:block;margin-bottom:12px}section{padding:14px}}
</style><header><small>COOKING ENGINE　 /　 4.0 α3</small><h1>鍋から一口まで</h1>38品・200工程　｜　調理と口内変化の試算</header>
<main><aside id=list></aside><section><select id=pick aria-label="料理"></select><h2 id=title></h2><div id=detail></div>
<h3>口の中の変化</h3><select id=metric aria-label="指標"><option value=2>粒子面積 mm²</option><option value=3>放出された塩分 %</option><option value=4>うま味相当濃度 g/100 g</option><option value=1>温度 ℃</option></select>
<svg viewBox="0 0 600 145" id=plot></svg><input id=cursor type=range min=0 step=1 aria-label="経過時点">
<p id=read></p><details><summary>再現用の入力を表示</summary><pre id=script></pre></details>
<hr><small>各料理につき6.2 gの代表試料を計算。50℃を上限に放熱する仮定で、食べやすさや安全を保証するものではありません。液体・軟質の1秒は固定値。料理名と合格基準は調理計算に渡しません。</small></section></main>
<script>
const data=DATA40,$=id=>document.getElementById(id);
const checks={fry:'米の高温接触 秒',wet:'水分比',gel:'糊化率',set:'液相のタンパク質変性率',meat:'内部の変性率',extract:'煮汁のIMP mg',soft:'軟化指標の最大値',salt:'中心層の塩 mg',warm:'平均温度 ℃',glu:'液相のGlu mg',gmp:'液相のGMP mg',foam:'気泡指標',emulsion:'油滴化した脂質の比率',dough:'生地網目と糊化率の小さい方'};
let r;
function plot(){
 const a=r.trace,i=+$('cursor').value,k=+$('metric').value,top=Math.max(.00001,...a.map(x=>x[k]));
 const X=i=>15+570*i/(a.length-1),Y=p=>130-110*p[k]/top;
 $('plot').innerHTML=`<path d="M15 130H585" stroke="#bfccc5"/><polyline fill="none" stroke="#17786c" stroke-width="3" points="${a.map((p,j)=>X(j)+','+Y(p)).join(' ')}"/><circle cx="${X(i)}" cy="${Y(a[i])}" r="6" fill="#ac4b24"/>`;
 $('read').textContent=a[i][0]+' 秒 ／ '+r.seconds+' 秒　'+$('metric').selectedOptions[0].textContent+'　'+a[i][k].toFixed(4)
}
function show(n){
 r=data[n];$('pick').value=n;
 Array.from($('list').children).forEach((b,j)=>b.setAttribute('aria-pressed',n===j));
 $('title').textContent=r.name;
 const initial=r.food_mg+r.held_mg+r.vapor_mg;
 const boxes=[['投入',initial],['蒸発',r.vapor_mg],['鍋に残す',r.held_mg],['提供',r.food_mg],['一口',r.bite_mg],['皿の残り',r.left_mg],['唾液',r.saliva_mg],['食塊',r.bolus_mg]];
 $('detail').innerHTML=`<small>判定名　${r.identified}　／　${r.steps}工程</small><p>${checks[r.check]}　${r.value} ≥ ${r.floor}　${r.passed?'達成':'未達'}</p>
 <ul>${boxes.map(([k,v])=>'<li>'+k+'<strong>'+(v/1000).toFixed(3)+' g</strong></li>').join('')}</ul>
 <p>提供前 ${r.cooked_C}℃ → 試食 ${r.mouth_C}℃　／　${({chew:'咀嚼',sip:'液体',soft:'軟質'})[r.mode]} ${r.seconds} 秒</p>
 <small>鍋の熱収支の最大残差 ${r.max_error_J.toExponential(2)} J</small>
 <b>${r.seconds>45?'　旧45秒上限超過':''}${r.vapor_mg/initial>.3?'　蒸発量が投入量の30%超':''}</b>`;
 $('cursor').max=r.trace.length-1;$('cursor').value=0;$('script').textContent=r.script;plot()
}
data.forEach((x,n)=>{const b=document.createElement('button');b.textContent=(n+1)+'　'+x.name;b.onclick=()=>show(n);$('list').append(b);$('pick').add(new Option(b.textContent,n))});
$('pick').onchange=e=>show(+e.target.value);$('metric').onchange=plot;$('cursor').oninput=plot;show(0)
</script></html>"""
(root/'compare40.html').write_text(html.replace('DATA40',data.replace('</','<\\/')))
