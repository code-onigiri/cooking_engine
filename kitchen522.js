(()=>{'use strict';
const $=id=>document.getElementById(id),player='p'+crypto.randomUUID(),cards=new Map(),foods=new Map();
let rev=-1,methods={},selected=null,pending=null,drag=null;
const title={pot:'鍋',pan:'フライパン',board:'まな板',plate1:'皿 1',plate2:'皿 2',hand:'手持ち',plate:'皿',oven:'オーブン',fryer:'フライヤー',pressure:'圧力鍋',steamer:'蒸し器',clay:'土鍋',wok:'中華鍋'};
const short={rice:'ご飯',water:'水',beef:'牛肉',pork:'豚肉',chicken:'鶏肉',mince:'ひき肉',onion:'玉ねぎ',potato:'じゃがいも',jp06214:'にんじん',tomato:'トマト',egg:'卵',flour:'小麦粉',cheese:'チーズ',butter:'バター',oil:'油',salt:'塩',soy:'しょうゆ',loaf:'食パン'};
const heatNames={sear:'焼く',simmer:'煮る',stir:'炒める',boil:'茹でる',fry:'揚げる',steam:'蒸す',bake:'焼成',grill:'グリル',reduce:'煮詰める'};
const label=id=>Object.hasOwn(title,id)?title[id]:id,food=id=>short[id]||foods.get(id)||id;
const name=p=>[...new Set(p.inputs.map(food))].join('・')||p.product||(p.main?'煮汁・肉汁':'取り分け');
const g=mg=>Number((mg/1000).toFixed(3))+' g',temp=t=>t.toFixed(1)+'℃';
function say(s,error=false){$('notice').textContent=s;$('notice').classList.toggle('error',error)}
async function get(path,body){const r=await fetch('/kitchen/'+path,body===undefined?{}:{method:'POST',body});if(!r.ok)throw Object.assign(Error(await r.text()),{status:r.status});return r.json()}
function sync(path,body){
 const run=async()=>{
  try{merge(await get(path,typeof body==='function'?body():body));if(body!==undefined)say('操作を反映しました')}
  catch(e){say(e.message,true);if(e.status===409)merge(await get('state'));throw e}
 };
 const job=(pending||Promise.resolve()).then(run);
 pending=job;
 const done=()=>{if(pending===job)pending=null};
 return job.then(done,done);
}
const act=(v,cmd)=>sync('action',()=>`${player} ${rev} ${v} ${cmd}`),host=cmd=>act(cards.keys().next().value,cmd);
function pantry(){
 const q=$('query').value.trim().toLowerCase(),ids=[...foods.keys()].filter(k=>(k+foods.get(k)+food(k)).toLowerCase().includes(q));
 if(q)ids.sort((a,b)=>Number(b.toLowerCase()===q)-Number(a.toLowerCase()===q));
 $('count').textContent=ids.length+' 件';$('foods').replaceChildren();
 for(const id of ids.slice(0,80)){
  const b=document.createElement('button');b.textContent=food(id);b.title=foods.get(id);const info=document.createElement('small');info.textContent=id;b.append(info);
  b.onclick=()=>add($('target').value,id);draggable(b,{id});$('foods').append(b);
 }
 if(ids.length>80)$('foods').append('検索で絞り込めます');$('foods').scrollTop=0;
}
function add(v,id){if($('grams').reportValidity()&&$('grams').value)act(v,`add ${id} ${$('grams').value}`)}
function draggable(b,item){b.draggable=true;b.ondragstart=e=>{drag=item;e.dataTransfer.setData('text/plain',item.id||item.token)};b.ondragend=()=>{drag=null}}
function transfer(src,dest){
 if(!src||src.vessel===dest)return say('別の器の食材を選んでください',true);
 if(src.main&&$('tilt').value){
  if($('tilt').reportValidity())act(src.vessel,`tilt ${dest} ${$('tilt').value}`);
  return;
 }
 if($('portion').reportValidity())act(src.vessel,`transfer ${src.token} ${dest} ${$('portion').value||'all'}`);
}
function selectPart(p){
 selected=p;$('chosen').textContent=p?`${label(p.vessel)} · ${p.token} ${name(p).slice(0,14)} ${g(p.massMg)}`:'食材を選んで移動';
 for(const {root,v} of cards.values())for(const b of root.querySelectorAll('[data-token]'))b.setAttribute('aria-pressed',p?.vessel===v.name&&b.dataset.token===p.token);
}
function card(v){
 const root=document.createElement('article');root.className='card';root.dataset.vessel=v.name;
 root.innerHTML=`<div class="row between"><h3></h3><div class="row"><span class="tag"></span><button class="transfer">移す</button></div></div>
 <div class="row between"><small class="mass"></small><small class="status"></small></div><canvas width="640" height="216"></canvas><div class="parts"></div>
 <div class="row controls heater"><select class="method" aria-label="加熱方法"></select><label><input class="temp" aria-label="設定温度" type="number" min="0" max="350">℃</label><label>攪拌 <input class="stir" type="number" min="0" max="1" step="0.1" value="0.2"></label><button class="burn primary">点火</button><button class="off">消火</button></div>
 <details><summary>切り方・配置・容量</summary><div class="row controls"><select class="cut" aria-label="切り方"><option value="dice">角切り</option><option value="slice">薄切り</option><option value="wedge">くし形</option><option value="julienne">千切り</option><option value="mince">みじん</option><option value="grate">すりおろす</option><option value="tear">ちぎる</option></select><label><input type="number" class="count" min="2" max="64" value="4">個</label><label><input class="mm" type="number" min="0.1" max="200" step="any" value="8">mm</label><button class="slice">切る</button></div>
 <div class="row"><label>X <input class="x" type="number" min="-1" max="1" step="0.1" value="0"></label><label>Y <input class="y" type="number" min="-1" max="1" step="0.1" value="0"></label><button class="place">配置</button></div>
 <div class="row"><label>容量 <input class="ml" type="number" min="50" max="100000"> ml</label><button class="capacity">変更</button></div></details>`;
 const el=k=>root.querySelector('.'+k),val=k=>el(k).value,cmd=s=>act(v.name,s);
 root.querySelector('h3').textContent=label(v.name);el('tag').textContent=label(v.device);el('ml').value=v.capacityMl;
 const heat=methods[v.device]||[];if(!heat.length)el('heater').remove();else{
  for(const m of heat)el('method').add(new Option(heatNames[m],m));
  el('method').value=v.burnerMethod||(heat.includes('sear')?'sear':heat.includes('simmer')?'simmer':heat[0]);
  el('temp').value=v.targetC||({sear:180,fry:175,bake:180,grill:180,steam:100}[val('method')]||96);
  el('burn').onclick=()=>cmd(`burn ${val('method')} ${val('temp')} ${val('stir')}`);el('off').onclick=()=>cmd('off');
 }
 const onSelected=fn=>selected?.vessel===v.name&&!selected.main?fn(selected.token):say('この器の固形食材を選んでください',true);
 el('slice').onclick=()=>onSelected(t=>cmd(`slice ${t} ${val('cut')} ${val('count')} ${val('mm')}`));
 el('place').onclick=()=>onSelected(t=>cmd(`place ${t} ${val('x')} ${val('y')}`));el('capacity').onclick=()=>cmd(`capacity ${val('ml')}`);
 el('transfer').onclick=()=>transfer(selected,v.name);
 root.ondragover=e=>{if(drag){e.preventDefault();root.classList.add('drop')}};root.ondragleave=()=>root.classList.remove('drop');
 root.ondrop=e=>{e.preventDefault();root.classList.remove('drop');if(drag)drag.id?add(v.name,drag.id):transfer(drag,v.name);drag=null};
 $('vessels').append(root);$('target').add(new Option('追加先：'+label(v.name),v.name));
 return {root,el,v};
}
function update(v){
 const entry=cards.get(v.name)||card(v);cards.set(v.name,entry);const {root,el}=entry;entry.v=v;
 root.classList.toggle('hot',!!v.burnerMethod);el('mass').textContent=`${g(v.massMg)} / ${v.capacityMl} ml · 器 ${temp(v.tempC)}`;
 el('status').textContent=(v.burnerMethod?heatNames[v.burnerMethod]+' '+v.targetC+'℃':'')+(v.spilledMg?' 溢れ '+g(v.spilledMg):'');
 if(v.viscosity)el('status').textContent+=' 粘度 '+Math.round(100*v.viscosity);
 if(v.charred>0)el('status').textContent+=' 焦げ';
 const parts=el('parts');parts.replaceChildren();for(const p of v.parts){
  const b=document.createElement('button');b.dataset.token=p.token;b.textContent=`${p.token} ${name(p).slice(0,14)} ${g(p.massMg)}`;b.title=`${name(p)} · ${p.cut} · ${p.mm} mm · ${p.contactJ.toFixed(2)} J`;
  const info=document.createElement('small');info.textContent=`表 ${temp(p.surfaceC)} / 芯 ${temp(p.centerC)}`;b.append(info);b.onclick=()=>selectPart(p);draggable(b,p);parts.append(b);
 }
 draw(root.querySelector('canvas'),v);
}
function color(t){const a=['#4778ad','#389f91','#e0b948','#d9582e','#75352a'],f=Math.min(4,Math.max(0,t/50)),i=Math.floor(f);return `color-mix(in srgb,${a[i]},${a[Math.min(4,i+1)]} ${(f-i)*100}%)`}
function draw(canvas,v){
 const c=canvas.getContext('2d');c.clearRect(0,0,640,216);c.textAlign='center';c.font='24px system-ui';c.fillStyle='#718176';
 const board=v.device==='board';c.strokeStyle='#a8aa98';c.lineWidth=7;c.beginPath();c.roundRect(20,board?175:20,600,board?12:170,board?4:28);c.stroke();
 if(!v.parts.length){c.fillText(v.name==='hand'?'手に持つ':board?'食材を置く':'ここに入れる',320,113);return}
 const solids=v.parts.filter(p=>!p.main),bath=v.parts.find(p=>p.main);
 if(bath){const h=Math.min(158,Math.max(14,158*bath.massMg/1000/v.capacityMl));c.fillStyle=color(bath.surfaceC);c.fillRect(32,181-h,576,h)}
 const cols=Math.max(1,Math.ceil(Math.sqrt(solids.length*3))),rows=Math.ceil(solids.length/cols);
 solids.forEach((p,i)=>{
  const dx=564/cols,dy=144/rows,w=Math.min(154,dx*.76),h=Math.min(dy*.82,Math.max(16,Math.sqrt(p.mm)*22));
  const x=320+(cols===1?p.x*150:dx*(i%cols-(cols-1)/2+.1*p.x)),y=102+dy*(Math.floor(i/cols)-(rows-1)/2+.08*p.y);
  for(let j=0;j<6;j++){
   const scale=1-j*.13;c.fillStyle=color(p.surfaceC+(p.centerC-p.surfaceC)*j/5);c.beginPath();c.roundRect(x-w*scale/2,y-h*scale/2,w*scale,h*scale,p.cut==='dice'?2:Math.min(w,h)*scale*.38);c.fill();
  }
  if(p.brown>0){c.strokeStyle=`rgba(62,27,12,${Math.min(.97,p.brown/36)})`;c.lineWidth=6;c.strokeRect(x-w/2,y-h/2,w,h)}
  if(w>44&&h>28){c.fillStyle='white';c.font='bold 20px system-ui';c.fillText(p.token,x,y+7)}
 });
 if(v.charred>0){c.fillStyle=`rgba(53,26,10,${Math.min(.95,v.charred)})`;c.fillRect(43,172,554,9)}
 if(!bath)return;
 const surface=181-Math.min(158,Math.max(14,158*bath.massMg/1000/v.capacityMl));
 const oil=bath.inputs.includes('oil')||v.burnerMethod==='fry'&&bath.waterMg<bath.massMg*.1;
 const boil=!oil&&bath.surfaceC>=v.boilingC-2;
 const splash=oil&&bath.surfaceC>125&&solids.some(p=>p.waterMg>0);
 if(!splash&&(oil||bath.surfaceC<60))return;
 const t=motion.matches?0:v.timePhase||0;
 c.lineWidth=3;
 for(let i=0;i<13;i++){
  const a=(i*.618+t)%1,x=56+i*43+Math.sin(5*a+i)*10;
  if(splash){c.fillStyle='#d89529';c.beginPath();c.arc(x,surface-60*4*a*(1-a),3+i%3,0,Math.PI*2);c.fill();continue}
  if(boil){c.strokeStyle='#fffbdf';c.beginPath();c.arc(x,surface+4+12*(1-a),2+6*a,0,Math.PI*2);c.stroke()}
  if(i%2)continue;
  const y=surface-75*a;
  c.strokeStyle=`rgba(119,151,169,${.7*(1-a)})`;c.lineWidth=5;c.beginPath();c.moveTo(x,y);c.bezierCurveTo(x+19,y-10,x-17,y-20,x,y-34);c.stroke();
 }
}
const motion=matchMedia('(prefers-reduced-motion: reduce)');
let running=false;
setInterval(()=>{
 if(!running||document.hidden||motion.matches)return;
 for(const {root,v} of cards.values())if(v.parts.some(p=>p.main&&p.surfaceC>=60)){
  v.timePhase=performance.now()/1400;draw(root.querySelector('canvas'),v);
 }
},110);
function merge(frame){
 running=frame.speed>0;
 if(!frame.full&&frame.revision===rev)return;
 rev=frame.revision;
 const oldTarget=$('target').value;
 if(frame.full){cards.clear();$('target').replaceChildren();$('vessels').replaceChildren();selected=null}
 for(const v of frame.vessels)update(v);
 if(frame.full&&cards.has(oldTarget))$('target').value=oldTarget;
 selectPart(selected?cards.get(selected.vessel)?.v.parts.find(p=>p.token===selected.token):null);
 $('time').textContent=Math.round(frame.time)+' 秒';$('speed').textContent=frame.speed?frame.speed+'× 加熱・放冷中':'一時停止中';
 for(const b of document.querySelectorAll('[data-speed]'))b.classList.toggle('active',+b.dataset.speed===frame.speed);
}
async function init(){
 const catalog=await get('catalog');methods=catalog.methods;
 for(const id of Object.keys(short))foods.set(id,short[id]);for(const f of catalog.foods)foods.set(f.id,f.name);
 for(const d of catalog.devices)$('device').add(new Option(label(d),d));$('device').value='pot';
 await sync('state');pantry();$('query').oninput=pantry;
 $('create').onclick=()=>host(`create ${$('newName').value.trim()} ${$('device').value}`);
 for(const b of document.querySelectorAll('[data-speed]'))b.onclick=()=>host('speed '+b.dataset.speed);
 $('advance').onclick=()=>host('advance '+$('jump').value);$('open').onclick=()=>$('load').click();
 $('load').onchange=async e=>{const f=e.target.files[0];if(f&&confirm('共有中の台所を保存データで置き換えますか？'))await sync('load?revision='+rev,f);e.target.value=''};
 setInterval(()=>{if(!pending&&!drag)sync(rev<0?'state':'state?since='+rev)},750);
}
init().catch(e=>say(e.message,true));
})();
