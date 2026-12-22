from suite40 import batch
from plate40 import consume
from validate35 import save

pan='pan iron 175 1.2 26 16 cells meal\nzones 3 .07 .78 auto\n'
crumb='layer 2 20 jp01079 12 egg 8 flour 3'
wrapper='layer 1.5 20 flour 18 water 10 salt 0.2'
recipes={
'カツ丼': ['add oil 20',crumb,'layer 9 10 pork 110',crumb,'fire 120 1150 0','flip','fire 120 950 0',
        'under 5 20 egg 55 water 32 soy 9 sugar 3 onion 20','fire 100 600 0','under 15 65 rice 165'],
'オムライス':['add butter 9','layer 3 20 egg 95 milk 10','fire 45 850 0',
         'layer 12 65 rice 150 ketchup 20 jp11288 35 onion 15','fire 45 600 0','flip','fire 20 300 0'],
'餃子':['add oil 8',wrapper,'layer 7 12 mince 70 chive 13 soy 5',wrapper,'fire 80 850 0',
       'add water 55 80','fire 160 650 0','fire 40 1000 0']}
def cases():
    for n,ops in recipes.items():
        for variation in ['base','flip_change','early','gentle','strong','stir','long_stir','control','restack']:
            lines=list(ops)
            if variation=='flip_change':
                if 'flip' in lines: lines.remove('flip')
                else: lines.insert(5,'flip')
            if variation=='early':
                lines.insert(next(i for i,x in enumerate(lines) if x.startswith('fire') and
                               sum(l.startswith('layer') for l in lines[:i])>=2),'peel 0.2')
            if variation in ('gentle','strong'): lines.append('peel '+('0.2' if variation=='gentle' else '1'))
            if variation=='control':
                if n=='カツ丼':
                    lines=[x.replace('under 5','layer 5') for x in lines]
                elif n=='オムライス':
                    lines[1],lines[3]=lines[3],lines[1]
                else:
                    lines.remove('add water 55 80')
            if variation=='restack':
                lines+=['peel 1','restack','fire 20 350 0']
            if variation=='stir': lines.append('fire 12 0 1')
            if variation=='long_stir': lines.append('fire 25 0 1')
            yield n,variation,pan+'\n'.join(lines)


def evaluate():
    data=list(cases())
    rows=[];layers=[];edges=[]
    for i in range(0,len(data),8):
        sub=data[i:i+8]
        for (name,variant,script),steps in zip(sub,batch(sub),strict=True):
            r=steps[-1]
            bites,_,stock=consume(r['meal'])
            for k,mg in r['input_mg'].items():
                assert mg==stock[k]+(r['vapor_mg'] if k=='water' else 0)
            info=dict(dish=name,variant=variant)
            links=r['links']
            live=[l for l in links if l['active']]
            rows.append(dict(**info,title=r['title'],active=len(live),bound=sum(l['bond']>=.2 for l in live),
                         detached=len(links)-len(live),vapor_mg=r['vapor_mg'],food_C=round(r['state']['temp'],3),
                         bites=bites,end=r['meal']['endpoint'],max_error_J=max(abs(x['pan']['residual_J']) for x in steps)))
            for p in r['parts']:
                if p['token']=='main':
                    continue
                layers.append(dict(**info,id=p['token'],ingredients='+'.join(p['inputs']),
                    wet_pct=round(p['water_mg']*100/p['mass_mg'],3),
                    contact_cm2s=round(p['local']['area_m2s']*10000,3),
                    **{k:round(p[k],5) for k in ('mass_mg','salt_mg','core_C','shell_C','shell_gel','shell_den','core_den','toast','charred')}))
            for l in links:
                edges.append(dict(**info,**l))
    return rows,layers,edges

if __name__=='__main__':
    for key,records in zip(('dishes','layers','links'),evaluate(),strict=True):
        save(key+'407.csv',records)
