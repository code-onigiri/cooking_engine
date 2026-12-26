"""Compose parcels without flattening their cells. The returned Kitchen owns every sink."""
from copy import deepcopy
from dataclasses import dataclass,field
import json
from parcel415 import Parcel,Stock,total,audit,fry,KEYS,check


def join(a,b,h):
    if not 0<h<=50 or a is b:raise ValueError('contact')
    if len(a.cells)+len(b.cells)>256:raise ValueError('cell limit')
    # A Parcel has one active aperture. Do not silently drop a second one.
    if a.cavity and b.cavity:raise ValueError('two cavities')
    a.validate();b.validate()
    p=deepcopy(a)
    ids={name:f'piece{len(p.cells)}_{i}' for i,name in enumerate(b.cells)}
    while set(ids.values())&p.cells.keys():ids={k:'x'+v for k,v in ids.items()}
    p.cells.update({ids[n]:deepcopy(c) for n,c in b.cells.items()})
    p.edges.extend([ids[u],ids[v],k] for u,v,k in b.edges)
    p.edges.append([p.face,ids[b.face],h])
    p.face=ids[b.face]
    if b.cavity:p.cavity=ids[b.cavity]
    p.opening=max(a.opening,b.opening)
    p.validate()
    audit(total([a.stock(),b.stock()]),p.stock())
    return p


@dataclass
class Kitchen:
    parts:dict
    inputs:Stock
    sinks:dict=field(default_factory=dict)
    stages:int=0

    @classmethod
    def start(cls,**parts):
        if len({id(p) for p in parts.values()})!=len(parts):raise ValueError('duplicate')
        return cls(deepcopy(parts),total(p.stock() for p in parts.values()))

    def verify(self):
        for p in self.parts.values():p.validate()
        for s in self.sinks.values():check(s)
        audit(self.inputs,total([*(p.stock() for p in self.parts.values()),*self.sinks.values()]),True)

    def split(self,key,new,mg):
        p=self.parts[key]
        if new in self.parts or not 0<mg<p.stock().mass():raise ValueError('split')
        if p.cavity:raise ValueError('open before splitting')
        self.parts[new]=p.take(mg)
        self.verify()

    def combine(self,key,other,h=.7):
        p=join(self.parts[key],self.parts[other],h)
        del self.parts[other]
        self.parts[key]=p
        self.verify()

    def save(self):
        self.verify()
        return json.dumps([421,{n:p.save() for n,p in self.parts.items()},self.inputs,self.sinks,self.stages],
                          allow_nan=False,separators=(',',':'))

    @classmethod
    def load(cls,raw):
        version,parts,initial,sinks,stages=json.loads(raw)
        if version!=421:raise ValueError('version')
        def stock(values):
            if set(values)!=set(KEYS):raise ValueError('stock')
            s=Stock()
            for k,v in values.items():s[k].update(v)
            return s
        w=cls({n:Parcel.load(p) for n,p in parts.items()},stock(initial),{n:stock(s) for n,s in sinks.items()},stages)
        w.verify()
        return w


def heat(tasks):
    """Batch independent kitchens. All transfers are audited by fry and again by origin."""
    if len({id(t[0]) for t in tasks})!=len(tasks):raise ValueError('duplicate kitchen')
    plans=[];modes=[]
    for w,key,device,t,sec in tasks:
        p=w.parts[key]
        plans.append((p,t,sec,0,.009,0,.25))
        modes.append((device,False))
    runs=fry(plans,devices=modes)
    for (w,key,device,t,sec),(result,out,_,_) in zip(tasks,runs,strict=True):
        before=w.parts[key]
        if device=='fryer':
            label='bath@oil'
            while label in before.stock()['fat']:label='next_'+label
            w.inputs['fat'][label]+=500000
        if any(c.reacted<before.cells[n].reacted for n,c in result.cells.items()):raise ValueError('history')
        w.parts[key]=result
        for n,s in out.items():w.sinks[f'{w.stages}/{n}']=s
        w.stages+=1
        w.verify()
