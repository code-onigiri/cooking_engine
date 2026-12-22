import csv
from suite40 import menu,batch,evaluate,ROOT
from validate35 import save

from kitchen import thickness
from plate40 import consume


def position(src,explicit):
    for line in src.splitlines():
        yield line
        if explicit and line.startswith('add ') and thickness(line.split()[1]):
            yield 'place mid'


def simulate(explicit=False):
    with (ROOT/'results404.csv').open() as f:
        baseline=list(csv.DictReader(f))
    with (ROOT/'calibration404.csv').open() as f:
        fit=next(csv.DictReader(f))
    cmd=f"zones 3 {fit['centre_share']} {fit['mid_share']} spatial"
    items=[(n,c,s.replace('\n','\n'+cmd+'\n',1)) for n,c,s in menu()]
    items=[(n,c,'\n'.join(position(s,explicit))) for n,c,s in items]
    assert len(items)==len(baseline)==38
    for i in range(0,len(items),8):
        sub=items[i:i+8]
        for j,(recipe,steps) in enumerate(zip(sub,batch(sub),strict=True)):
            x=evaluate(*recipe,steps)
            a=baseline[i+j]
            assert x['name']==a['name']
            r=steps[-1]
            z=r['zones']
            count,last,stock=consume(r['meal'])
            for key,mg in r['input_mg'].items():
                assert mg==stock[key]+r['meal']['withheld_mg'][key]+(r['vapor_mg'] if key=='water' else 0)
            yield dict(name=x['name'],placements=recipe[2].count('place mid'),bites=count,passed=x['passed'],end=x['end'],check=x['check'],value=x['value'],
                identified=x['identified'],same_name=x['identified']==a['identified'],
                food_C=x['cooked_C'],delta_C=round(x['cooked_C']-float(a['food_C']),2),
                vapor_mg=x['vapor_mg'],delta_mg=x['vapor_mg']-int(a['vapor_mg']),
                **{k:round(v,3) for k,v in z.items()},max_error_J=x['max_error_J'])

if __name__=='__main__':
    import sys
    explicit='--mid' in sys.argv
    data=list(simulate(explicit))
    save('mid405.csv' if explicit else 'results405.csv',data)
    print(len(data),sum(x['passed'] for x in data),sum(x['same_name'] for x in data))
