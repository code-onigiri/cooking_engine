"""Validation on reported condition means. Brisket endpoints calibrate only SC."""
from pathlib import Path
from statistics import mean
import subprocess
from validate35 import save,final,slab,CHICKEN,PORK

# Massey, table 6.10. Percent of total collagen in cook loss, and % mass loss.
DATA={
60:([2,6,8,14,20,26],[3.5,3.8,4.3,4.5,5.1,6.1],[29.2,29.4,31.4,31.5,33.8,34]),
70:([2,6,8,14,20,26],[6,6.7,6.1,9.1,10.3,15.1],[39.3,40.7,41.2,41.7,42.4,43.6]),
80:([2,6,8,12,14,20],[6.7,10.7,10.6,10.4,15.4,21.5],[43.1,43.1,42.8,44,42.9,44.9]),
90:([2,6,8,12,14,20],[8.8,16.5,25.8,27.2,28.8,40.5],[45.2,44.6,45.6,43.8,43.5,45.7])}


def compare():
    src=Path(__file__).parent/'physics'/'Reaction412.java'
    raw=subprocess.check_output(['java','-XX:ActiveProcessorCount=1','-Xlog:all=warning:stderr',str(src)],text=True)
    pred={}
    bench=[]
    for line in raw.splitlines():
        if line.startswith('bench'):
            _,n,p50,p95,check=line.split(',')
            bench.append(dict(groups=64,cells=n,p50_ms=int(p50)/1e6,p95_ms=int(p95)/1e6,checksum=check))
        else:
            t,h,val=line.split(',')
            pred[int(t),int(h)]=float(val)
    save('bench412.csv',bench)
    rows=[]
    def record(metric,subset,t,h,x,y):
        rows.append(dict(metric=metric,subset=subset,C=t,h=h,observed=x,predicted=round(y,5),error_pp=round(y-x,5)))
    beef={}
    for t,(times,sc,loss) in DATA.items():
        for h,x,v in zip(times,sc,loss,strict=True):
            record('brisket_SC','anchor' if h in (2,times[-1]) else 'time',t,h,x,pred[t,h])
            beef[t,h]=v
    # Repeat the existing v3.5 chicken dose calibration and test transfer.
    cases=[(food,t,h,mm,x) for food,values,mm in [('chicken',CHICKEN,25),('jp11127',PORK,10),('beef',beef,25)]
           for (t,h),x in values.items()]
    parts=final([slab(food,t,h,mm,layers=16) for food,t,h,mm,x in cases])
    doses=[p['thermal']['dose'] for p in parts]
    a=13.2/doses[2][0]
    b=(25.3-a*doses[5][0])/doses[5][1]
    for (food,t,h,mm,x),(lo,hi,*_) in zip(cases,doses,strict=True):
        subset=('anchor' if h==3 else 'time') if food=='chicken' else 'transfer'
        record(food+'_loss',subset,t,h,x,a*lo+b*hi)
    save('validation412.csv',rows)
    for k in dict.fromkeys(r['metric'] for r in rows):
        errors=[abs(r['error_pp']) for r in rows if r['metric']==k and r['subset']!='anchor']
        print(k,len(errors),mean(errors))


if __name__=='__main__':compare()
