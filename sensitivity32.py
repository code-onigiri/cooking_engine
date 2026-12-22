"""Hold the cooking history constant and change only core resolution."""
import csv
from kitchen import engine,run

def evaluate():
    base=(engine.ROOT/'trials32.txt').read_text().split('---')[0]
    text='---\n'.join(base.replace('16 cells',f'{n} cells') for n in (4,8,16,32,64))
    for row in run(text):
        if 'bite' not in row:
            continue
        p=row['parts'][1]
        yield dict(layers=len(p['cells']),core_C=round(p['core_C'],4),salt_mg=int(p['salt_mg']),
                   inner_salt_mg=p['core_mg']['salt'],surface_salt_mg=p['shell_mg']['salt'],
                   water_mg=int(p['water_mg']),vapor_mg=row['vapor_mg'])

if __name__=='__main__':
    rows=list(evaluate())
    with (engine.ROOT/'sensitivity32.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)
