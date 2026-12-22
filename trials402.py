"""Independent moisture stress test and fixed-control motion sweep."""
from pathlib import Path
from tempfile import TemporaryDirectory

from kitchen import compile_trials, engine, parse, split_output
from suite40 import batch, menu
from validate35 import save


def reference(alpha3=False):
    # CR0: 46.475 g of 60% water rice + 53.525 g absorbed water.
    # Inject before meshing, so no liquid bath is introduced.
    cases=[(w,mode) for w in (400,600,800,1000,1200,1400)
           for mode in ('alpha','stack','toss')]
    lines=[]
    for i,(w,mode) in enumerate(cases):
        src=f'pan iron 200 1.2 26 16 cells meal\nadd rice 100 90\nfire 180 {w} 0.9'
        for line in compile_trials(parse(src)):
            if (line.startswith('model403') and (not alpha3 or mode=='alpha')) or (line=='meal40' and mode=='alpha'):
                continue
            if line.startswith('add '):
                lines.extend(['add p0 rice 46.475 3 90','add p0 water 53.525 3 90'])
                continue
            if line.startswith('power29') and mode=='toss':
                lines.append('toss402 2.7 0.3 60')
            lines.append(f'@run{i}' if line.startswith('@') else line)
    with TemporaryDirectory() as d:
        path=Path(d)/'test.mouth'
        path.write_text('\n'.join(lines))
        _,snap=split_output(engine.physics(path,kitchen=True))
    for w,mode in cases:
        initial,r=next(snap),next(snap)
        assert initial['input_mg']['water']==81410
        p=r['parts'][-1]
        assert p['mass_mg']+r['vapor_mg']==100000
        assert abs(r['pan']['residual_J'])<.001
        wet=100*p['water_mg']/p['mass_mg']
        yield dict(W=w,mode=mode,water_pct=round(wet,3),SF0_pct=56.51,
                   error_pp=round(wet-56.51,3),vapor_mg=r['vapor_mg'],
                   pan_C=round(r['pan']['temp_C'],2))


def sweep():
    name,c,s=next(menu())
    cases=[(g,hz,f,z) for g in (90,180,360) for hz,f,z in
           [(0,.3,60),(2.4,.3,60),(2.7,.3,60),(3,.3,60),(2.7,.15,30),(2.7,.4,120)]]
    s=s.replace('add oil','source net 0 000\nadd oil')
    scripts=[(name,c,s.replace('rice 180',f'rice {g}').replace('fire 100',
             f'toss {hz} {f} {z}\nfire 100')) for g,hz,f,z in cases]
    for (g,hz,f,z),steps in zip(cases,batch(scripts),strict=True):
        a,b=steps[-2:]
        def area(key):
            return round((b['contact402'][key]-a['contact402'][key])*10000/100,2)
        assert abs(b['pan']['residual_J'])<.001
        yield dict(rice_g=g,Hz=hz,fraction=f,rise_mm=z,contact_cm2=area('contact_m2s'),
                   exposed_cm2=area('exposed_m2s'),vapor_mg=b['vapor_mg'],
                   pan_C=round(b['pan']['temp_C'],2),end=b['meal']['end'] if 'end' in b['meal'] else b['title'])


if __name__=='__main__':
    save('reference402.csv',list(reference()))
    save('motion402.csv',list(sweep()))
