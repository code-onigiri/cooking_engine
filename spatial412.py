"""Radial cell ownership through service and sequential bites."""
from collections import Counter, defaultdict
from copy import deepcopy
from inventory411 import Graph, Stock, MASS, KEYS
from meal40 import portion


class Spatial(Graph):
    def __init__(self,r,side,enzyme):
        super().__init__(r)
        if side not in ('surface','center','slice') or not 0<=enzyme<=1:
            raise ValueError('side or enzyme')
        self.side,self.enzyme=side,enzyme
        self.rx=r['rx412']
        self.layers=defaultdict(list)
        self.changes=[]
        self.states={}
        self.initial_states=Counter()
        self.eaten_states=Counter()
        self.flake_states=Counter()
        self.draws=[]
        self.raw=deepcopy(self.input)

    def convert(self,s,node,k,j,n):
        if not n:return
        for o,m in portion(s[k],n).items():
            if not m:continue
            s[k][o]-=m
            s[j][o]+=m
            self.input[k][o]-=m
            self.input[j][o]+=m
            self.changes.append((node,o,k,j,m))

    def prepare(self,r):
        self.cells=deepcopy(self.nodes)
        for p in r['parts']:
            t=p['token']
            names=[str(i) for i in range(len(p.get('cells',[])))] or ['center','surface']
            for suffix in names:
                node=t+'/'+suffix
                self.layers[t].append(node)
                s=self.cells[node]
                if not s.mass():continue
                temp,den,gel,brown,sol,hydro,bound=self.rx[node]
                # Sugar-binding proxy: only an assumed reducing fraction is available.
                sugar=min(round(s.amount('sugar')*.2*bound),s.amount('protein')//10)
                water=round(sugar*.1)
                self.convert(s,node,'sugar','water',water)
                self.convert(s,node,'sugar','other',sugar-water)
                # 2 anhydroglucose units + water -> maltose. Explicit added enzyme.
                starch=min(round(self.enzyme*hydro*s.amount('starch')),18*s.amount('water'))
                self.convert(s,node,'starch','sugar',starch)
                self.convert(s,node,'water','sugar',round(starch/18))
            self.layers[t].append(t+'/aroma')
        for node,o,k,j,m in self.changes:
            r['meal']['food_mg'][k]-=m
            r['meal']['food_mg'][j]+=m
        self.nodes=deepcopy(self.cells)
        self.plate()
        for p in r['parts']:
            t=p['token']
            for k in MASS:
                shell=self.cells[self.layers[t][-2]].amount(k)
                p['shell_mg'][k]=shell
                p['core_mg'][k]=self.nodes[t].amount(k)-shell
                p[k+'_mg']=self.nodes[t].amount(k)
        for k in MASS:
            if sum(self.raw[j].total() for j in MASS)!=self.input.mass():
                raise ValueError('conversion mass')
            for o in self.raw[k]:
                if sum(self.raw[j][o]-self.input[j][o] for j in MASS):
                    raise ValueError('conversion origin')
        self.plated=deepcopy(self.cells)

    def reconcile(self):
        # Project the net boundary flux per service interval, by origin.
        for t,path in self.layers.items():
            agg=self.nodes[t]
            for k in KEYS:
                current=Counter()
                for n in path:current.update(self.cells[n][k])
                for o in current.keys() | agg[k].keys():
                    delta=agg[k][o]-current[o]
                    if delta>0:
                        self.cells[path[-2]][k][o]+=delta
                    elif delta<0:
                        need=-delta
                        for n in reversed(path):
                            q=self.cells[n][k]
                            m=min(q[o],need)
                            q[o]-=m
                            need-=m
                            if not need:break
                        if need>1e-7:raise ValueError('boundary flux')
            if sum(self.cells[n].mass() for n in path)!=agg.mass():
                raise ValueError('cell projection')

    def partition(self,node):
        s=self.cells[node]
        if not s.mass():return Counter()
        _,den,gel,_,sol,_,_=self.rx[node]
        collagen=0
        for o,n in s['protein'].items():
            if o.split('@')[-1]=='beef':
                # Brisket reference, proxy for generic beef only.
                raw=sum(self.raw[k][o] for k in MASS)
                collagen+=min(n,round(raw*.0125*n/max(1,self.raw['protein'][o])))
        broth=sum(v for o,v in s['protein'].items() if o.startswith('src414_'))
        muscle=s.amount('protein')-collagen-broth
        cooked=round(muscle*den)
        soluble=round(collagen*sol)
        starch=s.amount('starch')
        paste=round(starch*gel)
        return Counter(gelatin414=broth,native=muscle-cooked,denatured=cooked,collagen=collagen-soluble,
                       soluble_proxy=soluble,granular=starch-paste,gelled=paste)

    def start(self,parts):
        self.free={p['token']:Counter(p.get('mobile412',{})) for p in parts}
        self.mobile_queue=defaultdict(list)
        for path in self.layers.values():
            for a in path[:-1]:
                self.states[a]=self.partition(a)
                self.initial_states.update(self.states[a])
        self.spilled_states=Counter()
        self.last_state=Counter()
        self.ready=deepcopy(self.cells)
        self.queue=defaultdict(list)

    def draw(self,t,n,flake=False):
        path=self.layers[t][:-1]
        if flake or self.side=='surface':path=path[::-1]
        amounts={a:int(self.cells[a].mass()) for a in path}
        if self.side=='slice' and not flake and n:
            quotas=portion(amounts,n)
        else:
            quotas={}
            for a,v in amounts.items():
                quotas[a]=min(n,v)
                n-=quotas[a]
            if n:raise ValueError('cell underflow')
        dst=Stock()
        details=[]
        self.last_state=Counter()
        for a,v in quotas.items():
            if not v:continue
            s=self.cells[a]
            q=portion({k:s.amount(k) for k in MASS},v)
            before=sum(v for o,v in dst['protein'].items() if o.startswith('src414_'))
            s.send(dst,q)
            gelatin=sum(v for o,v in dst['protein'].items() if o.startswith('src414_'))-before
            if gelatin:
                self.states[a]['gelatin414']-=gelatin
                self.last_state['gelatin414']+=gelatin
            for key,fields in [('protein',('native','denatured','collagen','soluble_proxy')),
                               ('starch',('granular','gelled'))]:
                n_take=q[key]-(gelatin if key=="protein" else 0)
                if n_take:
                    state=self.states[a]
                    transfer=portion({x:state[x] for x in fields},n_take)
                    state.subtract(transfer)
                    self.last_state.update(transfer)
            details.append((a,q))
        marker=self.cells[self.layers[t][-1]]
        total=sum(amounts.values())
        if total:marker.markers(dst,KEYS[7:],dst.mass()/total)
        (self.flake_states if flake else self.eaten_states).update(self.last_state)
        self.last_liquid=Counter()
        for o,n in dst['water'].items():
            if not n:continue
            remaining=sum(self.cells[a]['water'][o] for a in path)+n
            free=self.free[t][o]
            if not 0<=free<=remaining:raise ValueError('free water overflow')
            moved=portion({'liquid':free,'held':remaining-free},n)['liquid']
            self.free[t][o]-=moved
            self.last_liquid[o]=moved
        self.mobile_queue[t].append(self.last_liquid)
        self.queue[t].append(dst)
        self.draws.append((t,details))
        return {k:dst.amount(k) for k in MASS}

    def dispatch(self,t,dst,q,spill):
        part=self.queue[t].pop(0)
        for k in KEYS:
            self.nodes[t][k].subtract(part[k])
            if k not in MASS:
                for o,x in self.nodes[t][k].items():
                    if -1e-10<x<0:self.nodes[t][k][o]=0.
        if any(part.amount(k)!=q[k] for k in MASS):raise ValueError('portion')
        liquid=self.mobile_queue[t].pop(0)
        if spill and spill['water']:
            lost=self.nodes['spill']
            tagged=portion(liquid,spill['water'])
            # Preserve the carrier markers and dissolved solids, then replace
            # the water split by the subset that could actually escape.
            before=lost['water'].copy()
            if spill['protein']:
                gel=portion({o:v for o,v in part['protein'].items() if o.startswith('src414_')},spill['protein'])
                part['protein'].subtract(gel)
                lost['protein'].update(gel)
                self.spilled_states['gelatin414']+=spill['protein']
                self.eaten_states['gelatin414']-=spill['protein']
            part.send(lost,{k:v for k,v in spill.items() if k!='protein'})
            for o in list(lost['water']):
                part['water'][o]+=lost['water'][o]-before[o]
            lost['water']=before
            lost['water'].update(tagged)
            part['water'].subtract(tagged)
        dst.merge(part)

    def finish(self,meal):
        out=super().finish(meal)
        residual=sum(self.states.values(),Counter())
        if self.initial_states!=self.eaten_states+self.flake_states+self.spilled_states+residual:
            raise ValueError('chemical state imbalance')
        if any(self.queue.values()):raise ValueError('unserved')
        for t,path in self.layers.items():
            if t!='main' and self.free[t].total():raise ValueError('free water residual')
            if t!='main' and any(self.cells[a].mass() for a in path):
                raise ValueError('residual')
        return out
