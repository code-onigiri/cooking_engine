"""One-sided connected pore path, finite reservoir, SI except mm and mg."""
from copy import deepcopy
from math import isfinite,sqrt
from parcel415 import audit,total
from soak424 import move
from texture423 import fracture


def contact(raw,cooked,bath,layers,seconds,*,area=.009,mu=.001,radius=60,
            film_mg=0,connected=.6,compression=0.,strain=0.,tension=.06,wetting=.02):
    """Replay from the same dry reference at each requested observation time."""
    if not all(map(isfinite,(seconds,area,mu,radius,connected,compression,strain,tension,wetting))) or not (
        0<=film_mg<=cooked.cells[cooked.face].stock.amount("fat") and seconds>=0 and min(area,mu,radius,tension)>0 and 0<=connected<=1 and
        0<=compression<.8 and 0<=strain<=1 and 0<=wetting<=1 and layers and
        layers[0]==cooked.face and len(set(layers))==len(layers)):
        raise ValueError('path or material')
    links={frozenset((a,b)) for a,b,k in cooked.edges if k>0}
    if any(frozenset(pair) not in links for pair in zip(layers,layers[1:])):
        raise ValueError('disconnected')
    p,s=deepcopy((cooked,bath))
    if s.malt or s.ice or s.reacted or not s.stock.mass():raise ValueError('bath')
    before=total([p.stock(),s.stock])
    rows=[]
    resistance=0.
    for name in layers:
        c=p.cells[name]
        if c.ice or c.wet:raise ValueError('requires unsoaked layers')
        w=c.stock.amount('water')
        lost=max(0,raw.cells[name].stock.amount('water')-w)
        volume=area*c.mm*1e6  # mm3
        shrink=min(.22,.25*lost/volume)
        void=max(volume*c.porosity,.08*volume+.65*lost)
        oil=(c.stock.amount("fat")-(film_mg if name==p.face else 0))/.92
        water=max(0,w-.15*(c.stock.mass()-w-c.stock.amount('fat')))
        # Incompressible fluid limits pore collapse. Excess stays in the matrix.
        void=min(.8*volume*(1-shrink),void)
        occupied=min(void,oil+water)
        compressed=min(void-occupied,compression*volume)
        void-=compressed
        c.mm*=1-shrink-compressed/volume
        air=void-occupied
        c.porosity=void/(area*c.mm*1e6)
        c.porous_matrix=1.
        dry=fracture(c)['brittle']
        c.damage=max(c.damage,min(1,max(0,strain-.04)*4*dry))
        path=min(1,connected*(1+2*c.damage))
        r=radius*1e-6*(1+c.damage)*(1-compression)
        # Lucas-Washburn x² = Kt with permeability reduced by tortuosity and blockage.
        k=r*tension*wetting/(2*mu)*(path*c.porosity)**2*(air/void)**2
        length=c.mm*.001
        dt=length**2/k+2*length*resistance if k else float('inf')
        fraction=0.
        if k and seconds>0:
            fraction=min(1,k*seconds/(sqrt((k*resistance)**2+k*seconds)+k*resistance)/length)
        seconds=max(0,seconds-dt) if k else 0
        resistance+=length/k if k else 0
        # Specific volume per mg, assuming aqueous density for dissolved solids.
        specific=1+s.stock.amount('fat')*(1/.92-1)/max(1,s.stock.mass())
        mg=min(s.stock.mass(),max(0,int((air*path*fraction-.09)/specific)))
        oldfat=c.stock.amount('fat')
        move(s,c,mg)
        df=c.stock.amount('fat')-oldfat
        liquid=mg-df+df/.92
        c.wet=min(1,liquid/max(1,void))
        c.mm*=1+.12*c.wet
        c.porosity=void/(area*c.mm*1e6)
        f=fracture(c)
        # Triangular load to first break, relative units.
        break_strain=.04+.36*(1-f["brittle"])
        work=.5*f["force"]*break_strain*c.mm*(1-c.damage)
        rows.append(dict(layer=name,break_work=work,break_strain=break_strain,mm=c.mm,phi=c.porosity,crack=c.damage,
                         void_mm3=void,initial_liquid_mm3=occupied,added_mg=mg,
                         added_mm3=liquid,air_mm3=max(0,air-liquid), **f))
    audit(before,total([p.stock(),s.stock]))
    p.validate()
    return p,s,rows
