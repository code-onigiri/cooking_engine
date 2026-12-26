"""After-cooking transport on a detached layered serving. Temperatures in C, mass in mg."""
from collections import Counter
from copy import deepcopy
from math import cos, exp, pi, isfinite
from meal40 import portion
from oral409 import CP, eat

SHAPES={'broth':(0.,0.),'flat':(0.,0.),'pouch':(.08,.18),'roll':(.04,.35),'stuffed':(.02,.08),'hollow':(.32,.22)}


def melt(t):
    if t<=28:return 0.
    if t>=37:return 1.
    return (t-28)**2/35.1 if t<31.9 else 1-(37-t)**2/45.9


def source(k):
    if k=='aspic':return 'aspic'
    if k in ('stock409','kelp','dashi'):return 'stock'
    if k in ('soy','ketchup','miso'):return 'sauce'
    if k in ('pork','beef','mince','chicken','porkBoil','porkRoast'):return 'meat'
    return 'other'


def split(q,amount):
    if not amount:return Counter()
    taken=Counter(portion(q,amount))
    q.subtract(taken)
    return taken


class Node:
    def __init__(self,p,ingredients,pocket,shape,variation,face,stock=None,setting=22.):
        from kitchen import FOODS
        self.p=p
        self.id=p['token']
        self.mass=Counter(p['shell_mg'])+Counter(p['core_mg'])
        self.pocket=pocket
        self.setting=setting
        self.stock=stock
        self.quota={k:Counter() for k in ("water","fat","vapor")}
        self.liquid={}
        for c in ('water','fat'):
            if stock is not None:
                self.liquid[c]=stock[c]
                continue
            weights=Counter()
            for k,g in ingredients:
                weights[source(k)]+=round(float(FOODS[k][c])*10*g)
            n=self.mass[c]
            known=min(n,round(pocket['retained_mg'])) if pocket and c=='water' else 0
            if known:weights.pop('aspic',None)
            weights['other']+=max(0,n-known-sum(weights.values()))
            self.liquid[c]=split(weights,n-known)
            if known:self.liquid[c]['aspic']=known
        self.gelatin=sum(g*66.7 for k,g in ingredients if k=='aspic')
        self.imported=stock is not None and any(k.startswith('src414_') for k in stock['water'])
        if self.imported:
            self.gelatin=sum(v for k,v in stock['protein'].items() if k.startswith('src414_'))
            self.setting=21.8
        self.melt=pocket['melt'] if pocket and self.gelatin else 1.
        self.temp=[sum(sum(CP[c]*v for c,v in p[zone+'_mg'].items())*p[temp]
                       for zone,temp in [('shell','shell_C'),('core','core_mean_C')])/(1000*self.cap())]*8
        self.void,offset=SHAPES[shape]
        self.depth=[max(.15,p['mm']*(1+variation*cos(i*pi/4))) for i in range(8)]
        self.exposure=[1+offset*cos(i*pi/4) if face else 0 for i in range(8)]
        self.crisp=p['matrix']['crisp']
        # A humid hold can erase fracture contrast but not the original crust.
        self.crisp_ceiling=self.crisp
        self.carry=0.
        self.evaporated=Counter()
        self.initial=sum(self.mass.values())

    def cap(self):
        return sum(CP[c]*v for c,v in self.mass.items())*.001

    def mean(self):
        return sum(self.temp)/8

    def energy(self):
        return self.mean()*self.cap()+self.melt*self.gelatin*.012

    def update(self,dt,env,humidity):
        cap=self.cap()
        prev=self.temp
        self.temp=[t+.09*dt*(prev[i-1]+prev[(i+1)%8]-2*t) for i,t in enumerate(prev)]
        for i,t in enumerate(self.temp):
            self.temp[i]+=(env-t)*(1-exp(-dt*self.exposure[i]*.009/self.depth[i]))
        external=(self.mean()-sum(prev)/8)*cap
        t=self.mean()
        if self.gelatin:
            old=self.melt
            if t<self.setting:self.melt*=exp(-dt*(self.setting-t)/2700)
            else:self.melt=max(old,melt(t+(2.43 if self.imported else 0)))
            self.shift((old-self.melt)*self.gelatin*.012)
        if any(self.exposure):
            dry=max(1,sum(self.mass.values())-self.mass['water'])
            wet=self.mass['water']/dry
            self.carry+=dt*(1-humidity)*max(0,t-25)*self.initial*.000003*min(1,wet*4)
            n=min(int(self.carry),int(self.mass['water']*.98),int(max(0,t-20)*cap/2.26))
            self.carry-=int(self.carry)
            if n:
                self.mass['water']-=n
                if self.stock is None:self.evaporated.update(split(self.liquid['water'],n))
                else:
                    from inventory411 import apportion
                    self.evaporated.update(apportion(self.liquid['water'],n,self.quota['vapor']))
                external-=n*(2.26+.00418*self.mean())
                self.shift(-2.26*n)
            dry_heat=max(0,min(1,(t-90)/35))*(1-humidity)
            self.crisp+=(self.crisp_ceiling*dry_heat-self.crisp)*(1-exp(-dt*(.0025*min(1,wet)+.028*dry_heat+.005*humidity)))
        return external

    def shift(self,j):
        d=j/self.cap()
        self.temp=[x+d for x in self.temp]

    def mobile(self):
        water=self.liquid['water']
        fat=self.liquid['fat']
        hot=max(0,min(1,(self.mean()-12)/28))
        return {k:round(n*({'aspic':self.melt,'stock':1.,'sauce':.8,'meat':.09*self.p['core_den'],'other':.025}.get(source(k.split('@')[1]) if '@' in k else k,0)))
                for k,n in water.items()}|{'fat':round(sum(fat.values())*hot*.3)}

    def apply(self):
        p=self.p
        for c in ('water','fat'):
            if sum(self.liquid[c].values())!=self.mass[c] or min(self.liquid[c].values(),default=0)<0:
                raise ValueError('source imbalance')
            p['shell_mg'][c]=round(self.mass[c]*.3)
            p['core_mg'][c]=self.mass[c]-p['shell_mg'][c]
            p[c+'_mg']=self.mass[c]
        if self.stock is not None:
            for c in ('salt','sugar'):
                p['shell_mg'][c]=round(.3*self.mass[c])
                p['core_mg'][c]=self.mass[c]-p['shell_mg'][c]
                p[c+'_mg']=self.mass[c]
        p['mass_mg']=sum(self.mass.values())
        p['shell_C']=p['core_C']=p['core_mean_C']=self.mean()
        p['matrix']['crisp']=self.crisp
        p['mobile410']=(sum(self.mobile().values())-self.mobile()['fat'])/max(1,self.mass['water'])
        if self.stock is not None:
            p['mobile412']={o:n for o,n in self.mobile().items() if o!='fat'}
        if self.pocket:
            q=self.pocket
            if self.imported:q['liquid414']=self.melt
            q['gas_mg']=0
            q['retained_mg']=sum(self.mobile().values())-self.mobile()['fat']
            q['melt']=1.


