"""Donut dough table 1, DOI 10.1081/JFP-120017813, wet basis."""
from parcel415 import Parcel,Stock,fry
from validate35 import save
from statistics import mean

REF={
 180:([35.94,29.75,28.71,27.96,27.72,26.87,26.02,25.77,26.63],
      [7.85,12.84,14.02,13.87,15.13,14.71,14.87,15.64,14.03]),
 190:([36.59,29.74,28.48,27.34,26.71,26.49,24.26,24.83,24.71],
      [7.31,10.11,11.54,12.16,11.23,13.52,14.62,14.32,13.90]),
 200:([33.36,30.47,28.29,27.05,26.27,26.06,25.40,24.30,26.52],
      [8.69,12.47,13.87,13.49,14.36,14.87,14.45,13.75,11.20])}


def reference(temp):
    w,f=(round(a[0]*500) for a in REF[temp])
    s=Stock()
    for k,n in dict(water=w,fat=f,protein=4000,sugar=4500,starch=41500-w-f).items():
        s[k]['sample']=n
    p=Parcel()
    p.surround('ring',s,8.75,9,35,area=.014)
    return p


def compare():
    cases=[(t,i*15,w[i],f[i]) for t,(w,f) in REF.items() for i in range(1,9)]
    runs=fry([(reference(t),t,sec,60,.014,0,.25) for t,sec,_,_ in cases])
    rows=[]
    for (t,sec,w,f),(p,*_) in zip(cases,runs,strict=True):
        s=p.stock()
        water=100*s.amount('water')/s.mass()
        fat=100*s.amount('fat')/s.mass()
        rows.append(dict(temp=t,seconds=sec,role='development' if t==180 else 'transfer',
                     obs_water=w,water=round(water,3),water_error=round(water-w,3),
                     obs_fat=f,fat=round(fat,3),fat_error=round(fat-f,3)))
    return rows


if __name__=='__main__':
    rows=compare()
    save('validation415.csv',rows)
    for t in REF:
        print(t,*[mean(abs(x[k]) for x in rows if x['temp']==t) for k in ['water_error','fat_error']])
