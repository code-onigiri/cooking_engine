"""Replay the same 24 cooking histories used by audit31 with layer inventories."""
import csv
import audit31
from kitchen import engine, run


def audit():
    scripts=[s.replace('\n',' cells\n',1) for s in audit31.scenarios()]
    for r in run('\n---\n'.join(scripts)):
        p=r['pan']
        yield dict(trial=r['trial'],step=r['step'],layers=p['layers'],
                   mass_error_mg=int(sum(r['input_mg'].values())-r['state']['mass_mg']-r['vapor_mg']),
                   heat_error_J=p['residual_J'],projection_error_J=p['projection_error_J'])


if __name__=='__main__':
    rows=list(audit())
    with (engine.ROOT/'audit32.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)
    print(len(rows), [max(abs(r[k]) for r in rows) for k in list(rows[0])[3:]])
