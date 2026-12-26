"""Derived structure and independent sensible + latent enthalpy audit."""
from dataclasses import dataclass
from math import isfinite
from shape422 import capacity

LATENT=2.25630  # J/mg at 100 C (NBS 1939 table)
VAPOR=LATENT+.00418*100


@dataclass(frozen=True)
class Structure:
    protein_mg:float
    set_mg:float
    gel_mg:float
    fat_mg:int
    water_mg:int
    intact_protein_mg:float
    pore_fraction:float
    damage:float

    @classmethod
    def read(cls,c):
        s=c.stock.amount
        return cls(s('protein'),s('protein')*c.den,s('starch')*c.gel,
                   s('fat'),s('water'),s('protein')*(1-c.damage),c.porosity,c.damage)

    def potential(self,mass):
        den=self.set_mg/self.protein_mg if self.protein_mg else 0.
        return self.water_mg/mass*(1-.25*den)


def sensible(p):
    # Aggregate by species independently of the solver's heat-capacity function.
    return sum(cp*sum(c.temp*c.stock.amount(k) for c in p.cells.values())
               for k,cp in dict(water=.00418,fat=.002,protein=.0017,starch=.00145,
                                sugar=.00145,salt=.00145,other=.00145).items())


class Ledger:
    def __init__(self,p):
        self.initial=sensible(p)
        self.input=self.loss=self.peak=self.discharge=0.
        self.condensed=0

    def check(self,p,steam):
        err=sensible(p)+self.discharge+VAPOR*steam.mass()+self.loss-self.input-self.initial
        if not isfinite(err) or abs(err)>1e-6:raise ValueError(('heat imbalance J',err))
        self.peak=max(self.peak,abs(err))
        return err

    def condense(self,p,steam,target,limit):
        if type(limit)!=int or limit<0:raise ValueError('condensation limit')
        c=p.cells[target]
        cap=capacity(c)
        m=min(limit,steam.mass(),int(max(0,100-c.temp)*cap/LATENT))
        if m:
            energy=cap*c.temp+m*VAPOR
            steam.send(c.stock,{'water':m})
            c.temp=energy/capacity(c)
            self.condensed+=m
        self.check(p,steam)
        return m


def reserve(c):
    """Same GAB curve and high-temperature vapour pressure as Pores425."""
    t=max(100,c.temp)
    pressure=100*10**(5.08354-1663.125/(t+273.15-45.622))
    x=.675*min(1,101.325/pressure)
    return c.stock.amount('starch')*.08925*16.5*x/((1-x)*(1+15.5*x))
