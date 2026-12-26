"""Reusable cooked parcels. The stock is the only mass owner, edges carry no mass."""
from collections import Counter,defaultdict
from copy import deepcopy
from dataclasses import dataclass,field,replace
from math import exp,isfinite
from pathlib import Path
import json,subprocess,re
from inventory411 import Stock,MASS,KEYS,Graph,java_bolus
from meal40 import portion
from kitchen import FOODS
from oral409 import process
from service410 import sensory


@dataclass
class Cell:
    stock:Stock
    mm:float
    temp:float
    den:float=0.
    gel:float=0.
    brown:float=0.
    enzyme:float=0.
    soft:float=0.
    burn:float=0.
    malt:float=0.
    reacted:float=0.
    region:str='core'
    ice:float=0.
    damage:float=0.
    wet:float=0.
    porosity:float=0.
    porous_matrix:float=0.
    expressed:float=0.
    purge_carry:float=0.

    def params(self):
        return self.mm,self.temp,self.den,self.gel,self.brown,self.enzyme,self.soft,self.burn,self.malt


def check(stock):
    for k in KEYS:
        for o,n in stock[k].items():
            if not re.fullmatch('[a-zA-Z0-9_@.-]+',o) or not isfinite(n) or n<0 or (k in MASS and type(n)!=int):
                raise ValueError('invalid inventory')


def total(stocks):
    out=Stock()
    for s in stocks:out.merge(s)
    return out


def audit(a,b,chemical=False):
    check(a);check(b)
    for o in set().union(*a.values(),*b.values()):
        if sum(a[k][o]-b[k][o] for k in MASS):raise ValueError(('origin mass',o))
        for k in KEYS:
            if k in MASS and chemical:continue
            if abs(a[k][o]-b[k][o])>1e-6:raise ValueError(('origin',o,k))


