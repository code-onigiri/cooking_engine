import csv
from suite40 import menu,batch,evaluate,ROOT
from validate35 import save

from plate40 import consume


def simulate():
    with (ROOT/'results405.csv').open() as f:
        baseline=list(csv.DictReader(f))
    with (ROOT/'calibration404.csv').open() as f:
        fit=next(csv.DictReader(f))
    cmd=f"zones 3 {fit['centre_share']} {fit['mid_share']} auto"
    items=[(n,c,s.replace('\n','\n'+cmd+'\n',1)) for n,c,s in menu()]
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
            waters=[p['water36'] for p in r['parts'] if 'water36' in p]
            yield dict(name=x['name'],liquid_in_mg=sum(w['incoming'] for w in waters),
                liquid_out_mg=sum(w['outgoing'] for w in waters),**r['cycle'],bites=count,passed=x['passed'],end=x['end'],check=x['check'],value=x['value'],
                identified=x['identified'],same_name=x['identified']==a['identified'],
                food_C=x['cooked_C'],delta_C=round(x['cooked_C']-float(a['food_C']),2),
                vapor_mg=x['vapor_mg'],delta_mg=x['vapor_mg']-int(a['vapor_mg']),
                **{k:round(v,3) for k,v in z.items()},max_error_J=x['max_error_J'])

if __name__=='__main__':
    data=list(simulate())
    save('results406.csv',data)
    print(len(data),sum(x['passed'] for x in data),sum(x['same_name'] for x in data))
