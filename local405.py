from suite40 import batch
from validate35 import save
from plate40 import consume

def recipe(power=1600,stir=0,toss=0,places=('centre','mid','rim'),seconds=100):
    s=['pan iron 185 1.2 26 16 cells meal','zones 3 .07 .78 spatial','add oil 12']
    for p in places:
        s+=['add rice 60','place '+p]
    s+=[f'toss {toss} .3 60',f'fire {seconds} {power} {stir}']
    return '\n'.join(s)


def run():
    for power in [1600,2600]:
        specs=[('still',0,0),('stir',.6,0),('toss',0,2.7),('both',.6,2.7),('pile',0,0)]
        cases=[(label,'',recipe(power,mix,hz,('mid',)*3) if label=='pile' else recipe(power,mix,hz)) for label,mix,hz in specs]
        for (label,_,_),steps in zip(cases,batch(cases),strict=True):
            r=steps[-1]
            consume(r['meal'])
            parts=[p for p in r['parts'] if p['inputs']==['rice']]
            assert len(parts)==3
            for site,p in zip(('centre','mid','rim'),parts):
                z=p['local']
                assert abs(sum(z[k] for k in ['centre','mid','rim'])-1)<1e-9
                yield dict(W=power,mode=label,start=site if label!='pile' else 'mid',
                    wet_pct=round(100*p['water_mg']/p['mass_mg'],3),
                    shell_C=round(p['shell_C'],3),patch_C=round(p['patch_C'],3),
                    brown=round(p['brown'],4),toast=round(p['toast'],4),char=round(p['charred'],4),
                    **{k:round(v,6) for k,v in z.items()},total_vapor_mg=r['vapor_mg'])

if __name__=='__main__':
    save('local405.csv',list(run()))
