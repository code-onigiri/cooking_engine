"""One physical owner per stock. Aggregate views are not additional matter."""
from collections import Counter,defaultdict
from math import isfinite
from meal40 import portion

MASS='water fat protein starch sugar salt other'.split()
TASTE='glu imp gmp'.split()
AROMA='pepper clove cinnamon basil'.split()
KEYS=MASS+TASTE+AROMA


class Stock(dict):
    def __init__(self):
        super().__init__((k,Counter()) for k in KEYS)

    def ingest(self,rows):
        for origin,values in rows.items():
            for k,v in zip(KEYS,values,strict=True):
                if not isfinite(v) or v<0:raise ValueError('invalid source stock')
                if v:self[k][origin]+=v

    def amount(self,k):
        return sum(self[k].values())

    def mass(self):
        return sum(self.amount(k) for k in MASS)

    def markers(self,dst,keys,f):
        if not 0<=f<=1:raise ValueError('marker fraction')
        for k in keys:
            for origin,v in self[k].items():
                moved=v*f
                dst[k][origin]+=moved
                self[k][origin]-=moved

    def send(self,dst,amounts):
        n=sum(amounts.values())
        if n<0 or any(v<0 or v>self.amount(k) for k,v in amounts.items()):
            raise ValueError('overdraw')
        if not n:return
        self.markers(dst,AROMA,n/self.mass())
        water=self.amount('water')
        self.markers(dst,TASTE,amounts.get('water',0)/water if water else n/self.mass())
        for k,v in amounts.items():
            if not v:continue
            take=portion(self[k],v)
            self[k].subtract(take)
            dst[k].update(take)
        if not self.mass():
            self.markers(dst,TASTE,1.)

    def merge(self,other):
        for k in KEYS:self[k].update(other[k])


class Graph:
    def __init__(self,r):
        self.input=Stock()
        self.nodes=defaultdict(Stock)
        self.edges=[]
        self.kinds={}
        self.subsets={}
        self.input.ingest(r['stocks411']['input'])
        for node,rows in r['stocks411'].items():
            if node!='input':self.nodes[node].ingest(rows)
        for name in ('steam','exhaust'):
            self.kinds[name]='gas'
        for p in r['parts']:
            t=p['token']
            cells=p.get('cells',[])
            path=[f'{t}/{i}' for i in range(len(cells))] or [t+'/center',t+'/surface']
            for i,node in enumerate(path):
                self.kinds[node]='bath' if t=='main' else 'particle' if '_' in t else 'layer'
                if i:self.edges.append((path[i-1],node,'interior'))
                expected=cells[i]['mg'] if cells else p[['core_mg','shell_mg'][i]]
                if any(self.nodes[node].amount(k)!=expected[k] for k in MASS):
                    raise ValueError(('cell mismatch',node))
            self.kinds[t+'/aroma']='marker'
            self.edges.append((path[-1],'steam','evaporation'))
            if t!='main':self.edges.append((path[-1],'main/surface','bath interface'))
            if t in r.get('pockets',{}):
                self.kinds[t+'/void']='cavity'
                phase=r['pockets'][t]
                self.subsets[t+'/void']=dict(owner=t,water_mg=phase['gas_mg'],volume_ml=phase['volume_ml'])
                if not 0<=phase['gas_mg']<=p['water_mg']:raise ValueError('cavity water')
                self.edges.append((path[0],t+'/void','included vapor'))
        self.edges.append(('steam','exhaust','vent'))
        self.interfaces=[(l['lower'],l['upper']) for l in r.get('links',[]) if l['active']]
        for a,b in self.interfaces:
            def face(t):
                return t+'/'+str(len(next(x for x in r['parts'] if x['token']==t)['cells'])-1)
            self.edges.append((face(a),face(b),'contact'))
        if self.nodes['steam'].amount('water')+self.nodes['exhaust'].amount('water')!=r['vapor_mg']:
            raise ValueError('vapor mismatch')
        for k in MASS:
            if self.input.amount(k)!=r['input_mg'][k]:raise ValueError('input mismatch')
        self.audit()

    def audit(self):
        total=Stock()
        for stock in self.nodes.values():
            total.merge(stock)
            for k in KEYS:
                if any(not isfinite(x) or x<0 or (k in MASS and int(x)!=x) for x in stock[k].values()):
                    raise ValueError('invalid inventory')
        for k in KEYS:
            for origin in set(total[k])|set(self.input[k]):
                err=total[k][origin]-self.input[k][origin]
                if abs(err)>(0 if k in MASS else 1e-6):
                    raise ValueError(('source mismatch',origin,k,err))

    def plate(self):
        grouped=defaultdict(Stock)
        for key,stock in self.nodes.items():grouped[key.split('/')[0]].merge(stock)
        self.nodes=grouped
        self.audit()

    def finish(self,meal):
        # Apply actual layer allocations from oral409; never count the representative bite twice.
        for key,amounts in meal['detached411']:
            if hasattr(self,'dispatch'):self.dispatch(key,self.nodes['flakes'],amounts,None)
            else:self.nodes[key].send(self.nodes['flakes'],amounts)
        conversions=[]
        for i,b in enumerate(meal['bites'],1):
            dst=self.nodes['bite/'+str(i)]
            for t,q in b['portions411'].items():
                spill=b['spill_mg'] if t==b['inner411'] else Counter()
                if hasattr(self,'dispatch'):
                    self.dispatch(t,dst,q,spill)
                    continue
                if spill:self.nodes[t].send(self.nodes['spill'],spill)
                self.nodes[t].send(dst,{k:v-spill[k] for k,v in q.items()})
            if any(dst.amount(k)!=b['food_mg'][k] for k in MASS):raise ValueError('bite mismatch')
            end=b['samples'][-1]
            # Separate transformation ledger. Keep initial chemical identity for provenance.
            used=end['starch_used_mg']
            sugar=end['maltose_mg']
            wet=dst['water'].copy()
            wet['saliva']+=end['saliva_mg']
            starch=portion(dst['starch'],used) if used else {}
            water=portion(wet,sugar-used) if sugar>used else {}
            if sum(starch.values())+sum(water.values())!=sugar:raise ValueError('reaction mismatch')
            bolus=Counter({k:dst.amount(k) for k in MASS})
            bolus['water']+=end['saliva_mg']-sum(water.values())
            bolus['starch']-=used
            bolus['sugar']+=sugar
            if bolus!=b['bolus_mg']:raise ValueError('bolus ledger')
            conversions.append(dict(starch=starch,water=water,saliva=end['saliva_mg'],maltose=sugar))
        if not getattr(self,'partial415',False) and any(stock.mass() for t,stock in self.nodes.items() if t.startswith('p') and t!='plate_vapor'):
            raise ValueError('uneaten layers')
        self.audit()
        return conversions


