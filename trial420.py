"""Headspace integration using alpha18 fixtures."""
from mesh418 import sample,wrap
from parcel415 import Parcel,mix,fry,eat,digest
from dishes415 import cook
from validate35 import save

def run():
    pot,_=Parcel.cooked(cook())
    pot.cool(1800)
    curry=pot.take(38000)
    dough=mix([('flour',30000),('water',18000)],'d')
    fat=mix([('butter',5000)],'b')
    cases=[
        ('curry',curry,[(dough,5)],'fryer',175,105,4,.98),
        ('dumpling',sample([('pork',18000),('water',12000)]),[(mix([('flour',8000),('water',4000)],'w'),1.5)],'steam',100,180,2,.1),
        ('choux',sample([('water',2500)]),[(mix([('flour',12000),('egg',18000),('water',16000),('butter',6000)],'p'),4)],'oven',200,360,12,.998),
        ('laminated',sample([('flour',30000),('water',18000)]),[(fat,.5),(dough,2),(fat,.5),(dough,2)],'oven',195,420,8,.998)]
    for name,item,extra,device,t in [
            ('beef pie','beef','onion','oven',190),('cheese calzone','cheese','tomato','oven',210),
            ('chicken bun','chicken','onion','steam',100),('fish dumpling','fish','onion','steam',100),
            ('potato samosa','potato','onion','fryer',170),('tofu pouch','tofu','egg','steam',100),
            ('custard bun','milk','egg','oven',180),('rice croquette','rice','cheese','fryer',175)]:
        cases.append((name,sample([(item,23000),(extra,8000)]),[(dough,4)],device,t,150,5,0))
    plans=[];modes=[];pockets=[];labels=[]
    for i,(name,core,layers,device,t,half,ml,_) in enumerate(cases):
        p=wrap(core,layers,4)
        for rest,dt in ([(0,.25),(900,.25),(900,.1)] if i<4 else [(120,.25)]):
            plans.append((p,t,2*half,rest,.014,0,dt))
            modes.append((device,False))
            pockets.append((ml,75*sum(d for s,d in layers),.28))
            labels.append((name,rest,dt))
    opts=dict(devices=modes,pockets=pockets)
    metrics=[];snaps=[];again=[]
    runs=fry(plans,metrics=metrics,stop=350,snapshots=snaps,**opts)
    restored=fry(plans,metrics=again,resume=snaps,**opts)
    rows=[];plates=[]
    keys='gas_ug film_ug peak_ug up_ug down_ug peak_kPa strain damage heat_J cool_J reaction_J elastic_J drift_J local_J'.split()
    for label,a,b,m,r in zip(labels,runs,restored,metrics,again,strict=True):
        p,out,changes,_=a
        if p.save()!=b[0].save() or out!=b[1] or changes!=b[2] or m!=r:raise ValueError(('restart',label,m,r))
        if m[0]+m[1]!=out['headspace'].mass()*1000 or m[0]!=m[3]-m[4]:raise ValueError('mass')
        if m[12]>1e-6:raise ValueError(("energy drift",label,m[12]))
        rows.append(dict(case=label[0],rest=label[1],dt=label[2],**dict(zip(keys,m,strict=True)),
            face_C=p.cells[p.face].temp,inner_C=p.cells[p.cavity].temp,food_mg=p.stock().mass()))
        plates.append(eat(p))
    digest(plates)
    save('results420.csv',rows)
    dispersion(rows)
    bench=[]
    for stride in (1,4):
        n,median,p95,_=fry([plans[3]]*64,True,stride,devices=[modes[3]]*64,pockets=[pockets[3]]*64,metrics=[])
        bench.append(dict(n=n,stride=stride,median_ms=int(median)/1e6,p95_ms=int(p95)/1e6))
    save('bench420.csv',bench)


def dispersion(rows):
    import subprocess
    from pathlib import Path
    here=Path(__file__).parent
    ug=int(next(r["gas_ug"] for r in rows if r["case"]=="dumpling" and not r["rest"]))
    data=subprocess.check_output(["sh",str(here/"physics/forge24.sh"),"--dispersion420",str(ug)])
    (here/"dispersion420.csv").write_bytes(data)

if __name__=='__main__':run()
