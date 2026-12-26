from texture423 import Response,pour
from reuse422 import ingredient
from parcel415 import total,audit
from validate35 import save


def main():
    rows=[]
    for sample,y,k,n,ref in [('TP',64.1,3.8,.60,7.96),('MS1.5',100,7,.67,13.57),('SU30',42.6,3.2,.67,5.96)]:
        model=Response(0,y,k,n,0)
        calc=model.viscosity(10)
        rows.append(dict(sample=sample,observed_Pa_s=ref,calculated_Pa_s=calc,percent_error=100*(calc/ref-1)))
    save('validation423.csv',rows)
    film=ingredient('sauce',[('jp17036',50000)],25)
    rows=[]
    for stress in (5,14,16,20,30,45):
        a,b=pour(film,stress,1,2,20)
        audit(film.stock(),total(x.stock() for x in (a,b) if x))
        rows.append(dict(stress_Pa=stress,poured_mg=b.stock().mass() if b else 0))
    save('pour423.csv',rows)


if __name__=='__main__':main()