def contact(a,b,dt,carry):
    ca,cb=a.cap(),b.cap()
    reduced=ca*cb/(ca+cb)/8
    for i in range(8):
        k=.025*(1-max(a.void,b.void))/(a.depth[i]+b.depth[i])
        q=(b.temp[i]-a.temp[i])*reduced*(1-exp(-dt*k))
        a.temp[i]+=8*q/ca
        b.temp[i]-=8*q/cb
    for c in ('water','fat'):
        x,y=a.mass[c],b.mass[c]
        da,db=sum(a.mass.values()),sum(b.mass.values())
        rate=.0012 if c=='water' else .0003
        carry[c]+=dt*rate*(x*db-y*da)/(da+db)
        n=int(carry[c])
        carry[c]-=n
        if not n:continue
        src,dst=(a,b) if n>0 else (b,a)
        free=src.mobile()
        available=src.liquid[c] if c=='fat' else Counter({k:v for k,v in free.items() if k!='fat'})
        n=min(abs(n),sum(available.values()),free['fat'] if c=='fat' else src.mass[c])
        if not n:continue
        if src.stock is not None and c=='water':
            from inventory411 import TASTE
            src.stock.markers(dst.stock,TASTE,n/src.mass[c])
        if src.stock is not None:
            from inventory411 import apportion
            moved=apportion(available,n,src.quota[c])
        else:moved=split(available,n)
        if c=='water':src.liquid[c].subtract(moved)
        dst.liquid[c].update(moved)
        delta=(src.mean()-dst.mean())*n*CP[c]/1000
        src.mass[c]-=n
        dst.mass[c]+=n
        dst.shift(delta)


    if a.stock is not None:
        from inventory411 import diffuse
        diffuse(a,b,dt,carry)


