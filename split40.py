"""Metamorphic test: observe halfway through every firing stage."""
from suite40 import menu,batch
from validate35 import save


def split(script):
    for line in script.splitlines():
        if line.startswith('fire '):
            op,t,w,s=line.split()
            for _ in range(2):
                yield f'fire {float(t)/2:g} {w} {s}'
        else:
            yield line


def compare():
    data=list(menu())
    for start in range(0,len(data),7):
        tests=[]
        for name,c,src in data[start:start+7]:
            tests.extend([(name,c,src),(name,c,'\n'.join(split(src)))])
        groups=iter(batch(tests))
        for name,_,src in tests[::2]:
            a,b=next(groups)[-1],next(groups)[-1]
            def cells(r):
                return [p.get('cells') for p in r['parts']]
            yield dict(name=name,fires=src.count('fire '),layers=cells(a)==cells(b),
                mass=a['meal']['food_mg']==b['meal']['food_mg'],
                serving=a['meal']==b['meal'],taste=a['bite']==b['bite'],
                name_match=a['title']==b['title'],temp_delta_C=abs(a['state']['temp']-b['state']['temp']))


if __name__=='__main__':
    rows=list(compare())
    save('split40.csv',rows)
    print([r for r in rows if False in [r[k] for k in ['layers','mass','serving','taste','name_match']]])
