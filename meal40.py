"""Bridge one representative oral simulation to a conservative portion ledger."""
from math import isclose, isfinite


def portion(stock,amount):
    """Largest remainders, deterministic ties. Never take more than available."""
    total=sum(stock.values())
    if not 0<amount<=total or min(stock.values())<0:
        raise ValueError('invalid serving')
    pairs={k:divmod(v*amount,total) for k,v in stock.items()}
    out={k:n for k,(n,_) in pairs.items()}
    for k in sorted(stock,key=lambda x:-pairs[x][1])[:amount-sum(out.values())]:
        out[k]+=1
    return out


def finish(result,rows,engine,broth=False):
    samples=result.pop('_oral')
    if len(samples)!=len(rows) or any(a[0]!=b['sec'] for a,b in zip(samples,rows)):
        raise ValueError('oral timeline mismatch')
    solid=samples[0][-1]
    if not 0<=solid<=1:
        raise ValueError('structural fraction')
    food=dict(result['input_mg'])
    food['water']-=result['vapor_mg']
    withheld={k:0 for k in food}
    if broth:
        for part in result['parts']:
            if part['token']!='main':
                for k in food:
                    withheld[k]+=part['core_mg'][k]+part['shell_mg'][k]
                    food[k]-=part['core_mg'][k]+part['shell_mg'][k]
    mass=sum(food.values())
    state=rows[0] if broth else result['state']
    heat=result['serving_heat']
    cp=dict(water=.00418,fat=.002,protein=.0017,starch=.00145,sugar=.00145,salt=.00145,other=.00145)
    cap=sum(cp[k]*v for k,v in food.items())
    if abs(cap*(heat['initial_C']-heat['mouth_C'])-heat['loss_J'])>1e-5:
        raise ValueError('serving heat mismatch')
    if not isclose(heat['mouth_C'],rows[0]['C'],abs_tol=1e-6):
        raise ValueError('initial oral temperature mismatch')
    if mass!=state['mass_mg'] or not isclose(state['temp'],heat['initial_C'],abs_tol=1e-6):
        raise ValueError('dish to mouth mismatch')
    for p in result['parts']:
        m=p['matrix']
        if not all(isfinite(x) and x>=0 for x in m.values()) or m['inversion']>1:
            raise ValueError('invalid matrix')
        if m['drops_mg']+m['cream_mg']>p['fat_mg']+1e-5:
            raise ValueError('oil allocated twice')
    bite=result['bite']=list(engine.release(rows,liquid_share=1-solid,available_water=heat['available_water']))
    idx=next(i for i,r in enumerate(bite) if r['stage']!='chew')
    end=bite[idx]
    t,saliva,starch,sugar,_=samples[idx]
    if t!=end['sec'] or not isclose(saliva,rows[idx]['saliva_g']*1000,abs_tol=.001):
        raise ValueError('oral units')
    size=round(rows[0]['food_g']*1000)
    first=portion(food,size)
    rest={k:food[k]-first[k] for k in food}
    # Java chemistry runs at dish scale. Quantize once at the serving boundary.
    saliva=round(saliva)
    used=min(first['starch'],round(starch))
    water=min(first['water']+saliva,round(sugar-starch))
    bolus=first.copy()
    bolus['water']+=saliva-water
    bolus['starch']-=used
    bolus['sugar']+=used+water
    if min(bolus.values())<0 or sum(bolus.values())!=size+saliva:
        raise ValueError('oral mass mismatch')
    mode='chew' if solid else 'sip'
    if not solid and any(p['matrix']['viscosity']>0 or p['matrix']['drops_mg']>.5*mass
                         for p in result['parts'] if p['token']=='main'):
        mode='soft'
    result['meal']=dict(withheld_mg=withheld,serving='broth' if broth else 'all',food_mg=food,first_mg=first,remaining_mg=rest,bolus_mg=bolus,
        saliva_mg=saliva,starch_mg=used,water_used_mg=water,solid_share=solid,
        endpoint=end['stage'],seconds=t,mode=mode,
        after_s=bite[-1]['sec']-t)
    if end['stage']!='auto':
        result['meal']['remaining_mg']=food.copy()
    audit(result)


def audit(result):
    """Independent component reconciliation, including withheld solids."""
    m=result['meal']
    for k,added in result['input_mg'].items():
        served=m['food_mg'][k]
        if served+m['withheld_mg'][k]+(result['vapor_mg'] if k=='water' else 0)!=added:
            raise ValueError('kitchen ledger: '+k)
        first=m['first_mg'][k]
        if (first if m['endpoint']=='auto' else 0)+m['remaining_mg'][k]!=served:
            raise ValueError('plate ledger: '+k)
        delta={'water':m['saliva_mg']-m['water_used_mg'],'starch':-m['starch_mg'],
               'sugar':m['water_used_mg']+m['starch_mg']}.get(k,0)
        if first+delta!=m['bolus_mg'][k]:
            raise ValueError('mouth ledger: '+k)
    if m['after_s']!=20 or not all(x['stage']=='after' for x in result['bite'][-40:]):
        raise ValueError('residual timeline')
    if m['endpoint']!='auto' and m['remaining_mg']!=m['food_mg']:
        raise ValueError('unconsumed portion')
