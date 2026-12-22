from subprocess import check_output
from validate35 import save,ROOT

def fit():
    rows={}
    for l in check_output(['sh','physics/forge24.sh','--rings404'],cwd=ROOT,text=True).splitlines():
        iron,i,j,*temps=l.split(',')
        # Fit only shape. Divide all rises by the centre rise.
        c,m,r=[float(t)-20 for t in temps]
        if c>0:
            rows[iron,int(i),int(j)]=(m/c,r/c)
    def loss(key):
        m,r=rows[key]
        return (69.9*m-137)**2+(69.9*r-35)**2
    _,i,j=min((k for k in rows if k[0]=='true'),key=loss)
    result=[]
    for iron,c,m,r in [('true',89.9,157,55),('false',93.1,100,51.7)]:
        for site,obs,ratio in zip(['middle','rim'],[m,r],rows[iron,i,j]):
            pred=20+(c-20)*ratio
            result.append(dict(group='fit' if iron=='true' else 'check',site=site,observed_C=obs,
                predicted_C=round(pred,3),error_C=round(pred-obs,3),centre_share=i/100,mid_share=j/100))
    return result

if __name__=='__main__':
    save('calibration404.csv',fit())
