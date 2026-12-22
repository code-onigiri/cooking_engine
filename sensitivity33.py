"""Compare post-cut temperatures and fluxes across layer counts."""
import csv
from kitchen import engine,run


def evaluate():
    base=(engine.ROOT/'trials33.txt').read_text().split('---')[2].strip()
    source='\n---\n'.join(base.replace('16 cells', f'{n} cells') for n in (4,8,16,32,64))
    for row in run(source):
        if 'bite' in row:
            p=row['parts'][1]
            c=p['cut']
            yield dict(layers=len(p['cells']),mid_C=round(c['mid_C'],4),face_C=round(c['face_C'],4),
                       drip_mg=int(c['drip_mg']),cut_vapor_mg=int(c['vapor_mg']),
                       residual_J=row['pan']['residual_J'])


if __name__=='__main__':
    rows=list(evaluate())
    with (engine.ROOT/'sensitivity33.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)
