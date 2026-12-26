"""Mechanical processing on Parcel. No recipe identifiers in the operators."""
from copy import deepcopy
from math import isclose
from parcel415 import Parcel,Cell,total,audit,MASS
from workflow421 import join


def capacity(c):
    return sum(c.stock.amount(k)*cp for k,cp in zip(MASS,(.00418,.002,.0017,.00145,.00145,.00145,.00145)))


def state(p):
    return (sum(capacity(c)*c.temp for c in p.cells.values()),
            sum(c.reacted for c in p.cells.values()),sum(c.malt for c in p.cells.values()))


def verify(p,q):
    q.validate()
    audit(p.stock(),q.stock())
    if not all(isclose(a,b,abs_tol=1e-7,rel_tol=1e-12) for a,b in zip(state(p),state(q))):
        raise ValueError('heat or history')


def homogenize(p,mm):
    cells=list(p.cells.values())
    s=p.stock()
    energy,reacted,malt=state(p)
    def average(attr,key=None):
        weight=[c.stock.amount(key) if key else c.stock.mass() for c in cells]
        if not sum(weight):return 0.
        return sum(getattr(c,attr)*w for c,w in zip(cells,weight))/sum(weight)
    c=Cell(s,mm,energy/sum(map(capacity,cells)),den=average('den','protein'),
           gel=average('gel','starch'),soft=average('soft'),damage=average('damage'),wet=average('wet'),brown=average('brown'),
           burn=average('burn'),enzyme=average('enzyme'),malt=malt,reacted=reacted)
    return Parcel({'paste':c},[],'paste')


def shape(p,action,strength=.5):
    if any(c.ice for c in p.cells.values()):raise ValueError('thaw before processing')
    if p.cavity or not 0<strength<=1:raise ValueError('open food required')
    q=deepcopy(p)
    if action=='cut':
        piece=q.take(q.stock().mass()//2)
        q=join(q,piece,.12)
        for c in q.cells.values():c.mm*=.5
    elif action in ('mince','mash'):
        q=homogenize(p,1.8-strength)
        n=min(4 if action=='mince' else 2,p.stock().mass())
        if n>1:
            bits=[q.take(p.stock().mass()//n) for _ in range(n-1)]
            for b in bits:q=join(q,b,.18 if action=='mince' else .95)
        for c in q.cells.values():c.soft+=(1-c.soft)*strength*(.8 if action=='mash' else .4)
    elif action in ('knead','fold'):
        if action=='fold':
            b=q.take(q.stock().mass()//2)
            q=join(q,b,.5+strength)
        for edge in q.edges:edge[2]*=1+strength
        for c in q.cells.values():c.mm*=1-.25*strength
    else:raise ValueError(action)
    verify(p,q)
    return q
