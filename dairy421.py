"""Measured reference liquid. No extrapolation to hot or different formulations."""
from validate35 import save
from parcel415 import mix,MASS

FAT=(.5,1.5,3.5)
DATA={5:(.533,.516,.506),10:(.546,.529,.516),15:(.568,.542,.528),
      20:(.593,.557,.540),25:(.612,.573,.553)}


def conductivity(t,fat):
    if not 5<=t<=25 or not .5<=fat<=3.5:raise ValueError('milk range')
    low=5 if t<=15 else 15
    i=0 if fat<=1.5 else 1
    def interp(row):
        return row[i]+(row[i+1]-row[i])*(fat-FAT[i])/(FAT[i+1]-FAT[i])
    return interp(DATA[low])+(t-low)/10*(interp(DATA[low+10])-interp(DATA[low]))


def milk_contact(a,b,area,fat):
    if not 0<area<=1:raise ValueError('area')
    return area*2000/(a.mm/conductivity(a.temp,fat)+b.mm/conductivity(b.temp,fat))


def run():
    rows=[]
    for t in (10,20):
        for f,v in zip(FAT,DATA[t]):
            pred=conductivity(t,f)
            rows.append(dict(temp=t,fat=f,observed=v,predicted=round(pred,6),error=round(pred-v,6)))
    save('milk421.csv',rows)
    stock=mix([('milk',100000)],'reference')
    print(sum(stock.amount(k)*c for k,c in zip(MASS,[4.18,2,1.7,1.45,1.45,1.45,1.45]))/stock.mass())


if __name__=='__main__':run()
