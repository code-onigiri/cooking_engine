from copy import deepcopy
from parcel415 import Parcel,mix,eat,digest,fry,Cell,audit,total
from texture423 import load,fracture
from trial424 import sauce
from network426 import contact
from coupled427 import Contact
from shape422 import capacity
from validate35 import save

PATH=['coat/'+str(i) for i in reversed(range(6))]


def prepare():
    p=Parcel()
    p.surround('core',mix([('pork',45000),('salt',250)],'loin'),12,4,temp=12)
    p=load(p,'press',10)
    for e in p.edges:
        c=p.cells[e[0]]
        e[2]=.145*capacity(c)/c.mm**2
    p.surround('coat',mix([('flour',2200),('egg',6800),('jp01079',8000)],'crust'),3,6)
    return p


def cut(p):
    for n in PATH:
        c=p.cells[n]
        c.damage+=.18*(1-c.damage)
    p.opening=.25


def simulate(base,film,case,wait,dt=.25):
    p=deepcopy(base)
    if case=="separate":p.cool(52,22)
    if case=='early':cut(p)
    p.surround('sauce',mix([('jp17019',29000),('jp17007',4500),('sugar',1500)],'sauce'),3,1,temp=95)
    joint=p.edges[-1]
    if case=='separate':p.edges.pop()
    if case=='early':
        for n in PATH[1:]+['core/3']:
            p.edges.append(['sauce/0',n,.32])
    hot=Contact(p,exposed='sauce/0',paths=PATH,film_mg=film)
    hot.advance(12,140,dt)
    early_mass=sum(p.cells[n].stock["water"]["sauce0@jp17019"] for n in PATH)
    p.surround('egg',mix([('egg',35000)],'topping'),3,1,temp=22)
    p.edges[-1][2]=6.
    finish=Contact(p,exposed='sauce/0',setting=['egg/0'],paths=PATH,film_mg=film)
    finish.advance(40,300,dt)
    if case in ('late','separate'):
        cut(p)
        if case=='separate':p.edges.append(joint)
        for n in PATH[1:]+['core/3']:
            p.edges.append(['sauce/0',n,.32])
    p.surround('rice',mix([('rice',70000),('rice',70000)],'bowl'),15,1,temp=72,gel=1.)
    p.edges[-1]=['rice/0','coat/0',.7]
    p.edges.append(['rice/0','sauce/0',.5])
    p.face='egg/0'
    hold=Contact(p,exposed=p.face,setting=['egg/0'],paths=PATH,film_mg=film)
    hold.advance(wait,0,dt)
    steam=total([hot.steam,finish.steam,hold.steam])
    q=Parcel.load(p.save())
    plate=eat(q,mechanics=True,fracture_path=PATH)
    trace=plate['meal']['bites'][3]['samples']
    row=dict(case=case,wait_s=wait,dt=dt,served_mg=q.stock().mass(),steam_mg=steam.mass(),
             broth_12s_mg=early_mass,egg_C=q.cells['egg/0'].temp,egg_set=q.cells['egg/0'].den,
             center_C=q.cells['core/0'].temp,
             broth_inside_mg=sum(c.stock['water']['sauce0@jp17019'] for n,c in q.cells.items() if n in PATH),
             **{'layer'+str(i):fracture(q.cells[n])['crisp'] for i,n in enumerate(PATH)},
             rupture_s=next((r['sec'] for r in trace if r['broken427']==6),-1),
             released_1s=trace[10]['released_mg'])
    return plate,row,trace,steam


if __name__=='__main__':
    raw=prepare()
    m=[]
    p,out,*_=fry([(raw,175,240,10,.009,0,.05)],metrics=m,porous=[(240,0,60,.65,2.1e-9)])[0]
    film=m[0][4]
    base=contact(raw,p,sauce([('water',1)]),PATH,0,film_mg=film)[0]
    rows=[];plates=[];traces=[]
    for case in ('early','late','whole','separate'):
        for wait in (0,60,300):
            for dt in (.25,.125) if wait==60 else (.25,):
                plate,row,trace,steam=simulate(base,film,case,wait,dt)
                before=raw.stock()
                before['fat']['bath@oil']+=500000
                before=total([before,mix([('jp17019',29000),('jp17007',4500),('sugar',1500)],'sauce'),
                              mix([('egg',35000)],'topping'),mix([('rice',70000),('rice',70000)],'bowl')])
                audit(before,total([*out.values(),plate['graph'].input,steam]),True)
                rows.append(row)
                plates.append(plate)
                traces.extend(dict(case=case,wait=wait,dt=dt,**r) for r in trace[:31])
    digest(plates)
    save('results427.csv',rows)
    save('chew427.csv',traces)
