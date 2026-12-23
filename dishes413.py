"""Pair each actual pan run with the same operations and old retention law."""
from kitchen import trace_batch
from dishes407 import pan
from validate35 import save
from inventory411 import MASS
from collections import Counter


def cases():
    for food in ('chicken','beef','pork','onion'):
        for duration in (90,300):
            s=pan+f'add oil 6\nlayer 12 8 {food} 120\nfire {duration} 650 0\nflip\nfire {duration} 500 0'
            yield food,duration,s


def evaluate():
    rows=[]
    for enabled in (False,True):
        plans=[(s,'flat',0,[(120,22,.5)]) for _,_,s in cases()]
        for (food,duration,_),plate in zip(cases(),trace_batch(plans,side='slice',tissue413=enabled),strict=True):
            g=plate['graph']
            diff=Counter()
            for k in MASS:diff.update(g.raw[k])
            for node,stock in g.nodes.items():
                if not node.startswith('bite/'):
                    for k in MASS:diff.subtract(stock[k])
            bites=plate['meal']['bites']
            for b in bites:
                diff['saliva']+=b['samples'][-1]['saliva_mg']
                for origin,q in b['bolus_origins'].items():diff[origin]-=sum(q.values())
            if any(diff.values()):raise ValueError(diff)
            water=lambda prefix:sum(s.amount('water') for node,s in g.nodes.items() if node.startswith(prefix))
            rows.append(dict(food=food,seconds=2*duration,model='413' if enabled else '412',
                  bites=len(bites),water_eaten=water('bite/'),water_pan=water('main'),
                  water_vapor=water('steam')+water('exhaust')+water('plate_vapor'),
                  denatured=g.eaten_states['denatured'],error_mg=max(map(abs,diff.values()))))
    save('dishes413.csv',rows)
    return rows


if __name__=='__main__':evaluate()
