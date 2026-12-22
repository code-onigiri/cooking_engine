from pathlib import Path
import csv
from html import escape

root=Path(__file__).resolve().parent
def read(name):
    with (root/(name+'.csv')).open() as f:
        return list(csv.DictReader(f))

def table(keys,rows):
    def row(values):
        return '<tr>'+''.join('<td>'+escape(str(v))+'</td>' for v in values)+'</tr>'
    return '<div><table><thead>'+row(keys.split())+'</thead><tbody>'+''.join(map(row,rows))+'</tbody></table></div>'

a,b=read('baseline40'),read('baseline402')
assert len(a)==len(b)==38
delta=[]
for x,y in zip(a,b):
    assert x['name']==y['name']
    diff=int(y['vapor_mg'])-int(x['vapor_mg'])
    delta.append([x['name'],x['vapor_mg'],y['vapor_mg'],f'{diff:+}',y['identified'],y['check'],y['value'],y['passed']])
html="""<!doctype html><html lang=ja><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>鍋振りの効果 | 4.0 α2</title>
<style>body{max-width:960px;margin:auto;padding:4vw;background:#faf8f0;color:#154441;font:16px/1.6 system-ui}div{overflow:auto;max-height:68vh}table{width:100%;border-spacing:0;background:white;font-variant-numeric:tabular-nums}td{padding:6px 10px;text-align:right;white-space:nowrap;border-bottom:1px solid #eee}td:first-child{text-align:left}thead{position:sticky;top:0;background:#164640;color:white}tbody tr:hover{background:#ffecce}h2{margin-top:2em}b{color:#a04822}</style>
<small>COOKING ENGINE　4.0 α2</small><h1>鍋から離れると、米は乾くか</h1>
<p>卵チャーハンの米180 gで鍋振りを加えると、平均接触面は426 → 368 cm²、露出面は426 → 487 cm²。全工程の蒸発量は<b>約1 g減少</b>した。面積はモデル推定。周波数以外の動作条件は仮定。</p>
<h2>01　投入量と鍋振り</h2><p>米投入後100秒の平均面積と最終鍋温。蒸発量は卵の予備加熱を含む。浮く割合は1回ごとの対象率。</p>"""
m=read('motion402')
html+=table('米g Hz 浮く割合 高さmm 接触cm² 露出cm² 蒸発mg 鍋℃ 判定',[list(r.values()) for r in m])
html+='<h2>02　無油米飯の水分比較</h2><p>文献値56.51 ± 0.61%。鍋への正味入力は未詳。6水準の感度試験で、各列は湿量基準の水分%。</p>'
r=read('reference402')
html+=table('正味W α α2重なり α2重なり＋鍋振り',[ [r[i]['W']]+[v['water_pct'] for v in r[i:i+3]] for i in range(0,len(r),3)])
html+='<h2>03　固定入力38品</h2><p>鍋振りを追加せず前版と比較。差の絶対値順。合否は各料理の物理指標に対するもので、識別名の正解判定は含まない。</p>'
html+=table('料理 α蒸発mg α2蒸発mg 差mg 識別 指標 値 合格',sorted(delta,key=lambda x:-abs(int(x[3]))))
(root/'compare402.html').write_text(html+'</html>')
