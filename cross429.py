"""Exploratory leave-one-species-out. Each training species has equal weight."""
from math import exp
from statistics import mean
from trial429 import meat
from validate35 import save
from transport429 import Curve

def fit(rows):
    # Linear least squares at fixed time constant and sigmoid slope/midpoint.
    best=None
    species=set(r['species'] for r in rows)
    size={k:sum(r['species']==k for r in rows) for k in species}
    weights=[1/size[r['species']] for r in rows]
    for minutes in range(15,151,5):
        mobile=[r['mobile_mg']/1000
                *(1-exp(-60*r['hours']/minutes)) for r in rows]
        for mid in range(55,86,2):
            for width in range(4,21,2):
                xs=[x/(1+exp((mid-r['temp'])/width)) for r,x in zip(rows,mobile)]
                amp=min(1,sum(w*x*r['observed'] for w,x,r in zip(weights,xs,rows))/
                        sum(w*x*x for w,x in zip(weights,xs)))
                score=sum(w*(amp*x-r['observed'])**2 for w,x,r in zip(weights,xs,rows))
                model=(score,minutes*60,mid,width,amp)
                if best is None or model<best:best=model
    return Curve(*best[1:])

if __name__=='__main__':
    data=meat()
    rows=[]
    for name in sorted({r['species'] for r in data}):
        curve=fit([r for r in data if r['species']!=name])
        test=meat(curve,only=name)
        print(name,mean(abs(r['error_pp']) for r in test),curve)
        rows.extend(dict(**r,**vars(curve)) for r in test)
    print('overall',mean(abs(r['error_pp']) for r in rows))
    save('cross429.csv',rows)
