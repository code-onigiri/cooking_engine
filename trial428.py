from suite40 import menu
from kitchen import run
from parcel415 import Parcel,eat,digest
from validate35 import save


def cooked(start=0):
    recipes=list(menu())[start:]
    for i in range(0,len(recipes),6):
        batch=recipes[i:i+6]
        scripts=[s.removesuffix('serve broth').replace('\n','\nzones 3 .07 .78 auto\n',1) for _,_,s in batch]
        results=run('\n---\n'.join(scripts),trace411=True,calibrated411=True,tissue413=True)
        for (name,_,_),r in zip(batch,(r for r in results if 'meal' in r),strict=True):
            yield name,Parcel.cooked(r)[0]


def trial(items):
    from coupled427 import Contact
    from ledger428 import Structure,sensible
    from parcel415 import audit,total
    from shape422 import capacity
    rows=[];plates=[]
    for name,start in items:
        for dt in (.5,.25):
            p=Parcel.load(start.save())
            session=Contact(p,exposed=p.face)
            session.advance(30,dt=dt)
            cold=min(p.cells,key=lambda k:p.cells[k].temp)
            ledger=session.ledger
            m=ledger.condense(p,session.steam,cold,session.steam.mass()//2)
            session.advance(30,dt=dt)
            audit(start.stock(),total([p.stock(),session.steam]))
            temp=sensible(p)/sum(map(capacity,p.cells.values()))
            structure=[Structure.read(c) for c in p.cells.values()]
            rows.append(dict(name=name,dt=dt,cells=len(p.cells),initial_mg=start.stock().mass(),
                served_mg=p.stock().mass(),steam_mg=session.steam.mass(),condensed_mg=m,
                loss_J=ledger.loss,peak_error_J=ledger.peak,mean_C=temp,
                set_mg=sum(c.set_mg for c in structure),gel_mg=sum(c.gel_mg for c in structure),
                peak_C=max(c.temp for c in p.cells.values())))
            if dt==.25:
                plates.append(eat(p,mechanics=True))
    digest(plates)
    if len(rows)!=76:raise ValueError('menu')
    save('results428.csv',rows)


if __name__=='__main__':trial(cooked())
