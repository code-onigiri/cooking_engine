/** Closed headspace and an external vapour sink. Units mg, ml, kPa and J. */
class Phase419 {
    final Fry415.Node gas=new Fry415.Node("headspace");
    final double volume,stiffness;
    double peak,peakP,peakStretch,evapJ,condJ,error,externalJ;
    long made,returned;
    Phase419(double ml,double modulus){
        Forge24.require(ml>0&&modulus>0);
        volume=ml;stiffness=modulus;
    }
    static double saturation(double t){
        double k=t+273.15;
        return k>=344?100*pow(10,5.08354-1663.125/(k-45.622)):
            .611*exp(17.27*t/(237.3+t));
    }
    static double boiling(double aw){
        double a=95,b=160;
        for(int i=0;i<24;i++){
            double t=(a+b)/2;
            if(saturation(t)*aw<101.325)a=t;else b=t;
        }
        return b;
    }
    static double latent(double t){return 2.48524-.00228*t;}
    static double hv(double t){return 2.48524+.00190*t;}
    void transfer(Forge24.Cell c,Forge24.Cell v,long m){
        if(m==0)return;
        double h=c.cap()*c.t+v.q[0]*hv(v.t);
        if(m>0){
            double t=c.t;
            c.origin.move(v.origin,0,m,c.q[0]);
            c.q[0]-=m;v.add(0,m,t);
            c.heat(-latent(t)*m);
            if(v==gas.c){made+=m;evapJ+=latent(t)*m;}
            else externalJ+=latent(t)*m;
        }else{
            v.origin.move(c.origin,0,-m,v.q[0]);
            v.q[0]+=m;c.add(0,-m,v.t);
            c.heat(-m*latent(v.t));
            returned-=m;condJ-=m*latent(v.t);
        }
        error=max(error,abs(h-(c.cap()*c.t+v.q[0]*hv(v.t))));
    }
    void step(Fry415 f,double dt){
        var c=f.inside.c;var v=gas.c;
        double k=273.15+c.t;
        // Elastic response with trapped air. Steam at the interface temperature.
        double sat=c.awAt(c.q[0])*saturation(c.t);
        double air=101.325*k/298.15;
        double a=stiffness,b,stretch;
        // Solve a*x^2 + (101.325-a-sat)*x - air = 0 for volume ratio x.
        b=101.325-a-sat;
        stretch=max(0,min(.6,(-b+sqrt(b*b+4*a*air))/(2*a)-1));
        double target=sat*volume*(1+stretch)/(.46152*k);
        // Sub-mg dead band avoids alternating transfers at half-mg boundaries.
        long m=abs(target-v.q[0])<.95?0:round(target)-v.q[0];
        if(m>0)m=min(m,min((long)max(0,c.q[0]-c.bound()),min(c.mass()-1,(long)(max(0,c.t)*c.cap()/latent(c.t)))));
        transfer(c,v,m);
        double p0=air+v.q[0]*.46152*(v.t+273.15)/volume;
        b=101.325-a;
        double x=max(1,min(1.6,(-b+sqrt(b*b+4*a*p0))/(2*a)));
        peakP=max(peakP,p0/x-101.325);
        peakStretch=max(peakStretch,x-1);
        peak=max(peak,v.q[0]);
    }
    void report(){
        System.out.println("phase "+peak+" "+gas.c.q[0]+" "+made+" "+returned+" "+peakP+" "+peakStretch+" "+evapJ+" "+condJ+" "+externalJ+" "+error);
    }
    static void test(){
        for(int s:new int[]{0,60,80}){
            var c=new Forge24.Cell();c.q[0]=100000-s*1000;c.q[4]=s*1000;
            System.out.println("sugar "+s+" "+boiling(c.awAt(c.q[0])));
        }
        var c=new Forge24.Cell();c.q[0]=10000;c.t=-18;
        double h=c.cap()*c.t;c.freeze(0,1);
        double ice=c.ice;
        Forge24.require(ice>0&&abs(c.cap()*c.t-.33355*ice-h)<1e-6);
        c.heat(1000);c.freeze(0,1);
        Forge24.require(c.ice==0&&abs(c.cap()*c.t-h-1000)<1e-6);
        System.out.println("ice "+ice+" "+c.ice);
    }
}
