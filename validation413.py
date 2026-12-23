"""Evaluate the same thermal histories with baseline and profile-weighted capacity."""
from statistics import mean
from kitchen import run
from validate35 import slab,CHICKEN,PORK,save
from compare412 import DATA

EXTERNAL={(t,h):v for t,values in [(60,[18.16,21.13,22.46]),(65,[19.55,24.41,29.64]),
    (70,[25.21,28.79,30.58]),(75,[29.05,31.61,36.66])]
    for h,v in zip([2,3,4] if t<70 else [1,1.5,2],values,strict=True)}
BEEF={(t,h):v for t,(times,_,values) in DATA.items() for h,v in zip(times,values,strict=True)}
SETS=[('chicken',25,CHICKEN,[(60,3),(70,3)]),('jp11127',10,PORK,[(50,12),(60,12),(75,.5)]),
      ('beef',25,BEEF,[(60,6),(80,6)]),('jp11127',25,EXTERNAL,[])]


def evaluate(write=True):
    cases=[(food,mm,t,h,x,'external' if not fit else 'fit' if (t,h) in fit else 'check')
           for food,mm,data,fit in SETS for (t,h),x in data.items()]
    scripts=[slab(f,t,h,m,layers=16) for f,m,t,h,_,_ in cases]
    parts=[r['parts'][-1] for r in run('\n---\n'.join(scripts),tissue413=True) if 'bite' in r]
    weights={k:[0.]*4 for k,_,_,_ in SETS}
    groups={'chicken':iter([[1],[2]]),'jp11127':iter([[0],[1],[2]]),'beef':iter([[1],[2,3]])}
    rows=[]
    for (food,mm,t,h,x,role),p in zip(cases,parts,strict=True):
        q=p['tissue413']
        lo,hi,*_=p['thermal']['dose']
        old=13.601139989196973*lo+12.37597474646407*hi
        if role=='fit':
            indices=next(groups[food])
            basis=q['basis']
            residual=x-sum(a*b for a,b in zip(weights[food],basis))
            for j in indices:weights[food][j]=residual/sum(basis[i] for i in indices)
        rows.append(dict(food=food,mm=mm,C=t,h=h,role=role,observed=x,baseline=round(old,5),
                         projected=round(q['loss_pct'],5),error_pp=round(q['loss_pct']-x,5)))
    if write:print(weights)
    if write:save('validation413.csv',rows)
    for food,mm,_,_ in SETS:
        test=[r for r in rows if r['food']==food and r['mm']==mm and r['role']!='fit']
        if write:print(food,mm,len(test),*[mean(abs(r[k]-r['observed']) for r in test) for k in ('baseline','projected')])
    return rows


if __name__=='__main__':evaluate()
