"""Matched dough and filling. Each row is a separate simulation."""
from dishes415 import cook
from dough416 import proof,grid,allocate,serve,reload_meal
from parcel415 import Parcel,total,audit,fry,digest
from inventory411 import Graph,MASS
from validate35 import save
from copy import deepcopy

def main():
    r=cook()
    pot,by=Parcel.cooked(r)
    pot.cool(1800)
    filling=pot.take(38000)
    plans=[];devices=[];jobs=[]
    for desc,opened,kind,hours,shift,notch in [
        ('カレーピザ',True,'oven',16,0,0),('カレーパン',False,'fryer',16,0,0),
        ('包み焼き',False,'oven',16,0,0),('開放揚げ',True,'fryer',16,0,0),
        ('未発酵',False,'fryer',0,0,0),('長時間発酵',False,'fryer',30,0,0),
        ('左寄り',False,'fryer',16,-.2,0),('浅い傷',False,'fryer',16,0,.12),
        ('深い傷',False,'fryer',16,0,.45),('左寄り＋浅い傷',False,'fryer',16,-.2,.12)]:
        p=Parcel.load(filling.save())
        raw,s,gas,meta=proof(hours)
        hist,cut=grid(opened,shift,notch,meta['void'])
        area=.021 if opened else .014
        depth=(2.6 if opened else 4)*(1+(meta['volume']-1)*(.24 if opened else .45))
        p.surround('dough',s,depth,6,area=area)
        plans.append((Parcel.load(p.save()),*( (210,450) if kind=='oven' else (175,210)),120,area,cut,.25))
        devices.append((kind,opened))
        jobs.append((desc,hist,raw,gas,meta))
    snapshots=[]
    runs=fry(plans,devices=devices,stop=369,snapshots=snapshots)
    resumed=fry(plans,devices=devices,resume=snapshots)
    for (p,out,c,_),(q,loss,d,_) in zip(runs,resumed,strict=True):
        if p.save()!=q.save() or out!=loss or c!=d:raise ValueError('restart')
    allocations=allocate([(p,job[1]) for (p,*_),job in zip(runs,jobs)])
    plates=[];half=[]
    for (p,*_),slices in zip(runs,allocations):
        first,data=serve(p,slices,4)
        rest,left=reload_meal(data)
        half.append(rest)
        last,_=serve(rest,left,4)
        plates.extend([first,last])
    digest(plates)
    rows=[];bites=[]
    for i,(desc,hist,raw,gas,meta) in enumerate(jobs):
        p,out,_,_=runs[i]
        before=deepcopy(Graph(r).input)
        before.merge(raw)
        if devices[i][0]=='fryer':before['fat']['bath@oil']+=500000
        after=total([pot.stock(),gas,*by.values(),*out.values()])
        for j,plate in enumerate(plates[i*2:i*2+2]):
            for k,b in enumerate(plate['meal']['bites']):
                before['water']['saliva']+=b['samples'][-1]['saliva_mg']
                for o,v in b['bolus_origins'].items():
                    for key in MASS:after[key][o]+=v[key]
                core=sum(sum(v.values()) for n,v in b['portions411'].items() if p.cells[n].region=='core')
                bites.append(dict(case=desc,bite=4*j+k+1,food_mg=sum(b['food_mg'].values()),core_mg=core,
                    salt_mg=b['food_mg']['salt'],bolus_mg=sum(b['bolus_mg'].values())))
        errors=[sum(before[k][o]-after[k][o] for k in MASS) for o in set().union(*before.values(),*after.values())]
        if any(errors):raise ValueError((desc,errors))
        rows.append(dict(case=desc,device=devices[i][0],**meta,opening=round(p.opening,3),
            mass_mg=p.stock().mass(),vapor_mg=out['vapor'].mass(),oil_mg=p.stock()['fat']['bath@oil'],
            leak_mg=out['leak'].mass(),face_C=round(p.cells[p.face].temp,2),interface_C=round(p.cells[p.cavity].temp,2),
            first_half_core_mg=sum(b['core_mg'] for b in bites[-8:-4]),origin_error_mg=max(map(abs,errors))))
    save('results416.csv',rows);save('bites416.csv',bites)
    modes=[('pan',150),('pot',100),('steam',100),('oven',180),('fryer',175)]
    again=fry([(half[1],t,60,30,.007,0,.25) for _,t in modes],devices=[(m,False) for m,_ in modes])
    save('reuse416.csv',[dict(device=m,before_mg=half[1].stock().mass(),after_mg=p.stock().mass(),
        face_C=round(p.cells[p.face].temp,3),leak_mg=out['leak'].mass(),vapor_mg=out['vapor'].mass())
        for (p,out,*_),(m,t) in zip(again,modes)])
    print('10 restarts, 80 bites, 5 reheats')
if __name__=='__main__':main()
