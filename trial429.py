from parcel415 import Parcel,mix,fry,eat,digest,Stock,Cell
from coupled427 import Contact
from transport429 import partition,oil_endpoint
from calibrate429 import CHICKEN
from validate35 import save
from statistics import mean

PORK=[(60,(2,3,4),(18.16,21.13,22.46)),(65,(2,3,4),(19.55,24.41,29.64)),
      (70,(1,1.5,2),(25.21,28.79,30.58)),(75,(1,1.5,2),(29.05,31.61,36.66))]


DUCK=[(50,1,5.20),(50,3,8.79),(60,1,13.61),(60,3,25.93),
      (70,1,19.91),(70,3,28.83),(80,1,35.89),(80,3,39.26)]


def meat(curve=None,only=None):
    rows=[]
    for species,points in [('chicken',CHICKEN),('pork',[(t,h,v) for t,hs,vs in PORK for h,v in zip(hs,vs)]),('duck',DUCK)]:
        if only and species!=only:continue
        role='fit' if not only and species=='chicken' else 'test'
        for t,h,v in points:
            p=Parcel()
            if species=='chicken':s=mix([('chicken',100000)],'sample')
            elif species=='duck':
                s=Stock()
                for k,n in dict(water=73340,protein=23670,fat=2370,other=620).items():
                    s[k]['sample0@duck']=n
            else:
                # Raw moisture measured in the study. Lean composition for dry solids.
                s=Stock()
                for k,n in dict(water=72450,protein=21700,fat=4350,other=1500).items():
                    s[k]['sample0@loin']=n
            p.surround('matrix',s,15,1,temp=20)
            z=Contact(p,exposed=p.face,retention=True)
            mobile=s.amount("water")-partition(p.cells[p.face]).bound
            z.sealed_hold(t,h*3600,curve)
            pred=z.drip.mass()/1000
            rows.append(dict(species=species,role=role,mobile_mg=mobile,temp=t,hours=h,observed=v,predicted=pred,error_pp=pred-v,
                             energy_error=z.ledger.peak,**vars(partition(p.cells[p.face]))))
    if not only:save('meat429.csv',rows)
    return rows


def veg():
    rows=[]
    for name,w,q,v in [('potato',83.6,50.3,14.5),('pepper',94.6,86.6,5.6),
                       ('zucchini',94.7,83.5,5.7),('eggplant',92.8,43.6,42.3)]:
        pred,i,f=oil_endpoint(w/100,q/100)
        rows.append(dict(food=name,role='fit' if name=='potato' else 'test',raw=w,finish=q,
                         observed=v,predicted=pred,error_pp=pred-v,internal_mg=i,film_mg=f))
    save('vegetable429.csv',rows)
    return rows


if __name__=='__main__':
    for rows in (meat(),veg()):
        for role in ('fit','test'):
            print(role,mean(abs(r['error_pp']) for r in rows if r['role']==role))
