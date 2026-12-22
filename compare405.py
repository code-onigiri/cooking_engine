"""Offline view for the local placement, regression and tick experiments."""
import csv,json
from pathlib import Path
from html import escape

root=Path(__file__).resolve().parent
def read(name):
    with (root/name).open() as f:
        return list(csv.DictReader(f))

def table(names,rows):
    def row(vals):
        return '<tr>'+''.join('<td>'+escape(str(x))+'</td>' for x in vals)+'</tr>'
    return '<div class="scroll"><table><thead>'+row(names.split())+'</thead><tbody>'+''.join(map(row,rows))+'</tbody></table></div>'

data=read('local405.csv')
assert len(data)==30
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>同じ鍋の中の焼きむら | α5</title>
<style>
body{max-width:940px;margin:4vw auto;width:92%;font:16px/1.65 system-ui;background:#f6f5ee;color:#183e3c;font-variant-numeric:tabular-nums}
section{background:white;padding:20px;border-radius:16px}select{font:inherit;padding:7px;border-radius:7px;color:inherit}
#cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:12px;margin:18px 0}
article{padding:14px;border-radius:10px;background:#faf5e9}b{font-size:1.6em}i{display:block;height:7px;border-radius:8px;background:#257780;margin:6px 0 16px}
.scroll{overflow:auto;max-height:450px}table{background:white;width:100%;border-collapse:collapse;white-space:nowrap}td{padding:7px;text-align:right;border-bottom:1px solid #ddd}td:first-child{text-align:left}thead{position:sticky;top:0;background:#17423d;color:white}tbody tr:hover{background:#fde7c9}small{color:#52655e}
</style><small>COOKING ENGINE　4.0 α5</small><h1>同じ鍋の中の焼きむら</h1>
<p>油12 g、米60 gを3群、100秒。カードは投入時の位置ごとに同じ米を追跡。水分率は群全体、温度は終了時の外層。</p>
<section><select id="power" aria-label="正味入力"><option>1600</option><option>2600</option></select> W　
<select id="mode" aria-label="操作"><option value="still">静置</option><option value="stir">攪拌</option><option value="toss">鍋振り</option><option value="both">攪拌＋鍋振り</option><option value="pile">中間に重ねて静置</option></select>
<div id="cards"></div><div id="summary"></div></section>
<p>焦げは相対指標。数値はモデル予測で、実物の測定値や焦げた面積の割合を示さない。</p>
<script>
const data=DATA,by=id=>document.getElementById(id);
function draw(){
 const group=data.filter(r=>r.W===by('power').value&&r.mode===by('mode').value);
 by('cards').innerHTML=group.map((r,i)=>'<article>'+({centre:'中央',mid:'中間',rim:'外周'})[r.start]+'投入 ・ '+(i+1)+'群<br><b>'+Number(r.wet_pct).toFixed(2)+'%</b> 水分<i style="width:'+r.wet_pct+'%"></i>外層 '+Number(r.shell_C).toFixed(1)+' ℃<br>蒸発 '+r.evaporated_mg/1000+' g<br>焦げ '+r.char+'</article>').join('');
 const w=group.map(r=>+r.wet_pct);
 by('summary').textContent='水分率の幅 '+(Math.max(...w)-Math.min(...w)).toFixed(3)+' ポイント ｜ 全体の蒸発 '+group[0].total_vapor_mg/1000+' g';
}
by('power').onchange=by('mode').onchange=draw;draw();
</script>
<h2>Java物理計算の時間</h2><p>1更新で全鍋を50 ms分進める。Minecraft本体、同期、描画を含まない。単位はms。</p>""".replace('DATA',json.dumps(data))
html+=table('鍋数 固体群/鍋 中央値 p95 p99 最大',[[r['vessels'],r['solids']]+[round(float(v),3) for v in list(r.values())[2:]] for r in read('bench405.csv')])
a,b=read('results405.csv'),read('mid405.csv')
assert len(a)==len(b)==38
rows=[]
for x,y in zip(a,b):
    assert x['name']==y['name']
    rows.append([x['name'],y['placements'],int(x['vapor_mg'])/1000,int(y['vapor_mg'])/1000,
                 (int(y['vapor_mg'])-int(x['vapor_mg']))/1000,y['passed'],y['identified']])
html+='<h2>38品の配置試験</h2><p>標準配置と、位置指定可能な固体をすべて中間に置く条件。指定0回は対照。判定は中間配置時の物理指標と識別名。</p>'
html+=table('料理 指定回数 標準蒸発g 中間蒸発g 増減g 合格 識別',sorted(rows,key=lambda r:-abs(r[4])))
(root/'compare405.html').write_text(html+'</html>')
