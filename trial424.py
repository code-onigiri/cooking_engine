"""Compare uptake, drained films, substrate texture and oral processing."""
from math import log,exp
from parcel415 import Parcel,Cell,mix,eat,digest,fry
from soak424 import FLAKE,PLAIN,FROST,Porous,Liquid,soak,reference_liquid,response
from validate35 import save

def base(food,mg=20000,n=4):
    p=Parcel()
    p.surround('matrix',mix([(food,mg)],'dry'),8,n,gel=.85)
    return p


def sauce(items,t=20):
    return Cell(mix(items,'bath'),1,t)


def honey(t):
    if not 20<=t<=40:raise ValueError('range')
    t0,mu0,mu1,r0,r1=(20,14.095,3.8726,1419.8,1413.4) if t<=30 else (30,3.8726,1.3467,1413.4,1406.9)
    f=(t-t0)/10
    return Liquid(exp(log(mu0)+f*log(mu1/mu0)),0,r0+f*(r1-r0))


def cases():
    bread=Porous(.52,600,1.8,35)
    dense=Porous(.52,2400,.55,110)
    broth=sauce([('jp17019',60000),('jp17007',5000)],65)
    for name,food,liquid,mat,flow in [
        ('soup toast','jp01174',broth,bread,Liquid(.001)),
        ('french toast','jp01026',sauce([('milk',45000),('egg',25000)]),bread,Liquid(.012)),
        ('cutlet crust','jp01079',broth,FLAKE,Liquid(.001)),
        ('ramen','jp01048',broth,dense,Liquid(.001)),
        ('dumpling skin','jp01074',broth,dense,Liquid(.001)),
        ('demi patty','jp18050',sauce([('jp17105',60000)],60),dense,Liquid(.6,5)),
        ('fondue bread','jp01026',sauce([('jp13056',40000),('milk',20000)],60),bread,Liquid(2,8)),
        ('chocolate cake','jp01174',sauce([('jp15186',40000),('cream',15000)],42),bread,Liquid(1,4)),
        ('cereal milk','jp01137',sauce([('jp13005',80000)]),FLAKE,Liquid(.002))]:
        for t in (0,5,30,120,300):
            yield name,t,base(food),liquid,mat,flow,5
    for t in (20,30,40):
        yield 'honey'+str(t),30,base('jp01174'),sauce([('jp03022',60000)],t),bread,honey(t),10
    for name,food in [('water','water'),('soy','jp17007'),('ketchup','jp17036')]:
        s=sauce([(food,60000)])
        for d in (1,10,60):
            yield name+str(d),30,base('jp01174'),s,bread,reference_liquid(s) if name=='ketchup' else Liquid(.001 if name=='water' else .002),d
    for mu in (.001,.01,.1,1.):
        yield "viscosity"+str(mu),30,base("jp01174"),sauce([("water",60000)]),bread,Liquid(mu),10
    # Matched mass: no draining, supply limited to exactly 5g.
    for name,w in [('surface',0),('penetrated',1)]:
        yield name,300,base('jp01174'),sauce([('water',5000)]),bread,Liquid(.001,wetting=w),0


def experiment():
    rows=[];plates=[];plans=[]
    for name,t,basefood,s,mat,liquid,drain in cases():
        p,unused,dripped,m=soak(basefood,s,mat,liquid,t,drain)
        p=Parcel.load(p.save())
        plate=eat(p,mechanics=True)
        plates.append(plate)
        b=plate['meal']['bites'][3]
        cells=[p.cells[n] for n in basefood.cells]
        force=sum(response(c).force for c in cells)/len(cells)
        dry=sum(response(c).force for c in basefood.cells.values())/len(cells)
        rows.append(dict(case=name,seconds=t,drain=drain,**m,food_mg=p.stock().mass(),
            matrix_force=force,force_ratio=force/dry,wet_outer=cells[-1].wet,wet_inner=cells[0].wet,
            bite_N=b['threshold_N'],released_mg=b['samples'][min(5,len(b['samples'])-1)]['released_mg'],chew_s=b['samples'][-1]['sec'],salt_mg=b['food_mg']['salt']))
        if name=='french toast':plans.append((p,160,90,0,.008,0,.1))
    digest(plates)
    save('results424.csv',rows)
    reheated=[]
    for row,(p,out,*_) in zip([r for r in rows if r['case']=='french toast'],fry(plans,devices=[('pan',False)]*len(plans)),strict=True):
        reheated.append(dict(seconds=row['seconds'],food_mg=p.stock().mass(),evaporated=out['vapor'].mass(),
            face_C=p.cells[p.face].temp,core_C=p.cells['matrix/0'].temp,wet=p.cells['matrix/3'].wet))
    save('reheat424.csv',reheated)


def reference():
    rows=[]
    for name,mat in [('CF',FLAKE),('Ch1',PLAIN),('Ch2',FROST)]:
        for t in [30,60,90,180,300]:
            f=mat.uptake(t)
            rows.append(dict(sample=name,seconds=t,water_gain_g_per_g_dry=mat.capacity_ratio*f,
                loss_progress=t/(mat.half_loss+t),from_uptake=mat.change(f),cf_transfer=FLAKE.change(f)))
    save('reference424.csv',rows)


if __name__=='__main__':
    reference()
    experiment()
