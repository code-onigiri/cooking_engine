"""Cooking Engine 2.6. Python sensory layer, optional Forge physics input."""
import argparse
import csv
import io
import math
import os
import subprocess
from itertools import groupby
from pathlib import Path

ROOT = Path(__file__).resolve().parent
# Single-solute means from PMC5390504. Concentration in mM.
CURVES = {
    'sweet': [(100,10.1),(200,20.2),(400,25.4)],
    'salty': [(100,17.6),(200,20.2),(400,27.3)],
    'sour': [(1,11.2),(3,19.6),(7,26.7)],
    'bitter': [(1,9.2),(2,19.1),(4,25.5)],
    'umami': [(3,12.8),(6,14),(12,16.3)]
}

def intensity(kind, x):
    """No extrapolation, missing values are not zero."""
    if x == 0:
        return 0.
    curve=CURVES[kind]
    for (a,b),(c,d) in zip(curve,curve[1:]):
        if a<=x<=c:
            return b+(d-b)*math.log(x/a)/math.log(c/a)
    return None

def receptors(r):
    # nominal mM assuming 1 kg/L. Umami refers only to added MSG monohydrate.
    mm=dict(sweet=r['sucrose_pct']*10000/342.30,
            salty=r['salt_pct']*10000/58.44,
            sour=r['citric_mg100']*10/192.12,
            bitter=r['caffeine_mg100']*10/194.19,
            umami=r['addedMsg']*10000/187.13)
    out={k:intensity(k,x) for k,x in mm.items()}
    out['suppression_possible']=int(mm['sweet']>0 and any(mm[k]>0 for k in ('salty','sour','bitter')))
    return out

def physics(path, fracture=0.5, *, kitchen=False):
    if not 0 <= fracture <= 2:
        raise ValueError('fracture must be between 0 and 2')
    p=subprocess.run(['sh','forge24.sh',str(Path(path).resolve())],
        cwd=ROOT/'physics',env=dict(os.environ,LAB_DETAIL='true',LAB_KITCHEN=str(int(kitchen)),LAB_FRACTURE=str(fracture)),
        stdout=subprocess.PIPE,text=True,check=True)
    return p.stdout

def series(text):
    raw=csv.DictReader(io.StringIO(text))
    for (name,op),group in groupby(raw,lambda r:(r['trial'],r['op'])):
        yield name,op,[{k:float(v) for k,v in r.items() if k!='trial' and v} for r in group]

