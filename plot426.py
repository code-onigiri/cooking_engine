import csv
from pathlib import Path

rows=list(csv.DictReader(Path('layers426.csv').read_text().splitlines()))
svg=['<svg xmlns="http://www.w3.org/2000/svg" width="820" height="530" viewBox="0 0 820 530">',
     '<rect width="100%" height="100%" fill="#fffaf0"/>',
     '<g font-family="sans-serif" fill="#263432" text-anchor="middle">']

def label(x,y,s,size=16):
    svg.append(f'<text x="{x}" y="{y}" font-size="{size}">{s}</text>')

label(410,38,'衣の断面とサクサク感の推移  ·  α26',23)
label(410,70,'数値はモデル指標  /  橙が濃いほど割れやすい  /  加熱240秒の試験',15)
for j,title in enumerate(['表面','第2層','第3層','第4層','第5層','肉側']):
    label(232+j*99,111,title)
cases=[('broth',t,'出汁') for t in ('0','0.1','0.5','1','3','10')]+[('thick','1','粘度8倍'),('cracked','1','亀裂あり')]
for i,(case,t,name) in enumerate(cases):
    y=124+i*47+(12 if i>=6 else 0)
    label(95,y+27,name+'  '+t+' 秒')
    data=[float(r['crisp']) for r in rows if (r['fry_s'],r['case'],r['seconds'])==('240',case,t)]
    assert len(data)==6
    for j,v in enumerate(data):
        x=185+j*99
        svg.append(f'<rect x="{x}" y="{y}" width="94" height="42" rx="5" fill="#e08816" opacity="{.06+.94*min(1,v/.7)}"/>')
        label(x+47,y+27,f'{v:.2f}')
Path('profile426.svg').write_text('\n'.join(svg+['</g></svg>\n']))
