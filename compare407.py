"""Standalone view of measured simulation outputs and reproducible scripts."""
import csv,json
from pathlib import Path
from dishes407 import cases

root=Path(__file__).resolve().parent
def read(name):
    with (root/(name+'407.csv')).open() as f:
        return list(csv.DictReader(f))
records=read('dishes')
layers=read('layers')
edges=read('links')
for row,(dish,mode,script) in zip(records,cases(),strict=True):
    assert row['dish']==dish and row['variant']==mode and row['end']=='auto'
    def matching(data):
        return [x for x in data if (x['dish'],x['variant'])==(dish,mode)]
    row['layers']=matching(layers)
    row['links']=matching(edges)
    row['script']=script
    assert len(row['links'])-int(row['detached'])==int(row['active'])
assert len(records)==27

html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>重なりと剥離 | Cooking Engine α7</title>
<style>
body{max-width:960px;width:92%;margin:4vw auto 9vh;color:#193f39;background:#f6f5ee;font:16px/1.65 system-ui;font-variant-numeric:tabular-nums}
select{font:inherit;padding:9px;max-width:100%;color:inherit;border:1px solid #b2c5bb;border-radius:8px;background:white}
section{padding:20px;background:white;border-radius:15px;margin:16px 0}
#pile{display:flex;gap:14px;align-items:flex-end;flex-wrap:wrap}
article{min-width:190px;flex:1;border-bottom:5px solid #304643;padding-bottom:5px}
.cell{padding:9px 13px;border-radius:8px;margin:3px 0;background:#f4e6cd;color:#372a1a}
.cell b{display:block}.link{padding:4px;text-align:center;color:#285f56;font-size:14px;background:#e5f3ee}
small{color:#546c68}.scroll{overflow:auto}table{width:100%;white-space:nowrap;border-collapse:collapse}td,th{padding:8px;text-align:right;border-bottom:1px solid #ddd}td:first-child,th:first-child{text-align:left}th{background:#17443d;color:white}tr:hover{background:#fcf0dc}pre{overflow:auto;padding:12px;background:#173f3a;color:white;border-radius:9px}h2{font-size:1.15em}summary{cursor:pointer}#headline{font-size:1.2em}
</style><small>COOKING ENGINE　4.0 α7</small><h1>重ねる、返す、はがす</h1>
<p>3品 × 9条件の計算結果。料理と操作を切り替えると、完成時の重なりと、各層の加熱・水分移動を比較できます。</p>
<select id="dish" aria-label="料理"></select> <select id="mode" aria-label="試験条件"></select>
<section><b id="headline"></b><p id="details"></p><div id="pile"></div>
<small>下線は下側。横に並んだものは分離した塊です。各層は中心温度と全層の水分率を示します。厚みは模式的です。</small></section>
<section><h2>接触面を通った正味量</h2><p>正は下から上、負は上から下。分離後は切れた時点の向き。結合度は0〜1の仮指標です。</p>
<div class="scroll"><table><thead><tr><th>下 → 上<th>接触<th>結合度<th>熱 kJ<th>水 g<th>塩 mg<th>糖 mg</thead><tbody id="faces"></tbody></table></div></section>
<section><h2>層ごとの状態</h2><div class="scroll"><table><thead><tr><th>層<th>質量 g<th>外層 ℃<th>表面糊化<th>表面変性<th>焼き色指標<th>鍋接触 cm²·秒</thead><tbody id="parts"></tbody></table></div>
<details><summary>試験に使った入力を開く</summary><pre id="script"></pre></details></section>
<p>料理名は材料と構造から推定。包み込みは上下の層で近似しています。温度は未校正のモデル出力です。</p>
<script>
const records=DATA,by=id=>document.getElementById(id),dish=by('dish'),mode=by('mode');
const labels={base:'標準',flip_change:'裏返しの有無を変更',early:'加熱前に弱くはがす',gentle:'完成後に弱くはがす',strong:'完成後に全分離',stir:'強い攪拌 12秒',long_stir:'強い攪拌 25秒',control:'比較条件',restack:'全分離後に重ね直して20秒加熱'};
const foods={jp01079:'パン粉衣',pork:'豚肉',egg:'卵',rice:'ご飯',flour:'皮',mince:'餡'};
const fmt=(x,d=2)=>Number(x).toFixed(d);
for(const name of new Set(records.map(r=>r.dish)))dish.add(new Option(name,name));
for(const [key,label] of Object.entries(labels))mode.add(new Option(label,key));
function draw(){
 const r=records.find(x=>x.dish===dish.value&&x.variant===mode.value);
 const nodes=new Map(r.layers.map(p=>[p.id,p]));
 const name=id=>{let p=nodes.get(id);return id+' '+foods[p.ingredients.split('+')[0]]};
 const live=r.links.filter(l=>l.active==='True'),down=new Map(live.map(l=>[l.upper,l])),covered=new Set(live.map(l=>l.lower));
 const note=mode.value==='control'?{'カツ丼':'卵液を上に載せる','オムライス':'投入順を逆にする','餃子':'差し水なし'}[dish.value]+' ｜ ':'';
 by('headline').textContent=note+'識別　'+r.title;
 by('details').textContent='接触 '+r.active+' 面 ｜ 結合度0.2以上 '+r.bound+' 面 ｜ 蒸発 '+r.vapor_mg/1000+' g ｜ 食品平均 '+fmt(r.food_C,1)+' ℃';
 let html='';
 for(let id of nodes.keys())if(!covered.has(id)){
   html+='<article>';let n=0;
   while(id){
     if(++n>nodes.size)throw Error('cycle');
     const p=nodes.get(id),l=down.get(id);
     html+='<div class="cell" style="background:hsl('+Math.max(20,55-p.core_C*.28)+' 80% '+(96-p.wet_pct*.15)+'%)"><b>'+name(id)+'</b>中心 '+fmt(p.core_C,1)+' ℃　水分 '+fmt(p.wet_pct,1)+'%</div>';
     if(l)html+='<div class="link">結合度 '+fmt(l.bond,3)+'</div>';
     id=l?.lower;
   }
   html+='</article>';
 }
 by('pile').innerHTML=html;by('script').textContent=r.script;
 const tr=values=>'<tr>'+values.map(v=>'<td>'+v+'</td>').join('')+'</tr>';
 by('faces').innerHTML=r.links.map(l=>tr([name(l.lower)+' → '+name(l.upper),l.active==='True'?'接触':'分離',fmt(l.bond,3),fmt(l.heat_J/1000),fmt(l.water_mg/1000,3),l.salt_mg,l.sugar_mg])).join('');
 by('parts').innerHTML=r.layers.map(p=>tr([name(p.id),p.mass_mg/1000,fmt(p.shell_C,1),fmt(p.shell_gel),fmt(p.shell_den),fmt(p.toast),fmt(p.contact_cm2s,0)])).join('');
}
dish.onchange=mode.onchange=draw;draw();
</script></html>"""
(root/'compare407.html').write_text(html.replace('DATA',json.dumps(records,ensure_ascii=False)))
