"""Top-down bites and three mechanical release events, before saliva."""
from collections import Counter
from meal40 import portion


def eat(r):
    parts={p['token']:p for p in r['parts']}
    food=r['meal']['food_mg']
    stock={t:{k:p['shell_mg'][k]+p['core_mg'][k] for k in food} for t,p in parts.items()}
    pan=stock.pop('main',dict.fromkeys(food,0))
    size=sum(r['meal']['first_mg'].values())
    below={l['upper']:l['lower'] for l in r['links'] if l['active']}
    order=r['stack_order']
    tops=sorted(set(stock)-set(below.values()),key=lambda t:order.index(t) if t in order else -1,reverse=True)
    pockets={x['inner']:x for x in r['surfaces'] if x['kind']=='wrap408'}
    bites=[]
    total=Counter(pan)
    for top in tops:
        chain=[top]
        while chain[-1] in below:
            chain.append(below[chain[-1]])
        while True:
            left={t:sum(stock[t].values()) for t in chain}
            if not sum(left.values()):
                break
            # A shallow first scoop favours the exposed face. Subsequent bites cut through.
            weights={t:int(n*(1+.6/(1+i) if not bites else 1)) for i,(t,n) in enumerate(left.items())}
            amount=min(size,sum(left.values()))
            take=portion(weights,amount)
            if any(take[t]>left[t] for t in chain):
                take=portion(left,amount)
            pulses=[Counter(dict.fromkeys(food,0)) for _ in range(3)]
            for i,t in enumerate(chain):
                if not take[t]:
                    continue
                piece=portion(stock[t],take[t])
                for k,n in piece.items():
                    stock[t][k]-=n
                pocket=pockets.get(t)
                retained=pocket['cover']*pocket['seal'] if pocket and not pocket['broken'] else 0
                p=parts[t]
                wet=piece['water']/take[t]
                mobile=max(0,wet-.55*piece['protein']/take[t]-.28*p['shell_gel']*piece['starch']/take[t])
                # Water and solutes leave together. Solids break up later.
                for k,n in piece.items():
                    free=round(n*mobile) if k in ('salt','water','sugar') else 0
                    delayed=round(free*retained)
                    pulses[1][k]+=delayed
                    pulses[0][k]+=free-delayed
                    early=(1-retained)*(.3+.6*p['matrix']['crisp'])/(1+i)
                    crumb=min(n-free,round((n-free)*early))
                    pulses[0][k]+=crumb
                    pulses[2 if i>0 else 1][k]+=n-free-crumb
            if sum(sum(x.values()) for x in pulses)!=amount:
                raise ValueError('bite mass')
            for x in pulses:
                total.update(x)
            bites.append(dict(layers=take,pulses=pulses))
    if total!=Counter(food) or any(sum(q.values()) for q in stock.values()):
        raise ValueError('structured component imbalance')
    return dict(bites=bites,pan_mg=pan)
