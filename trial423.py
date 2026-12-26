from layers423 import simulate
from parcel415 import Parcel,eat,digest,fry
from reuse422 import ingredient
from texture423 import response,load
from validate35 import save


def main():
    rows=[];profiles=[];plates=[];bites=[]
    for (n,t,dt),start,p in simulate():
        cells=[c for c in p.cells.values() if c.region=='core']
        for i,c in enumerate(cells):
            profiles.append(dict(n=n,t=t,dt=dt,depth_mm=12*(1-(i+.5)/n),temp=c.temp,ice_mg=c.ice,force=response(c).force))
        # Same 3 mm band for all resolutions >=4.
        def band(seq):
            return sum(c.temp for c in seq)/len(seq)
        rows.append(dict(n=n,t=t,dt=dt,ice_g=sum(c.ice for c in cells)/1000,
                         inner3=band(cells[:n//4]) if n>=4 else '',
                         outer3=band(cells[-(n//4):]) if n>=4 else ''))
        if n==8 and dt==.05:
            for mode in ('intact','press','stretch','knead','bite'):
                q=p if mode=='intact' else load(p,mode,12)
                q=Parcel.load(q.save())
                plate=eat(q,mechanics=True)
                plates.append(plate)
                b=plate['meal']['bites'][3]
                bites.append(dict(seconds=t,mode=mode,threshold_N=b['threshold_N'],duration_s=b['samples'][-1]['sec'],
                    ice_g=sum(c.ice for c in q.cells.values())/1000,mm=sum(c.mm for c in q.cells.values())))
    digest(plates)
    save('bands423.csv',rows);save('profiles423.csv',profiles);save('bites423.csv',bites)
    materials=[]
    for name,items in [('mozzarella',[('jp13056',30000)]),('chocolate',[('jp15186',30000)]),
            ('gelatin',[('jp11198',2001),('water',27999)]),('ketchup',[('jp17036',30000)])]:
        for t in (10,20,25,30,35,40,50,60):
            for cooling in ([False,True] if name=='gelatin' else [False]):
                c=next(iter(ingredient('test',items,t).cells.values()))
                r=response(c,cooling)
                materials.append(dict(material=name,t=t,cooling=cooling,solid=r.solid,force=r.force,
                    yield_Pa=r.yield_pa,viscosity_1=r.viscosity(1),viscosity_100=r.viscosity(100)))
    save('materials423.csv',materials)
    plans=[]
    for items in ([('egg',30000)],[('flour',7000),('water',23000)]):
        for sec in (0,30,90,180):
            plans.append((ingredient('test',items),100,sec,0,.014,0,.1))
    heated=[]
    for i,(p,*_) in enumerate(fry(plans,devices=[('steam',False)]*len(plans))):
        c=p.cells[p.face]
        heated.append(dict(food='egg' if i<4 else 'slurry',sec=plans[i][2],temp=c.temp,den=c.den,
            gelatinized=c.gel,force=response(c).force,viscosity_10=response(c).viscosity(10)))
    save('heated423.csv',heated)


if __name__=='__main__':main()
