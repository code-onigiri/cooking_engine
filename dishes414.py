from collections import Counter
from kitchen import trace_batch
from stock414 import Tissue,extract,tag,vector,MASS
from dishes409 import dumpling
from validate35 import save


def cases():
    tendon=Tissue(70000,3000,3000,21000,0,3000)
    base={'tendon':tendon}
    for t in (60,80,90):
        for h in (2,8,20):
            yield f'{t}C {h}h',(base,60000,t,3600*h),3600,360,1
    standard=(base,60000,90,28800)
    for label,cool,steam,seal in [('brief chill',180,360,1),('early',3600,60,1),('gap',3600,360,.45)]:
        yield label,standard,cool,steam,seal
    mix=dict(base,belly=Tissue(20000,24000,5000,500,0,500),onion=Tissue(45000,50,0,0,1500,3450))
    yield 'mixed',(mix,60000,90,28800),3600,360,1
    yield 'dilute',(base,240000,90,28800),3600,360,1
    yield 'thick',({'tendon':Tissue(70000,3000,3000,21000,0,3000,30)},60000,90,28800),3600,360,1
    yield 'water',({},60000,90,28800),3600,360,1


def audit(raw,solid,left,taken,plate):
    g=plate['graph']
    diff=Counter()
    for k in MASS:
        diff.update(raw[k])
        diff.subtract(solid[k])
        diff.subtract(left.stock[k])
        for o in set(raw[k])|set(g.raw[k]):
            if o.startswith('src414_'):
                if g.raw[k][o]!=taken.stock[k][o] or raw[k][o]-solid[k][o]-left.stock[k][o]!=g.raw[k][o]:
                    raise ValueError(('handoff',o,k))
            else:diff[o]+=g.raw[k][o]
        for node,s in g.nodes.items():
            if not node.startswith('bite/'):diff.subtract(s[k])
        # Track per component separately up to handoff. Later oral chemistry
        # conserves origin total, not necessarily component names.
    for b in plate['meal']['bites']:
        diff['saliva']+=b['samples'][-1]['saliva_mg']
        for o,q in b['bolus_origins'].items():diff[o]-=sum(q.values())
    if any(diff.values()):raise ValueError(diff)
    return max(map(abs,diff.values()))


def evaluate():
    jobs=list(cases())
    cooked=extract([x[1] for x in jobs])
    takes=[b.cool(job[2]).take(30000) for job,(_,_,b,_) in zip(jobs,cooked)]
    plans=[(dumpling(seconds=sec,seal=seal),'pouch',0,[]) for _,_,_,sec,seal in jobs]
    plates=trace_batch(plans,side='slice',tissue413=True,carry414=takes)
    rows=[]
    bites=[]
    o=tag('tendon')
    for (name,_,_,_,_),(raw,solid,b,states),portion,p in zip(jobs,cooked,takes,plates,strict=True):
        err=audit(raw,solid,b,portion,p)
        g=p['graph']
        eaten=0
        for i,bit in enumerate(p['meal']['bites'],1):
            amount=bit['bolus_origins'].get(o,{}).get('protein',0)
            eaten+=amount
            bites.append(dict(case=name,bite=i,tendon_mg=amount,liquid_mg=bit['liquid_mg'],
                        spill_water=bit['spill_mg']['water'],peak_mg=bit['peak_mg']))
        spilled=g.nodes['spill']['protein'][o]
        if eaten+spilled!=portion.stock['protein'][o]:raise ValueError('protein loss')
        rows.append(dict(case=name,soluble=states.get(o,{}).get('soluble',0),
            in_broth=raw['protein'][o]-solid['protein'][o],left=b.stock['protein'][o],
            taken=portion.stock['protein'][o],fat=portion.stock.amount('fat'),wall=portion.stock.amount('other'),
            gel_frac=round(1-portion.liquid,5),melt=round(next(iter(p['history'][0].values()))['melt'],5),
            eaten=eaten,spilled=spilled,error_mg=err))
    return rows,bites


if __name__=='__main__':
    rows,bites=evaluate()
    save('results414.csv',rows)
    save('bites414.csv',bites)
