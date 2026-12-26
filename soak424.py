"""Soak in a finite bath, lift and drain. SI units except mg, mm, and degrees C."""
from dataclasses import dataclass
from copy import deepcopy
from math import exp,expm1,log1p,isfinite,sqrt,isclose
from parcel415 import Parcel,Cell,Stock,MASS,total,audit
from meal40 import portion
from shape422 import capacity
from texture423 import response

@dataclass(frozen=True)
class Porous:
    alpha:float
    beta:float
    capacity_ratio:float  # water gain per initial dry mass
    half_loss:float       # time to half the asymptotic Peleg change

    def uptake(self,t):
        return -expm1(-(t/self.beta)**self.alpha)

    def change(self,f):
        if f>=1:return 1.
        t=self.beta*(-log1p(-f))**(1/self.alpha)
        return t/(t+self.half_loss)


# Published fits for semi-skimmed milk. Equilibrium moisture minus initial dry-basis water.
FLAKE=Porous(.52,958,3.98-.0667/.9333,2357/83.2)
PLAIN=Porous(.54,3617,6.13-.0633/.9367,2306/128)
FROST=Porous(.54,5134,5.70-.06/.94,635/81.91)


@dataclass(frozen=True)
class Liquid:
    mu:float               # effective viscosity Pa s
    yield_pa:float=0.
    rho:float=1000.
    wetting:float=1.

    def retained(self,mg,area,length,seconds):
        if not mg:return 0
        # Mean film thickness, vertical plate, gravity drainage with yield floor.
        h=mg*1e-6/(self.rho*area)
        rest=min(h,self.yield_pa/(self.rho*9.81))
        mobile=h-rest
        h2=rest+mobile/sqrt(1+2*self.rho*9.81*seconds*mobile**2/(3*self.mu*length))
        return min(mg,round(h2*self.rho*area*1e6))


def move(src,dst,mg):
    if not mg:return
    amount=portion({k:src.stock.amount(k) for k in MASS},mg)
    s=Stock()
    src.stock.send(s,amount)
    x=Cell(s,1,src.temp)
    energy=dst.temp*capacity(dst)+x.temp*capacity(x)
    dst.stock.merge(s)
    dst.temp=energy/capacity(dst)


def soak(food,bath,material,fluid,seconds,drain=5,area=.004,length=.06):
    """One continuous dip with a fresh liquid Cell. Returns food, remaining bath and runoff."""
    values=(seconds,drain,area,length,fluid.mu,fluid.yield_pa,fluid.rho,fluid.wetting,
            material.alpha,material.beta,material.capacity_ratio,material.half_loss)
    if not all(map(isfinite,values)) or min(seconds,drain,fluid.yield_pa,fluid.wetting)<0 or min(
            area,length,fluid.mu,fluid.rho,*values[-4:])<=0:raise ValueError('contact')
    food.validate()
    if food.cavity or any(c.ice or c.wet for c in food.cells.values()) or bath.ice or bath.malt or bath.reacted:
        raise ValueError('requires open dry structure and fresh liquid')
    p=deepcopy(food);s=deepcopy(bath)
    path=[p.face]
    # Only a simple through-thickness chain has an unambiguous penetration direction.
    while len(path)<len(p.cells):
        linked=[b if a==path[-1] else a for a,b,k in p.edges if path[-1] in (a,b)]
        fresh=[n for n in linked if n not in path]
        if len(fresh)!=1:raise ValueError('branched substrate')
        path.append(fresh[0])
    before=total([p.stock(),s.stock])
    heat=sum(c.temp*capacity(c) for c in [*p.cells.values(),s])
    # Area and depth are fixed during one dip. The empirical reference already includes drainage.
    water=s.stock.amount('water')/s.stock.mass()
    clock=seconds*fluid.wetting*.002/fluid.mu
    filling=material.uptake(clock)
    caps=[(p.cells[n].stock.mass()-p.cells[n].stock.amount('water'))*material.capacity_ratio for n in path]
    goal=round(sum(caps)*filling/water) if water else 0
    left=min(goal,s.stock.mass())
    absorbed=left
    for i,(name,cap) in enumerate(zip(path,caps)):
        c=p.cells[name]
        mg=min(left,round(cap/water)) if water else 0
        if i==len(path)-1:mg=left
        w0=c.stock.amount('water')
        move(s,c,mg)
        left-=mg
        local=(c.stock.amount('water')-w0)/max(cap,1e-9)
        c.wet=material.change(min(1,local))
    # Pickup is capped at a nominal 2 mm. Both thickness cap and contact coefficient are provisional.
    picked=min(s.stock.mass(),round(area*.002*fluid.rho*1e6)) if seconds else 0
    retained=fluid.retained(picked,area,length,drain)
    drip=Cell(Stock(),1,s.temp)
    move(s,drip,picked-retained)
    if retained:
        n='film'
        while n in p.cells:n+='x'
        film=Cell(Stock(),retained*.001/(area*fluid.rho),s.temp,region='film')
        move(s,film,retained)
        p.edges.append([p.face,n,.35*area*2000/(p.cells[p.face].mm+film.mm)])
        p.cells[n]=film;p.face=n
    p.validate()
    audit(before,total([p.stock(),s.stock,drip.stock]))
    end=sum(c.temp*capacity(c) for c in [*p.cells.values(),s,drip])
    if not isclose(heat,end,abs_tol=1e-7):raise ValueError('sensible heat')
    return p,s,drip,dict(inside_mg=absorbed,film_mg=retained,drip_mg=picked-retained,
        wet_layers=sum(p.cells[n].wet>0 for n in path),heat_error_J=abs(heat-end))


