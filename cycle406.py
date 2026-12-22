from suite40 import batch
from plate40 import consume
from validate35 import save

pan='pan iron 185 1.2 26 16 cells meal\nzones 3 .07 .78 auto\n'
def scenarios():
    s=pan+'add oil 12\nadd rice 180\nfire 100 1600 0.6'
    yield 'single',s
    yield 'three',s.replace('add rice 180','\n'.join(['add rice 60']*3))
    yield 'still',s.replace('0.6','0')
    yield 'remix',s.replace('fire 100 1600 0.6','fire 60 1600 0\nfire 40 1600 0.6')
    yield 'late',s.replace('add rice 180','add rice 60\nfire 10 1600 0.6\nadd rice 120').replace('fire 100','fire 90')
    yield 'toss',s.replace('fire 100','toss 2.7 0.3 60\nfire 100').replace('1600 0.6','1600 0')
    for t in (5,25,80):
        yield 'steam'+str(t),pan+f'add water 180 95\nfire 25 1600 0\nadd potato 100 {t}\nfire 45 900 0'
    yield 'grain',pan+'add water 230 90\nadd grain 100\nfire 480 500 0.1'
    yield 'meat',pan+'add water 300 85\nadd salt 4\nadd chicken 100 10\nfire 480 650 0.1'

def evaluate():
    tests=[(name,'',s) for name,s in scenarios()]
    for (name,_,_),steps in zip(tests,batch(tests),strict=True):
        r=steps[-1]
        consume(r['meal'])
        solids=[p for p in r['parts'] if p['token']!='main']
        water=[p['water36'] for p in solids]
        wet=[100*p['water_mg']/p['mass_mg'] for p in solids]
        yield dict(case=name,**r['cycle'],net_vapor_mg=r['vapor_mg'],
            dew_solid_mg=sum(p['condensed_mg'] for p in solids),
            liquid_in_mg=sum(w['incoming'] for w in water),
            liquid_out_mg=sum(w['outgoing'] for w in water),
            wet_min=round(min(wet),4),wet_max=round(max(wet),4),
            residual_J=r['pan']['residual_J'])
if __name__=='__main__':
    save('cycle406.csv',list(evaluate()))
