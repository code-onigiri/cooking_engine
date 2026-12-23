"""SC in cook loss (brisket). Separate the historical fit from an added release lag."""
from compare412 import DATA
from stock414 import extract,tag,Tissue
from statistics import mean
from validate35 import save


def evaluate():
    meat=Tissue(73300,4800,19250,1250,0,1400,25)
    cases=[(t,h,value,'anchor' if h in (2,hours[-1]) else 'time')
           for t,(hours,values,_) in DATA.items() for h,value in zip(hours,values)]
    plans=[({'meat':meat},60000,t,h*3600) for t,h,_,_ in cases]
    rows=[]
    o=tag('meat')
    for (t,h,value,role),(_,_,bath,state) in zip(cases,extract(plans),strict=True):
        out=bath.stock['protein'][o]*100/meat.collagen
        rows.append(dict(C=t,h=h,role=role,measured=value,soluble_pct=state[o]['soluble']*.08,
                         released_pct=round(out,4),error_pp=round(out-value,4)))
    return rows


if __name__=='__main__':
    rows=evaluate()
    save('validation414.csv',rows)
    print(mean(abs(r['error_pp']) for r in rows if r['role']=='time'))
