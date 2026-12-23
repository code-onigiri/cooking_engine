from dishes407 import pan
from dishes409 import dumpling
from dishes410 import jobs as old
from kitchen import trace_batch
from inventory411 import MASS,KEYS
from validate35 import save

def jobs():
    for name,v,s,shape,u,stages in old():
        if v in ('直後','冷却','蒸し直し10分','乾式10分','出汁'):
            yield name,v,s,shape,u,stages
    spiced=dumpling().replace('soy 5','soy 5 jp17063 1 jp17062 0.5 pork 15 sugar 2')
    for label,change in [('香辛料',''),('強くつまむ','grip'),('隙間','gap')]:
        s=spiced
        if change=='grip':s=s.replace('steam 3','steam 35')
        if change=='gap':s=s.replace('20 1 8','20 .45 8')
        yield '香味包み',label,s,'pouch',.1,[(120,22,.5)]
    rice=pan+'add oil 10\nadd rice 210\nadd salt 1\nadd salt 1\nfire 80 600 .3'
    yield '炒めご飯','塩を2回',rice,'flat',0,[(60,20,.55)]
    yield '炒めご飯','塩水',rice.replace('add salt 1','add water 5\nadd salt 1'),'flat',0,[(60,20,.55)]
    yield '炒めご飯','攪拌なし',rice.replace('600 .3','600 0'),'flat',0,[(60,20,.55)]
    katsu=next(x[2] for x in old() if x[0]=='トンカツ')
    yield 'スープ','汁も飲む',pan+'add water 120\nadd salt .7\nadd sugar 1.2\nadd soy 4\nfire 60 800 0','broth',0,[(30,22,.6)]
    yield 'トンカツ','剥離',katsu.replace('pan 3 26','pan 45 26'),'flat',0,[]
    yield '卵とじ','煮汁',katsu+'pour 5 20 egg 55 stock409 32 soy 9 sugar 3 onion 20\nfire 100 600 0\nunder 15 65 rice 165','flat',0,[(300,22,.6)]


def evaluate():
    cases=list(jobs())
    plates=trace_batch([x[2:] for x in cases])
    return cases,plates

def write(cases,plates):
    summary=[]
    balance=[]
    flow=[]
    for (name,label,*_),p in zip(cases,plates,strict=True):
        g=p['graph']
        bites=p['meal']['bites']
        info=dict(dish=name,variant=label)
        max_marker=0
        for k in KEYS:
            for origin,v in g.input[k].items():
                if not v:continue
                sums=dict(eaten=0,main=0,steam=0,exhaust=0,plate_vapor=0,flakes=0,spill=0)
                for node,stock in g.nodes.items():
                    if stock[k][origin]:
                        sums['eaten' if node.startswith('bite/') else node]+=stock[k][origin]
                error=sum(sums.values())-v
                if k in MASS and error:raise ValueError('integer mismatch')
                max_marker=max(abs(error),max_marker)
                balance.append(dict(**info,origin=origin,component=k,unit='mg' if k in MASS+['glu','imp','gmp'] else 'marker',
                                    initial=v,**sums,error=error))
        for i,b in enumerate(bites,1):
            for origin,row in b['bolus_origins'].items():
                if not sum(row.values()):continue
                flow.append(dict(**info,bite=i,origin=origin,**row))
        summary.append(dict(**info,nodes=len(g.kinds),edges=len(g.edges),bites=len(bites),origins=len(set().union(*g.input.values())),
                            input_mg=g.input.mass(),food_mg=sum(sum(b['food_mg'].values()) for b in bites),
                            remaining_mg=sum(stock.mass() for name,stock in g.nodes.items() if not name.startswith('bite/')),
                            saliva_mg=sum(b['samples'][-1]['saliva_mg'] for b in bites),
                            maltose_mg=sum(b['java411']['maltose'] for b in bites),
                            first_liquid_mg=bites[0]['liquid_mg'],first_peak_mg=round(bites[0]['peak_mg']),
                            first_salt_mg=bites[0]['food_mg']['salt'],first_euc=round(bites[0]['java411']['euc_g100'],6),
                            first_spice=bites[0]['java411']['spice'],max_marker_error=max_marker,heat_error_J=p['energy_error_J']))
    save('results411.csv',summary)
    save('origins411.csv',balance)
    save('bolus411.csv',flow)


if __name__=='__main__':
    write(*evaluate())
