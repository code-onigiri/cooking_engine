"""Material response proxies. Not a calibrated tooth-force or safety model."""
from dataclasses import dataclass
from math import exp,isfinite
from copy import deepcopy
from shape422 import verify
from inventory411 import MASS


@dataclass(frozen=True)
class Response:
    force:float
    yield_pa:float
    consistency:float
    power:float
    solid:float

    def viscosity(self,rate):
        if not isfinite(rate) or rate<=0:raise ValueError('shear rate')
        return (self.yield_pa+self.consistency*rate**self.power)/rate


def response(c,cooling=False):
    s=c.stock
    m=s.mass()
    def fraction(*ids):
        return sum(v for k in MASS for o,v in s[k].items() if o.split('@')[-1] in ids)/m
    def set_fraction(mid,width):
        return 1/(1+exp(max(-60,min(60,(c.temp-mid)/width))))
    ice=c.ice/m
    dairy=fraction('jp13056')
    chocolate=fraction('jp15186','jp15187')
    gelatin=min(1,fraction('jp11198')/.0667)
    sauce=fraction('jp17036')
    egg=fraction('egg')
    starch=c.gel*s.amount('starch')/m
    dry=max(0,1-s.amount('water')/m-s.amount('fat')/m)
    matrix=(dairy*set_fraction(40,4)+chocolate*set_fraction(33.1,1.8)
            +gelatin*set_fraction(21.80 if cooling else 29.47,1.3)+egg*c.den)
    base=max(0,1-dairy-chocolate-gelatin-egg-sauce)
    network=matrix+base*(c.den*s.amount('protein')/m+starch+.35*dry**2)
    solid=min(1,network+ice)*(1-c.damage)
    # 15 mm ball indentation equivalent. Parameters except the reference load are proxies.
    force=.15+18*(ice/.51)**2*(1-c.damage)+12*network*(1-c.damage)*(1-.55*c.soft)
    if c.wet:
        force*=1-.8*c.wet
        solid*=1-.8*c.wet
    return Response(force,14*sauce+180*solid**2,.01+2*sauce+70*starch+8*solid,
                    max(.2,1-.6*solid-.5*sauce),solid)


def load(p,mode,newtons):
    if not isfinite(newtons) or newtons<0 or mode not in ('press','stretch','knead','bite'):
        raise ValueError('load')
    q=deepcopy(p)
    if not newtons:return q
    for c in q.cells.values():
        r=response(c)
        stress=newtons/r.force
        strain=min(.55,stress/(3+stress))
        damage=1-exp(-max(0,stress-1)*(.35 if mode=='bite' else .12))
        c.damage+=damage*(1-c.damage)
        # Residual thickness after unloading, allowing for elastic recovery.
        c.mm=max(.05,c.mm*(1-strain*(.25+.65*damage)*(.8 if mode=='stretch' else 1)))
    for e in q.edges:
        a,b,h=e
        ratio=(p.cells[a].mm+p.cells[b].mm)/(q.cells[a].mm+q.cells[b].mm)
        loss=max(q.cells[k].damage-p.cells[k].damage for k in (a,b))
        e[2]=h*ratio*(1-.85*loss)*(1.15 if mode=='knead' else 1)
    verify(p,q)
    return q


def pour(p,stress_pa,seconds,depth_mm,width_mm,density=1.):
    """Gravity/stress-driven transfer of a uniform film, density g/ml.
    Estimate mean velocity as half the surface shear rate times depth.
    """
    if len(p.cells)!=1 or p.cavity:raise ValueError('uniform film only')
    if not all(isfinite(x) and x>=0 for x in (stress_pa,seconds,depth_mm,width_mm,density)):
        raise ValueError('film')
    source=deepcopy(p)
    c=source.cells[source.face]
    if c.ice:raise ValueError('frozen')
    r=response(c)
    rate=(max(0,stress_pa-r.yield_pa)/r.consistency)**(1/r.power)
    mg=min(c.stock.mass(),round(.5*rate*depth_mm**2*width_mm*seconds*density))
    if not mg:return source,None
    if mg==c.stock.mass():return None,source
    return source,source.take(mg)


def fracture(c):
    """Exploratory brittle fraction and crispness, separate from compressive force."""
    water=c.stock.amount('water')/c.stock.mass()
    hydration=c.stock.amount("water")/max(1,c.stock.mass()-c.stock.amount("fat")) if c.porous_matrix else water
    brittle=1/(1+exp((hydration-.12)/.025))
    return dict(water_pct=100*water,force=response(c).force,brittle=brittle,
                crisp=brittle*c.porosity*(1-c.wet)*(1-c.damage))
