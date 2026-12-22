"""Separate numerical convergence from comparison with measured endpoints."""
import csv
import math
from pathlib import Path
from kitchen import run

ROOT = Path(__file__).resolve().parent
# Sotome et al., Nippon Shokuhin Kagaku Kogaku Kaishi, 53 (2006), Table 1.
# https://doi.org/10.3136/nskkk.53.451
MEDIA = [('water',3980,29.85,1.27), ('steam',3480,29.08,1.07),
         ('aqua',4260,29.10,.96)]


def exact_sphere(radius, alpha, initial, target=90):
    """Fixed 100 C surface. Fourier series at r=0, evaluated near threshold."""
    def temperature(t):
        z = math.pi**2*alpha*t/radius**2
        return 100+2*(initial-100)*sum((-1)**(j+1)*math.exp(-z*j*j) for j in range(1,51))
    lo, hi = .05*radius**2/alpha, radius**2/alpha
    for _ in range(55):
        mid = .5*(lo+hi)
        if temperature(mid)<target:
            lo=mid
        else:
            hi=mid
    return hi


def evaluate():
    trials, tags = [], []
    def add(tag, h, mm='auto', layers=16, dt=1, mass=150, temp=8.5):
        trials.append(f'grid sphere {mm} {layers} {dt}\nadd potato {mass} {temp}\nenv 3000 100 {h}')
        tags.append((tag,h,layers,dt,mass,temp))
    for kind,h,_,_ in MEDIA:
        add(kind,h)
    for n in (2,4,8,16,32,64):
        add('spatial',1e9,layers=n,dt=.1)
        add('layers',3980,layers=n)
    for dt in (.1,.5,1,5,10,30):
        add('time',3980,dt=dt)
    for mass,temp in ((140,10),(160,7)):
        add('size',3980,mass=mass,temp=temp)
    for mm in (50,55,60):
        add('diameter',3980,mm=mm)
    results = [x for x in run('\n---\n'.join(trials)) if 'bite' in x]
    refs = {key: (t*60, s*60) for key,_,t,s in MEDIA}
    for (kind,h,n,dt,m,temp), result in zip(tags,results,strict=True):
        p=result['parts'][0]['thermal']
        ref, sd = refs.get(kind, (None,None))
        if kind=='spatial':
            ref = exact_sphere(p['diameter_mm']/2,p['alpha_mm2_s'],temp)
        elif kind in ('layers','time','size','diameter'):
            ref = refs['water'][0]
        if p['t90_s']<0:
            raise ValueError('threshold not reached')
        yield dict(case=kind,h=h,layers=n,dt=dt,mass=m,initial=temp,diameter_mm=p['diameter_mm'],
                   t90_s=p['t90_s'],reference_s=ref,spread_s=sd,error_s=p['t90_s']-ref,
                   drift_J=p['drift_J'])


if __name__=='__main__':
    rows=list(evaluate())
    with (ROOT/'validation30.csv').open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n')
        writer.writeheader()
        for r in rows:
            writer.writerow({k: round(v,8) if isinstance(v,float) else v for k,v in r.items()})
    print('MAE (three media, minutes)',sum(abs(r['error_s']) for r in rows[:3])/180)
