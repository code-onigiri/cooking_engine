"""No fitting by dish. Literature comparisons keep sample and protocol differences explicit."""
from parcel415 import Parcel,Cell,mix,fry
from shape422 import capacity
from validate35 import save
from statistics import mean


def checks():
    for food,value in [('beef',3.44),('loaf',2.72),('butter',2.04),('jp06214',3.86),
                       ('jp06065',4.06),('flour',1.8),('skim',3.93),('potato',3.48)]:
        yield 'handbook',food,value,capacity(Cell(mix([(food,1000)],'ref'),1,20))
    for w,cp in [(830,.871),(220,.495)]:
        c=Cell(mix([('potato',1000)],'ref'),1,20)
        # Replace only moisture fraction. Preserve dry component ratios.
        dry=(capacity(c)-.00418*798)/202
        yield 'calorimetry',f'potato_{w/10}pct',cp*4.184,dry*(1000-w)+.00418*w
    for oil,values in [('peanut',[2.055,2.095,2.117]),('olive',[1.742,1.756,1.769]),
                       ('soybean',[1.692,1.741,1.765]),('sunflower',[2.257,2.302,2.328])]:
        for t,v in zip((40,60,70),values):
            yield 'oil_table',f'{oil}_{t}C',v,capacity(Cell(mix([('oil',1000)],'ref'),1,t))


def chips():
    plans=[];configs=[];labels=[]
    for name,mm,seconds,t1,t2,lo,hi in [('continuous',1.3,180,175,160,1.3,1.5),
                                          ('batch',1.6,540,140,148,1.8,2.)]:
        for temp in (t1,(t1+t2)/2,t2):
            p=Parcel()
            p.surround('slab',mix([('potato',round(10000*mm/2))],'raw'),mm/2,3,area=.01)
            for rest in (0,60):
                plans.append((p,temp,seconds,rest,.01,0,.05))
                configs.append((seconds,0,60,.65,2.1e-9))
                labels.append((name,temp,seconds,lo,hi,rest))
    data=[]
    runs=fry(plans,metrics=[],porous=configs)
    new=fry(plans,metrics=[],porous=configs,sorption=True)
    for label,(p,*_),old in zip(labels,new,runs,strict=True):
        name,temp,sec,lo,hi,rest=label
        s=p.stock()
        v=100*s.amount('water')/s.mass()
        data.append(dict(method=name,temp=temp,seconds=sec,low=lo,high=hi,
                         rest=rest,baseline_pct=100*old[0].stock().amount("water")/old[0].stock().mass(),predicted_pct=v,error_pp=v-max(lo,min(v,hi)),oil_pct=100*s.amount('fat')/s.mass()))
    save('chips428.csv',data)


if __name__=='__main__':
    rows=[dict(source=g,material=f,ref_cp=r,model_cp=p,error=p-r) for g,f,r,p in checks()]
    for g in sorted(set(r['source'] for r in rows)):
        print(g,mean(abs(r['error']) for r in rows if r['source']==g))
    save('validation428.csv',rows)
    chips()
