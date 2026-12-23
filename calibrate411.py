"""Parameter and sensitivity checks. These are not validation data for cooked dishes."""
import subprocess
from pathlib import Path
from dishes409 import dumpling
from kitchen import trace_batch
from inventory411 import eugenol_pa
from validate35 import save

def checks():
    raw=subprocess.check_output(['sh','forge24.sh','reference411'],cwd=Path(__file__).parent/'physics',text=True)
    laws={t:values for t,*values in (list(map(float,l.split(','))) for l in raw.splitlines())}
    rows=[]
    def check(name,unit,old,new,reference,role):
        rows.append(dict(name=name,unit=unit,prior=old,updated=new,reference=reference,role=role,
                    prior_abs_pct=round(100*abs(old/reference-1),4) if old is not None else '',
                    new_abs_pct=round(100*abs(new/reference-1),4)))
    check('NaCl pork 8 C','m2/s',*laws[8][:2],1.8e-10,'anchor')
    for label,d,role in [('rotating disk',5e-10,'anchor'),('infinite dilution',5.233e-10,'comparison'),
                         ('150 mM',4.846e-10,'comparison')]:
        check('sucrose 25 C '+label,'m2/s',*laws[25][2:],d,role)
    check('eugenol 25 C','Pa',None,eugenol_pa(25),3.01,'anchor')
    check('gelatin 100 C 2 h','C',22,20.56,20.56,'anchor')
    save('calibration411.csv',rows)
    recipes=[('50C 6h',28.06),('50C 12h',27.55),('50C 24h',27.06),
             ('100C 2h',20.56),('100C 6h',16.56),('100C 12h',11.57),('legacy',22)]
    plates=trace_batch([(dumpling(),'pouch',0,[(1800,5,.85)],t) for _,t in recipes])
    save('gelling411.csv',[dict(profile=label,setting_C=t,liquid_fraction=round(p['history'][-1]['p2']['melt'],4),
        first_liquid_mg=p['meal']['bites'][0]['liquid_mg'],peak_mg=round(p['meal']['bites'][0]['peak_mg']))
        for (label,t),p in zip(recipes,plates,strict=True)])

if __name__=='__main__':checks()