@dataclass
class Parcel:
    cells:dict=field(default_factory=dict)
    edges:list=field(default_factory=list)
    face:str=''
    cavity:str=''
    opening:float=0.

    def stock(self):
        return total(x.stock for x in self.cells.values())

    def validate(self):
        if not 0<=self.opening<=1:raise ValueError('opening')
        if not self.cells or self.face not in self.cells or self.cavity and self.cavity not in self.cells:
            raise ValueError('missing face or cavity')
        for n,c in self.cells.items():
            check(c.stock)
            if (not re.fullmatch('[a-zA-Z0-9_./-]+',n) or n in ('vapor','oil','leak') or c.stock.mass()<=0
                or not 0<=c.expressed<=1 or not 0<=c.purge_carry<1 or c.porous_matrix not in (0,1) or not 0<=c.porosity<=1 or not 0<=c.wet<=1 or not 0<=c.damage<=1 or not 0<=c.ice<=c.stock.amount('water') or not isfinite(c.reacted) or c.reacted<0 or not all(map(isfinite,c.params())) or c.mm<=0 or not -1e-8<=c.malt<=c.stock.amount("sugar")+1e-8 or not all(0<=v<=1 for v in (c.den,c.gel,c.enzyme))):
                raise ValueError(('cell',n))
        for a,b,k in self.edges:
            if a not in self.cells or b not in self.cells or a==b or not isfinite(k) or k<=0:
                raise ValueError('bad contact')

    def save(self):
        self.validate()
        return json.dumps(dict(version=1,opening=self.opening,face=self.face,cavity=self.cavity,edges=self.edges,
            cells={n:dict({key:float(v) for key,v in vars(c).items() if key not in ('stock','region') and (key not in ('ice','damage','wet','porosity','porous_matrix','expressed','purge_carry') or v)},
                region=c.region,stock={k:{o:v for o,v in sorted(c.stock[k].items()) if v} for k in KEYS})
                for n,c in self.cells.items()}),
            allow_nan=False,separators=(',',':'))

    @classmethod
    def load(cls,data):
        d=json.loads(data)
        if d.pop('version')!=1:raise ValueError('version')
        for n,row in d['cells'].items():
            stock=Stock()
            raw=row.pop('stock')
            if set(raw)!=set(KEYS):raise ValueError('component schema')
            for k,v in raw.items():stock[k].update(v)
            d['cells'][n]=Cell(stock,**row)
        p=cls(**d)
        p.validate()
        return p

    def take(self,mg):
        if type(mg)!=int:raise ValueError('integer mg')
        q=portion({n:c.stock.mass() for n,c in self.cells.items()},mg)
        before=self.stock()
        out=Parcel({},deepcopy(self.edges),self.face,self.cavity,self.opening)
        for n,c in self.cells.items():
            s=Stock()
            if q[n]:c.stock.send(s,portion({k:c.stock.amount(k) for k in MASS},q[n]))
            if q[n]:
                malt=c.malt*s.amount('sugar')/max(1,s.amount('sugar')+c.stock.amount('sugar'))
                reacted=c.reacted*s.mass()/(s.mass()+c.stock.mass())
                ice=c.ice*(s.amount('water')/max(1,s.amount('water')+c.stock.amount('water')))
                out.cells[n]=replace(c,stock=s,malt=malt,reacted=reacted,ice=ice)
                c.ice-=ice
                c.reacted-=reacted
                c.malt-=malt
        for p in [self,out]:
            p.cells={n:c for n,c in p.cells.items() if c.stock.mass()}
            p.edges=[e for e in p.edges if e[0] in p.cells and e[1] in p.cells]
            if p.face not in p.cells:p.face=next(reversed(p.cells),'')
            if p.cavity not in p.cells:p.cavity=''
        audit(before,total([self.stock(),out.stock()]))
        return out

    def cut(self,opening):
        if not self.cavity or not 0<=opening<=1:raise ValueError('opening')
        self.opening=max(self.opening,opening)

    def press(self,force):
        from oral409 import shear
        if not self.cavity or not isfinite(force) or force<0:raise ValueError('load')
        wall=[c for c in self.cells.values() if c.region!='core']
        limit=sum(shear(c.mm,c.gel,0) for c in wall)
        if not limit:raise ValueError('no shell')
        self.cut(min(1,max(0,force/limit-1)))

    def cool(self,seconds,ambient=5):
        if not 0<=seconds<=86400 or not -5<=ambient<=50:raise ValueError('cooling')
        for c in self.cells.values():
            c.temp=ambient+(c.temp-ambient)*exp(-seconds/(480 if c.region=='core' else 180))

    def surround(self,role,stock,depth,count,temp=25,enzyme=0,gel=0,area=.014):
        names=[f'{role}/{i}' for i in range(count)]
        if set(names)&set(self.cells) or not names or stock.mass()<count:raise ValueError('layer')
        left=deepcopy(stock)
        for i,n in enumerate(names):
            s=Stock()
            left.send(s,portion({k:left.amount(k) for k in MASS},left.mass()//(count-i)))
            c=Cell(s,depth/count,temp,gel=gel,enzyme=enzyme,region=role)
            if self.face:
                prev=self.cells[self.face]
                self.edges.append([self.face,n,.20*area*2000/(prev.mm+c.mm)])
            self.cells[n]=c
            self.face=n

    @classmethod
    def cooked(cls,r):
        g=Graph(r)
        p=cls()
        rem={}
        for name,s in g.nodes.items():
            if name in ('steam','exhaust'):rem[name]=s;continue
            if name.endswith('/aroma') or not s.mass():continue
            t,den,gel,brown,*_=r['rx412'][name]
            soft,burn=r['structure415'][name]
            p.cells[name]=Cell(deepcopy(s),5,t,den,gel,brown,soft=soft,burn=burn)
        p.face='main/surface' if 'main/surface' in p.cells else next(reversed(p.cells))
        p.cavity=p.face if p.face.startswith('main/') else ''
        for part in r['parts']:
            t=part['token']
            keys=[n for n in p.cells if n.startswith(t+'/')]
            if not keys:continue
            keys.sort(key=lambda n:int(n.split('/')[1]) if not t=='main' else n.endswith('surface'))
            p.cells[keys[-1]].stock.merge(g.nodes[t+'/aroma'])
            if t!='main':
                for n in keys:p.cells[n].mm=max(.1,part['mm']/(2*len(keys)))
            for a,b in zip(keys,keys[1:]):
                p.edges.append([a,b,1.5])
            if keys[-1]!=p.face:p.edges.append([keys[-1],p.face,.4])
        p.validate()
        audit(g.input,total([p.stock(),*rem.values()]))
        return p,rem


def mix(items,label):
    s=Stock()
    for i,(name,mg) in enumerate(items):
        q=FOODS[name]
        if type(mg)!=int or mg<=0:raise ValueError('portion')
        amounts=portion({k:round(float(q[k])*1000) for k in MASS},mg) if mg<=100000 else None
        if amounts is None:raise ValueError('split large addition')
        for k,v in amounts.items():
            if v:s[k][f'{label}{i}@{name}']=v
    return s


def fry(plans,bench=False,stride=1,*,devices=None,stop=-1,snapshots=None,resume=None,continuation=False,pockets=None,metrics=None,clusters=None,porous=None,sorption=False,oil_mu=None):
    if oil_mu is not None and (not sorption or not 0<oil_mu<=2):raise ValueError("oil viscosity")
    if sorption and porous is None:raise ValueError("sorption requires porous mode")
    import hashlib
    if clusters is not None and (pockets is not None or metrics is None or len(clusters)!=len(plans)
            or bench):raise ValueError('cluster mode')
    if porous is not None and (metrics is None or len(porous)!=len(plans) or bench or resume or stop!=-1 or clusters or pockets):raise ValueError("porous mode")
    legacy=porous is None and clusters is None and pockets is None and not continuation and devices is None and resume is None and stop==-1
    if type(stop)!=int or stop < -1 or stop>=0 and snapshots is None:raise ValueError('snapshot target')
    if pockets is not None and (metrics is None or len(pockets)!=len(plans) or (any(len(item)==2 for item in pockets) and (stop!=-1 or resume or bench))):raise ValueError("phase mode")
    tags=[]
    lines=[]
    if devices is None:devices=[('fryer',False)]*len(plans)
    if len(devices)!=len(plans) or resume is not None and len(resume)!=len(plans):raise ValueError('batch length')
    for i,(p,temp,sec,rest,area,cut,dt) in enumerate(plans):
        kind,opened=devices[i]
        if kind not in ('oven','pan','pot','steam','fryer') or type(opened)!=bool:raise ValueError('device')
        if kind in ('pot','steam') and temp!=100:raise ValueError('bath temperature')
        p.validate()
        if not (100<=temp<=220 and type(sec)==type(rest)==int and 0<=sec<=1800 and 0<=rest<=3600
                and 0<area<1 and 0<=cut<=1 and dt in (.05,.1,.2,.25,.5,1)):
            raise ValueError('invalid fry parameters')
        name='bath@oil'
        while name in p.stock()['fat']:name='next_'+name
        first=len(lines)
        lines.append(f'batch {temp} {sec} {rest} {area} {max(cut,p.opening)} {name}'+('' if legacy else f' {kind} {opened}'+(' True' if continuation else '')))
        if pockets is not None:
            if not p.cavity or "headspace" in p.cells:raise ValueError("phase cavity")
            ml,k,*extra=pockets[i]
            if not (0<ml<=10000 and 0<k<=10000):raise ValueError("pocket")
            if extra:
                if len(extra)>2 or not 0<=extra[0]<=1 or opened or p.opening or cut:raise ValueError("sealed pocket")
                lines.append(f"precise {ml} {k} {extra[0]}")
                if len(extra)==2:
                    if not 0<=extra[1]<=10:raise ValueError("shear")
                    lines.append(f"couple {extra[1]}")
            else:lines.append(f"phase {ml} {k}")
        for n,c in p.cells.items():
            if c.ice and (pockets is not None or clusters is not None or cut or p.opening):
                raise ValueError('ice requires intact non-pocket heating')
            lines.append(' '.join(map(str,['cell',n,*c.params(),*([c.ice] if c.ice else [])])))
            for o in sorted(set().union(*c.stock.values())):
                lines.append(' '.join(map(str,['source',o,*[c.stock[k][o] for k in KEYS]])))
        for e in p.edges:lines.append(' '.join(map(str,['edge',*e])))
        if clusters is not None:
            if opened or cut or p.opening or p.cavity or any(n.startswith('void/') for n in p.cells):
                raise ValueError('closed sites only')
            if not 1<=len(clusters[i])<=32:raise ValueError('site count')
            for n,(ml,k,limit) in clusters[i].items():
                if n not in p.cells or not (0<ml<=1000 and 0<k<=10000 and 0<limit<=10000):
                    raise ValueError('site')
                lines.append(f'void {n} {ml} {k} {limit}')
        if porous is not None:
            first,gap,radius,connected,diff=porous[i]
            if not (type(first)==type(gap)==int and 0<=first<=sec and 0<=gap<=1800 and 0<radius<=1000 and 0<=connected<=1 and 0<diff<=1e-6) or any(c.ice for c in p.cells.values()):raise ValueError("porous schedule")
            lines.append(f"pores {first} {gap} {radius} {connected} {diff} {p.cells[p.face].porosity} {sorption} {oil_mu or 0}")
        solve=f'solve {p.face} {p.cavity or "-"} {dt}'
        if not legacy:
            if stop>=round((sec+rest)/dt):raise ValueError('snapshot beyond end')
            tag=hashlib.sha256(('\n'.join(lines[first:]+[solve])+p.save()).encode()).hexdigest()
            tags.append(tag)
            solve+=f' {stop}'
            if resume is not None:
                import base64
                saved,payload=resume[i].split('.',1)
                if saved!=tag:raise ValueError('snapshot belongs to another plan')
                base64.b64decode(payload,validate=True)
                solve+=' '+payload
        lines.append(solve)
    if not lines:return []
    if bench:
        if stride not in (1,2,4,5,10) or len(plans)%stride:raise ValueError('invalid scheduling')
        lines=[x.replace('solve ','queue ') for x in lines]+[f'bench {stride}']
    output=subprocess.check_output(['sh',str(Path(__file__).parent/'physics/forge24.sh'),'--fry415'],
            input='\n'.join(lines)+'\n',text=True)
    if bench:return output.split()[1:]
    results=[]
    for line in output.splitlines():
        if line.startswith("phase "):
            metrics.append(list(map(float,line.split()[1:])))
            if porous is not None and devices[len(results)-1][0]=='fryer':
                p.cells[p.face].porosity=metrics[-1][1]
        elif line.startswith('snapshot '):
            snapshots.append(tags[len(results)]+'.'+line.split()[1])
        elif line.startswith('elapsed '):
            p=deepcopy(plans[len(results)][0])
            stocks=defaultdict(Stock)
            changes={}
            results.append((p,stocks,changes,int(line.split()[1])))
        elif line.startswith('cell '):
            _,n,t,d,g,b,s,burn,used,water,bound,cond,enz,reacted,malt,*ice=line.split()
            if n in p.cells:
                c=p.cells[n]
                c.stock=stocks[n]
                c.temp,c.den,c.gel,c.brown,c.soft,c.burn,c.enzyme=map(float,[t,d,g,b,s,burn,enz])
                c.reacted+=float(reacted)
                c.ice=float(ice[0]) if ice else 0.
                c.malt=float(malt)
                changes[n]=tuple(map(int,[used,water,bound,cond]))
        elif line.startswith('#stock411,'):
            _,n,o,*v=line.split(',')
            stocks[n].ingest({o:list(map(int,v[:7]))+list(map(float,v[7:]))})
        else:raise ValueError(line)
    for plans_index,((p,stocks,changes,ns),(start,temp,sec,rest,area,cut,dt)) in enumerate(zip(results,plans,strict=True)):
        p.validate()
        if set(changes)!=set(p.cells):raise ValueError('missing node')
        for n,c in p.cells.items():
            if c.wet:c.wet*=min(1,c.stock.amount('water')/max(1,start.cells[n].stock.amount('water')))
            stocks.pop(n)
        p.opening=max(start.opening,cut)
        before=start.stock()
        name='bath@oil'
        while name in before['fat']:name='next_'+name
        if devices[plans_index][0]=='fryer':before['fat'][name]+=500000
        end=total([p.stock(),*stocks.values()])
        audit(before,end,True)
        a,w,b,c=map(sum,zip(*changes.values()))
        if [end.amount(k)-before.amount(k) for k in MASS]!=[c-w,0,0,-a,a+w-b,0,b-c]:
            raise ValueError('reaction ledger')
    return results


class MealGraph(Graph):
    def __init__(self,p):
        self.nodes=defaultdict(Stock,{n:deepcopy(c.stock) for n,c in p.cells.items()})
        self.input=p.stock()
        self.edges=deepcopy(p.edges)


def eat(p,count=8,limit=None,*,slices=None,mechanics=False,fracture_path=()):
    """Cut across a tapered parcel. Each bite consumes its own actual cell stocks."""
    if not 1<=count<=100 or limit is not None and not 1<=limit<=count:raise ValueError('bite count')
    graph=MealGraph(p)
    graph.partial415=limit is not None and limit<count
    cells=p.cells
    # End slices contain less filling than the middle. No assumption about its ingredients.
    parts={}
    for n,c in cells.items():
        s=c.stock
        dry=1-s.amount('water')/s.mass()
        parts[n]=dict(shell_C=c.temp,core_C=c.temp,shell_gel=c.gel,brown=c.brown,
            matrix={'crisp':(1-c.wet)*max(0,min(1,(dry-.65)*3)) if c.region!='core' else 0},mm=c.mm,
            mobile410=.35/(1+10*c.gel*s.amount('starch')/s.mass()) if c.region=='core' else .02)
        if c.porosity:
            from texture423 import fracture
            parts[n]['matrix']['crisp']=fracture(c)['crisp']
        if c.region=='film':
            parts[n]['matrix']['crisp']=0
            parts[n]['mobile410']=.95
        elif c.wet:
            parts[n]['mobile410']+=c.wet*(.5-parts[n]['mobile410'])
    if mechanics:
        from texture423 import response
        for n,c in cells.items():parts[n]["force423"]=response(c).force
    if fracture_path:
        if not mechanics or len(set(fracture_path))!=len(fracture_path):raise ValueError("bite path")
        for i,n in enumerate(fracture_path):
            from texture423 import fracture
            f=fracture(cells[n])
            parts[n]["path427"]=(i,.5*f["force"]*(.4-.36*f["brittle"])*cells[n].mm*(1-cells[n].damage))
    weights={i:round(1000*(1-((2*i+1)/count-1)**2)) for i in range(count)}
    alloc={}
    for n,c in cells.items():
        share=weights if c.region=='core' else {i:1000 for i in weights}
        # Transpose portion() by scaling the target weights above the mg count.
        alloc[n]=portion({i:w*c.stock.mass() for i,w in share.items()},c.stock.mass())
    if slices is not None:
        if set(slices)!=set(cells):raise ValueError('missing slice')
        for n,v in slices.items():
            if len(v)!=count or any(type(m)!=int or m<0 for m in v) or sum(v)!=cells[n].stock.mass():
                raise ValueError('slice inventory')
        alloc=slices
    left={n:Counter({k:c.stock.amount(k) for k in MASS}) for n,c in cells.items()}
    meal=dict(detached411=[],bites=[])
    for i in range(limit or count):
        q={}
        for n,v in left.items():
            if alloc[n][i]:
                q[n]=portion(v,alloc[n][i])
                v.subtract(q[n])
        if not q:continue
        b=process(parts,q,parts[p.face],None,None,None,3,26,0)
        b.update(portions411=q,inner411=None)
        meal['bites'].append(b)
    # Remaining parcel nodes are legitimate inventory after a partial meal.
    meal['reactions411']=graph.finish(meal)
    rem=deepcopy(p)
    if graph.partial415 and rem.cavity:rem.cut(1)
    for n,c in rem.cells.items():
        c.ice*=graph.nodes[n].amount('water')/max(1,c.stock.amount('water'))
        c.reacted*=graph.nodes[n].mass()/c.stock.mass()
        c.malt*=graph.nodes[n].amount('sugar')/max(1,c.stock.amount('sugar'))
        c.stock=graph.nodes[n]
    rem.cells={n:c for n,c in rem.cells.items() if c.stock.mass()}
    rem.edges=[e for e in rem.edges if e[0] in rem.cells and e[1] in rem.cells]
    if rem.face not in rem.cells:rem.face=next(reversed(rem.cells),'')
    if rem.cavity not in rem.cells:rem.cavity=''
    return dict(graph=graph,meal=meal,remainder=rem)


def digest(plates):
    sensory(plates)
    java_bolus(plates)
    for p in plates:
        bolus=Stock()
        raw=deepcopy(p['graph'].input)
        for b in p['meal']['bites']:
            raw['water']['saliva']+=b['samples'][-1]['saliva_mg']
            for o,row in b['bolus_origins'].items():
                for k in MASS:bolus[k][o]+=row[k]
        rest=p['remainder'].stock()
        for n,stock in p['graph'].nodes.items():
            if n.startswith('bite/'):
                for k in KEYS[7:]:bolus[k].update(stock[k])
        audit(raw,total([rest,bolus]),True)
