// Kernel parameters are the first 10 columns exported by verify17.py.
// One instance per bowl. Times in s. The caller owns the ingredient ledger.
final class Dairy17 {
    final double[] p;
    double x,air,connected,inversion,tau,mu,flow;
    long fat,water,snf;
    Dairy17(double[] p){this.p=p;}
    void advance(double dt){
        double dx=p[0]*dt, rise=Math.min(dx,Math.max(0,1-x));
        air+=(p[2]*p[6]-air)*(-Math.expm1(-p[1]*rise));
        air*=Math.exp(-p[3]*(dx-rise));
        x+=dx;
        connected=1-Math.exp(-x*x);
        double u=Math.max(0,Math.min(1,(connected-.74)/(1-Math.exp(-1.45*1.45)-.74)+1e-10));
        inversion=u*u*(3-2*u);
        double body=(1-inversion)*connected*(.18+air/(1+air)*1.45);
        tau=32*body*body;
        double k=p[4]+p[5]*body,n=1-.50*body;
        mu=tau/10+k*Math.pow(10,n-1);
        flow=Math.pow(Math.max(0,10-tau)/k,1/n);
        fat=(long)Math.rint(p[7]*inversion);
        water=(long)Math.rint(p[8]*inversion);
        snf=(long)Math.rint(p[9]*inversion);
    }
    // Only use the flow fields before inversion.
    double checksum(){return x+air+connected+inversion+tau+mu+flow+fat+water+snf;}
}
