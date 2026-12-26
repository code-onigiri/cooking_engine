"""Mechanical access to a liquid pocket, then per-bite sensory processing."""
from collections import Counter
import csv
from math import exp, log, sin, pi, sqrt
import cooking_engine as engine
from meal40 import portion

with (engine.ROOT/'physics/rice24.csv').open() as stream:
    curve=[float(x['maltose_mg100']) for x in csv.DictReader(stream)]
curve[3]=curve[4]=(curve[3]+curve[4])/2
CP=dict(water=4.18,fat=2,protein=1.7,starch=1.45,sugar=1.45,salt=1.45,other=1.45)


def shear(mm,gel,pressure_ratio):
    # 1 mm cooked dough sheet, blade shear. Transfer to teeth is provisional.
    return 19.64*mm*(.6+.4*gel)*(1-.5*min(1,pressure_ratio))


def process(parts,portions,skin,inner,phase,surface,lift,bite,liquid):
    meal=Counter()
    heat=cap=gel=crust=brown=area=0.
    for key,q in portions.items():
        p=parts[key]
        m=sum(q.values())
        meal.update(q)
        capacity=sum(CP[k]*n for k,n in q.items())
        cap+=capacity
        heat+=capacity*min(50,.3*p['shell_C']+.7*p['core_C'])
        gel+=q['starch']*p['shell_gel']
        crust+=m*p['matrix']['crisp']
        brown+=m*p['brown']
        area+=m*min(15,max(3,p['mm']*1.3))
    filling=portions.get(inner,{})
    stress=surface['kPa']/max(.01,phase['limit_kPa']) if phase else 0
    limit=shear(skin['mm'],skin['shell_gel'],stress)
    mechanics="force423" in skin
    if mechanics:
        limit=sum(sum(q.values())*parts[k]["force423"] for k,q in portions.items())/sum(meal.values())
    cycles=0.
    compression=min(1,lift/limit)
    opened=bool(surface and surface['broken'])
    event='unwrapped' if not phase else 'cooking' if opened else 'lift' if compression>=1 else 'intact'
    intact=surface['cover']*surface['seal'] if surface and event=='intact' else 0
    # Grip acts on one patch. An open seam drains some liquid before the bite.
    spill=Counter()
    spill['water']=round(liquid*(1-intact)*(.25+.55*compression))
    if spill['water']:
        for k in ('salt','sugar'):
            spill[k]=round(filling[k]*spill['water']/max(1,filling['water']))
        if parts[inner].get('mobile_protein414'):
            spill['protein']=round(parts[inner]['mobile_protein414']*spill['water']/max(1,liquid))
        for k,n in spill.items():
            meal[k]-=n
            heat-=n*CP[k]*min(50,.3*parts[inner]['shell_C']+.7*parts[inner]['core_C'])
            cap-=n*CP[k]
    if not phase and 'mobile410' in skin:
        # Unwrapped foods express water from the matrix during compression.
        liquid=sum(round(parts[k]['mobile410']*q['water']) for k,q in portions.items())
        filling=meal
    drink=skin.get('drink411',False)
    if drink:
        event='sip'
        liquid=meal['water']
    free=liquid-spill['water']
    mass=sum(meal.values())
    temp=heat/cap
    strength=limit*(1-.25*compression**2)
    rupture=None if event=='intact' else 0.
    open_area=1-intact
    escaped=0.
    peak=peak_time=0
    exposure=0
    rows=[]
    history=[]
    hz=1.2
    path=sorted((parts[k]["path427"],k) for k in portions if "path427" in parts[k])
    layered=bool(path)
    if path:hz=1.57  # measured natural-environment mean, see research427
    work=0.
    broken=[]
    remaining=crust
    for i in range(1201):
        t=i/10
        n=t*hz
        force=0 if drink else bite*sin(pi*(n%1))**2
        if i:cycles+=.1*hz*(min(2.,force/limit) if mechanics else 1.)
        if i:
            if path:
                # Effective stroke in mm. A layer exposes the next after rupture.
                work+=force*.1*hz*.12
                if work>=path[0][0][1] and force>0:
                    (_,cost),key=path.pop(0)
                    work-=cost
                    broken.append(key)
                    remaining=max(0,remaining-sum(portions[key].values())*parts[key]['matrix']['crisp'])
            if rupture is None and force>=strength:
                rupture=t
                event='bite'
            strength*=exp(-.1*hz*(.045+.14*force/limit))
            if rupture is not None:
                open_area=min(1,open_area+.1*(1.8+5*force/limit))
            # Aperture and compression govern emptying. No prescribed burst time.
            available=free*len(broken)/(len(broken)+len(path)) if path else free
            delta=(free-escaped) if drink else (available-escaped)*(1-exp(-.1*open_area*(1.4+8*force/limit)))
            escaped+=delta
            if delta>peak:
                peak=delta
                peak_time=t
            temp+=(37-temp)*(1-exp(-.012*(1+n/(8+n))))
            exposure+=.1*min(1,max(0,(temp-5)/25))*min(1,max(0,(65-temp)/20))
        saliva=round(t*3.31*1000/60)
        x=min(4,4*exposure/25.25)
        a=min(3,int(x))
        malt=curve[a]+(x-a)*(curve[a+1]-curve[a])
        used=min(meal['starch'],round(gel*(malt-curve[0])/36000*324/342))
        sugar=round(used*342/324)
        hydro=sugar-used
        if hydro>meal['water']+saliva:
            used=sugar=hydro=0
        fragment=1-exp(-(cycles if mechanics else n)*.12)
        accessible=escaped/free if free else open_area
        liquid_salt=(filling.get('salt',0)-spill['salt'])*free/max(1,filling.get('water',0)-spill['water'])
        salt=liquid_salt*accessible+(meal['salt']-liquid_salt)*fragment
        amount=mass+saliva
        # One relative aroma marker, gated by mechanical access.
        aroma=accessible*(free/mass)*exp(-.08*t)*(1+temp/50)
        rows.append(dict(sec=t,chews=n,food_g=mass/1000,saliva_g=saliva/1000,C=temp,
            area_mm2=area/mass*exp(-(cycles if mechanics else n)*log(9/2.2)/30.3),crisp=remaining/mass*exp(-.3*n),
            coreWater=0,protein=meal['protein']/mass,den=0,brown=brown/mass,fat=meal['fat']/mass,
            soft=fragment,gelled=gel/mass,lim=0,cit=0,hex=aroma,maltose_mg100=100000*sugar/amount,
            salt_pct=100*salt/amount,sucrose_pct=100*meal['sugar']*fragment/amount,
            addedMsg=0,citric_mg100=0,caffeine_mg100=0,euc_g100=0,
            access_water=escaped/mass,mechanically_closed=bool(phase and rupture is None)))
        history.append(dict(sec=t,force_N=round(force,3),open=round(open_area,4),
            released_mg=round(escaped,3),saliva_mg=saliva,maltose_mg=sugar,starch_used_mg=used))
        if path or broken:
            history[-1].update(broken427=len(broken),crisp427=remaining/mass)
        if drink and i>=10:break
        if n>=1 and rows[-1]['area_mm2']<=2.2 and rows[-1]['crisp']<.15 and (not phase or rupture is not None) and (saliva+escaped)/mass+.12*meal['water']/mass>=.08:
            break
    samples=[]
    for h,s in zip(history,engine.release(rows,liquid_share=1 if drink else free/mass,available_water=.12*meal['water']/mass)):
        if s['stage']=='after':
            break
        samples.append(dict(h,**{k:s[k] for k in ('C','salt_pct','salty','signal','resistance','stage')}))
    end=samples[-1]
    bolus=meal.copy()
    bolus['water']+=end['saliva_mg']+end['starch_used_mg']-end['maltose_mg']
    bolus['starch']-=end['starch_used_mg']
    bolus['sugar']+=end['maltose_mg']
    if sum(bolus.values())!=mass+end['saliva_mg'] or min(bolus.values())<0:
        raise ValueError('bolus imbalance')
    return dict(**({"hz427":hz} if layered else {}),**({"load423":(limit,bite)} if mechanics else {}),mobile_salt_mg=liquid_salt,food_mg=meal,spill_mg=spill,bolus_mg=bolus,threshold_N=limit,
                event=event,rupture_s=rupture,liquid_mg=liquid,peak_mg=peak,peak_s=peak_time,
                residual_mg=free-escaped,samples=samples)


