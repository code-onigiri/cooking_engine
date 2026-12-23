from dishes409 import dumpling
from dishes407 import pan
from dishes408 import cases
from kitchen import serve_batch

def jobs():
    katsu=next(s for d,v,s in cases() if d=='カツ丼' and v=='標準').split('pour')[0].replace('layer ','dynamics pan 3 26\nlayer ',1)
    gyoza=next(s for d,v,s in cases() if d=='餃子' and v=='標準').replace('layer ','dynamics pan 3 26\nlayer ',1)
    cold=(1800,5,.85)
    room=(600,22,.55)
    for name,recipe,shape in [('小籠包',dumpling(),'pouch'),('トンカツ',katsu,'flat'),('餃子',gyoza,'stuffed')]:
        for label,stages in [('直後',[]),('室温10分',[room]),('冷却',[cold]),('蒸し直し',[cold,(300,100,1)]),('乾式再加熱',[cold,(240,165,.08)]),('蒸し直し10分',[cold,(600,100,1)]),('乾式10分',[cold,(600,165,.08)])]:
            yield name,label,recipe,shape,0.,stages
    for shape in ['pouch','roll','hollow','stuffed']:
        yield '小籠包',shape,dumpling(),shape,.35,[cold,(180,100,1)]
    yield '出汁入り包み','出汁',dumpling(stock='stock409'),'pouch',.1,[room]


def evaluate():
    from validate35 import save
    rows=[]
    liquids=[]
    for (name,label,*_),r in zip(jobs(),serve_batch([j[2:] for j in jobs()]),strict=True):
        h=r['history'][-1]
        b=r['meal']['bites'][0]
        info=dict(dish=name,condition=label)
        core=next(iter(h.values()))
        outer=list(h.values())[-1]
        rows.append(dict(**info,core_C=round(core['C'],2),outer_C=round(outer['C'],2),
            range_C=round(outer['high']-outer['low'],2),melt=round(core['melt'],4),
            crisp=round(outer['crisp'],4),liquid_mg=b['liquid_mg'],peak_mg=round(b['peak_mg']),
            rupture_s=b['rupture_s'],evap_mg=r['evaporated_mg'],energy_error_J=r['energy_error_J'],
            saliva_mg=b['java']['saliva_mg'],peak_salt_pct=round(b['java']['peak_salt_pct'],4),aroma=round(b['java']['aroma'],5),bites=len(r['meal']['bites'])))
        for token,node in h.items():
            for c in ('water','fat','vapor','free'):
                for source,n in node[c].items():
                    if n:liquids.append(dict(**info,token=token,kind=c,source=source,mg=n))
    save('results410.csv',rows)
    save('liquids410.csv',liquids)


if __name__=='__main__':
    evaluate()
