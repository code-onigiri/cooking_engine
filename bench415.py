"""Measure the full wall-clock integration separately from the JVM hot loop."""
from time import perf_counter
from dishes415 import cook,wrap
from parcel415 import Parcel,eat,fry,digest
from validate35 import save
import zlib


def bench():
    t=perf_counter()
    pot,_=Parcel.cooked(cook())
    prep=perf_counter()
    pot.cool(1800)
    bun=wrap(pot.take(38000))
    data=bun.save().encode()
    bun=Parcel.load(data)
    start=perf_counter()
    plan=(bun,175,210,120,.014,0,.25)
    result=fry([plan])[0][0]
    end=perf_counter()
    digest([eat(result)])
    finish=perf_counter()
    save('wall415.csv',[dict(curry_s=prep-t,assembly_s=start-prep,fry_s=end-start,eating_s=finish-end,
        total_s=finish-t,json_bytes=len(data),zlib_bytes=len(zlib.compress(data)))])
    values=[]
    runs=fry([(bun,175,210,120,.014,0,dt) for dt in (.05,.2,.25)])
    save('steps415.csv',[dict(dt=dt,food_mg=p.stock().mass(),oil_mg=500000-out['oil'].mass(),
                             sauce_C=p.cells[p.cavity].temp,beef_C=p.cells['p1/0'].temp)
                         for dt,(p,out,_,_) in zip((.05,.2,.25),runs,strict=True)])
    for n,stride in [(1,1),(16,1),(64,1),(64,4),(60,5)]:
        count,p50,p95,checksum=fry([plan]*n,bench=True,stride=stride)
        values.append(dict(parcels=count,stride=stride,cells=len(bun.cells)*n,p50_ms=int(p50)/1e6,
                           p95_ms=int(p95)/1e6,checksum=checksum))
    save('bench415.csv',values)


if __name__=='__main__':bench()
