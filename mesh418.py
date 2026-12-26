"""Conservative subdivision of wall contacts over a persistent ingredient graph."""
from copy import deepcopy
from dataclasses import dataclass,field
from math import exp
from parcel415 import Parcel,Stock,mix,audit,total,fry,eat,digest
from spatial417 import split
from dishes415 import cook
from validate35 import save


def pressure(t):
    k=t+273.15
    if 344<=k<=373:return 100*10**(5.08354-1663.125/(k-45.622))
    return .611*exp(17.27*t/(237.3+t))


def wrap(core,layers,n,area=.014):
    if n not in (2,4,8):raise ValueError('mesh')
    p=deepcopy(core)
    p.cavity=p.face
    skin,rest=split(layers[-1][0],[1,4])
    p.face=''
    p.surround('skin',skin,layers[-1][1]*.2,1)
    wall=layers[:-1]+[(rest,layers[-1][1]*.8)]
    strips=[split(s,[1]*n) for s,d in wall]
    for i in range(n):
        p.face=p.cavity
        for j,(_,d) in enumerate(wall):
            p.surround(f'w{i}_{j}',strips[j][i],d,1,area=area/n)
        p.edges.append([p.face,'skin/0',400*area/n/(p.cells[p.face].mm+p.cells['skin/0'].mm)])
    p.face='skin/0'
    audit(total([core.stock(),*[s for s,d in layers]]),p.stock())
    return p


@dataclass
class Pocket:
    ml:float
    gas:Stock=field(default_factory=Stock)
    condensate:Stock=field(default_factory=Stock)
    stretch:float=0
    damage:float=0

    def update(self,p,stream,vent,wall):
        # Only vapour routed into the pocket can contribute to steam pressure.
        t=p.cells[p.cavity].temp
        before=total([self.gas,self.condensate,stream])
        captured=round(stream.amount('water')*(1-vent))
        stream.send(self.gas,{'water':captured})
        k=t+273.15
        cap=int(pressure(t)*self.ml*(1+self.stretch)/(.46152*k))
        self.gas.send(self.condensate,{'water':max(0,self.gas.mass()-cap)})
        def excess(e):
            return max(0,(101.325*k/298.15+self.gas.mass()*.46152*k/self.ml)/(1+e)-101.325)
        lo,hi=0,.6
        for _ in range(30):
            m=(lo+hi)/2
            if excess(m)>m*wall*75:lo=m
            else:hi=m
        ratio=(1+self.stretch)/(1+lo)
        self.stretch=lo
        stress=excess(lo)
        self.damage=max(self.damage,min(1,max(0,stress-14*wall)/60))
        p.cut(self.damage)
        for c in p.cells.values():
            if c.region!='core':c.mm*=ratio
        # Damage propagates from the cavity across successive wall interfaces.
        for edge in p.edges:
            a,b,h=edge
            if not b.startswith('w') and b!='skin/0':continue
            depth=int(b.split('_')[1].split('/')[0]) if b!='skin/0' else 10
            detached=max(0,self.damage-.12*depth)
            edge[2]=h*(1-.9*detached)/ratio
        audit(before,total([self.gas,self.condensate,stream]))
        return stress


def sample(items):
    p=Parcel()
    p.surround('core',mix(items,'f'),3,1)
    return p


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
    jobs=[];plans=[];modes=[]
    for name,core,layers,device,t,half,ml,vent in cases:
        for n in (2,4,8):
            p=wrap(core,layers,n)
            plans.append((p,t,half,0,.014,0,.25))
            modes.append((device,False))
            jobs.append((name,n,core,Pocket(ml),vent,sum(d for s,d in layers)))
    first=fry(plans,devices=modes)
    second=[];rows=[]
    for job,plan,(p,out,*_) in zip(jobs,plans,first):
        name,n,core,pocket,vent,wall=job
        stress=pocket.update(p,out['vapor'],vent,wall)
        rows.append(dict(case=name,n=n,original_cells=len(core.cells),mid_C=round(p.cells[p.cavity].temp,4),
            gas_mg=pocket.gas.mass(),condensate_mg=pocket.condensate.mass(),excess_kPa=round(stress,3),
            strain=round(pocket.stretch,4),damage=round(p.opening,4)))
        second.append((Parcel.load(p.save()),*plan[1:]))
    plates=[]
    for job,row,plan,(_,old,*_),(p,out,*_) in zip(jobs,rows,plans,first,fry(second,devices=modes,continuation=True),strict=True):
        name,n,core,pocket,_,_=job
        before=plan[0].stock()
        if name=='curry':
            before['fat']['bath@oil']+=500000
            before['fat']['next_bath@oil']+=500000
        audit(before,total([p.stock(),*old.values(),*out.values(),pocket.gas,pocket.condensate]),True)
        if not set(core.cells)<=set(p.cells):raise ValueError('missing tissue')
        row.update(final_C=round(p.cells[p.cavity].temp,4),interface_mg=p.cells[p.cavity].stock.mass(),food_mg=p.stock().mass(),leak_mg=out['leak'].mass())
        plates.append(eat(p))
    digest(plates)
    save('results418.csv',rows)


if __name__=='__main__':run()
