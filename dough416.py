"""Effective gas yield, voxel occupancy and persistent cut cursor."""
from pathlib import Path
import json,subprocess
from math import exp,isfinite
from collections import deque
from parcel415 import Parcel,mix,audit,total,eat
from inventory411 import Stock
from meal40 import portion


def proof(hours,yeast=300):
    if not isfinite(hours) or hours<0 or type(yeast)!=int or yeast<0:raise ValueError('proof')
    recipe=[('flour',33000),('water',17500),('butter',2700),('salt',500),('sugar',2300)]
    if yeast:recipe.append(('jp17083',yeast))
    raw=mix(recipe,'d')
    s=mix(recipe,'d')
    gas=Stock()
    # Normalized sigmoidal expansion. The yield and retention are scenario estimates.
    def curve(t):return 1/(1+exp((15-t)/4.4))
    x=(curve(hours*yeast/300)-curve(0))/(1-curve(0))
    used=min(s.amount('sugar'),round(540*x))
    if used:
        for o,m in portion(s['sugar'],used).items():
            co2=round(m*88/180)
            s['sugar'][o]-=m
            s['other'][o]+=m-co2
            gas['other'][o]+=co2
    audit(raw,total([s,gas]),True)
    volume=1+2*gas.mass()/264
    return raw,s,gas,dict(hours=hours,game_s=round(hours*5),sugar_mg=used,gas_mg=gas.mass(),
        ethanol_eq_mg=used-gas.mass(),volume=round(volume,5),void=round(1-1/volume,6))


def grid(opened,shift=0,notch=0,void=0):
    """32³ normalized disc or ellipsoid. Flood a notch through connected weak sites."""
    if abs(shift)>.25 or not 0<=notch<=1 or not 0<=void<1:raise ValueError('geometry')
    vox={}
    for i in range(32):
        x=(i-15.5)/16
        for j in range(32):
            y=(j-15.5)/16
            for k in range(32):
                z=(k-15.5)/16
                if x*x+y*y+(0 if opened else z*z)>1:continue
                r=(x-shift)**2+y*y
                core=(z>0 and r<.7**2) if opened else r+z*z<.65**2
                if opened and z>0 and not core:continue
                vox[i,j,k]=int(core)
    todo=deque(v for v in vox if v[0]<16*notch and abs(v[1]-16)<=1 and abs(v[2]-15)<=1)
    damaged=set(todo)
    breached=False
    while todo:
        i,j,k=todo.popleft()
        if vox[i,j,k]:
            breached=True
            continue
        for v in ((i+1,j,k),(i,j-1,k),(i,j+1,k),(i,j,k-1),(i,j,k+1)):
            if v not in vox or v in damaged:continue
            if v[0]>=16*notch+void*3 or abs(v[1]-16)+abs(v[2]-15)>2:continue
            damaged.add(v)
            todo.append(v)
    hist=[[0]*8 for _ in range(2)]
    for (i,j,k),role in vox.items():hist[role][i//4]+=1
    return hist,min(1,len(damaged)/140) if breached and not opened else 0


def allocate(jobs):
    lines=[]
    for p,hist in jobs:
        for c in p.cells.values():
            w=hist[int(c.region=='core')]
            lines.append(' '.join(map(str,[c.stock.mass(),len(w),*w])))
    result=subprocess.check_output(['sh',str(Path(__file__).parent/'physics/forge24.sh'),'--slice416'],
        input='\n'.join(lines)+'\n',text=True)
    it=iter(result.splitlines())
    return [{n:json.loads(next(it)) for n in p.cells} for p,hist in jobs]


def serve(p,slices,count):
    size=len(slices[p.face])
    plate=eat(p,size,count,slices=slices)
    if count==size:return plate,None
    rest=plate['remainder']
    return plate,json.dumps([rest.save(),{n:slices[n][count:] for n in rest.cells}])


def reload_meal(data):
    raw,slices=json.loads(data)
    return Parcel.load(raw),slices
