"""Fixed recipe, paired boundary and mechanism trials."""
from suite40 import batch,menu
from validate35 import save


def cases():
    name,c,src=next(menu())
    for kind,lift,bits in [('net',0,x) for x in ('000','100','010','001','110','111')]+[
            (k,t,'111') for k in ('net','gas','ih','wood') for t in (0,.08) if k!='net' or t]:
        s=src.replace('add oil',f'source {kind} {lift} {bits}\nadd oil')
        yield name,c,s.replace('fire 100','toss 2.7 0.3 60\nfire 100')


def rows():
    data=list(cases())
    for (_,_,s),steps in zip(data,batch(data),strict=True):
        _,kind,lift,flags=s.splitlines()[1].split()
        r=steps[-1]
        p=r['pan']
        z=r['source403']
        rice=next(x for x in r['parts'] if 'rice' in x['inputs'])
        assert r['vapor_mg']+r['state']['mass_mg']==253000
        assert abs(p['residual_J'])<.001
        yield dict(source=kind,lift_s=lift,features=flags,gross_J=round(z['gross_J']),
                   delivered_J=round(p['input_J']),rejected_J=round(z['rejected_J']),
                   peak_cloud_mg=round(z['peak_mg'],2),vapor_mg=r['vapor_mg'],
                   patch_C=round(rice['patch_C'],2),toast=round(rice['toast'],3),
                   pan_C=round(p['temp_C'],2),food_C=r['state']['temp'],label=r['title'])


if __name__=='__main__':
    save('source403.csv',list(rows()))
    from trials402 import reference
    save('reference403.csv',list(reference(alpha3=True)))
