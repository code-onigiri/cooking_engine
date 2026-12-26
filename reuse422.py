from parcel415 import Parcel,mix,fry,eat,digest,audit,total
from dishes415 import cook
from workflow421 import join
from shape422 import shape
from validate35 import save


def ingredient(label,items,temp=20,depth=4):
    p=Parcel()
    p.surround(label,mix(items,label),depth,1,temp=temp)
    p.cells[p.face].region='core'
    return p


def initial_ice(c):
    # Same equilibrium and binding law as Forge24.Cell.freeze, at fixed temperature.
    from math import exp
    s=c.stock
    free=max(0,s.amount("water")-.55*s.amount("protein")-.28*s.amount("starch")*c.gel-.09*s.amount("other"))
    eq=exp(6010/8.3144626*(1/273.15-1/(273.15+c.temp)))
    u=s.amount("sugar")/342.3
    lo,hi=0,free
    for _ in range(50):
        mid=(lo+hi)/2
        m=(free-mid)/18.015
        aw=m/(m+u+1.85*s.amount("salt")/58.44)*exp(-6.47*(u/(m+u))**2)
        if aw>eq:lo=mid
        else:hi=mid
    return lo


def coat(p):
    for label,food,mg,mm in [('dust','flour',2500,.4),('wash','egg',5000,.6),('crumb','jp01079',10000,2.5)]:
        p.surround(label,mix([(food,mg)],label),mm,1)
    return p


def run():
    potato=ingredient('veg',[('potato',50000)])
    white=ingredient('sauce',[('milk',40000),('flour',6000),('butter',5000)])
    beef=ingredient('meat',[('beef',60000)])
    first=fry([(potato,100,500,30,.012,0,.25),(white,100,420,60,.012,0,.25),
               (beef,190,480,60,.012,0,.25)],devices=[('pot',False),('pot',False),('oven',False)])
    potato,white,beef=[Parcel.load(p.save()) for p,*_ in first]
    salad=shape(join(potato,ingredient('dressing',[('jp17042',8000)]),.5),'mash',.7)
    salad.cool(600)
    white.cool(1200)
    patty=shape(join(shape(beef,'mince'),ingredient('binder',[('egg',6500),('onion',8000)]),.5),'knead')
    pot,_=Parcel.cooked(cook())
    original=pot.stock()
    curry=pot.take(45000)
    audit(original,total([pot.stock(),curry.stock()]))
    udon=join(curry,ingredient('noodles',[('jp01039',65000),('water',30000)],70),1.5)
    jobs=[('potato',coat(salad),'fryer',175,150),('cream',coat(white),'fryer',175,150),
          ('udon',udon,'pot',100,180),('patty',patty,'pan',165,210)]
    for sec in (15,45,90,180):
        ice=ingredient('ice',[('jp13042',50000)],-18,12)
        ice.cells[ice.face].ice=initial_ice(ice.cells[ice.face])
        jobs.append(('ice',coat(ice),'fryer',180,sec))
    plans=[(Parcel.load(p.save()),t,sec,0,.014,0,.25) for _,p,_,t,sec in jobs]
    modes=[(mode,False) for _,_,mode,_,_ in jobs]
    snaps=[]
    runs=fry(plans,devices=modes,stop=30,snapshots=snaps)
    resumed=fry(plans,devices=modes,resume=snaps)
    if any(a[0].save()!=b[0].save() or a[1:3]!=b[1:3] for a,b in zip(runs,resumed,strict=True)):raise ValueError("restore")
    plates=[];rows=[]
    for (name,before,mode,t,sec),(p,out,*_) in zip(jobs,runs,strict=True):
        c=p.cells[next(iter(p.cells))]
        if p.save()!=Parcel.load(p.save()).save():raise ValueError('roundtrip')
        rows.append(dict(case=name,device=mode,time=sec,n=len(p.cells),before=before.stock().mass(),
            after=p.stock().mass(),vapor=out['vapor'].mass(),oil=500000-out['oil'].mass() if mode=='fryer' else 0,
            face_C=p.cells[p.face].temp,first_cell_C=c.temp,initial_ice_mg=before.cells[next(iter(before.cells))].ice,ice_mg=c.ice))
        plates.append(eat(p))
    digest(plates)
    save('reuse422.csv',rows)


if __name__=='__main__':run()
