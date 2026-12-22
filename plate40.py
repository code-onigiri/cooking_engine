"""Deplete every plate in integer mg. Oral kinetics apply only to bite one."""
from collections import Counter
from meal40 import portion
from suite40 import menu,batch
from validate35 import save


def consume(m):
    if m['endpoint']!='auto':
        raise ValueError('unfinished bite')
    stock=dict(m['food_mg'])
    swallowed=Counter()
    bites=0
    while sum(stock.values()):
        size=min(6200,sum(stock.values()))
        piece=portion(stock,size)
        for k,mg in piece.items():
            stock[k]-=mg
        swallowed.update(piece)
        bites+=1
        if bites==1 and (piece!=m['first_mg'] or stock!=m['remaining_mg']):
            raise ValueError('first bite mismatch')
    if dict(swallowed)!=m['food_mg'] or any(stock.values()):
        raise ValueError('plate loss')
    return bites,size,swallowed


def verify():
    items=list(menu())
    for start in range(0,len(items),9):
        tests=items[start:start+9]
        for (name,_,_),rows in zip(tests,batch(tests),strict=True):
            r=rows[-1]
            m=r['meal']
            n,last,total=consume(m)
            for k,v in r['input_mg'].items():
                if v!=total[k]+m['withheld_mg'][k]+(r['vapor_mg'] if k=='water' else 0):
                    raise ValueError(name+' '+k)
            yield dict(name=name,bites=n,last_bite_mg=last,consumed_mg=sum(total.values()),
                withheld_mg=sum(m['withheld_mg'].values()),vapor_mg=r['vapor_mg'],
                input_mg=sum(r['input_mg'].values()),**total)


if __name__=='__main__':
    rows=list(verify())
    save('plate40.csv',rows)
    print(len(rows),sum(r['bites'] for r in rows),sum(r['consumed_mg'] for r in rows))