def diffuse(a,b,dt,carry):
    """Dissolved solutes, paired flux on the same contact used for heat and water."""
    from math import exp
    from oral409 import CP
    u,v=a.mass['water'],b.mass['water']
    if not u or not v:return
    t=.5*(a.mean()+b.mean())
    length=max(.0001,.0005*(a.p['mm']+b.p['mm']))
    pork=any('pork' in p.p['inputs'] for p in (a,b))
    salt=9.2e-10*exp(.018*(min(100,t)-20))
    if pork:salt+=(1.8e-10-salt)*max(0,min(1,(20-t)/12))
    sugar=5e-10*exp(36300/8.314462618*(1/298.15-1/(273.15+max(5,min(40,t)))))
    for c,d in [('salt',salt),('sugar',sugar)]:
        carry[c]+=(a.mass[c]*v-b.mass[c]*u)/(u+v)*(1-exp(-2*dt*d/length**2))
        n=int(carry[c])
        carry[c]-=n
        if not n:continue
        src,dst=(a,b) if n>0 else (b,a)
        n=min(src.mass[c],abs(n))
        if n:
            transfer=portion(src.stock[c],n)
            src.stock[c].subtract(transfer)
            dst.stock[c].update(transfer)
            delta=(src.mean()-dst.mean())*n*CP[c]/1000
            src.mass[c]-=n
            dst.mass[c]+=n
            dst.shift(delta)


def java_bolus(plates):
    import subprocess
    from pathlib import Path
    pending={}
    lines=[]
    for j,p in enumerate(plates):
        meal=p['meal']
        for i,(b,rx) in enumerate(zip(meal['bites'],meal['reactions411'],strict=True),1):
            stock=p['graph'].nodes[f'bite/{i}']
            key=f'{j}.{i}'
            b['bolus_origins']={}
            pending[key]=b
            for origin in sorted(set().union(*stock.values())|{'saliva'}):
                mass=[stock[k][origin] for k in MASS]
                if origin=='saliva':mass[0]=rx['saliva']
                other=[rx['water'].get(origin,0),rx['starch'].get(origin,0)]+[stock[k][origin] for k in TASTE+AROMA]
                lines.append(' '.join(map(str,[key,origin,*mass,*other])))
    if not lines:return
    java=Path(__file__).parent/'physics'/'Meal411.java'
    proc=subprocess.run(['java','-XX:-UsePerfData','-Xlog:all=warning:stderr',str(java)],
                        text=True,input='\n'.join(lines),stdout=subprocess.PIPE,check=True)
    for line in proc.stdout.splitlines():
        key,name,*raw=line.split()
        b=pending[key]
        if name=='*':
            v=dict(zip(['mass','maltose','salt_pct','sugar_pct','euc_g100','spice'],map(float,raw),strict=True))
            if v['mass']!=sum(b['bolus_mg'].values()) or v['maltose']!=b['samples'][-1]['maltose_mg']:
                raise ValueError('Java digestion mismatch')
            for k in MASS:
                if sum(row[k] for row in b['bolus_origins'].values())!=b['bolus_mg'][k]:
                    raise ValueError('Java bolus mismatch')
            b['java411']=v
            del pending[key]
        else:
            b['bolus_origins'][name]=dict(zip(MASS,map(int,raw),strict=True))
    if pending:raise ValueError('missing Java results')


def apportion(q,n,carry):
    """Conservative integer flux with persistent signed remainder per source."""
    if not n:return Counter()
    total=sum(q.values())
    if not 0<n<=total:raise ValueError('transfer out of range')
    out=Counter()
    for k,v in q.items():
        quota=v*n/total
        out[k]=int(quota)
        carry[k]+=quota-out[k]
    for _ in range(n-sum(out.values())):
        k=max((key for key in q if q[key]>out[key]),key=lambda key:carry[key])
        out[k]+=1
        carry[k]-=1
    q.subtract(out)
    for k in q:
        if q[k]==0:carry[k]=0
    return out


def eugenol_pa(t):
    """Log interpolation in reciprocal temperature below the NIST fit. No cold extrapolation."""
    from math import exp,log
    k=max(298.15,min(526.7,t+273.15))
    def nist(x):
        return 1e5*10**(5.08897-2463.351/(x-42.226))
    if k>=351.6:return nist(k)
    alpha=(1/298.15-1/k)/(1/298.15-1/351.6)
    return 3.01*exp(alpha*log(nist(351.6)/3.01))