def release(rows, half_life=6., partition=3., residue=.08, yield_mg=1., liquid_share=None, available_water=0.):
    """Simulate a bite. Non-calibrated knobs are explicit scenario parameters."""
    if not (half_life>0 and partition>=0 and 0<=residue<=1 and yield_mg>=0):
        raise ValueError('invalid scenario')
    first=rows[0]
    bound=first['coreWater']*first['food_g']*first['protein']*first['den']
    # Hypothetical pyrazine concentration, not a measured yield.
    py=yield_mg*math.log1p(first['brown'])*min(1,first['protein']/.10)
    mobile=1/(1+partition*first['fat'])
    initial=first['area_mm2']
    prior=juice=nose=vent=adapt=0.
    remaining=py
    for r in rows:
        t=r['sec']
        dt=t-prior
        prior=t
        n=r['chews']
        fracture=max(0,first['crisp']-r['crisp'])
        # Retrievable juice is a subset of the existing food water.
        juice=bound*(1-math.exp(-max(0,n-1)/6))
        wet=(r['saliva_g']+juice)/first['food_g']
        if liquid_share is not None:
            wet+=available_water
        wet+=r.get("access_water",0.)
        area=r['area_mm2']
        # Fraction of original structure still offering resistance.
        resistance=(area/initial if initial else 0)*(1-r['soft'])*math.exp(-wet)
        spring=first['gelled']*resistance*math.exp(-n/20)
        exposed=1-resistance
        flux=remaining*(-math.expm1(-dt*mobile*(.04+.22*fracture+.12*exposed)))
        lost=nose*(-math.expm1(-dt/3))
        nose+=flux-lost
        vent+=lost
        remaining-=flux
        assert abs(nose+remaining+vent-py)<1e-8
        signal=nose+r['lim']+r['cit']+r['hex']
        adapt+=(signal-adapt)*(-math.expm1(-dt/8))
        blocked=[name for name,fail in (
            ('scripted',initial<=0), ('first_chew',n<1),
            ('size',area>2.2), ('moisture',wet<.08), ('crust',r['crisp']>=.15)
        ) if fail]
        if liquid_share==1:
            blocked=['sip'] if t<1 else []
        if r.get("mechanically_closed"):
            blocked.append("wrapper")
        ready=not blocked
        # Liquids, frozen foods and chocolate keep scripted ending.
        end=ready or r is rows[-1]
        stage=('auto' if ready else 'limit') if end else 'chew'
        base=dict(sec=t,stage=stage,area_mm2=area,wet=wet,blocked='|'.join(blocked),chews=n,C=r['C'],crisp=r['crisp'],juice_g=juice,
                  resistance=resistance,spring=spring,py_proxy=nose,signal=signal,
                  adapted_proxy=signal/(1+adapt),maltose=r['maltose_mg100'],
                  salt_pct=r['salt_pct'],euc=r['euc_g100'],**receptors(r))
        yield base
        if end:
            break
    # Residual signal only. Do not carry bolus concentrations into this phase.
    for i in range(1,41):
        f=residue*2**(-i*.5/half_life)
        value=signal*f
        adapt+=(value-adapt)*(-math.expm1(-.5/8))
        yield dict(sec=t+i*.5,stage='after',signal=value,py_proxy=nose*f,
                   adapted_proxy=value/(1+adapt))

def oav(mg_kg,threshold_mg_kg):
    if threshold_mg_kg<=0 or mg_kg<0:
        raise ValueError('invalid concentration')
    return mg_kg/threshold_mg_kg

def simulate(text,**options):
    for name,op,rows in series(text):
        for sample in release(rows,**options):
            yield dict(trial=name,op=op,**sample)

def main():
    p=argparse.ArgumentParser()
    p.add_argument('source',nargs='?',type=Path,default=ROOT/'demo.csv')
    p.add_argument('-o',type=Path,default=Path('results.csv'))
    p.add_argument('--half-life',type=float,default=6)
    p.add_argument('--partition',type=float,default=3)
    p.add_argument('--fracture',type=float,help='crust sensitivity 0..2 (.mouth only)')
    a=p.parse_args()
    if a.fracture is not None and a.source.suffix!='.mouth':
        p.error('--fracture requires a .mouth file for physics recalculation')
    text=physics(a.source, .5 if a.fracture is None else a.fracture) if a.source.suffix=='.mouth' else a.source.read_text()
    result=list(simulate(text,half_life=a.half_life,partition=a.partition))
    with a.o.open('w',newline='') as f:
        w=csv.DictWriter(f,fieldnames=result[0]);w.writeheader();w.writerows(result)
    for r in result:
        if r['stage'] in ('auto','limit'):
            print(r['trial'],r['stage'],r['sec'],'s')

def panel_estimate(food, **means):
    """Product-level panel means only. No scale conversion from nominal taste curves."""
    import json
    model=json.loads((ROOT/'panels.json').read_text())[food]
    if not model['beats_mean']:
        return None
    if set(means)!=set(model['features']):
        raise ValueError(model['features'])
    values=[means[k] for k in model['features']]
    if not all(a<=x<=b for x,a,b in zip(values,model['lo'],model['hi'])):
        return None
    return model['intercept']+sum(x*w for x,w in zip(values,model['weights']))

if __name__=="__main__":
    main()
