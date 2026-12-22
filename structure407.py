"""Explain structural candidates from active interfaces, without recipe IDs."""
def recognize(phase):
    parts={p['token']:p for p in phase.get('parts',[])}
    active=[l for l in phase.get('links',[]) if l['active']]
    if not active:
        return []
    above={l['lower']:l['upper'] for l in active}
    below={v:k for k,v in above.items()}
    if len(above)!=len(active) or len(below)!=len(active):
        raise ValueError('branching stack')
    names=[]
    def add(name,*reasons):
        names.append(dict(name=name,points=len(reasons),reasons=list(reasons)))
    def has(k,food):
        return food in parts[k]['inputs']
    def egg(k):
        return has(k,'egg') and not has(k,'jp01079') and parts[k]['shell_den']>.5
    def crumbs(k):
        return has(k,'jp01079') and parts[k]['shell_gel']>.3
    def dough(k):
        return has(k,'flour') and has(k,'water') and parts[k]['shell_gel']>.5
    for k in sorted(above.keys()-below.keys()):
        order=[k]
        while order[-1] in above:
            order.append(above[order[-1]])
        for i,j in zip(order,order[1:]):
            if has(i,'rice') and has(i,'ketchup') and egg(j):
                add('オムライス風','ケチャップ入りの米層','別の卵層が上面に接触','卵表面の凝固')
        for i,j,l in zip(order,order[1:],order[2:]):
            if dough(i) and dough(l) and has(j,'mince') and parts[j]['core_den']>.5:
                add('餃子風','小麦生地で具を挟む','両面の糊化','ひき肉中心の変性')
            if crumbs(i) and crumbs(l) and has(j,'pork') and parts[j]['core_den']>.5:
                if has(k,'rice') and any(egg(t) for t in order):
                    add('カツ丼風','米の土台','豚肉の両側にパン粉層','肉中心の変性','別の卵層の凝固')
    return names
