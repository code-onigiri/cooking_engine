"""Component-resolved extraction, cooling and portioning of a reusable cooking liquid."""
from collections import Counter
from dataclasses import dataclass
from math import exp,isfinite
from pathlib import Path
from subprocess import check_output
import re
from inventory411 import Stock,MASS
from meal40 import portion


@dataclass(frozen=True)
class Tissue:
    water:int
    fat:int
    muscle:int
    collagen:int
    wall:int
    other:int
    mm:float=10

    def vector(self):
        q=[self.water,self.fat,self.muscle,self.collagen,self.wall,self.other]
        if not all(type(x)==int and 0<=x<=10**8 for x in q) or not 1<=self.mm<=100:
            raise ValueError('invalid wet mass or thickness')
        return q


def put(stock,key,values):
    for k,v in zip(MASS,values,strict=True):
        if v:stock[k][key]+=v


def vector(s,key):
    return [s[k][key] for k in MASS]


def tag(name):
    if not re.fullmatch('[a-zA-Z0-9_]+',name):raise ValueError('source name')
    return 'src414_'+name+'@aspic'


@dataclass
class Broth:
    stock:Stock
    temp:float
    liquid:float=1.

    def cool(self,seconds,env=5):
        if not (0<=env<=self.temp and 0<=seconds<=86400 and int(seconds)==seconds):
            raise ValueError('cooling conditions')
        # Fixed-size bowl, effective cooling and setting rates are provisional.
        strength=min(1,self.stock.amount('protein')/(.0667*max(1,self.stock.mass())))
        for _ in range(int(seconds)):
            self.temp=env+(self.temp-env)*exp(-1/420)
            if self.temp<21.8:
                self.liquid=min(self.liquid,1-strength+max(0,self.liquid-1+strength)*exp(-(21.8-self.temp)/2700))
        return self

    def take(self,mg):
        if type(mg)!=int:raise ValueError('integer mg required')
        stock=Stock()
        self.stock.send(stock,portion({k:self.stock.amount(k) for k in MASS},mg))
        return Broth(stock,self.temp,self.liquid)

    def commands(self,target,mm,grams):
        if round(grams*1000)!=self.stock.mass() or not (0<=self.liquid<=1 and 0<=self.temp<=100):
            raise ValueError('invalid broth portion')
        for key in sorted(set().union(*(self.stock[k] for k in MASS))):
            q=vector(self.stock,key)
            if not sum(q):continue
            if not re.fullmatch('src414_[a-zA-Z0-9_]+@aspic',key) or any(type(v)!=int or v<0 for v in q):
                raise ValueError('invalid origin row')
            yield ' '.join(map(str,['carry414',target,key.split('@')[0],mm,self.temp,self.liquid,*q]))


def extract(plans,dt=5):
    """Plans contain (source -> Tissue, bath water mg, bath C, seconds)."""
    if not .1<=dt<=60:raise ValueError('step')
    results=[]
    lines=[]
    pending=[]
    for pieces,water,temp,seconds in plans:
        if not (type(water)==int and water>0 and 0<temp<=100 and 0<seconds<=172800):
            raise ValueError('bath')
        b=Broth(Stock(),temp)
        raw,solid=Stock(),Stock()
        for s in (raw,b.stock):s['water'][tag('bath')]=water
        states={}
        results.append((raw,solid,b,states))
        for name,p in pieces.items():
            if name=='bath':raise ValueError('reserved')
            origin=tag(name)
            q=p.vector()
            put(raw,origin,[p.water,p.fat,p.muscle+p.collagen,0,0,0,p.wall+p.other])
            lines.append(' '.join(map(str,[len(pending),temp,seconds,dt,p.mm,*q])))
            pending.append((origin,results[-1]))
    if not lines:return results
    src=Path(__file__).parent/'physics'/'forge24.sh'
    output=check_output(['sh',str(src),'--extract414'],input='\n'.join(lines)+'\n',text=True)
    for i,(line,(o,(raw,solid,b,states))) in enumerate(zip(output.splitlines(),pending,strict=True)):
        index,w,f,g,p,melt,render,soft,t=line.split()
        if int(index)!=i or not isfinite(float(t)):raise ValueError('extraction sequence')
        moved=[int(w),int(f),int(g),0,0,0,int(p)]
        remain=[a-v for a,v in zip(vector(raw,o),moved)]
        if min(remain+moved)<0 or int(g)>int(melt) or int(f)>int(render) or int(p)>int(soft):
            raise ValueError('invalid extraction')
        put(solid,o,remain)
        put(b.stock,o,moved)
        states[o]=dict(soluble=int(melt),rendered=int(render),softened=int(soft),temperature=float(t))
    return results