def serve(result,trial,stages,shape='pouch',variation=0.,*,graph=None,setting=22.):
    if shape not in SHAPES or not 0<=variation<=.85:raise ValueError('geometry')
    if graph is None and shape=='broth':raise ValueError('broth requires trace_batch')
    if graph is None and not result.get('surfaces'):
        raise ValueError('serve410 requires a layered dish with wrap, coat or pour')
    r=deepcopy(result)
    _,lift,bite,_=next((x for x in trial if x[0]=='dynamics409'),('',3,26,''))
    if graph is not None:
        if hasattr(graph,'prepare'):graph.prepare(r)
        else:graph.plate()
        r['_service411']=True
        r['_drink411']=shape=='broth'
        r.setdefault('links',[])
        r.setdefault('surfaces',[])
        r.setdefault('stack_order',[])
    nodes={}
    for p in r['parts']:
        t=p['token']
        if t=='main':
            if shape!='broth' or not p['mass_mg']:continue
            if p['water_mg']<.5*p['mass_mg']:raise ValueError('broth mode requires an aqueous medium')
            p['mm']=8
            p['drink411']=True
            nodes[t]=Node(p,[],None,shape,0,True,graph.nodes[t],setting)
            continue
        op,k,g,items=trial[int(t[1:].split('_')[0])]
        ingredients=items if op in ('layer','under') else [(k,g)]
        face=sum(l['active'] and t in (l['upper'],l['lower']) for l in r['links'])<2
        nodes[t]=Node(p,ingredients,r.get('pockets',{}).get(t),shape,variation,face,None if graph is None else graph.nodes[t],setting)
    interfaces=graph.interfaces if graph else [(l['lower'],l['upper']) for l in r['links'] if l['active']]
    edges=[(nodes[a],nodes[b],Counter()) for a,b in interfaces]
    initial=sum(x.energy() for x in nodes.values())
    external=0.
    def sources():
        return [sum((x.liquid[c]+(x.evaporated if c=='water' else Counter()) for x in nodes.values()),Counter())
                for c in ('water','fat')]
    start=sources()
    history=[]
    for seconds,env,humidity in [(0,20,0),*stages]:
        if not (isinstance(seconds,int) and 0<=seconds<=86400 and 0<=env<=200 and 0<=humidity<=1):
            raise ValueError('invalid holding conditions')
        for step in range(seconds):
            for a,b,c in edges:contact(a,b,1,c)
            for x in nodes.values():
                external+=x.update(1,env,humidity)
                if graph and any(x.exposure) and x.stock['clove']:
                    from inventory411 import eugenol_pa
                    factor=eugenol_pa(x.mean())/eugenol_pa(100)
                    x.stock.markers(graph.nodes['plate_vapor'],['clove'],1-exp(-.0015*factor))
        if hasattr(graph,'reconcile'):graph.reconcile()
        history.append({t:dict(C=x.mean(),low=min(x.temp),high=max(x.temp),melt=x.melt,crisp=x.crisp,
                            free=x.mobile(),water=dict(x.liquid['water']),fat=dict(x.liquid['fat']),
                            vapor=dict(x.evaporated)) for t,x in nodes.items()})
    if sources()!=start:raise ValueError('origin imbalance')
    vapor=0
    for x in nodes.values():
        x.apply()
        vapor+=sum(x.evaporated.values())
        if graph is not None:graph.nodes['plate_vapor']['water'].update(x.evaporated)
    error=sum(x.energy() for x in nodes.values())-initial-external
    if not isfinite(error) or abs(error)>.001:raise ValueError(('heat',error))
    r['meal']['food_mg']['water']-=vapor
    for s in r['surfaces']:
        if s['kind']=='wrap408':
            x=nodes[s['inner']]
            s['kPa']=max(0,(10**(4.6543-1435.264/(min(99.85,x.mean())+208.302))-.0234)*28*s['seal']*s['cover'])
            if s['broken']:s['kPa']=0
            nodes[s['outer']].p['mm']=min(nodes[s['outer']].depth)
    if graph is not None:graph.audit()
    if hasattr(graph,'start'):
        graph.start(r['parts'])
        r['_spatial']=graph
    meal=eat(r,lift,bite)
    if graph is not None:
        meal['reactions411']=graph.finish(meal)
    return dict(history=history,meal=meal,evaporated_mg=vapor,energy_error_J=error)


def sensory(plates):
    from pathlib import Path
    import subprocess
    bites=[b for p in plates for b in p['meal']['bites']]
    lines=[]
    for b in bites:
        values=[sum(b['food_mg'].values()),b['food_mg']['salt'],b['mobile_salt_mg'],b['samples'][0]['C'],
                b['liquid_mg']-b['spill_mg']['water']]
        if "load423" in b:values.extend([-b.get("hz427",1),*b["load423"]])
        lines.append(' '.join(map(str,values+[s['released_mg'] for s in b['samples']])))
    src=Path(__file__).parent/'physics'/'Sensory410.java'
    raw=subprocess.run(['java','-XX:-UsePerfData','-Xlog:all=warning:stderr',str(src)],input='\n'.join(lines)+'\n',capture_output=True,text=True,check=True)
    for b,line in zip(bites,raw.stdout.splitlines(),strict=True):
        q=dict(zip('C saliva_mg salt_pct peak_salt_pct salty aroma'.split(),map(float,line.split()),strict=True))
        end=b['samples'][-1]
        if abs(q['C']-end['C'])>1e-6 or q['saliva_mg']!=end['saliva_mg'] or abs(q['salt_pct']-end['salt_pct'])>.0001:
            raise ValueError(('Java parity',q,end))
        if not isfinite(q['salty']):q['salty']=None
        b['java']=q
