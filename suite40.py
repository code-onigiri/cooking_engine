from kitchen import engine,run
ROOT=engine.ROOT

def menu():
    for line in (ROOT/'menu40.txt').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        name,check,temp,ops=line.split('|')
        script=[f'pan iron {temp} 1.2 26 16 cells meal']
        for op in ops.split('+'):
            script.append(op if op.split()[0] in ('fire','press','cut','whip','serve','knead') else 'add '+op)
        yield name,check,'\n'.join(script)


def batch(items):
    data=[]
    for r in run('\n---\n'.join(i[2] for i in items)):
        data.append(r)
        if 'meal' in r:
            yield data
            data=[]


def evaluate(name,check,script,steps):
    r=steps[-1]
    ps=r['parts']
    m=r['meal']
    s=r['state']
    main=next((p for p in ps if p['token']=='main'),None)
    target=next((p for p in ps if 'cells' in p),None)
    if check=='fry':
        v=max(p['fry_s'] for p in ps if 'rice' in p['inputs'])
    elif check=='soft':
        v=max(x['soft'] for p in ps if set(p['inputs']) & {'potato','onion','jp06214'} and 'cells' in p for x in p['cells'])
    elif check=='meat':
        v=target['core_den']
    elif check=='extract':
        v=main['umami_mg']['imp']
    elif check in ('glu','gmp'):
        v=main['umami_mg'][check]
    elif check=='salt':
        v=target['cells'][0]['mg']['salt']
    elif check=='dough':
        v=min(main['matrix']['network'],s['gel'])
    elif check=='foam':
        v=main['matrix']['air']
    elif check=='emulsion':
        v=main['matrix']['drops_mg']/main['fat_mg']
    elif check=='set':
        v=main['shell_den']
    else:
        v=s[{'gel':'gel','warm':'temp','wet':'water'}[check]]
    floor=dict(fry=15,wet=.75,gel=.8,set=.7,soft=.1,meat=.7,extract=1,salt=1,warm=60,
               dough=.3,foam=.5,emulsion=.7,glu=1,gmp=.1)[check]
    return dict(name=name,identified=r['title'],steps=len(steps),check=check,value=round(v,5),
        floor=floor,passed=v>=floor,mode=m['mode'],end=m['endpoint'],seconds=m['seconds'],
        cooked_C=round(r['serving_heat']['initial_C'],2),mouth_C=round(r['serving_heat']['mouth_C'],2),
        food_mg=sum(m['food_mg'].values()),held_mg=sum(m['withheld_mg'].values()),
        bite_mg=sum(m['first_mg'].values()),left_mg=sum(m['remaining_mg'].values()),
        saliva_mg=m['saliva_mg'],bolus_mg=sum(m['bolus_mg'].values()),
        vapor_mg=r['vapor_mg'],max_error_J=max(abs(x['pan']['residual_J']) for x in steps),
        script=script,trace=[[x['sec'],x['C'],x['area_mm2'],x['salt_pct'],x['euc']]
            for x in r['bite'] if x['stage']!='after'])


def evaluate_all():
    items=list(menu())
    for i in range(0,len(items),9):
        sub=items[i:i+9]
        for recipe,steps in zip(sub,batch(sub),strict=True):
            yield evaluate(*recipe,steps)


if __name__=='__main__':
    import json
    from validate35 import save
    results=list(evaluate_all())
    save('results40.csv',[{k:v for k,v in r.items() if k not in ('trace','script')} for r in results])
    (ROOT/'results40.json').write_text(json.dumps(results,ensure_ascii=False,allow_nan=False))
    print(len(results),sum(x['steps'] for x in results),sum(x['passed'] for x in results))
