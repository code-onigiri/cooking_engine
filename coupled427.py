"""Transient contact graph on Parcel. Edge conductance W/K, seconds, mg."""
from math import exp, expm1, isfinite
from ledger428 import Ledger, Structure, LATENT, reserve
from collections import defaultdict
from parcel415 import Stock, audit, total
from meal40 import portion
from shape422 import capacity


def egg_response(temp):
    # DSC peak centres at pH 7, not measured kinetic constants.
    return sum(w/(1+exp((centre-temp)/3)) for centre,w in [(65,.3),(84,.7)])


def flux(a,b,water,salt):
    amount={'water':water,'salt':salt}
    a.stock.send(b.stock,amount)
    energy=(.00418*water+.00145*salt)*(a.temp-b.temp)
    b.temp+=energy/capacity(b)


class Contact:
    def __init__(self,p,*,exposed,setting=(),paths=(),film_mg=0,area=.009,sorption=False,retention=False):
        p.validate()
        if exposed not in p.cells or not set(setting).issubset(p.cells) or not 0<area<=1:
            raise ValueError('contact geometry')
        if any(c.ice for c in p.cells.values()):raise ValueError('frozen')
        self.p=p
        self.exposed=exposed
        self.setting=set(setting)
        self.carry=defaultdict(float)
        self.steam=Stock()
        self.drip=Stock()
        self.base=p.stock()
        self.ledger=Ledger(p)
        self.sorption=sorption
        self.retention=retention
        self.pores={}
        self.time=0.
        for i,n in enumerate(paths):
            c=p.cells[n]
            room=c.porosity*c.mm*area*1e6
            fat=c.stock.amount('fat')-(film_mg if not i else 0)
            water=c.stock.amount('water')
            bound=.15*(c.stock.mass()-water-c.stock.amount('fat'))
            self.pores[n]=(max(0,room-fat/.92),bound,room)

    def mobile(self,c):
        if self.retention:
            from transport429 import partition
            return c.stock.amount("water")-partition(c).bound
        return c.stock.amount("water")-(reserve(c) if self.sorption else 0)

    def potential(self,n):
        c=self.p.cells[n]
        w=c.stock.amount('water')
        if n in self.pores:
            space,bound,_=self.pores[n]
            return min(1,w/max(1,bound+space))
        return Structure.read(c).potential(c.stock.mass())

    def sealed_hold(self,temp,seconds,curve=None):
        from transport429 import hold
        hold(self,temp,seconds,curve)

    def cool(self,seconds,ambient=5):
        """Include a whole-parcel cooling boundary in this session's heat balance."""
        self.ledger.check(self.p,self.steam)
        before={n:c.temp for n,c in self.p.cells.items()}
        self.p.cool(seconds,ambient)
        self.ledger.loss+=sum(capacity(c)*(before[n]-c.temp) for n,c in self.p.cells.items())
        self.time+=seconds
        self.ledger.check(self.p,self.steam)

    def advance(self,seconds,heater=0,dt=.25,ambient=22):
        if not (0<dt<=1 and 0<=seconds<=3600 and 0<=heater<=1000 and isfinite(ambient)):
            raise ValueError('boundary')
        cells=self.p.cells
        while seconds>1e-9:
            h=min(dt,seconds)
            seconds-=h
            self.time+=h
            s=cells[self.exposed]
            cap=capacity(s)
            delta=(heater/.14+ambient-s.temp)*(-expm1(-.14*h/cap))
            self.ledger.input+=heater*h
            self.ledger.loss+=heater*h-cap*delta
            s.temp+=delta
            # Latent heat to atmospheric vapour, no mass-free temperature clamp.
            if s.temp>100:
                mobile=self.mobile(s)
                m=min(int((s.temp-100)*cap/LATENT),max(0,int(mobile)),s.stock.mass()-1)
                if m:
                    vapour=portion(s.stock['water'],m)
                    self.steam['water'].update(vapour)
                    s.stock['water'].subtract(vapour)
                    s.temp-=(LATENT+.00418*(100-s.temp))*m/capacity(s)
            for n in self.setting:
                c=cells[n]
                c.den+=max(0,egg_response(c.temp)-c.den)*(1-exp(-h/4))
            # Reverse sweep on alternate substeps to reduce order bias.
            edges=self.p.edges
            for x,y,g in (edges if int(round(self.time/dt))%2 else reversed(edges)):
                a,b=cells[x],cells[y]
                u,v=capacity(a),capacity(b)
                r=1/u+1/v
                heat=(a.temp-b.temp)*(1-exp(-g*r*h))/r
                a.temp-=heat/u
                b.temp+=heat/v
                scale=1+2*max(a.damage,b.damage)
                setting=max((cells[n].den for n in (x,y) if n in self.setting),default=0)
                rate=18*g*scale*(1-.8*setting)
                key=(x,y)
                self.carry[key]+=h*rate*(self.potential(x)-self.potential(y))
                z=int(self.carry[key])
                self.carry[key]-=z
                src,dst=(a,b) if z>0 else (b,a)
                w=src.stock.amount('water')
                mobile=self.mobile(src)
                m=min(abs(z),max(0,int(mobile)),src.stock.mass()-1)
                if m:
                    sk=('salt',x,y)
                    self.carry[sk]+=m*src.stock.amount('salt')/w*(1 if z>0 else -1)
                    salt=min(max(0,int(self.carry[sk])*(1 if z>0 else -1)),
                             src.stock.amount('salt'),src.stock.mass()-1-m)
                    self.carry[sk]-=salt*(1 if z>0 else -1)
                    flux(src,dst,m,salt)
            for n,(space,bound,room) in self.pores.items():
                c=cells[n]
                c.wet=min(1,max(0,c.stock.amount('water')-bound)/max(1,room))
        self.p.validate()
        self.ledger.check(self.p,self.steam)
        audit(self.base,total([self.p.stock(),self.steam,self.drip]))
