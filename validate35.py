"""Reproduce v3.5 calibration, held-out means and protocol sensitivity."""
import csv
import subprocess
from pathlib import Path
from statistics import mean
from kitchen import run

ROOT=Path(__file__).resolve().parent
# Published group means, % loss. Sources and protocol mismatches in research35.md.
CHICKEN={(60,1):6.58,(60,2):11.7,(60,3):13.2,(70,1):17.3,(70,2):22.4,(70,3):25.3}
PORK={(50,12):14.5,(50,24):11.6,(55,12):21.1,(55,24):19.8,
      (60,12):21.7,(60,24):23.5,(75,.5):32.6}
YIELDS=[[89.45,96.05,97.82,97.45],[90.40,98.03,98.61,97.97]]


def slab(food,temp,hours,mm,h=95,layers=32,step=5):
    parts=[f'grid slab {mm} {layers} {step}',f'add {food} 140 4']
    seconds=round(3600*hours)
    while seconds:
        t=min(seconds,18000)
        parts.append(f'env {t} {temp} {h}')
        seconds-=t
    return '\n'.join(parts)


def final(scripts):
    return [r['parts'][-1] for r in run('\n---\n'.join(scripts)) if 'bite' in r]


def evaluate():
    cases=[('chicken',t,h,25,95) for t,h in CHICKEN]
    cases+=[('jp11127',t,h,10,95) for t,h in PORK]
    cases+=[('chicken',t,h,mm,k) for mm,k in [(15,95),(35,95),(25,600)] for t,h in CHICKEN]
    us=final([slab('pork',t,1.5,25.4) for t in (63,71)])
    parts=final([slab(*case) for case in cases]+[slab('fish',55,.45,27,600,32,1)])
    fish=parts.pop()
    doses=[p['thermal']['dose'] for p in parts]
    # Only 3-hour endpoints determine the two amplitudes.
    a=CHICKEN[60,3]/doses[2][0]
    b=(CHICKEN[70,3]-a*doses[5][0])/doses[5][1]
    # Exploratory temperature basis; fit only the two 12-hour extremes.
    base=PORK[50,12]/doses[6][2]
    slope=(PORK[60,12]-base*doses[10][2])/doses[10][3]
    rows=[]
    def add(group,condition,unit,observed,predicted):
        rows.append(dict(group=group,condition=condition,unit=unit,observed=observed,
                         predicted=round(predicted,5),error=round(predicted-observed,5)))
    for i,((food,t,h,mm,k),(lo,hi,u,v)) in enumerate(zip(cases,doses,strict=True)):
        group='sensitivity' if i>=13 else 'pork_external' if food=='jp11127' else 'fit' if h==3 else 'time_check'
        ref=(PORK if food=='jp11127' else CHICKEN)[t,h]
        add(group,f'{food} {t}C {h}h {mm}mm h={k}','pp',ref,a*lo+b*hi)
        if food=='jp11127' and h>=12:
            label='slow_fit' if h==12 and t in (50,60) else 'slow_check'
            add(label,f'{food} {t}C {h}h {mm}mm h={k}','pp',ref,base*u+slope*v)
    diff=[a*p['thermal']['dose'][0]+b*p['thermal']['dose'][1] for p in us]
    add('US_contrast','pork 71 vs 63C 90min 25.4mm','pp',10.04,diff[1]-diff[0])
    fatty=final([slab('pork',t,h,10) for t,h in PORK])
    for ((t,h),ref),p in zip(PORK.items(),fatty,strict=True):
        lo,hi,*_=p['thermal']['dose']
        add('fat_sensitivity',f'pork {t}C {h}h 10mm h=95','pp',ref,a*lo+b*hi)
    # Exercise the actual runtime curve, not an independent Python copy.
    raw=subprocess.check_output(['sh','forge24.sh','--retention35'],cwd=ROOT/'physics',text=True)
    factors=list(map(float,raw.split()))
    for day,values in zip((0,3),YIELDS):
        for salt,y in enumerate(values):
            group='salt_external_day' if day else 'salt_fit' if salt<2 else 'salt_check'
            pred=(100-YIELDS[0][0])*factors[salt]
            add(group,f'day {day} NaCl {salt}%','pp',round(100-y,2),pred)
    add('fish_approx','fish 55C 27min 27mm h=600','C',52,fish['thermal']['temperatures'][0])
    return rows,a,b,base,slope


def save(name,rows):
    with (ROOT/name).open('w',newline='') as stream:
        w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n')
        w.writeheader()
        w.writerows(rows)


if __name__=='__main__':
    rows,a,b,base,slope=evaluate()
    print("slow",base,slope)
    print('low, high',a,b)
    save('validation35.csv',rows)
    for g in dict.fromkeys(r['group'] for r in rows):
        errors=[r['error'] for r in rows if r['group']==g]
        print(g,len(errors),'MAE',mean(map(abs,errors)),'bias',mean(errors))
