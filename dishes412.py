"""Run identical cooks with three serving geometries and an enzyme control."""
from collections import Counter
from dishes411 import jobs
from dishes407 import pan
from kitchen import trace_batch
from validate35 import save
from inventory411 import MASS


def cases():
    yield from jobs()
    yield '牛肉','焼き',pan+'add oil 8\nlayer 16 10 beef 150\nfire 180 850 0\nflip\nfire 150 700 0','flat',0,[]
    yield '牛肉','甘い衣',pan+'add oil 8\nlayer 6 12 beef 90 sugar 12 flour 15\nfire 150 1100 0\nflip\nfire 100 700 0','flat',0,[]
    yield '穀粉生地','酵素対照',pan+'layer 12 30 flour 70 water 80\nfire 180 240 0','flat',0,[]


def evaluate():
    plans=list(cases())
    rows=[]
    flow=[]
    reactions=[]
    for side,enzyme in [('slice',0),('surface',0),('center',0),('slice',1)]:
        subset=plans if not enzyme else plans[-1:]
        plates=trace_batch([p[2:] for p in subset],side=side,enzyme=enzyme)
        for (dish,label,*_),p in zip(subset,plates,strict=True):
            g=p['graph']
            info=dict(dish=dish,variant=label,side=side,enzyme=enzyme)
            bites=p['meal']['bites']
            for i,b in enumerate(bites,1):
                s=b['states412']
                q=b['food_mg']
                if s['denatured']+s['native']+s['collagen']+s['soluble_proxy']!=q['protein'] or s['gelled']+s['granular']!=q['starch']:
                    raise ValueError('bite partition')
                flow.append(dict(**info,bite=i,food=sum(q.values()),water=q['water'],salt=q['salt'],sugar=q['sugar'],
                                 liquid=b['liquid_mg'],denatured=s['denatured'],gelled=s['gelled'],
                                 salt_pct=b['java411']['salt_pct'],cells=' '.join(a for path in b['cells412'].values() for a,_ in path)))
            for n,o,k,j,m in g.changes:
                reactions.append(dict(**info,cell=n,origin=o,reactant=k,product=j,mg=m))
            balance=Counter()
            for k in MASS:balance.update(g.raw[k])
            for t,s in g.nodes.items():
                if not t.startswith('bite/'):
                    for k in MASS:balance.subtract(s[k])
            for b in bites:
                balance['saliva']+=b['samples'][-1]['saliva_mg']
                for o,q in b['bolus_origins'].items():balance[o]-=sum(q.values())
            error=max(map(abs,balance.values()))
            if error:raise ValueError(balance)
            first=bites[0]
            rows.append(dict(**info,bites=len(bites),origin_error_mg=error,
                        first_water=first['food_mg']['water'],first_salt=first['food_mg']['salt'],
                        first_sugar=first['food_mg']['sugar'],first_liquid=first['liquid_mg'],
                        first_gelled=first['states412']['gelled'],first_denatured=first['states412']['denatured'],
                        cook_maltose=sum(m for _,_,_,j,m in g.changes if j=='sugar'),
                        bound_residue=sum(m for _,_,_,j,m in g.changes if j=='other'),
                        collagen_proxy=g.initial_states['soluble_proxy']))
    save('results412.csv',rows)
    save('bites412.csv',flow)
    save('changes412.csv',reactions)


if __name__=='__main__':evaluate()
