"""Forward tests without final moisture input. All slabs use the same geometry."""
from parcel415 import Parcel,mix,fry,eat,digest
from coupled427 import Contact
from validate35 import save


def main():
    labels=[];plans=[];configs=[]
    for food in ('potato','jp06214','rice','loaf','tofu','chicken','fish','beef','jp01048','egg'):
        for sec in (60,180):
            p=Parcel()
            p.surround('matrix',mix([(food,15000)],'base'),1.5,3,area=.01)
            plans.append((p,170,sec,30,.01,0,.05))
            configs.append((sec,0,60,.65,2.1e-9))
            labels.append((food,sec))
    plates=[];rows=[]
    for mu in (None,.0211,.0188):
        metrics=[]
        results=fry(plans,metrics=metrics,porous=configs,sorption=True,oil_mu=mu)
        for label,(p,out,*_),m in zip(labels,results,metrics,strict=True):
            s=p.stock()
            _,phi,hot,cool,film,*_=m
            if hot+cool+film!=s['fat']['bath@oil']:raise ValueError('oil')
            z=Contact(p,exposed=p.face,sorption=True,retention=mu is not None)
            z.advance(30)
            rows.append(dict(food=label[0],seconds=label[1],mu=mu or 'legacy',water=s.amount('water'),
                             hold_water=p.stock().amount('water'),oil_mg=hot+cool+film,
                             internal_hot=hot,internal_rest=cool,film=film,steam=out['vapor'].mass()))
            plates.append(eat(Parcel.load(p.save()),mechanics=True))
    digest(plates)
    save('matrix429.csv',rows)


if __name__=='__main__':main()
