"""Replayable stress cases and ledger reconstruction, using only the standard library."""
import csv
import random
from kitchen import engine, run


def scenarios():
    rng=random.Random(31)
    foods=['chicken','potato','rice','tofu','onion','beef','pork','egg']
    for _ in range(24):
        pan=f'pan iron {rng.randint(80,205)} 1.2 26 {rng.choice([4,8,16,32])}'
        batch=[pan,'add water 50','add oil 5','add salt 1']
        for _ in range(3):
            batch.append(f'add {rng.choice(foods)} {rng.randint(40,120)} {rng.randint(2,30)}')
        batch.extend([f'fire {rng.randint(10,60)} {rng.randint(500,3200)} {rng.choice([0,.3,.85])}',
                      'add egg 20','fire 30 800 .6'])
        yield '\n'.join(batch)


def audit():
    for r in run('\n---\n'.join(scenarios())):
        p=r['pan']
        yield dict(trial=r['trial'],step=r['step'],layers=p['layers'],
                   mass_error_mg=int(sum(r['input_mg'].values())-r['state']['mass_mg']-r['vapor_mg']),
                   heat_error_J=p['residual_J'],projection_error_J=p['projection_error_J'])


if __name__=='__main__':
    rows=list(audit())
    with (engine.ROOT/'audit31.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)
    print(len(rows), [max(abs(r[k]) for r in rows) for k in list(rows[0])[3:]])
