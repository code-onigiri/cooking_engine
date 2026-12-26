"""Water partitions are views, not extra stocks. All masses in mg."""
from math import exp,isfinite
from dataclasses import dataclass
from ledger428 import reserve
from parcel415 import total,audit,Stock
from shape422 import capacity
from calibrate429 import film

TAU=3900
LOW=.21325770968523394
HIGH=.43158014145129164
UPTAKE=.10628542859718254


@dataclass(frozen=True)
class Water:
    bound:float
    cellular:float
    capillary:float
    free:float


def partition(c):
    s=c.stock.amount
    liquid=s('water')-c.ice
    bound=min(liquid,reserve(c)+.5*s('protein')*min(1,max(0,(180-c.temp)/80)))
    rest=liquid-bound
    cell=min(rest,3*s('protein')*(1-c.damage)*(1-c.den))
    pore=min(rest-cell,c.porosity*c.stock.mass())
    return Water(bound,cell,pore,rest-cell-pore)


@dataclass(frozen=True)
class Curve:
    tau:float
    mid:float
    width:float
    amplitude:float

    def __post_init__(self):
        if not all(map(isfinite,vars(self).values())) or min(self.width,self.tau)<=0 or not 0<=self.amplitude<=1:
            raise ValueError('response curve')


def hold(session,temp,seconds,curve=None):
    """Lumped isothermal sealed hold. Expressed liquid leaves the solid, stays in bag."""
    if not (0<=seconds<=86400 and 0<=temp<100):raise ValueError('hold')
    p=session.p
    for c in p.cells.values():
        session.ledger.input+=capacity(c)*(temp-c.temp)
        c.temp=temp
        w=partition(c)
        target=max(0,min(1,LOW+(HIGH-LOW)*(temp-60)/10))
        if curve:
            target=curve.amplitude/(1+exp(min(700,(curve.mid-temp)/curve.width)))
        # Remaining expressible fraction of mobile water. Same conversion variable
        # is carried through holds; the stock already excludes earlier purge.
        prev=c.expressed
        new=prev+max(0,target-prev)*(1-exp(-seconds/(curve.tau if curve else TAU)))
        mobile=min(w.cellular+w.free+w.capillary,3*c.stock.amount('protein')*(1-prev))
        release=mobile*(new-prev)/max(1e-12,1-prev)+c.purge_carry
        n=min(int(release),int(mobile),c.stock.mass()-1)
        c.purge_carry=release-int(release)
        if not mobile:continue
        c.expressed=new
        c.den=max(c.den,new)
        if n:
            c.stock.send(session.drip,{'water':n})
            session.ledger.discharge+=.00418*n*temp
    session.time+=seconds
    session.ledger.check(p,session.steam)
    audit(session.base,total([p.stock(),session.steam,session.drip]))
    p.validate()


def oil_endpoint(start_water,end_fraction,area=.02,drain_s=450,mu=.0211):
    """Water fractions, 100g input, retained dry solids. Invert measured endpoint."""
    if not (0<=end_fraction<=start_water<1 and area>0 and drain_s>=0 and mu>0):
        raise ValueError('endpoint')
    residue=film(area,drain_s,mu)
    # final = start - water_lost + oil; oil = k*water_lost + residue
    lost=max(0,(100000*(start_water-end_fraction)-end_fraction*residue)/
             (1-end_fraction*(1-UPTAKE)))
    internal=UPTAKE*lost
    mass=100000-lost+internal+residue
    return 100*(internal+residue)/mass,internal,residue