def eat(r,lift,bite):
    parts={p['token']:p for p in r['parts']}
    food=r['meal']['food_mg']
    stock={t:{k:p['shell_mg'][k]+p['core_mg'][k] for k in food} for t,p in parts.items()}
    pan={} if r.get('_drink411') else stock.pop('main',{})
    total=Counter(pan)
    bites=[]
    below={l['upper']:l['lower'] for l in r['links'] if l['active']}
    order=r['stack_order']
    flakes=Counter()
    spatial=r.get("_spatial")
    detached=[]
    for surface in r['surfaces']:
        if surface['kind']!='coat408':
            continue
        # Local detachment on the gripped face. Detached crumbs remain on plate.
        t=surface['outer']
        bond=next((l['bond'] for l in r['links'] if l['active'] and t in (l['lower'],l['upper']) and surface['inner'] in (l['lower'],l['upper'])),None)
        if bond is None:
            continue
        patch=min(.4,max(0,lift/(5+25*bond)-1)*.2)
        loss=round(sum(stock[t].values())*patch)
        if loss:
            removed=spatial.draw(t,loss,True) if spatial else portion(stock[t],loss)
            detached.append((t,removed))
            flakes.update(removed)
            for k,n in removed.items():
                stock[t][k]-=n
    total.update(flakes)
    for top in reversed(order+[t for t in stock if t not in order]):
        if top in below.values():
            continue
        chain=[top]
        while chain[-1] in below:
            chain.append(below[chain[-1]])
        pockets=[k for k in chain if k in r.get('pockets',{})]
        if len(pockets)>1:
            raise ValueError('one pocket per connected stack')
        inner=pockets[0] if pockets else None
        phase=r.get('pockets',{}).get(inner)
        surface=next((s for s in r['surfaces'] if s['inner']==inner and s['kind']=='wrap408'),None)
        skin=parts[surface['outer']] if surface else parts[top]
        size=sum(sum(stock[k].values()) for k in chain)
        count=int(phase['pieces']) if phase else (size+6199)//6200
        juice=round(max(0,phase['retained_mg']*phase['melt']-phase['gas_mg'])) if phase else 0
        for left in range(count,0,-1):
            q={}
            local={}
            states=Counter()
            mobile={}
            for k in chain:
                q[k]={c:(v+left-1)//left for c,v in stock[k].items()}
                if spatial:
                    q[k]=spatial.draw(k,sum(q[k].values()))
                    states.update(spatial.last_state)
                    mobile[k]=spatial.last_liquid.total()
                    local[k]=spatial.draws[-1][1]
                for c,n in q[k].items():
                    stock[k][c]-=n
            serving=min((juice+left-1)//left,q.get(inner,{}).get('water',0))
            if spatial and phase:serving=mobile[inner]
            juice-=serving
            if not sum(sum(v.values()) for v in q.values()):
                continue
            view=parts
            if spatial:
                view={k:dict(parts[k]) for k in chain}
                for k,rows in local.items():
                    if k==inner:
                        view[k]['mobile_protein414']=spatial.queue[k][-1].amount('protein') and sum(
                            v for o,v in spatial.queue[k][-1]['protein'].items() if o.startswith('src414_'))*phase.get('liquid414',1.)
                    view[k]["mobile410"]=mobile[k]/max(1,q[k]["water"])
                    for field,index,weight in [('shell_gel',2,'starch'),('brown',3,None)]:
                        w=[v[weight] if weight else sum(v.values()) for _,v in rows]
                        if sum(w):view[k][field]=sum(m*spatial.rx[n][index] for m,(n,v) in zip(w,rows))/sum(w)
            b=process(view,q,skin,inner,phase,surface,lift,bite,serving)
            if spatial:
                states['gelatin414']-=b['spill_mg']['protein']
                b.update(cells412=local,states412=states)
            total.update(b['food_mg'])
            total.update(b['spill_mg'])
            if r.get('_service411'):b.update(portions411=q,inner411=inner)
            bites.append(b)
        if juice:
            raise ValueError('unallocated pocket water')
    if total!=Counter(food):
        raise ValueError('serving imbalance')
    answer=dict(bites=bites,pan_mg=pan,flakes_mg=flakes)
    if r.get('_service411'):answer['detached411']=detached
    return answer
