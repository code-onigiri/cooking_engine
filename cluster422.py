from parcel415 import Parcel,mix,fry
from validate35 import save


def run():
    p=Parcel()
    for i in range(3):
        p.surround('w'+str(i),mix([('water',5000),('flour',2000),('egg',1500)],'d'+str(i)),2,1)
    metrics=[]
    settings=[(200,200,200),(200,200,40),(25,35,40)]
    sites=[{n:(6,125,limit) for n,limit in zip(p.cells,row)} for row in settings]
    snaps=[];again=[]
    args=dict(plans=[(p,185,240,0,.01,0,.25)]*3,devices=[('oven',False)]*3,clusters=sites)
    runs=fry(**args,metrics=metrics,stop=850,snapshots=snaps)
    restored=fry(**args,metrics=again,resume=snaps)
    if metrics!=again or any(a[0].save()!=b[0].save() or a[1:3]!=b[1:3] for a,b in zip(runs,restored,strict=True)):raise ValueError("restore")
    rows=[]
    for i,((q,out,*_),m) in enumerate(zip(runs,metrics,strict=True)):
        if m[0]>1e-6:raise ValueError('balance')
        for j,n in enumerate(q.cells):
            peak,ug,vent,opened=m[1+j*4:5+j*4]
            rows.append(dict(case=i,site=n,threshold=settings[i][j],peak_kPa=peak,gas_ug=ug,vent_mg=vent,
                             ruptured=int(opened),temp=q.cells[n].temp,drift_J=m[0]))
    save('cluster422.csv',rows)


if __name__=='__main__':run()
