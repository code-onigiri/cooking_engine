from parcel415 import fry,mix,Parcel,eat,digest
from texture423 import fracture
from validate35 import save


def chicken(food='chicken',coat='flour'):
    p=Parcel()
    p.surround('core',mix([(food,45000)],'meat'),12,4)
    p.surround('coat',mix([(coat,9000),('water',7500),('salt',400)],'batter'),3,2)
    return p


def main():
    plans=[];configs=[];metrics=[];labels=[]
    for first,gap,rest in [(180,0,30),(180,0,150),(120,120,30),(120,60,30),(120,240,30),(120,120,0)]:
        for dt in (.05,.25):
            plans.append((chicken(),175,180,rest,.009,0,dt))
            configs.append((first,gap,60,.65,2.1e-9))
            labels.append(('chicken',first,gap,rest,dt))
    for food,coat in [('pork','jp01079'),('fish','flour')]:
        plans.append((chicken(food,coat),175,180,30,.009,0,.05))
        configs.append((180,0,60,.65,2.1e-9))
        labels.append((food,180,0,30,.05))
    runs=fry(plans,metrics=metrics,porous=configs)
    rows=[];plates=[];dips=[]
    for label,(p,out,*_),m in zip(labels,runs,metrics,strict=True):
        ev,phi,hot,cold,film,w1,w2=m
        oil=500000-out['oil'].mass()
        if hot+cold+film!=oil:raise ValueError('oil')
        rows.append(dict(zip(('food','first','gap','rest','dt'),label),surface_evap=ev,phi=phi,hot=hot,cold=cold,
                         film=film,oil_mg=oil,rest_water_change=w2-w1,core_C=p.cells['core/0'].temp,
                         salt_mg=p.cells['core/3'].stock.amount('salt'),**fracture(p.cells[p.face])))
        plates.append(eat(p,mechanics=True))
        if label[4]==.05:
            from trial424 import sauce,soak,FLAKE,Liquid
            for seconds in (0.1,1,10):
                bath=sauce([("jp17019",60000),("jp17007",5000)],65)
                q,_,_,info=soak(p,bath,FLAKE,Liquid(.001),seconds,2)
                q=Parcel.load(q.save())
                dips.append(dict(food=label[0],first=label[1],gap=label[2],rest=label[3],seconds=seconds,**info,**fracture(q.cells[p.face])))
                plates.append(eat(q,mechanics=True))
    save("dip425.csv",dips)
    digest(plates)
    save('results425.csv',rows)


if __name__=='__main__':main()
