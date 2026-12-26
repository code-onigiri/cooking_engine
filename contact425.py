"""Finite sauce layer contacts. Component probes, not complete dishes."""
from parcel415 import fry, mix, eat, digest
from trial424 import base, sauce, soak, Liquid, Porous
from texture423 import response
from validate35 import save


def main():
    plans=[];labels=[];metrics=[]
    for food in ('jp06134','pork','jp01048'):
        for sec in (30,120,600):
            p=base(food)
            stock=mix([('water',18000),('oil',1000),('salt',500),('sugar',500)],'bath')
            stock['glu']['bath0@water']=1.
            stock['pepper']['bath1@oil']=1.
            p.surround('film',stock,2,1)
            plans.append((p,100,sec,0,.009,0,.25))
            labels.append((food,sec))
    runs=fry(plans,devices=[('pot',False)]*len(plans),metrics=metrics,
             porous=[(sec,0,60,.65,2.1e-9) for _,sec in labels])
    rows=[];plates=[]
    for (food,sec),(p,*_) in zip(labels,runs,strict=True):
        cells=[c for n,c in p.cells.items() if n.startswith('matrix/')]
        rows.append(dict(food=food,seconds=sec,**{
            key:sum(v for c in cells for name,v in c.stock[key].items() if name.startswith('bath'))
            for key in ('water','fat','salt','sugar','glu','pepper')}))
        plates.append(eat(p,mechanics=True))
    save('transfer425.csv',rows)
    rows=[]
    for name,food,items,mu in [
        ('coffee toast','jp01174',[('jp16045',50000)],.001),
        ('egg bread','jp01026',[('egg',25000),('milk',45000)],.012),
        ('butter bread','jp01026',[('butter',25000)],.04)]:
        for sec in (1,30,120):
            p=base(food)
            q,_,_,info=soak(p,sauce(items,45),Porous(.52,600,1.8,35),Liquid(mu),sec,2)
            rows.append(dict(case=name,seconds=sec,**info,force=response(q.cells[p.face]).force))
            plates.append(eat(q,mechanics=True))
    digest(plates)
    save('bread425.csv',rows)


if __name__=='__main__':main()
