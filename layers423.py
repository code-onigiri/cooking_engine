"""Resolution and time-step sweep. Same 50 g slab, fixed total path and area."""
from parcel415 import Parcel,mix,fry
from reuse422 import initial_ice,coat
from validate35 import save


def frozen(n):
    p=Parcel()
    p.surround('ice',mix([('jp13042',50000)],'ice'),12,n,temp=-18)
    for c in p.cells.values():
        c.region='core'
        c.ice=initial_ice(c)
    return coat(p)


def simulate():
    jobs=[(n,t,dt) for n in (1,2,4,8,16) for t in (15,45,90,180) for dt in (.05,.25)]
    plans=[(frozen(n),180,t,0,.014,0,dt) for n,t,dt in jobs]
    runs=fry(plans)
    for job,plan,run in zip(jobs,plans,runs,strict=True):
        yield job,plan[0],run[0]


def bench():
    rows=[]
    for n,stride in ((1,1),(4,1),(4,4),(8,1),(16,1)):
        size,med,p95,_=fry([(frozen(n),180,90,0,.014,0,.25)]*64,True,stride)
        rows.append(dict(layers=n,stride=stride,count=size,median_ms=int(med)/1e6,p95_ms=int(p95)/1e6))
        print(rows[-1],flush=True)
    save('bench423.csv',rows)


if __name__=='__main__':
    rows=[]
    for (n,t,dt),start,p in simulate():
        ice=[c for c in p.cells.values() if c.region=='core']
        rows.append(dict(layers=n,seconds=t,dt=dt,center=ice[0].temp,rim=ice[-1].temp,
            shell=p.cells[p.face].temp,ice_g=sum(c.ice for c in ice)/1000))
    save('layers423.csv',rows)
    bench()
