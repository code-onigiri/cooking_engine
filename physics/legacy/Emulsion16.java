// v1.6 representative-droplet mixer and settling model. Masses in mg.
final class Emulsion16 {
    double oil,drops,cream,d=100;
    double water,yolk;
    Emulsion16(double water,double yolk){this.water=water;this.yolk=yolk;}
    void mix(double h,double input,double target,double k){
        oil+=input;
        drops+=cream;cream=0;
        double free=Math.max(0,oil-drops),area=drops/d;
        double ratio=free/(water*1.5+drops);
        double incoming=free*(-Math.expm1(-h*k/(1+ratio*ratio)));
        drops+=incoming;
        if(drops>0)d=target+(drops/(area+incoming/250)-target)*Math.exp(-h*k);
    }
    void rest(double h){
        double covered=Math.min(1,yolk*(80000./7500)*(d/3.5)/Math.max(drops+cream,1e-15));
        double survive=Math.exp(-h*(1-covered)/90);
        drops*=survive; cream*=survive;
        double phi=(drops/.92)/Math.max(1,water+yolk+drops/.92);
        double v=9.81*80*(d*1e-6)*(d*1e-6)/.018;
        double rise=drops*(-Math.expm1(-h*v*Math.pow(1-phi,4.65)/.05));
        drops-=rise;cream+=rise;
    }
    double checksum(){return oil+drops+cream+d;}
}
