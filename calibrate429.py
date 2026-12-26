"""Fit from one meat and one vegetable. No validation data imported."""
from math import exp,sqrt


CHICKEN=[(60,1,6.58),(60,2,11.7),(60,3,13.2),(70,1,17.3),(70,2,22.4),(70,3,25.3)]
MOBILE=74.6-.5*23.3


def fit():
    # Least squares at fixed time constant; grid search for shared time scale.
    best=None
    for minutes in range(1,361):
        x=[MOBILE*(1-exp(-60*h/minutes)) for t,h,y in CHICKEN]
        coeff=[]
        for j in (0,3):
            idx=range(j,j+3)
            coeff.append(sum(x[i]*CHICKEN[i][2] for i in idx)/sum(x[i]**2 for i in idx))
        score=sum((x[i]*coeff[i//3]-y)**2 for i,(_,_,y) in enumerate(CHICKEN))
        best=min(best or (score,minutes,*coeff),(score,minutes,*coeff))
    return best[1:]


def film(area,seconds,mu=.0211,length=.05):
    """mg, laminar gravity drainage, 60 C effective viscosity."""
    h=.00018
    return area*920e6*h/sqrt(1+2*920*9.81*seconds*h*h/(3*mu*length))


def uptake():
    # Per 100 g input. Observed final moisture and absorbed oil per final mass.
    final=(100-83.6)/(1-.503-.145)
    return (.145*final-film(.02,450)/1000)/(83.6-.503*final)


if __name__=='__main__':print(fit(),uptake(),film(.02,450))
