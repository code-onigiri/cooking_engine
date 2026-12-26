"""python fuzz422.py start count. Each seed is independent."""
import random,sys
from collections import Counter
from parcel415 import Parcel,mix
from workflow421 import Kitchen
from shape422 import shape,state,verify
from validate35 import save
from fuzz421 import foods


def case(seed):
    r=random.Random(seed)
    p=Parcel()
    for i in range(r.randint(2,4)):
        p.surround('s'+str(i),mix([(r.choice(foods),r.randint(5000,20000))],str(i)),r.uniform(1,6),1,temp=r.uniform(5,96),gel=r.random())
        c=p.cells[p.face]
        c.malt=r.random()*c.stock.amount('sugar')
        c.reacted=r.random()*2
    w=Kitchen.start(food=p)
    acts=[]
    for j in range(4):
        action=r.choice(('cut','fold','knead','mince','mash'))
        acts.append(action)
        w.parts['food']=shape(w.parts['food'],action,r.uniform(.1,1))
        if j==1:
            w.split('food','rest',r.randint(1000,4000))
            raw=w.save()
            w=Kitchen.load(raw)
            if raw!=w.save():raise ValueError('restore')
            w.combine('food','rest')
    result=w.parts['food']
    verify(p,result)
    return dict(seed=seed,actions='-'.join(acts),cells=len(result.cells),error_J=abs(state(result)[0]-state(p)[0]))


def run(start=0,count=10000):
    stats=Counter()
    rows=[]
    for seed in range(start,start+count):
        try:row=case(seed)
        except Exception:
            print('replay: python fuzz422.py',seed,1,flush=True)
            raise
        rows.append(row)
        stats.update(row['actions'].split('-'))
        if len(rows)%1000==0:print(len(rows),flush=True)
    print(stats,max(r['error_J'] for r in rows),len(set(r['actions'] for r in rows)))
    if count==1:print(rows)
    if start==0 and count==10000:
        summary=Counter(r['actions'] for r in rows)
        save('fuzz422.csv',[dict(actions=k,count=v) for k,v in sorted(summary.items())])


if __name__=='__main__':run(*map(int,sys.argv[1:]))
