"""Curry from the common pan engine, saved, portioned, enclosed and fried."""
from dishes407 import pan
from kitchen import run
from inventory411 import MASS
from parcel415 import Parcel,mix,total,audit,fry,eat,digest
from validate35 import save

CURRY=pan+"""add oil 12
add beef 90
add onion 80
fire 120 800 .4
add potato 85
add water 220 85
fire 420 500 .25
add jp17051 42
fire 180 400 .35"""


def cook():
    return list(run(CURRY,trace411=True,calibrated411=True,tissue413=True))[-1]


def wrap(p,thickness=6,crumb=True,enzyme=0):
    dough=mix([('flour',33000),('water',17500),('butter',2700),('salt',500),('sugar',2300)],'d')
    p.surround('dough',dough,thickness,6,enzyme=enzyme)
    if crumb:
        p.surround('egg',mix([('egg',4000)],'wash'),.5,1)
        p.surround('crumb',mix([('jp01079',8000)],'coat'),1,2,gel=.7)
    return p


def cases():
    base=dict(cool=1800,temp=175,seconds=210,rest=120,cut=0,force=0,thickness=6,crumb=True,enzyme=0,dt=.25)
    for name,edit in [('標準',{}),('冷却なし',dict(cool=0)),('揚げた直後',dict(rest=0)),
            ('短時間',dict(seconds=90)),('長時間',dict(seconds=330)),('低温',dict(temp=155)),
            ('高温',dict(temp=190)),('薄い生地',dict(thickness=3)),('厚い生地',dict(thickness=9)),
            ('パン粉と卵なし',dict(crumb=False)),('小さな開口',dict(cut=.15)),('切れ目',dict(cut=.6)),
            ('酵素あり',dict(enzyme=1)),('酵素・長時間',dict(enzyme=1,temp=190,seconds=330)),
            ('押し潰し',dict(force=125)),('刻み幅0.05秒',dict(dt=.05))]:
        yield name,base|edit


def evaluate(r):
    pot,by=Parcel.cooked(r)
    plans=[]
    jobs=list(cases())
    for name,opt in jobs:
        p=Parcel.load(pot.save())
        p.cool(opt['cool'])
        filling=p.take(38000)
        audit(pot.stock(),total([p.stock(),filling.stock()]))
        if set(pot.cells)!=set(filling.cells) or filling.edges!=pot.edges:raise ValueError('structure')
        bun=wrap(filling,opt['thickness'],opt['crumb'],opt['enzyme'])
        bun=Parcel.load(bun.save())
        if opt.get('force'):bun.press(opt['force'])
        plans.append((bun,opt['temp'],opt['seconds'],opt['rest'],.014,opt['cut'],opt['dt']))
    runs=fry(plans)
    plates=[eat(Parcel.load(p.save())) for p,*_ in runs]
    digest(plates)
    rows=[];bites=[];layers=[];ledger=[]
    for (name,opt),(start,*_),(p,out,changes,ns),plate in zip(jobs,plans,runs,plates,strict=True):
        s=p.stock()
        # Global origin cross-check includes the pan remainder, evaporated water,
        # frying medium, leaks and saliva. Components may change during digestion.
        from inventory411 import Graph,Stock
        raw=Graph(r).input
        extra=total(c.stock for c in start.cells.values() if c.region!='core')
        raw.merge(extra)
        raw['fat']['bath@oil']+=500000
        original=Parcel.load(pot.save())
        original.take(38000)
        unserved=total([original.stock(),*by.values(),*out.values()])
        bolus=Stock()
        for bit in plate['meal']['bites']:
            raw['water']['saliva']+=bit['samples'][-1]['saliva_mg']
            for o,q in bit['bolus_origins'].items():
                for k in MASS:bolus[k][o]+=q[k]
        for o in sorted(set().union(*raw.values(),*unserved.values(),*bolus.values())):
            initial,left,consumed=[sum(stock[k][o] for k in MASS) for stock in (raw,unserved,bolus)]
            if initial!=left+consumed:raise ValueError(('whole run',o))
            ledger.append(dict(case=name,origin=o,input_mg=initial,remaining_mg=left,bolus_mg=consumed,error_mg=initial-left-consumed))
        remaining=plate['remainder'].stock()
        if remaining.mass():raise ValueError('unfinished')
        for n,c in p.cells.items():
            layers.append(dict(case=name,cell=n,region=c.region,before_mg=start.cells[n].stock.mass(),
                after_mg=c.stock.mass(),before_C=round(start.cells[n].temp,3),after_C=round(c.temp,3),
                gel=round(c.gel,6),den=round(c.den,6),brown=round(c.brown,4),
                maltose=sum(changes[n][:2]),bound=changes[n][2],malt_bound=round(c.reacted,6)))
        for i,b in enumerate(plate['meal']['bites'],1):
            q=b['portions411']
            fill=sum(sum(v.values()) for n,v in q.items() if p.cells[n].region=='core')
            bites.append(dict(case=name,bite=i,food=sum(b['food_mg'].values()),core=fill,
                salt=b['food_mg']['salt'],fat=b['food_mg']['fat'],saliva=b['samples'][-1]['saliva_mg'],
                oral_sugar=b['samples'][-1]['maltose_mg'],bolus=sum(b['bolus_mg'].values())))
        a,w,b,c=map(sum,zip(*changes.values()))
        rows.append(dict(case=name,**opt,opening=p.opening,food=s.mass(),water=s.amount('water'),vapor=out['vapor'].mass(),
            oil=500000-out['oil'].mass(),leak=out['leak'].mass(),sauce_C=round(p.cells[p.cavity].temp,2),
            beef_C=round(p.cells['p1/0'].temp,2),face_C=round(p.cells[p.face].temp,2),
            maltose=a+w,bound=b,malt_bound=round(sum(x.reacted for x in p.cells.values()),5)))
    half=eat(runs[0][0],limit=4)
    rest=Parcel.load(half['remainder'].save())
    warm,loss,_,_=fry([(rest,160,45,60,.008,0,.25)])[0]
    finish=eat(warm,count=4)
    digest([half,finish])
    if finish['remainder'].stock().mass():raise ValueError('leftover')
    print('pot',pot.stock().mass(),'nodes',len(pot.cells),'half',rest.stock().mass(),'reheated',warm.stock().mass())
    reuse=[dict(full=runs[0][0].stock().mass(),first_half=runs[0][0].stock().mass()-rest.stock().mass(),
                saved=rest.stock().mass(),oil=500000-loss['oil'].mass(),vapor=loss['vapor'].mass(),
                leak=loss['leak'].mass(),second_half=warm.stock().mass(),left=finish['remainder'].stock().mass())]
    return rows,bites,layers,plans,ledger,reuse


if __name__=='__main__':
    rows,bites,layers,plans,ledger,reuse=evaluate(cook())
    for name,data in [('results',rows),('bites',bites),('cells',layers),('origins',ledger),('reuse',reuse)]:save(name+'415.csv',data)
