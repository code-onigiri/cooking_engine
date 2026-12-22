from dishes407 import pan
from suite40 import batch


def dumpling(mode='steam',lift=3,bite=26,seal=1,pieces=8,mm=1.5,stock='aspic',seconds=360):
    return pan+f"""add water 240 88
dynamics {mode} {lift} {bite}
layer 7 8 mince 70 chive 13 soy 5 {stock} 30
wrap {mm} 20 {seal} {pieces} flour 36 water 20.16 salt .401
fire {seconds} 1000 0"""


def cases():
    for name,kw in [('標準',{}),('弱く噛む',dict(bite=10)),('強くつまむ',dict(lift=35)),
                    ('薄皮',dict(mm=1)),('厚皮',dict(mm=2)),('隙間',dict(seal=.45)),
                    ('大判',dict(pieces=2)),('融解前',dict(seconds=60)),('加水対照',dict(stock='stock409')),
                    ('加水・60秒',dict(stock='stock409',seconds=60)),
                    ('加水・隙間',dict(stock='stock409',seal=.45)),
                    ('融解中',dict(seconds=140)),('湯煮',dict(mode='pan'))]:
        yield '小籠包',name,dumpling(**kw)
    from dishes408 import cases as old
    for name,v,script in old():
        if name in ('餃子','カツ丼') and v in ('標準','剥離','大判'):
            if name=='カツ丼' and v=='標準':
                yield name,'強くつまむ',script.replace('layer ', 'dynamics pan 45 26\nlayer ',1)
            yield name,v,script.replace('layer ', 'dynamics pan 3 26\nlayer ',1)


def trajectory():
    return dumpling(seconds=60)+''.join(f'\nfire {s} 1000 0' for s in [30,30,10,10,10,10,10,10,60,60,60])


def evaluate():
    from validate35 import save
    data=list(cases())+[('小籠包','時系列',trajectory())]
    results=[]
    curves=[]
    mouths=[]
    trace=[]
    for (dish,variant,_),steps in zip(data,batch(data),strict=True):
        r=steps[-1]
        if variant=='時系列':
            if r['oral409']!=base['oral409']:
                raise ValueError('time segmentation')
            elapsed=0
            for step,dt in zip(steps[-12:],[60,30,30,10,10,10,10,10,10,60,60,60],strict=True):
                elapsed+=dt
                key,p=next(iter(step['pockets'].items()))
                part=next(x for x in step['parts'] if x['token']==key)
                trace.append(dict(sec=elapsed,core_C=round(part['core_C'],3),mean_C=round(part['core_mean_C'],3),melt=round(p['melt'],5),
                    liquid_mg=round(p['retained_mg']*p['melt']),gas_mg=round(p['gas_mg'],4),
                    pressure_kPa=round(step['surfaces'][0]['kPa'],3),condensed_mg=step['cycle']['condensed_mg']))
            continue
        if not results:
            base=r
        info=dict(dish=dish,variant=variant)
        meal=r['oral409']
        p=next(iter(r.get('pockets',{}).values()),{})
        first=meal['bites'][0]
        for i,b in enumerate(meal['bites'],1):
            end=b['samples'][-1]
            mouths.append(dict(**info,bite=i,food_mg=sum(b['food_mg'].values()),spill_mg=sum(b['spill_mg'].values()),
                bolus_mg=sum(b['bolus_mg'].values()),endpoint=end['stage'],**end))
        for s in first['samples']:
            curves.append(dict(**info,**{k:round(v,6) if isinstance(v,float) else v for k,v in s.items()}))
        error=sum(r['input_mg'].values())-r['vapor_mg']-sum(meal['pan_mg'].values())-sum(meal['flakes_mg'].values())-sum(sum(b['food_mg'].values())+sum(b['spill_mg'].values()) for b in meal['bites'])
        if error:
            raise ValueError('meal mass')
        results.append(dict(**info,bites=len(meal['bites']),event=first['event'],threshold_N=round(first['threshold_N'],3),
            rupture_s=first['rupture_s'],peak_s=first['peak_s'],peak_mg_100ms=round(first['peak_mg'],2),
            liquid_mg=first['liquid_mg'],spilled_water_mg=first['spill_mg']['water'],
            cooking_leak_mg=r['surfaces'][0]['leak_mg'],tag_leak_mg=round(p.get('leaked_mg',0)),
            flakes_mg=sum(meal['flakes_mg'].values()),swallow_s=first['samples'][-1]['sec'],
            remaining_tag_mg=round(p.get('retained_mg',0)),error_mg=error,energy_error_J=r['pan']['residual_J']))
    for name,rows in [('results',results),('curves',curves),('meals',mouths),('steam',trace)]:
        save(name+'409.csv',rows)


if __name__=='__main__':
    evaluate()
