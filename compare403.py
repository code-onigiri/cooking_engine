"""Build a standalone comparison without a web server."""
from pathlib import Path
from html import escape
import csv

root=Path(__file__).resolve().parent
def read(name):
    with (root/(name+'.csv')).open() as f:
        return list(csv.DictReader(f))

def table(keys,rows):
    def row(v):
        return '<tr>'+''.join('<td>'+escape(str(i))+'</td>' for i in v)+'</tr>'
    return '<div><table><thead>'+row(keys.split())+'</thead><tbody>'+''.join(map(row,rows))+'</tbody></table></div>'

a,b=read('baseline402'),read('results40')
assert len(a)==len(b)==38
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>鍋に届く熱 | α3</title>
<style>body{max-width:1000px;margin:auto;padding:4vw;background:#faf8f0;color:#154441;font:16px/1.6 system-ui}div{overflow:auto;max-height:70vh}table{width:100%;border-spacing:0;background:white;font-variant-numeric:tabular-nums}td{padding:7px 10px;text-align:right;white-space:nowrap;border-bottom:1px solid #eee}td:first-child{text-align:left}thead{position:sticky;top:0;background:#164640;color:white}tbody tr:hover{background:#ffecce}h2{margin-top:2em}b{color:#a04822}</style>
<small>COOKING ENGINE　4.0 α3</small><h1>鍋振りで失う熱と、米に残る水</h1>
<p>卵チャーハン253 g、毎秒2.7回。鍋への正味入力を基準に、1回80 msの受熱中断を仮定すると、蒸発量は<b>114.99 → 89.54 g</b>。この差は実験で確かめる必要がある。</p>
<h2>01　同じ材料で熱源を切り替える</h2><p>正味指定は鍋に届く出力、他は機器・燃料の入力。効率は湯沸かし試験を参考にした仮定。熱源間の性能順位は示さない。</p>"""
src=read('source403')
names=dict(net='正味指定',gas='ガス',wood='薪',ih='IH')
html+=table('熱源 中断ms/回 鍋入力kJ 蒸発g 鍋℃ 食品℃ 識別',[
    (names[x['source']],int(float(x['lift_s'])*1000),round(int(x['delivered_J'])/1000,2),
     int(x['vapor_mg'])/1000,x['pan_C'],round(float(x['food_C']),1),x['label']) for x in src[5:]])
html+='<h2>02　各機構を切り分ける</h2><p>正味指定で受熱中断なし。局所温度と焼き色指標は表面の推定値。</p>'
html+=table('有効な機構 滞留ピークmg 蒸発g 局所℃ 焼き色指標',[
    (n,x['peak_cloud_mg'],int(x['vapor_mg'])/1000,x['patch_C'],x['toast']) for n,x in zip(
    ['旧条件','蒸気','保水','反転','蒸気＋保水','全部'],src[:6],strict=True)])
html+='<h2>03　無油米飯の最終水分</h2><p>参照値56.51%。実測1点に対し正味入力が不明なため6通りを試算。鍋振りあり。</p>'
html+=table('W α2％ α3％ α3誤差ポイント',[(x['W'],x['water_pct'],y['water_pct'],y['error_pp']) for x,y in zip(read('reference402'),read('reference403'),strict=True) if x['mode']=='toss'])
html+='<h2>04　38品の回帰</h2><p>鍋振りなしの元レシピ。合否は料理別の物理指標を評価。差の絶対値順。</p>'
rows=[]
for x,y in zip(a,b,strict=True):
    assert x['name']==y['name']
    rows.append((x['name'],x['vapor_mg'],y['vapor_mg'],int(y['vapor_mg'])-int(x['vapor_mg']),y['cooked_C'],y['identified'],y['passed']))
html+=table('料理 α2蒸発mg α3蒸発mg 差mg 食品℃ 識別 合格',sorted(rows,key=lambda r:-abs(r[3])))
(root/'compare403.html').write_text(html+'</html>')