def reference_liquid(cell):
    r=response(cell)
    return Liquid(r.viscosity(10),r.yield_pa)


def rest_on_plate(p,material,fluid,seconds):
    """Horizontal rest with no runoff. Consume only the film that survived lifting.
    Recover the normalized front from wetness, then advance the same uptake clock.
    """
    if not isfinite(seconds) or seconds<0:raise ValueError('rest')
    q=deepcopy(p)
    s=q.cells[q.face]
    if s.region!='film' or not seconds:return q
    if not s.stock.amount('water'):return q
    before=p.stock()
    heat=sum(capacity(c)*c.temp for c in q.cells.values())
    path=[q.face]
    while len(path)<len(q.cells):
        neighbors=[u if v==path[-1] else v for u,v,_ in q.edges if path[-1] in (u,v)]
        candidates=[n for n in neighbors if n not in path]
        if len(candidates)!=1:raise ValueError('chain')
        path.append(candidates[0])
    water=s.stock.amount('water')/s.stock.mass()
    amounts=[]
    for key in path[1:]:
        c=q.cells[key]
        f=1 if c.wet>=1 else material.uptake(material.half_loss*c.wet/(1-c.wet))
        # Dry mass includes solids delivered by the same fluid on the first dip.
        dry=(c.stock.mass()-c.stock.amount('water'))/(1+f*material.capacity_ratio*(1-water)/water)
        cap=dry*material.capacity_ratio
        amounts.append((c,f*cap,cap))
    capacity_mg=sum(v for _,_,v in amounts)
    stored=sum(v for _,v,_ in amounts)
    if capacity_mg<=stored:return q
    elapsed=material.beta*(-log1p(-stored/capacity_mg))**(1/material.alpha)
    goal=capacity_mg*material.uptake(elapsed+seconds*.002*fluid.wetting/fluid.mu)
    original=s.stock.mass()
    left=min(original,max(0,round((goal-stored)/water)))
    for c,old,cap in amounts:
        if not left or cap<=old:continue
        mg=min(left,round((cap-old)/water))
        w=c.stock.amount('water')
        move(s,c,mg)
        left-=mg
        c.wet=material.change(min(1,(old+c.stock.amount('water')-w)/cap))
    if s.stock.mass():
        s.mm*=s.stock.mass()/original
        for e in q.edges:
            if q.face in e[:2]:
                e[2]=.35*2000*(original*.001/(p.cells[p.face].mm*fluid.rho))/(q.cells[path[1]].mm+s.mm)
    else:
        del q.cells[q.face]
        q.edges=[e for e in q.edges if q.face not in e[:2]]
        q.face=path[1]
    q.validate()
    audit(before,q.stock())
    if not isclose(heat,sum(capacity(c)*c.temp for c in q.cells.values()),abs_tol=1e-7):
        raise ValueError('plate heat')
    return q
