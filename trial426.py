from parcel415 import Parcel,mix,fry,eat,digest
from trial424 import sauce
from validate35 import save


def cutlet(n=6):
    p=Parcel()
    p.surround('core',mix([('pork',45000)],'meat'),12,4)
    p.surround('coat',mix([('jp01079',9000),('water',7500),('salt',400)],'batter'),3,n)
    return p


def main():
    from network426 import contact
    raw=cutlet()
    layers=['coat/'+str(i) for i in reversed(range(6))]
    metrics=[]
    cooked=fry([(raw,175,t,10,.009,0,.05) for t in (180,240)],metrics=metrics,
               porous=[(t,0,60,.65,2.1e-9) for t in (180,240)])
    rows=[];plates=[]
    for t,(p,*_),m in zip((180,240),cooked,metrics):
        for case,opts in [('broth',{}),('thick',dict(mu=.008)),('cracked',dict(strain=.2)),
                          ('pressed',dict(compression=.1)),('closed',dict(connected=0))]:
            for sec in (0,.1,.5,1,3,10,30,60,120):
                bath=sauce([('jp17019',60000),('jp17007',5000)],65)
                q,_,data=contact(raw,p,bath,layers,sec,film_mg=m[4],**opts)
                rows.extend(dict(fry_s=t,case=case,seconds=sec,**d) for d in data)
                plates.append(eat(Parcel.load(q.save()),mechanics=True))
    save('layers426.csv',rows)
    digest(plates)


if __name__=='__main__':main()
