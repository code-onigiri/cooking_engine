from suite40 import batch
from dishes407 import pan
from validate35 import save

def cases():
    for name,soup in [('餃子',False),('小籠包',True)]:
        for variant,mm,seal,g in [('標準',1.5,1,36),('薄皮',1,1,24),('厚皮',2.4,1,58),('隙間',1.5,.45,36),('皮不足',1.5,1,12),('大判',1.5,1,36)]:
            lines=['add water 120 88' if soup else 'add oil 8',
                   'layer 7 12 mince 70 chive 13 soy 5'+(' water 30' if soup else ''),
                   f"wrap {mm} 20 {seal} {2 if variant=='大判' else 8} flour {g} water {g*.56} salt 0.401"]
            lines+=['fire 360 850 0'] if soup else ['fire 80 850 0','add water 55 80','fire 160 650 0','fire 40 1000 0']
            yield name,variant,pan+'\n'.join(lines)
    for variant,g,t in [('標準',24,100),('衣少量',8,100),('短時間',24,20),('長時間',24,180),('剥離',24,100)]:
        lines=['add oil 20','layer 9 10 pork 110',f'coat 2 20 jp01079 {g} egg 16 flour 6',
               'fire 120 1150 0','flip','fire 120 950 0','pour 5 20 egg 55 water 32 soy 9 sugar 3 onion 20',
               f'fire {t} 600 0','under 15 65 rice 165']
        if variant=='剥離':lines.append('peel 1')
        yield 'カツ丼',variant,pan+'\n'.join(lines)


def evaluate():
    data=list(cases())
    rows=[]
    log=[]
    for (name,variant,_),steps in zip(data,batch(data),strict=True):
        r=steps[-1]
        meal=r['structured_meal']
        s=r['surfaces'][0]
        filling=next(p for p in r['parts'] if p['token']==s['inner'])
        info=dict(dish=name,variant=variant)
        for i,b in enumerate(meal['bites'],1):
            for stage,x in zip(['接触','破断','粉砕'],b['pulses']):
                log.append(dict(**info,bite=i,layers_mg=' '.join(f'{k}={v}' for k,v in b['layers'].items() if v),
                                stage=stage,**{k+'_mg':x[k] for k in r['input_mg']}))
        first=meal['bites'][0]
        eaten=sum(sum(b['layers'].values()) for b in meal['bites'])
        pan_mg=sum(meal['pan_mg'].values())
        error=sum(r['input_mg'].values())-r['vapor_mg']-pan_mg-eaten
        if error:
            raise ValueError(error)
        rows.append(dict(**info,coverage=round(s['cover'],3),core_C=round(filling['core_C'],2),
                         peak_kPa=round(s['peak_kPa'],2),broken=int(s['broken']),leak_mg=s['leak_mg'],
                         wick_mg=r['surfaces'][-1]['wick_mg'],inner_water_mg=filling['water_mg'],
                         bites=len(meal['bites']),first_layers=sum(v>0 for v in first['layers'].values()),
                         contact_mg=first['pulses'][0]['water'],break_mg=first['pulses'][1]['water'],
                         grind_mg=first['pulses'][2]['water'],eaten_mg=eaten,pan_mg=pan_mg,vapor_mg=r['vapor_mg'],error_mg=error))
    save('results408.csv',rows)
    save('bites408.csv',log)
    return rows

if __name__=='__main__':
    evaluate()
