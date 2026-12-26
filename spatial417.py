"""Reduce voxel occupancy to coupled thermal columns. Mass stays in Parcel."""
from copy import deepcopy
from math import exp
from dough416 import grid
from parcel415 import Parcel,mix,total,audit,fry,eat,digest
from meal40 import portion
from inventory411 import MASS,Stock
from dishes415 import cook
from validate35 import save


def split(stock,weights):
    rest=deepcopy(stock)
    result=[]
    for m in portion({i:w*stock.mass() for i,w in enumerate(weights)},stock.mass()).values():
        s=Stock()
        rest.send(s,portion({k:rest.amount(k) for k in MASS},m))
        result.append(s)
    return result


def build(core,layers,offset,area,compression=1,detail=0):
    hist,_=grid(False,offset)
    count=detail or (4 if abs(offset)>.1 else 2)
    if count not in (2,4):raise ValueError('resolution')
    def weights(role):
        cuts=[0,3,4,5,8] if count==4 else [0,4,8]
        return [sum(hist[role][a:b]) for a,b in zip(cuts,cuts[1:])]
    reference=grid(False)[0][0]
    cuts=[0,3,4,5,8] if count==4 else [0,4,8]
    fractions=[sum(reference[a:b])/sum(reference) for a,b in zip(cuts,cuts[1:])]
    p=Parcel()
    # Common exterior film, then independent paths from the filling to that film.
    shell,depth=layers[-1]
    film,last=split(shell,[1,4])
    p.surround('skin',film,depth*.2*compression,1)
    layers=layers[:-1]+[(last,.8*depth)]
    columns=[split(core,weights(1))]+[split(s,weights(0)) for s,d in layers]
    walls=[]
    for i,group in enumerate(zip(*columns)):
        p.face=''
        local_area=area*fractions[i]
        factor=weights(0)[i]/sum(weights(0))/fractions[i]*compression
        walls.append(sum(d for s,d in layers)*factor+depth*.2*compression)
        for j,s in enumerate(group):
            mm=3 if not j else layers[j-1][1]*factor
            p.surround(f'c{i}_{j}',s,mm,1,area=local_area)
            if not j:p.cells[p.face].region='core'
            if i:p.edges.append([f'c{i-1}_{j}/0',p.face,.035])
        p.edges.append([p.face,'skin/0',400*local_area/(p.cells[p.face].mm+p.cells['skin/0'].mm)])
    p.face='skin/0'
    p.cavity=f'c{walls.index(min(walls))}_0/0'
    audit(total([core,film,*[s for s,d in layers]]),p.stock())
    return p,walls


def cavity(p,wall,void_ml,vent):
    # Interim estimate from local water vapour saturation and thermal air expansion.
    t=p.cells[p.cavity].temp
    pressure=max(0,101.325*((273.15+t)/298.15-1)+.611*exp(17.27*t/(237.3+t))-3.17)
    pressure*=1-vent
    strain=min(.6,pressure*.012/wall)
    volume=void_ml*(1+strain)
    excess=pressure/(1+strain)-14*wall
    p.cut(max(p.opening,min(1,max(0,excess/60))))
    for n,c in p.cells.items():
        if c.region!='core':c.mm/=1+strain
    for e in p.edges:
        if p.cells[e[0]].region!='core' or p.cells[e[1]].region!='core':e[2]*=1+strain
    return volume,pressure/(1+strain)


def run():
    pot,_=Parcel.cooked(cook())
    pot.cool(1800)
    curry=pot.take(38000).stock()
    dough=mix([('flour',30000),('water',18000)],'d')
    butter=mix([('butter',5000)],'b')
    paste=mix([('flour',12000),('egg',18000),('water',16000),('butter',6000)],'p')
    meat=mix([('pork',18000),('water',12000)],'m')
    cases=[
        ('カレーパン',curry,[(dough,5)],'fryer',175,210,4,.12),
        ('小籠包',meat,[(mix([('flour',8000),('water',4000)],'w'),1.5)],'steam',100,360,2,.12),
        ('シュー皮',mix([('water',2500)],'v'),[(paste,4)],'oven',200,720,12,.2),
        ('クロワッサン層',dough,[(butter,.5),(dough,2),(butter,.5),(dough,2)],'oven',195,840,8,.65)]
    jobs=[];plans=[];devices=[]
    for name,core,layers,device,temp,sec,void,vent in cases:
        for shift,press,detail in [(0,1,0),(-.2,1,0),(0,1,4),(-.2,.65,4)]:
            p,w=build(core,layers,shift,.014,press,detail)
            plans.append((p,temp,sec//2,0,.014,0,.25))
            devices.append((device,False))
            jobs.append((name,shift,press,w,void,vent))
    mid=fry(plans,devices=devices)
    second=[];rows=[]
    for (p,out,*_),job,plan in zip(mid,jobs,plans):
        name,shift,press,w,void,vent=job
        left=p.cells['c0_0/0']
        right=p.cells[f'c{len(w)-1}_0/0']
        volume,pressure=cavity(p,min(w),void,vent)
        rows.append(dict(case=name,shift=shift,compression=press,columns=len(w),
            left_mm=round(w[0],3),right_mm=round(w[-1],3),left_C=round(left.temp,3),right_C=round(right.temp,3),
            left_water_delta_mg=left.stock.amount('water')-plan[0].cells['c0_0/0'].stock.amount('water'),
            void_ml=round(volume,3),pressure_proxy_kPa=round(pressure,2),opening=round(p.opening,4)))
        second.append((Parcel.load(p.save()),*plan[1:]))
    # Suppress fresh immersion film on stage two. Fractional edge carries reset.
    end=fry(second,devices=devices,continuation=True)
    plates=[]
    for row,(p,out,*_),(_,old,*_),plan in zip(rows,end,mid,plans):
        row.update(mass_mg=p.stock().mass(),leak_mg=out['leak'].mass(),vapor_mg=out['vapor'].mass()+old['vapor'].mass())
        before=plan[0].stock()
        if row['case']=='カレーパン':
            before['fat']['bath@oil']+=500000
            before['fat']['next_bath@oil']+=500000
        audit(before,total([p.stock(),*old.values(),*out.values()]),True)
        plates.append(eat(p))
    digest(plates)
    save('results417.csv',rows)
    bench=[]
    for i in (0,1):
        for stride in (1,4):
            n,median,p95,_=fry([plans[i]]*64,True,stride,devices=[devices[i]]*64)
            bench.append(dict(columns=rows[i]['columns'],items=n,stride=stride,median_ms=int(median)/1e6,p95_ms=int(p95)/1e6))
    save('bench417.csv',bench)


if __name__=='__main__':run()
