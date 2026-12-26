"""Deterministic seed replay. Use python fuzz421.py FIRST COUNT for a subset."""
import random,sys
from collections import Counter
from workflow421 import Kitchen,heat
from parcel415 import Parcel,mix,eat,digest
from validate35 import save

foods='water milk egg flour butter rice potato pork beef onion chicken cheese fish tomato tofu sugar'.split()
devices=['pan','oven','steam','pot','fryer']


def generate(seed):
    r=random.Random(seed)
    parts={}
    for label in 'abc':
        p=Parcel()
        for j in range(r.randint(1,2)):
            item=r.choice(foods)
            p.surround(f'layer{j}',mix([(item,r.randint(2500,16000))],label+str(j)),r.uniform(.8,4),1,temp=r.randint(5,70))
        parts[label]=p
    w=Kitchen.start(**parts)
    cmds=[]
    for stage in range(2):
        for _ in range(r.randint(2,5)):
            keys=sorted(w.parts)
            op=r.choice(['cool','save','split','join'])
            k=r.choice(keys)
            if op=='split' and len(keys)<6 and w.parts[k].stock().mass()>2000:
                new=next(i for i in 'abcdef' if i not in keys)
                cmd=['split',k,new,r.randint(500,w.parts[k].stock().mass()-500)]
                w.split(*cmd[1:])
            elif op=='join' and len(keys)>1:
                cmd=['join',k,r.choice([i for i in keys if i!=k]),r.uniform(.1,2)]
                w.combine(*cmd[1:])
            elif op=='cool':
                cmd=['cool',k,r.randint(1,300)]
                w.parts[k].cool(cmd[2])
            else:
                cmd=['save']
                w=Kitchen.load(w.save())
            cmds.append(cmd)
            w.verify()
        if stage:
            for other in list(w.parts)[1:]:
                k=next(iter(w.parts))
                w.combine(k,other)
                cmds.append(['join',k,other,.7])
        dev=r.choice(devices)
        cmd=['heat',max(w.parts,key=lambda i:w.parts[i].stock().mass()),dev,100 if dev in ['pot','steam'] else r.randint(130,200),r.randint(5,60)]
        cmds.append(cmd)
        yield w,cmds
        raw=w.save()
        w=Kitchen.load(raw)
        if raw!=w.save():raise ValueError('round trip')
        if stage:yield w,cmds


def run(first=0,count=2048):
    stats=Counter();plates=[];rows=[]
    for start in range(first,first+count,512):
        seeds=range(start,min(start+512,first+count))
        streams=[generate(i) for i in seeds]
        for step in range(2):
            group=[next(g) for g in streams]
            tasks=[(w,*cmds[-1][1:]) for w,cmds in group]
            try:heat(tasks)
            except Exception:
                print('failing batch',start,step,flush=True)
                raise
        for seed,g in zip(seeds,streams):
            w,cmds=next(g)
            p=next(iter(w.parts.values()))
            if len(w.parts)!=1 or w.stages!=2:raise ValueError(seed)
            stats.update(c[0] for c in cmds)
            steps=[c[2] for c in cmds if c[0]=='heat']
            if count==1:print("replay",seed,cmds)
            rows.append(dict(seed=seed,first=steps[0],second=steps[1],ops=len(cmds),cells=len(p.cells),mass=p.stock().mass()))
            if seed%32==0:plates.append(eat(p))
        print('passed',len(rows),flush=True)
    if plates:digest(plates)
    print(stats,'meals',len(plates))
    if first==0 and count==2048:save('runs421.csv',rows)


if __name__=='__main__':run(*map(int,sys.argv[1:]))
