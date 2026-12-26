from mesh418 import wrap,sample,mix,fry
from validate35 import save


def main():
    core=sample([('pork',18000),('water',12000)])
    p=wrap(core,[(mix([('flour',8000),('water',4000)],'w'),1.5)],4)
    configs=[(dt,shear) for dt in (.25,.1) for shear in (None,0,.5)]
    opts=dict(plans=[(p,100,360,0,.014,0,dt) for dt,_ in configs],devices=[('steam',False)]*6,
        pockets=[(2,112.5,.28)+(() if s is None else (s,)) for _,s in configs])
    m=[];n=[];snaps=[]
    a=fry(**opts,metrics=m,stop=1100,snapshots=snaps)
    b=fry(**opts,metrics=n,resume=snaps)
    rows=[]
    for (dt,s),r,t,x,y in zip(configs,a,b,m,n,strict=True):
        if r[0].save()!=t[0].save() or r[1:3]!=t[1:3] or x!=y:raise ValueError('restore')
        if s is not None and abs(sum(x[14:17])-x[0])>1e-8:raise ValueError('population')
        rows.append(dict(dt=dt,shear='off' if s is None else s,temperature=r[0].cells[r[0].cavity].temp,
            gas_ug=x[0],large_ug=x[16] if s is not None else '',factor=x[17] if s is not None else 1,drift=x[12]))
    save('coupled421.csv',rows)


if __name__=='__main__':main()
