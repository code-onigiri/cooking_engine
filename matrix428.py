"""Matched thin-slab stress tests. Inputs are composition only."""
from parcel415 import Parcel,mix,fry,eat,digest
from validate35 import save
from coupled427 import Contact


def main():
    plans=[];configs=[];labels=[]
    for food in ('potato','jp06214','rice','loaf','tofu','chicken','fish','beef','jp01048','egg'):
        for sec in (60,180):
            p=Parcel()
            p.surround('matrix',mix([(food,15000)],'base'),1.5,3,area=.01)
            plans.append((p,170,sec,30,.01,0,.05))
            configs.append((sec,0,60,.65,2.1e-9))
            labels.append((food,sec))
    rows=[];plates=[]
    old=fry(plans,metrics=[],porous=configs)
    new=fry(plans,metrics=[],porous=configs,sorption=True)
    for (food,sec),(a,*_),(p,*_) in zip(labels,old,new,strict=True):
        s=p.stock()
        contact=Contact(p,exposed=p.face,sorption=True)
        contact.advance(30)
        plates.append(eat(p,mechanics=True))
        rows.append(dict(material=food,sec=sec,baseline_water=a.stock().amount('water'),
            water_mg=s.amount('water'),oil_mg=s['fat']['bath@oil'],
            after_hold_mg=p.stock().amount('water'),error_J=contact.ledger.peak))
    digest(plates)
    save('matrix428.csv',rows)


if __name__=='__main__':main()
