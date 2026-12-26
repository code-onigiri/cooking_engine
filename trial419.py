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
    plans=[];modes=[];pockets=[];labels=[]
    for name,core,layers,device,t,half,ml,_ in cases:
        p=wrap(core,layers,4)
        for rest,dt in [(0,.25),(900,.25),(900,.1)]:
            plans.append((p,t,2*half,rest,.014,0,dt))
            modes.append((device,False))
            pockets.append((ml,75*sum(d for s,d in layers)))
            labels.append((name,rest,dt))
    metrics=[]
    runs=fry(plans,devices=modes,pockets=pockets,metrics=metrics)
    plates=[];rows=[]
    for (p,out,*_),label,values in zip(runs,labels,metrics,strict=True):
        name,rest,dt=label
        peak,gas,made,returned,pressure,strain,evap,cond,external,error=values
        if gas!=made-returned or gas!=out['headspace'].mass() or error>1e-7:raise ValueError('phase balance')
        rows.append(dict(case=name,rest_s=rest,dt=dt,peak_mg=int(peak),gas_mg=int(gas),
            evaporated_mg=int(made),condensed_mg=int(returned),peak_kPa=round(pressure,3),
            stretch=round(strain,5),evap_J=round(evap,5),cond_J=round(cond,5),
            external_latent_J=round(external,4),max_step_error_J=error,interface_C=round(p.cells[p.cavity].temp,3),
            food_mg=p.stock().mass()))
        plates.append(eat(p))
    digest(plates)
    save('results419.csv',rows)


if __name__=='__main__':run()
