import java.util.*;
import java.nio.file.*;
import java.io.*;
import static java.lang.Math.*;

/** Discrete food parcels. The ledger holds actual mg. Air is tracked separately. */
public class Forge24 {
 static final int W=0,F=1,P=2,S=3,U=4,N=5,R=6,K=7;
 // Same salt/water convention for environment grids and material cells.
 static double setStep(double t,double salt,double dt){
    return rate(dt*(.027*clamp01((t-51+min(4,100*salt))/9)+.12*clamp01((t-63)/14)));
 }
 // Relative loss, not a new bound-water inventory. Ground chicken, day zero.
 static double retentionFactor(double percent){
    return exp(-.982410281009045*min(2,max(0,percent)));
 }
 static final double[] cp={.00418,.002,.0017,.00145,.00145,.00145,.00145};
 static final Map<String,double[]> library=new TreeMap<>();
 static double clamp01(double x){return min(1,max(0,x));}
 static double rate(double x){return x<=0?0:-expm1(-x);}
 static void require(boolean ok){if(!ok)throw new IllegalArgumentException("invalid operation");}
 static final class Cell {
    Matter411.Stock origin;
    final Reaction412 rx=new Reaction412();
    final double[] taste=new double[8];
    void diffuseTaste(Cell dst,double f){
        double sum=q[W]+dst.q[W];if(sum==0)return;
        for(int j=0;j<8;j++){
            double d=(taste[j]*dst.q[W]-dst.taste[j]*q[W])/sum*f;
            if(j<3)Matter411.exchange(origin,dst.origin,7+j,d,taste[j],dst.taste[j]);
            taste[j]-=d;dst.taste[j]+=d;
        }
    }
    final double[] tr=new double[5]; // MSG, added sucrose, vanilla, citric acid, caffeine (mg)

    // Physical subsets of the original W, F, U, R and P ledger. Units mg, J, degrees C.
    double ice,diam,crystal,cb,iv,v,network,acid,dairy,acidGel,peakIce,seed,energy;
    double bound(){return min(q[W],.55*q[P]+.28*q[S]*gel+.09*(q[R]-acid));}
    double dissolved(){return max(0,q[U]-crystal);}
    double ionic(){return q[N]*1000./58.44/max(1,q[W]-ice);}
    double ph(){
        // Effective titration slope, mmol H+ per pH. Acid is lactic acid equivalent.
        double buffer=(.003*q[W]+.68*q[P])/1000;
        return max(2.2,(dairy>0?6.68:6.8)-(acid/90.08)/max(.0001,buffer));
    }
    double awAt(double liquid){
        if(liquid<=0)return 0;
        double m=liquid/18.015,u=dissolved()/342.30;
        double x=u/(m+u),salts=1.85*q[N]/58.44+acid/90.08+.0045*dairy/58.44*1.85;
        return m/(m+u+salts)*exp(-6.47*x*x);
    }
    double activity(){
        double w=max(0,q[W]-ice);
        if(w==0)return 0;
        double db=w/max(1,mass()-q[W]);
        // Potato chip anchors on a dry basis, smooth high-moisture tail.
        double sorb=db<.0065?.076*db/.0065:db<.029?.076+.134*(db-.0065)/.0225:
             1-.79*exp(-9*(db-.029));
        double matrix=clamp01((q[S]+q[P]+q[R]-acid)/(1.+mass()-q[W]-q[F]-q[U]-q[N]));
        return awAt(w)*(1-matrix*(1-sorb));
    }
    private static final double[] SOLUBILITY={1.79,2.039,2.381,2.873,3.621,4.87};
    static double sol(double x){
        double[] a=SOLUBILITY;
        double k=max(0,min(4.999999,x/20));int i=(int)k;
        return a[i]+(a[i+1]-a[i])*(k-i);
    }
    void freeze(double stir,double dt){
        if(q[W]==0||ice==0&&t>=0)return;
        // enthalpy H=C*T-L*m. Chemical potential from liquid water activity.
        final double latent=.33355;
        double c=cap(),h=c*t-latent*ice,old=ice,hi=max(0,q[W]-bound()),lo=0;
        double all=hi;
        if(h>=0||hi==0)hi=0;
        else if(awAt(all)>=.999999999)hi=min(all,-h/latent);
        else{
            for(int i=0;i<26;i++){
                double trial=(lo+hi)/2,tc=(h+latent*trial)/c;
                double eql=exp(6010/8.3144626*(1/273.15-1/(273.15+min(0,tc))));
                if(tc<0&&awAt(all-trial)>eql)lo=trial;else hi=trial;
            }
            hi=lo;
        }
        ice=hi;t=(h+latent*ice)/c;
        if(ice<.01){diam=0;peakIce=0;return;}
        double frac=ice/q[W];
        if(old<.01)diam=5+14*(1-stir);
        if(ice>old){
            double growth=(ice-old)/q[W];
            double size=25+55*(1-stir);
            if(peakIce<.42)diam+= (size-diam)*rate(8*growth);
            else diam*=cbrt(ice/max(old,.01));
        }else if(frac<peakIce-.01)diam*=1+.4*(old-ice)/q[W];
        peakIce=max(peakIce,frac);
        diam=min(500,diam);
    }
    void chemistry(double dt,double stir){
        double liquid=max(0,q[W]-ice);
        if(q[U]>0){
            double target=max(0,q[U]-sol(t)*liquid);
            if(q[W]==0)crystal=q[U];
            else if(ice<.01){
                double k=target>crystal?.00035+.006*stir+.02*seed:.03+.09*stir;
                crystal+=(target-crystal)*rate(dt*k);
            }
            crystal=clamp(crystal,0.,(double)q[U]);
        }
        if(cb>0){
            double m4=iv*rate(dt*max(0,t-27.5)*.08),m5=v*rate(dt*max(0,t-33.8)*.055);
            iv-=m4;v-=m5;
            double liquidFat=max(0,cb-iv-v);
            double nuclei=clamp01(80*v/cb);
            double j4=.006*clamp01((27.5-t)/5)*(1-.96*nuclei);
            double j5=clamp01((33.8-t)/6)*(.000043+.0007*stir+.006*nuclei)*clamp01((t-4)/16);
            // Slow nucleation in the working window. Faster bulk solidification below it.
            double growth=liquidFat*rate((j4+j5)*dt*(.018+.982*clamp01((26-t)/4)));
            if(j4+j5>0){iv+=growth*j4/(j4+j5);v+=growth*j5/(j4+j5);}
            // Shear disperses seeds in the working window. Excess temperature erases the network.
            double window=clamp01((t-23)/3)*clamp01((34-t)/2);
            network+=(1-network)*rate(.026*dt*stir*window*clamp01(40*v/cb));
            network*=exp(-dt*.06*max(0,t-33.8));
        }
        if(dairy>0){
            double drive=clamp01((5.2-ph())/.6);
            acidGel+=(1-acidGel)*rate(dt*.018*drive*(1+.25*min(1,ionic())));
        }
    }
    double modulus(){return cb<=0?0:pow(clamp01((iv+v)/cb),2)*(97.6+329.4*network)*clamp01(cb/(.28*mass()));}
    void subset(Cell dst,int k,double f){
        if(k==W)for(int j=0;j<8;j++){double d=taste[j]*f;taste[j]-=d;dst.taste[j]+=d;}
        if(k==U||k==R)for(int j=0;j<5;j++)if((j==1)==(k==U)){
            double moved=tr[j]*f;dst.tr[j]+=moved;tr[j]-=moved;
        }
        if(k==W){double m=ice*f;if(m>0)dst.diam=(dst.diam*dst.ice+diam*m)/(dst.ice+m);
            dst.ice+=m;ice-=m;dst.peakIce=max(dst.peakIce,peakIce);}
        if(k==U){dst.crystal+=crystal*f;crystal*=1-f;}
        if(k==R){dst.acid+=acid*f;acid*=1-f;}
        if(k==P){
            double m=dairy*f;
            if(m>0)dst.acidGel+=(acidGel-dst.acidGel)*m/(dst.dairy+m);
            dst.dairy+=m;dairy*=1-f;
        }
        if(k==F){
            double m=cb*f;
            if(m>0)dst.network+=(network-dst.network)*m/(dst.cb+m);
            dst.cb+=m;dst.iv+=iv*f;dst.v+=v*f;cb*=1-f;iv*=1-f;v*=1-f;
        }
    }
    void validate(){
        require(ice>=0&&ice<=q[W]+1e-5&&crystal>=0&&crystal<=q[U]+1e-5&&iv>=0&&v>=0&&iv+v<=cb+1e-5&&cb<=q[F]+1e-5&&acid<=q[R]+1e-5&&dairy<=q[P]+1e-5&&Double.isFinite(activity()+network+ph()+diam));
    }
    long[] q=new long[K];
    double t=20,gel,den,soft,brown,burn;
    long mass(){return q[W]+q[F]+q[P]+q[S]+q[U]+q[N]+q[R];}
    double cap(){double n=0;for(int i=0;i<K;i++)n+=cp[i]*q[i];return n;}
    void add(int i,long mg,double temp){
        if(mg<=0)return;
        t+=(temp-t)*(mg*cp[i]/(cap()+mg*cp[i]));q[i]+=mg;
    }
    void heat(double j){double c=cap();if(c>0)t+=j/c;}
    void react(double dt){react(dt,0);}
    void react(double dt,double cut){
        double hydration=clamp01(q[W]/(1.+1.4*q[S]));
        double step=q[S]==0?0:(1-gel)*rate(.14*dt*clamp01((t-55)/28)*hydration);
        gel+=step;
        if(step!=0)heat(-step*q[S]*.009);
        double salt=q[N]/(1.+q[W]);
        if(q[P]>0)den+=(1-den)*setStep(t,salt,dt);
        soft+=(1-soft)*rate(.003*dt*clamp01((t-70)/25)*hydration*(1+2*clamp01(cut)));
        long mg=mass();
        double dry=clamp01(1-q[W]/(.65*mg+1));
        if(origin!=null)rx.step(t,dt,gel,1-dry,q[P]>0,q[S]>0,q[U]>0);
        brown+=dt*dry*clamp01((t-108)/55)*clamp01((q[P]+q[S]+q[U]*3.)/(1+mg*.15));
        burn+=dt*dry*max(0,t-175)/65;
    }
 }
 static long move(Cell a,Cell b,int k,long qty){
    long m=min(a.q[k],max(0,qty));if(m==0)return 0;
    if(k==S)b.gel+=(a.gel-b.gel)*m/(b.q[S]+m);
    if(k==P)b.den+=(a.den-b.den)*m/(b.q[P]+m);
    if(a.origin!=null){
        if(b.origin==null)b.origin=new Matter411.Stock();
        b.rx.mix(a.rx,k,(double)m/(b.q[k]+m));
        a.origin.move(b.origin,k,m,a.q[k]);
        if(k==W)for(int j=7;j<10;j++)a.origin.marker(b.origin,j,(double)m/a.q[k]);
    }
    a.subset(b,k,(double)m/a.q[k]);b.add(k,m,a.t);a.q[k]-=m;return m;
 }
 static void portion(Cell a,Cell b,double f){portion(a,b,f,-1);}
 static void portion(Cell a,Cell b,double f,long offset){
    double ratio=f*a.mass()/(1e-15+b.mass()+f*a.mass());
    b.soft+=(a.soft-b.soft)*ratio;b.brown+=(a.brown-b.brown)*ratio;b.burn+=(a.burn-b.burn)*ratio;
    if(offset<0){
        for(int i=0;i<K;i++)move(a,b,i,round(a.q[i]*f));
        return;
    }
    // A weighed serving rounds once over the entire shell + core, not once per nutrient.
    long previous=round(offset*f);
    for(int i=0;i<K;i++){
        offset+=a.q[i];
        long total=round(offset*f);
        move(a,b,i,total-previous);
        previous=total;
    }
 }
 static void exchange(Cell a,Cell b,double conductance,double dt){
    double ca=a.cap(),cb=b.cap();if(min(ca,cb)<=0)return;
    double c=ca*cb/(ca+cb),q=(a.t-b.t)*c*rate(dt*conductance/c);
    a.t+=-q/ca;b.t+=q/cb;
 }
 static final class Body {
    Thermal30 thermal;
    double saltQuota411;
    // Game freshness follows the food, not the vessel. It never recovers on reheating.
    double freshness=1;
    void age(double seconds,double temperature){
        long m=mass();
        if(m==0)return;
        double moist=clamp01((q(W)/(double)m-.12)/.60);
        double rate=temperature<0?.008:temperature<8?.10:temperature<15?.35:temperature<50?1:.18;
        double exposure=seconds*rate*(.06+.94*moist)*(1+.45*damage);
        freshness*=exp(-exposure/43200.);
    }
    Matter411.Stock notes411;
    final double[] notes=new double[7]; // last four are relative spice markers
    // A thin representative crust within the shell. Relative strength and fracture proxies.
    double crust,crustAw=1,crustWater=1,damage22,previousLoss;
    void texture(double dt,double env){
        if(mm<=0)return;
        Cell a=shell;
        long outer=a.mass(),inner=core.mass();
        if(outer+inner==0)return;
        double delta=max(0,evaporated-previousLoss);previousLoss=evaporated;
        double eligible=clamp01((a.q[S]+a.q[P])/(1.+.3*outer));
        double hot=clamp01((max(patch,a.t)-103)/35);
        double dried=clamp01(evaporated/((outer+inner)*.14+1));
        crust+=(1-crust)*rate(dt*.065*hot*dried*eligible);
        double dry=max(1,outer-a.q[W]);
        double eq=min(2,a.q[W]/dry);
        if(crust<.0001)crustWater=eq;
        else {
            double wet=clamp01(core.q[W]/(.7*inner+1));
            double inflow=(.00062+.00032*damage)*wet*(1-hot);
            double capillary=clamp01(coverWater/(dry+.01));
            crustWater+=(eq-crustWater)*rate((.004+.030*capillary)*dt*(1-hot))+inflow*dt;
            crustWater*=exp(-dt*.12*hot-delta/(dry*.12));
            crustWater=clamp(crustWater,0.,min(2,eq*12));
        }
        double d=crustWater;
        crustAw=(d<.0065?.076*d/.0065:d<.029?.076+.134*(d-.0065)/.0225:1-.79*exp(-9*(d-.029)))*a.awAt(max(.001,a.q[W]));
    }
    double crisp(){return crust*clamp01((.75-crustAw)/.27)*(1-damage22);}
    // Normalized peak stress for a plate and work to first fracture under a linear ramp
    double breakStrain(){return .012+.16*crustAw;}
    double elastic(){return crust*(1-damage22)*(.045+.955*pow(1-crustAw,2));}
    double breakWork(){return .5*elastic()*pow(breakStrain(),2);}
    double hardness(){return pow(shell.ice/(1.+shell.q[W]),2)/(1+air)+shell.modulus()/427+.3*shell.acidGel;}
    double toughness(){return crust*(.08+.92*crustAw)*(1-damage22);}
    void bite(double strain){
        require(strain>=0&&strain<=1);
        double limit=breakStrain();
        if(crust>0&&strain>limit)damage22+=(1-damage22)*rate((strain-limit)/.025);
    }
    void hold(double seconds,double temp,double stir,double dt){
        require(seconds>0&&seconds<=86400&&temp>=-45&&temp<=100&&stir>=0&&stir<=1&&mm==0&&mass()>0);
        Cell a=shell;
        int n=(int)ceil(seconds/dt);double h=seconds/n;
        for(int i=0;i<n;i++){
            double gain=(temp-a.t)*rate((.009+.018*stir)*h)*a.cap();
            a.energy+=gain;a.heat(gain);a.freeze(stir,h);a.chemistry(h,stir);
            if(a.ice>0&&stir>0){
                double foam=clamp01(24.*a.q[P]/mass())*clamp01((.95-a.ice/a.q[W])/.42);
                air+=(foam-air)*rate(h*.009*stir);
            }
            for(int j=3;j<notes.length;j++)notes[j]*=exp(-h*.0015*clamp01((a.t-30)/70));
            if(a.t>0&&a.ice==0)air*=exp(-h*.003);
        }
    }
    Cell shell=new Cell(),core=new Cell();
    double hotSeconds,frySeconds,contactDuty=1,turnRate,orientation=1;
    String lastFace;
    double otherPatch=20;
    String layerId;
    String product="";
    long aspicWater,aspicProtein;
    double liquid414=-1;
    double locked409;
    Engine.Link407 above,below;
    int placed=-1;
    int family=-1;
    double dewCarry,bridgeCarry,saltCarry,sugarCarry;
    long condensate;
    double bias,localT,contactArea,airArea,contactIntegral;
    final double[] location=new double[3];
    double simmer40;
    double released,whipped,inversion,viscosity,coverWater,stuck,film,patch=20,toast,charred,mm,damage,air,emul,contact,clumps,coat,absorbed,evaporated,retro,aroma,work,tension,net,lock;
    boolean prepared;
    double prepDamage;
    long prepWaterBath;
    double[] residual=new double[22];
    Bubble18 bubbles=new Bubble18();
    Emulsion16 liquid=new Emulsion16(0,0);
    Body(double d){mm=d;}
    long mass(){return shell.mass()+core.mass();}
    long q(int i){return shell.q[i]+core.q[i];}
    long count(int i,double n){double v=n+residual[i];long m=(long)v;residual[i]=v-m;return m;}
    double active(){return mm==0?1:clamp01(2.5/mm);}
    void mixTo(Body b,double f){mixTo(b,f,false);}
    void mixTo(Body b,double f,boolean weighed){
        double transferred=mass()*f,ratio=transferred/(transferred+b.mass()+1e-12);
        b.freshness+=(freshness-b.freshness)*ratio;
        b.crust+=(crust-b.crust)*ratio;b.crustWater+=(crustWater-b.crustWater)*ratio;b.crustAw+=(crustAw-b.crustAw)*ratio;
        b.damage22+=(damage22-b.damage22)*ratio;b.previousLoss+=previousLoss*f;previousLoss*=1-f;
        b.damage+=(damage-b.damage)*ratio;b.prepDamage+=(prepDamage-b.prepDamage)*ratio;b.prepared|=prepared;
        long prepMoved=round(prepWaterBath*f);b.prepWaterBath+=prepMoved;prepWaterBath-=prepMoved;
        b.coat+=(coat-b.coat)*ratio;b.clumps+=(clumps-b.clumps)*ratio;
        b.emul+=emul*f; emul*=1-f;
        for(int j=0;j<notes.length;j++){b.notes[j]+=notes[j]*f;notes[j]*=1-f;}
        b.aroma+=aroma*f;aroma*=1-f;
        b.air+=air*f;air*=1-f;
        b.coverWater+=coverWater*f;coverWater*=1-f;b.film+=film*f;film*=1-f;b.absorbed+=absorbed*f;absorbed*=1-f;
        b.liquid.drops+=liquid.drops*f;liquid.drops*=1-f;
        b.liquid.cream+=liquid.cream*f;liquid.cream*=1-f;
        b.retro+=(retro-b.retro)*ratio;
        b.patch+=(patch-b.patch)*ratio;b.toast+=(toast-b.toast)*ratio;b.charred+=(charred-b.charred)*ratio;if(net>0||b.net==0)b.net+=(net-b.net)*ratio;b.lock+=(lock-b.lock)*ratio;
        b.released+=released*f;released*=1-f;b.evaporated+=evaporated*f;evaporated*=1-f;b.bubbles.small+=bubbles.small*f;bubbles.small*=1-f;
        b.bubbles.medium+=bubbles.medium*f;bubbles.medium*=1-f;
        b.bubbles.large+=bubbles.large*f;bubbles.large*=1-f;
        b.bubbles.pores+=bubbles.pores*f;bubbles.pores*=1-f;
        long offset=weighed?shell.mass():-1;
        portion(shell,b.shell,f,weighed?0:-1);
        portion(core,b.mm==0?b.shell:b.core,f,offset);
    }
    void knead(double h,double input,double rest){
        Mechanics19 m=new Mechanics19(h);m.work=work;m.tension=tension;m.damage=damage;
        m.knead(input);m.relax(rest);work=m.work;tension=m.tension;net=m.measure().net();
    }
    void gas(double ml){
        bubbles.step(ml,0,0,20,0,.54,.94);
    }
    double pores(){return bubbles.pores+(bubbles.small+bubbles.medium+bubbles.large)*.54*Bubble18.expand(min(99,core.t),.94);}
    void diffuse(Cell a,Cell b,int k,int slot,double r){
        if(min(a.q[W],b.q[W])==0)return;
        if(k==U&&thermal instanceof Material32 m&&m.flowMode()){
            double amount=(a.dissolved()*b.q[W]-b.dissolved()*a.q[W])/(a.q[W]+b.q[W]);
            long mg=count(slot,amount*r);
            if(mg>0)Flow37.dissolved(a,b,mg);
            if(mg<0)Flow37.dissolved(b,a,-mg);
            return;
        }
        double eq=(a.q[k]*(double)b.q[W]-b.q[k]*(double)a.q[W])/(a.q[W]+b.q[W]);
        long x=count(slot,eq*r);
        if(x>0)move(a,b,k,x);else move(b,a,k,-x);
    }
    double solids(){return (shell.q[S]*shell.gel+core.q[S]*core.gel+shell.q[P]*shell.den+core.q[P]*core.den)/(1.+mass());}
    double thick(){return clamp01(1-exp(-6*solids()-2*liquid.drops/(1.+mass())-1.8*q(U)/(1.+mass())));}
    void syncOil(){
        Cell a=shell;
        liquid.water=a.q[W];liquid.oil=a.q[F];liquid.yolk=emul;
        if(liquid.drops+liquid.cream>a.q[F]){
            double z=a.q[F]/(liquid.drops+liquid.cream);liquid.drops*=z;liquid.cream*=z;
        }
    }
    void phases(double dt,double stir){
        syncOil();
        Cell a=shell;
        if(a.q[W]>0&&a.q[F]>0){
            if(stir>.1)liquid.mix(dt,0,3.5,.65*stir);else liquid.rest(dt);
        }
        if(a.q[W]>0&&a.q[P]>0&&stir>.6){
            double target=7*clamp01(9.*a.q[P]/mass())/(1+50.*a.q[F]/mass())*(1-a.den);
            air+=(target-air)*rate(dt*.016*stir);
        }else air*=exp(-dt*.001*(1-a.den));
    }
    void removeVapor(Engine e,long m){
        if(m<=0)return;
        shell.heat(-2.26*m);
        e.vaporJ+=m*(2.26+cp[W]*shell.t);
        if(e.tracker!=null)shell.origin.move(e.tracker.cloud,W,m,shell.q[W]);
        shell.q[W]-=m;e.vapor+=m;evaporated+=m;
    }
    void evaporate(Engine e){
        Cell a=shell;
        if(a.t<=e.boiling()||a.q[W]==0)return;
        long m=e.flash(a);
        if(e.device!=null && e.device.covered()){
            // Condensate returns to the vessel; latent heat escapes via the lid.
            long returned=round(.88*m);
            a.heat(-2.26*returned);
            m-=returned;
        }
        removeVapor(e,m);
    }
    void step(Engine e,Body bath,double temp,double stir,double dt){
        long initialMg=mass();
        if(initialMg==0)return;
        Cell a=shell,b=core;
        Water36 water36=thermal instanceof Material32 m36?m36.water:null;
        boolean in=!e.steam409&&below==null&&bath!=null&&bath!=this&&bath.mass()>0;
        Cell l=in?bath.shell:null;
        double size=max(.1,mm),fac=active(),g=initialMg*.001;
        double poreVolume=mm>0&&!(thermal instanceof PanLayers31)?pores():0;
        double heat=e.panMode?0:(mm==0?.10:.075*pow(fac,.72))*(.55+.65*stir);
        double cut=clamp01(prepDamage),leak=1+2*cut;
        double surroundings=temp;
        if(in){
            double wet=clamp01(l.q[W]/(initialMg*.5+1)),oil=clamp01(l.q[F]/(initialMg*.6+1));
            exchange(a,l,g*fac*(.07+.50*wet+.18*oil)*(1+stir),dt);
            surroundings+=(l.t-temp)*max(wet,oil);
            heat*=1-max(wet,oil);
            if(l.q[W]>0){
                double r=rate(dt*(.005+.018*stir)*fac*leak);
                diffuse(l,a,N,0,r);diffuse(l,a,U,1,r*.72);
                double cap=max(0,2.1*q(S)+.35*q(P)-q(W));
                if(water36==null)move(l,a,W,count(2,cap*rate(dt*.006*fac*clamp01((l.t-45)/40))));
                move(a,l,S,count(3,a.q[S]*rate(dt*.00032*a.gel*fac*(1+stir)*leak)));
                move(a,l,P,count(4,a.q[P]*rate(dt*.00022*(1-a.den)*fac*leak)));
                double flow=rate(dt*.009*fac*(1+stir));
                long solidMg=mass(),bathMg=bath.mass();
                double x=(aroma*bathMg-bath.aroma*solidMg)/(solidMg+bathMg)*flow;
                aroma-=x;bath.aroma+=x;
                a.diffuseTaste(l,r);if(!(thermal instanceof Material32))b.diffuseTaste(a,r*.35);
                for(int j=0;j<notes.length;j++){
                    double d=water36!=null&&water36.flow!=null?Flow37.exchange(this,bath,j,flow)
                            :(notes[j]*bathMg-bath.notes[j]*solidMg)/(solidMg+bathMg)*flow;
                    if(j>=3)Matter411.exchange(notes411,bath.notes411,7+j,d,notes[j],bath.notes[j]);
                    notes[j]-=d;bath.notes[j]+=d;
                }
            }
            if(l.q[W]==0&&l.q[F]>0&&water36!=null&&water36.flow!=null){
                double flow=rate(dt*.009*fac*(1+stir));
                for(int j=0;j<notes.length;j++){
                    double d=Flow37.exchange(this,bath,j,flow);
                    if(j>=3)Matter411.exchange(notes411,bath.notes411,7+j,d,notes[j],bath.notes[j]);
                    notes[j]-=d;bath.notes[j]+=d;
                }
            }
            if(l.q[F]>0){
                double film=max(0,mass()*.038*fac-a.q[F]*.55);
                this.film+=move(l,a,F,count(5,film*rate(dt*.24)));
            }
            if(l.q[P]>0&&stir>0&&l.q[W]>0){
                double bind=rate(dt*stir*.05*(1-l.den));
                double delta=(1-coat)*bind*clamp01(l.q[P]/(.02*mass()+1));
                coat+=delta;
                double captured=min(.2,delta*.26*mass()/(1+l.mass()));
                for(int k=0;k<K;k++)move(l,a,k,count(12+k,l.q[k]*captured));
            }
            if(l.t>75&&q(F)>0&&l.q[W]>0)move(a,l,F,count(6,a.q[F]*rate(dt*.00025)));
        }
        if(!e.panMode)a.t+=(temp-a.t)*rate(dt*heat*g/max(.1,a.cap()));
        evaporate(e);
        if(mm>0){
            if(!e.steam409&&thermal instanceof Material32 layers&&layers.face!=null)
                layers.contact(this,bath.shell,dt,stir);
            if(water36!=null){
                if(!e.steam409&&below==null)water36.step(this,bath.shell,dt,e.load36);
                else water36.prepare(dt,e.load36);
            }
            if(thermal instanceof PanLayers31 grid)grid.conduct(this,dt);
            else{
                double phi=poreVolume/(poreVolume+g/1.14);
                exchange(a,b,g*4.6/(size*size)*(1-.46*phi)*(1+.7*stir),dt);
            }
            if(!(thermal instanceof Material32)){
                double saltD=9.2e-10*exp(.018*(min(100,a.t)-20))*(1+damage+1.4*a.soft);
                double r=rate(dt*saltD*1e6*12/(size*size));
                diffuse(a,b,N,7,r);diffuse(a,b,U,8,.7*r);
                double target=.30+(.10*b.den*clamp01(q(P)/(mass()*.14+1)));
                double water=(target*q(W)-a.q[W])*rate(dt*(.006*fac+.004*stir));
                long mw=count(9,water);
                if(mw>0)move(b,a,W,mw);else move(a,b,W,-mw);
                if(b.t>e.boiling()&&b.q[W]>0){
                    double excess=(b.t-e.boiling())*b.cap();b.heat(-excess);a.heat(excess);
                }
            }
            // Cumulative loss of holding capacity, bounded by structure, not a constant leak.
            double muscle=clamp01((q(P)/(double)mass()-.10)*12)*clamp01(1-4.*q(S)/mass());
            double denature=(a.q[P]*a.den+b.q[P]*b.den)/(1.+q(P));
            double shrink=muscle*denature*clamp01((b.t-46)/34);
            if(thermal instanceof Material32 m&&m.axis!=0)
                shrink*=retentionFactor(100.*q(N)/mass());
            // Cut tissue releases a bounded fraction of its moisture as it softens.
            double capacityLoss=.37*shrink+.15*cut*a.soft*(1-muscle);
            double free=max(0,capacityLoss*(q(W)+released+evaporated)-released-evaporated);
            long loss=water36!=null?0:count(10,free*rate(dt*.023*(.5+fac)*leak));
            if(loss>0){
                Cell dest=bath!=null?bath.shell:e.juice();
                long outer=move(a,dest,W,min(a.q[W]/2,loss));
                long inner=thermal instanceof Material32?0:move(b,dest,W,loss-outer);
                released+=outer+inner;
                if(bath!=null&&dest==bath.shell)prepWaterBath+=outer+inner;
            }
            double suction=max(0,.19*evaporated-absorbed);
            film=min(film,a.q[F]);
            if(!(thermal instanceof Material32)&&(temp<80||a.t>125)){
                long oil=move(a,b,F,count(11,min(film,suction)*rate(dt*(temp<80?.09:.001))));
                absorbed+=oil;film-=oil;
            }
            // Dry contact spots can be hotter than a moist shell. Diagnostic, no extra energy flux.
            double exposed=clamp01(evaporated/(.14*mass()+1))*(1-.70*stir);
            double eq=a.t+exposed*max(0,surroundings-a.t);
            if(turnRate>0){
                double swap=.5*(patch-otherPatch)*rate(dt*turnRate);
                patch-=swap;otherPatch+=swap;
                otherPatch+=(a.t-otherPatch)*rate(dt*.4);
            }
            patch+=(eq-patch)*rate(dt*.4);
            toast+=dt*clamp01((patch-110)/60)*exposed;
            charred+=dt*max(0,patch-175)/50*exposed;
            if(q(S)>0)clumps=clamp01(clumps+(1-clumps)*dt*.025*a.gel*(1-stir)*clamp01(a.q[W]/(a.mass()*.6+1))-clumps*rate(dt*stir*(.08+coat*.6)));
            contact+=dt*(1-stir*.65);
            if(bubbles.small+bubbles.medium+bubbles.large>0){
                double fixed=rate(dt*.028*clamp01((b.t-60)/6)*(.5*b.gel+.5*b.den));
                bubbles.step(0,dt/3500,dt*(1+3*(1-net))*1e-4,min(99,b.t),fixed,.54,.94);
                lock+=(1-lock)*fixed;
            }
        }else phases(dt,stir);
        evaporate(e);
        a.freeze(stir,dt);a.chemistry(dt,stir);a.react(dt,cut);
        if(!(thermal instanceof Material32)){b.freeze(0,dt);b.chemistry(dt,0);b.react(dt,cut);}
        texture(dt,temp);
        if(e.meal40&&in&&l.q[W]>0&&l.t>=85&&l.t<=105&&a.t>=60)simmer40+=dt;
        if(a.t>=60)hotSeconds+=dt;
        if(a.t>=60&&e.panMode&&(e.spatial?localT:e.panT)>=145)frySeconds+=dt*contactDuty;
        if(q(S)>0){
            double t=mm>0?b.t:a.t;
            retro+=(1-retro)*rate(dt*.00003*clamp01((30-t)/25)*max(a.gel,b.gel));
            retro*=exp(-dt*.05*clamp01((t-55)/20));
        }
        double baseRate=.0015*clamp01((a.t-30)/70);
        double keep=exp(-dt*baseRate);
        for(int j=0;j<notes.length;j++){
            double before411=notes[j];
            if(j==4&&notes[j]>0&&e.panMode&&e.area29>0){
                // Clove proxy: relative pure eugenol pressure. Clamp to fitted interval.
                double k=max(351.6,min(526.7,a.t+273.15));
                double ratio=pow(10,2463.351*(1/(373.15-42.226)-1/(k-42.226)));
                notes[j]*=exp(-dt*baseRate*ratio);
            }else notes[j]*=keep;
            if(j>=3&&notes411!=null&&before411>0)
                notes411.marker(e.tracker.out,7+j,1-notes[j]/before411);
        }
        aroma*=exp(-dt*.0015*clamp01((a.t-30)/70));
    }
 }
 static final class Engine {
    Station435 station;
    Process435 process;
    Device435 device;
    Transport436 transport;
    Craft43 craft;
    Mill50 mill;
    Structure50 structure;
    Pieces52 pieces;
    Boil51 boil;
    Extract43 extract;
    double boiling(){return device==null?100:device.boiling;}
    Matter411 tracker;
    boolean calibrated411,tissue413;
    long drySalt411;
    double seasoningCarry411;
    // Only dry NaCl explicitly added to the pan. A wet bath uses Flow37 instead.
    void season411(Body[] groups,double stir,double h){
        Cell pan=groups[0].shell;
        if(pan.q[W]>0){drySalt411=0;seasoningCarry411=0;return;}
        drySalt411=min(drySalt411,pan.q[N]);
        if(drySalt411==0||steam409)return;
        double area=0;
        for(int i=1;i<groups.length;i++)area+=groups[i].contactArea;
        if(area<=0)return;
        double renewal=stir+hz402*fraction402;
        seasoningCarry411+=drySalt411*rate(h*(.012+.15*renewal)*min(1,area/area29));
        long target=min(drySalt411,(long)seasoningCarry411);
        seasoningCarry411-=floor(seasoningCarry411);
        if(target==0)return;
        long pending=target;
        for(int i=1;i<groups.length;i++){
            Body b=groups[i];
            b.saltQuota411+=target*b.contactArea/area;
            long whole=min(pending,(long)max(0,floor(b.saltQuota411)));
            deposit411(b,pan,whole);
            pending-=whole;
        }
        while(pending-->0){
            Body best=null;
            for(int i=1;i<groups.length;i++){
                Body b=groups[i];
                if(b.contactArea>0&&(best==null||b.saltQuota411>best.saltQuota411))best=b;
            }
            deposit411(best,pan,1);
        }
    }
    void deposit411(Body b,Cell pan,long n){
        b.saltQuota411-=n;
        Cell c=b.shell;
        long room=max(0,(long)(.36*max(0,c.q[W]-c.bound()-c.ice))-c.q[N]);
        drySalt411-=move(pan,c,N,min(room,n));
    }
    int mask; boolean clean=true;
    Map<String,Body> all=new LinkedHashMap<>();
    long[] input=new long[K];long vapor;
    double clock;
    Cell juice(){return station==null?all.computeIfAbsent("_juice",k->new Body(0)).shell:body("main").shell;}
    Body body(String id){return Objects.requireNonNull(all.get(id),id);}
    Body create(String id,double mm){
        require(mm>=0&&mm<=200&&all.size()<128&&!all.containsKey(id)&&id.matches("[a-zA-Z0-9_]+"));
        Body b=new Body(mm);all.put(id,b);return b;
    }
    void add(String id,String key,double grams,double mm,double t){
        addPart(id,key,grams,mm,t,0,1);
    }
    long[] carry414;
    String source414;
    void import414(String[] p){
        require(tracker!=null&&p.length==13&&p[2].matches("[a-zA-Z0-9_]+"));
        long[] q=new long[K];
        long mg=0;
        for(int i=0;i<K;i++){
            q[i]=Long.parseLong(p[6+i]);require(q[i]>=0&&q[i]<=100000000);
            mg+=q[i];
        }
        require(mg>0&&mg<=100000000);
        double liquid=num(p,5);
        require(liquid>=0&&liquid<=1);
        carry414=q;source414=p[2]+"@aspic";
        try{add(p[1],"aspic",mg/1000.,num(p,3),num(p,4));}
        finally{carry414=null;source414=null;}
        body(p[1]).liquid414=liquid;
    }
    void prep434(String[] p){
        require(p.length==6);
        Body b=body(p[1]);
        long water=Long.parseLong(p[2]),salt=Long.parseLong(p[3]);
        double penetration=num(p,4),damage=num(p,5);
        require(water>=0&&water<=100000000&&salt>=0&&salt<=100000000);
        require(penetration>=0&&penetration<=1&&damage>=0&&damage<=1);
        require(b.mm>0&&b.mass()>0&&b.thermal==null&&b.family<0);
        b.prepared=true;
        b.prepDamage=1-(1-b.prepDamage)*(1-damage);
        b.damage=1-(1-b.damage)*(1-damage);
        if(water>0){
            mask|=1;
            long shell=round(.3*water);
            addPrep(b,W,shell,water-shell);
        }
        if(salt>0){
            mask|=2;
            long core=round(salt*.7*penetration);
            addPrep(b,N,salt-core,core);
        }
    }
    void addPrep(Body b,int k,long shell,long core){
        addPrep(b.shell,k,shell);addPrep(b.core,k,core);
    }
    void addPrep(Cell c,int k,long mg){
        if(mg<=0)return;
        double temp=c.t;
        freshJ+=mg*cp[k]*temp;
        c.add(k,mg,temp);
        input[k]+=mg;
        if(tracker!=null){
            String src=tracker.serial+"@"+(k==W?"water":"salt");
            if(c.origin==null)c.origin=new Matter411.Stock();
            c.origin.add(src,k,mg);
            tracker.input.add(src,k,mg);
        }
    }
    void addPart(String id,String key,double grams,double mm,double t,int index,int parts){
        require((grams>=.01||carry414!=null)&&grams<=100000&&t>=0&&t<=300);
        double[] v=Objects.requireNonNull(library.get(key),key);
        mask|=switch(key){case "water"->1;case "salt"->2;case "msg"->4;case "skim"->8;case "sugar"->16;case "vanilla"->32;case "cocoa"->64;case "cocoaButter"->256;default->128;};
        int tag=switch(key){case "msg"->0;case "sugar"->1;case "vanilla"->2;case "citric"->3;case "caffeine"->4;default->-1;};
        Body b=all.containsKey(id)?body(id):create(id,mm);
        require(b.mm==mm);
        long batchMg=round(grams*1000),mg=(batchMg+index)/parts,left=mg;
        double fraction=mg/(double)(b.mass()+mg);
        b.clumps+=(v[7]*.85-b.clumps)*fraction;
        b.emul+=mg*v[8];
        int spice=switch(key){
            case "jp17063"->3;case "jp17062"->4;case "jp17067"->5;
            case "jp17077","jp06238"->6;default->-1;
        };
        if(calibrated411&&id.equals("main")&&key.equals("salt")&&b.shell.q[W]==0)drySalt411+=mg;
        if(tracker!=null){
            if(index==0)tracker.id=carry414!=null?source414:(++tracker.serial)+"@"+key;
            if(b.notes411==null)b.notes411=new Matter411.Stock();
            if(spice>=0){
                b.notes411.add(tracker.id,7+spice,mg/1000.);
                tracker.input.add(tracker.id,7+spice,mg/1000.);
            }
        }
        if(spice>=0)b.notes[spice]+=mg/1000.;
        double cumulative=0;
        for(int i=0;i<K;i++){
            cumulative+=v[i];long x=i==K-1?left:(round(batchMg*cumulative/100)+index)/parts-(mg-left);
            if(carry414!=null)x=carry414[i];
            left-=x;input[i]+=x;
            if(key.equals("aspic")||key.equals("stock409")){
                if(i==W)b.aspicWater+=x;
                if(i==P)b.aspicProtein+=x;
            }
            long shell=mm==0?x:round(.3*x);
            for(Cell c:new Cell[]{b.shell,b.core}){
                long amount=c==b.shell?shell:x-shell;
                // Incoming ingredients start with the same zero denaturation as a fresh body.
                if(i==P&&amount>0)c.den*=c.q[P]/(double)(c.q[P]+amount);
                if(i==S&&amount>0)c.gel+=(v[7]-c.gel)*amount/(c.q[i]+amount);
                double[] v24=tasteDB.get(key);
                if(tracker!=null){
                    if(c.origin==null)c.origin=new Matter411.Stock();
                    c.origin.add(tracker.id,i,amount);tracker.input.add(tracker.id,i,amount);
                    if(v24!=null)for(int j=0;j<3;j++){
                        c.origin.add(tracker.id,7+j,v24[j]*amount);
                        tracker.input.add(tracker.id,7+j,v24[j]*amount);
                    }
                }
                if(v24!=null)for(int j=0;j<8;j++)c.taste[j]+=v24[j]*amount;
                freshJ+=amount*(cp[i]*t+(i==S?.009*v[7]:0));
                c.add(i,amount,t);if(tag>=0)c.tr[tag]+=amount;
                if(i==P)c.dairy+=amount*v[9];
                if(i==F)c.cb+=amount*v[10];
                if(i==R)c.acid+=amount*v[11];
                if(i==U)c.crystal+=amount*v[12];
                if(v.length>13){
                    if(i==U)c.tr[1]+=amount*v[13];
                    if(i==R)c.tr[3]+=amount*v[14];
                }
            }
        }
    }
    void heat(String list,String medium,double seconds,double temp,double stir,double step){
        require(seconds>0&&seconds<=20000&&temp>=0&&temp<=500&&stir>=0&&stir<=1&&step>0);
        Body bath=medium.equals("-")?null:body(medium);
        require(bath==null||bath.mm==0);
        Body[] items=list.equals("-")?new Body[0]:Arrays.stream(list.split(",")).map(this::body).toArray(Body[]::new);
        require(new HashSet<>(Arrays.asList(items)).size()==items.length&&!Arrays.asList(items).contains(bath));
        int n=(int)ceil(seconds/(temp>105?step/10:step));
        for(int i=0;i<n;i++)tick(items,bath,temp,stir,seconds/n);
    }
    void tick(Body[] items,Body bath,double t,double s,double dt){
        if(bath!=null)bath.step(this,null,t,s,dt);
        for(Body z:items)z.step(this,bath,t,s,dt);
        clock+=dt;
    }
    // Surface dressing. The component quantities, including topping water, remain in the ledger.
    void dress(String from,String target,double fraction){
        Body src=body(from),dst=body(target);
        require(src!=dst&&src.mm==0&&dst.mm>0&&fraction>0&&fraction<=1);
        long w=src.q(W);long m=src.mass();
        src.mixTo(dst,fraction);
        dst.coverWater+=w-src.q(W);
        dst.coat=clamp01(dst.coat+(m-src.mass())/(.25*dst.mass()+1));
    }
    void oven(String names,double sec,double temp,double dt){
        require(sec>0&&sec<=14400&&temp>=100&&temp<=500);
        var a=Arrays.stream(names.split(",")).map(this::body).toArray(Body[]::new);
        require(new HashSet<>(Arrays.asList(a)).size()==a.length);
        Kitchen20.Zone[] z=new Kitchen20.Zone[a.length];
        for(int i=0;i<a.length;i++){
            var x=a[i];require(x.mm>0&&x.mass()>0);
            double cap=min(x.q(W),x.coverWater)*.001;
            double dry=(x.mass()-x.q(W))*.001;
            double water=x.q(W)*.001-cap;
            z[i]=new Kitchen20.Zone(dry,water,cap,x.mm,x.shell.t,x.core.t,x.net,x.bubbles);
            z[i].gel=x.core.gel;z[i].set=x.core.den;z[i].lock=x.lock;
        }
        int n=(int)ceil(sec/dt);double h=sec/n;
        var env=new Kitchen20.Heat(temp,false,0);
        for(int j=0;j<n;j++){
            for(var zone:z){
                // vent mobile gas exceeding a strain-limited expansion before thermal lock
                double expander=.54*Bubble18.expand(min(zone.core,99),.94);
                double limit=max(0,zone.mass()*(.75+3*zone.net)-zone.gas.pores)/expander;
                double v=zone.mobile();
                if(v>limit){
                    double f=limit/v;
                    zone.gas.small*=f;zone.gas.medium*=f;zone.gas.large*=f;zone.gas.escaped+=v-limit;
                }
                zone.step(env,h);
            }
            for(int i=1;i<z.length;i++){
                var x=z[i-1];var y=z[i];double c=x.mass(),d=y.mass();
                double flow=(x.skin-y.skin)*c*d/(c+d)*rate(.012*h);
                x.skin-=flow/c;y.skin+=flow/d;
            }
        }
        for(int i=0;i<a.length;i++){
            Body x=a[i];var u=z[i];u.audit();
            long evap=min(x.q(W),round(u.evap*1000)),first=min(x.shell.q[W],evap);
            x.shell.q[W]-=first;x.core.q[W]-=evap-first;x.evaporated+=evap;vapor+=evap;
            x.coverWater=round(u.cover*1000);
            x.shell.t=u.skin;x.core.t=u.core;x.lock=u.lock;
            if(x.q(S)>0){x.core.gel=u.gel;x.shell.gel=max(x.shell.gel,u.gel);}
            if(x.q(P)>0){x.core.den=u.set;x.shell.den=max(x.shell.den,u.set);}
            x.shell.brown+=u.brown;x.shell.burn+=u.burn;x.bubbles=u.gas;
        }
        clock+=sec;
    }
    // Power-limited pan node. Ambient exchange occurs here, not twice in the parcel.
    double panCap,panT=20,resistance,adhesion;
    void pan(double kg,double cpMetal,double t,double r,double stick){
        require(kg>0&&cpMetal>0&&t>=0&&t<=500&&r>=0&&stick>=0);
        panCap=kg*cpMetal;panT=t;resistance=r;adhesion=stick;
    }
    void fry(String names,String medium,double seconds,double watts,double stir,double dt){
        require(panCap>0&&watts>=0&&watts<=10000&&seconds>0&&seconds<=3600&&stir>=0&&stir<=1);
        Body bath=body(medium);require(bath.mm==0);
        Body[] items=Arrays.stream(names.split(",")).map(this::body).toArray(Body[]::new);
        require(!Arrays.asList(items).contains(bath)&&new HashSet<>(Arrays.asList(items)).size()==items.length);
        int n=(int)ceil(seconds/(dt/10));double h=seconds/n;
        double total=bath.mass();for(var b:items)total+=b.mass();
        for(int j=0;j<n;j++){
            panT+=h*(watts-4*(panT-20))/panCap;
            require(panT<=550);
            for(int k=-1;k<items.length;k++){
                Body b=k<0?bath:items[k];Cell x=b.shell;
                if(x.mass()==0)continue;
                double conductance=42*(.15+.85*b.mass()/total)*(.5+.7*stir)/(1+resistance*1500);
                double c=x.cap()*panCap/(x.cap()+panCap),heat=(panT-x.t)*c*rate(h*conductance/c);
                panT-=heat/panCap;x.heat(heat);b.evaporate(this);
                b.stuck+=h*adhesion*clamp01((panT-90)/80)*(1-stir)*clamp01((x.q[P]+x.q[S])/(1.+x.mass()));
            }
            panMode=true;
            tick(items,bath,panT,stir,h);panMode=false;
        }
    }
    boolean panMode;
    void whip(Body x,double sec){
        require(x.mm==0&&x.mass()>0&&sec>=0&&sec<3600&&abs(x.shell.t-10)<.01);
        double fat=x.q(F)/(double)x.mass();
        require(fat>=.36&&fat<=.400001);
        double a=(fat-.36)/.04,k=1.70814361-.27792271*a;
        double[] p={1./270,k,(1.3-.26*a)/rate(k),9*log((1.3-.26*a)/(.76-.37*a)),.014+(fat*100-30)*.034/15,5.3,1,
          .9747625*x.q(F),.1885875*x.q(F),.015325*x.q(F)};
        var cream=new Dairy17(p);
        x.whipped+=sec;cream.advance(x.whipped);clock+=sec;
        x.air=cream.air;x.inversion=cream.inversion;x.viscosity=cream.mu;
    }
    void separate(Body src,String id){
        require(src.mm==0&&src.inversion>0);
        Body dst=create(id,0);
        double fat=src.q(F)*src.inversion;
        move(src.shell,dst.shell,F,round(fat*.9747625));
        move(src.shell,dst.shell,W,round(fat*.1885875));
        long solids=src.mass()-src.q(W)-src.q(F);
        for(int i=P;i<K;i++)move(src.shell,dst.shell,i,round(fat*.015325*src.q(i)/max(1.,solids)));
        src.whipped=src.air=src.viscosity=src.inversion=0;
    }
    void strain(Body src,String id,double pass){
        require(src.mm==0&&pass>=0&&pass<=1);
        Body dst=create(id,0);
        for(int i=0;i<K;i++){
            double f=switch(i){case S->pass;case R->src.shell.acid>0?1:pass;case P->1-max(src.shell.den,src.shell.acidGel)*(1-pass);default->1;};
            move(src.shell,dst.shell,i,round(src.q(i)*f));
        }
        dst.emul=src.emul;src.emul=0;dst.aroma=src.aroma;src.aroma=0;
        dst.liquid=src.liquid;src.liquid=new Emulsion16(0,0);
    }
    // For long extruded strands at constant boiling temperature. Uses the v2.0 sorption law.
    void boil(Body x,Body bath,double sec,double dt){
        require(x.mm>0&&x.mm<=10&&bath.mm==0&&x.q(S)>0&&bath.shell.t>=95&&sec>0&&sec<=10800);
        var z=new Kitchen20.Zone(.001*(x.mass()-x.q(W)),x.q(W)*.001,0,x.mm,x.shell.t,x.core.t,x.net,x.bubbles);
        var env=new Kitchen20.Heat(100,true,bath.q(W)*.001);
        z.gel=x.core.gel;z.set=x.core.den;z.lock=x.lock;
        int n=(int)ceil(sec/dt);double h=sec/n;
        long ing=0,lost=0,cg=0;
        for(int j=0;j<n;j++){
            z.step(env,h);
            long take=round(z.taken*1000),inner=round(z.centerGain*1000),out=round(z.lost*1000);
            move(bath.shell,x.shell,W,take-ing);move(x.shell,x.core,W,inner-cg);
            long k=move(x.shell,bath.shell,S,out-lost);move(x.core,bath.shell,S,out-lost-k);
            ing=take;lost=out;cg=inner;
            x.diffuse(bath.shell,x.shell,N,0,rate(h*.014));
            x.diffuse(x.shell,x.core,N,7,rate(h*.04/(x.mm*x.mm)));
            x.diffuse(bath.shell,x.shell,U,1,rate(h*.009));
            x.diffuse(x.shell,x.core,U,8,rate(h*.026/(x.mm*x.mm)));
        }
        z.audit();x.bubbles=z.gas;x.core.t=z.core;x.shell.t=z.skin;
        x.core.gel=x.shell.gel=z.gel;x.core.den=x.shell.den=z.set;x.lock=z.lock;
        clock+=sec;
    }
    void audit(){
        if(station!=null){station.audit();return;}
        for(Body b:all.values()){b.shell.validate();b.core.validate();}
        for(int k=0;k<K;k++){
            long m=k==W?vapor:0;
            for(Body b:all.values()){
                require(b.shell.q[k]>=0&&b.core.q[k]>=0&&Double.isFinite(b.core.t+b.shell.t+b.pores()+b.aroma+b.air));
                m+=b.q(k);
            }
            if(m!=input[k])throw new AssertionError("component "+k+" diff "+(m-input[k]));
        }
    }
    // One shared liquid phase. Alternate traversal to avoid always giving the
    // first solid first access to the available coating.
    boolean reverse;
    // NIST JANAF at 400 K, cal/mol/K converted to J/kg/K.
    double freshJ,vaporJ;
    static double enthalpy(Cell a){
        return a.cap()*a.t+.009*a.q[S]*a.gel-.33355*a.ice;
    }
    double storedJ(){
        double result=0;
        for(Body b:all.values())result+=enthalpy(b.shell)+enthalpy(b.core);
        if(dynamic409)for(Surface408 x:surfaces)result+=x.latent();
        return result;
    }
    double balance(){
        return freshJ+energyIn-lossJ-panCap*(panT-startT)-storedJ()-vaporJ;
    }
/** Equal radial widths. Absolute temperatures, lumped heat capacity per annulus. */
static class Rings404 {
    static final double[] w={1./9,3./9,5./9};
    final double[] t=new double[3],flux=new double[3],load=new double[3];
    final double g,cap,loss,mid,centre;
    double peak,back;
    Rings404(boolean iron,double area,double capacity,double temp,double mm,double c,double m){
        require(mm>=.2&&mm<=20&&c>=0&&m>=0&&c+m<=1);
        cap=capacity;loss=80*area;centre=c;mid=m;
        g=2*PI*(iron?80.2:237)*mm*.001;
        Arrays.fill(t,temp);
    }
    double mean(){return t[0]*w[0]+t[1]*w[1]+t[2]*w[2];}
    void advance(double watts,double h){
        // Explicit interface exchange with substeps for thin/light capacity combinations.
        int n=max(1,(int)ceil(h*(12*g+loss)/cap*2));
        double step=h/n;
        for(int j=0;j<n;j++){
            double a=g*(t[0]-t[1]),b=2*g*(t[1]-t[2]);
            t[0]+=step*((watts*centre-a)/w[0]-loss*(t[0]-20))/cap;
            t[1]+=step*((watts*mid+a-b)/w[1]-loss*(t[1]-20))/cap;
            t[2]+=step*((watts*(1-centre-mid)+b)/w[2]-loss*(t[2]-20))/cap;
        }
        Arrays.fill(flux,0);
    }
    double contact(double coverage,double stir){
        double remain=coverage,weighted=0;
        for(int i=0;i<3;i++){
            double share=min(w[i],max(0,remain));
            remain-=share;
            load[i]=stir*w[i]+(1-stir)*share/coverage;
            weighted+=load[i]*t[i];
        }
        return weighted;
    }
    void transfer(double k,double temp){
        for(int i=0;i<3;i++)flux[i]+=load[i]*k*(t[i]-temp);
    }
    void finish(double target){
        for(int i=0;i<3;i++)t[i]-=flux[i]/(cap*w[i]);
        require(abs(mean()-target)*cap<.0001);
        peak=max(peak,max(t[0],max(t[1],t[2])));
    }
}

    Rings404 rings;
    // A link represents one interface, not an additional mass inventory.
    static final class Link407 {
        Body lower,upper;
        double contact=1;
        double strength,joules,carry,saltCarry,sugarCarry;
        long water,salt,sugar;
        boolean active=true;
        Link407(Body l,Body u){
            lower=l;upper=u;l.above=this;u.below=this;
        }
        void detach(){
            active=false;lower.above=null;upper.below=null;
        }
        void reverse(){
            Body tmp=lower;lower=upper;upper=tmp;
            joules=-joules;water=-water;salt=-salt;sugar=-sugar;
            carry=-carry;saltCarry=-saltCarry;sugarCarry=-sugarCarry;
        }
        static double binder(Cell c){
            double wet=clamp01(c.q[W]/(.35*c.mass()+1));
            return wet*clamp01((c.q[P]*c.den+c.q[S]*c.gel)/(.15*c.mass()+1));
        }
        void update(double h,double stir,double toss){
            Cell a=lower.shell,b=upper.shell;
            double area=min(weight(lower),weight(upper))*.001*contact;
            double hot=clamp01((min(a.t,b.t)-35)/35);
            double glue=max(binder(a),binder(b));
            strength+=(1-strength)*rate(h*(.003+.06*hot)*glue*(1-stir)/(1+toss));
            strength*=exp(-h*(.08*stir+.025*toss));
            double k=area*(180+320*strength);
            double reduced=a.cap()*b.cap()/(a.cap()+b.cap());
            double q=(a.t-b.t)*reduced*rate(h*k/reduced);
            a.heat(-q);b.heat(q);joules+=q;
            double x=max(0,a.q[W]-a.bound()-a.ice),y=max(0,b.q[W]-b.bound()-b.ice);
            x*=1-lower.locked409;y*=1-upper.locked409;
            double da=max(1,a.mass()-a.q[W]),db=max(1,b.mass()-b.q[W]);
            carry+=(x*db-y*da)/(da+db)*rate(h*contact*(.008+.022*strength));
            long request=(long)carry;carry-=request;
            if(request==0)return;
            int sign=request>0?1:-1;
            Cell src=sign==1?a:b,dst=sign==1?b:a;
            long n=min(abs(request),(long)min(src.mass()-1,sign==1?x:y));
            if(n<=0)return;
            double f=sign*n/(double)src.q[W];
            saltCarry+=f*src.q[N];sugarCarry+=f*src.dissolved();
            long s=move(src,dst,N,min(max(0,(long)(sign*saltCarry)),src.mass()-n-1));
            long u=Flow37.dissolved(src,dst,min(max(0,(long)(sign*sugarCarry)),src.mass()-n-1));
            saltCarry-=(long)saltCarry;sugarCarry-=(long)sugarCarry;
            salt+=sign*s;sugar+=sign*u;
            water+=sign*move(src,dst,W,n);
        }
    }
    // Two skins share one seam. Pressure is a stress proxy, not a gas inventory.
    boolean dynamic409,steam409;
    double lift409,bite409;
    static double melt409(double t){
        // Integrated triangular DSC peak. Peak and support from porcine gelatin.
        if(t<=28)return 0;
        if(t>=37)return 1;
        if(t<31.9)return (t-28)*(t-28)/(9*3.9);
        return 1-(37-t)*(37-t)/(9*5.1);
    }
    final ArrayList<Surface408> surfaces=new ArrayList<>();
    final class Surface408 {
        final String kind;
        final Body outer,inner,base;
        final double seal,pieces;
        double cover,kPa,peak,drip,wick,saltCarry,sugarCarry;
        long leaked,absorbed;
        boolean broken;
        double melted,gas,tagLost,tagLeak,previousW=-1,limit409,volume;
        double latent(){return melted*inner.aspicProtein*.012+gas*2.26;}
        double retained(){return min(inner.q(W),max(0,inner.aspicWater-tagLost));}
        void track(){
            double w=inner.q(W);
            if(previousW>w){
                double tag=max(0,inner.aspicWater-tagLost);
                double held=tag*(1-melted);
                tagLost+=min(tag,max(tag-w,(previousW-w)*max(0,tag-held)/max(1,previousW-held)));
            }
            previousW=w;
        }
        void phase(double h){
            track();
            double old=latent(),t=inner.core.t;
            melted=inner.aspicProtein==0?(inner.aspicWater>0?1:0):max(melted,melt409(t+(inner.liquid414>=0?2.43:0)));
            inner.locked409=clamp01(retained()*(1-melted)/max(1,inner.q(W)));
            // Free headspace in mL. Vapor remains a subset of the filling water.
            volume=inner.mass()*.00008*(1+kPa/100);
            double eq=pressure(t)*100*volume/(.4615*(273.15+t));
            gas=min(inner.q(W),gas+((broken?0:eq*cover*seal)-gas)*rate(3*h));
            inner.shell.heat(old-latent());
        }
        void report409(){
            double w=retained();
            System.out.println("#phase409,"+inner.layerId+","+melted+","+gas+","+volume+","+latent()+","+inner.aspicWater+","+w+","+tagLeak+","+limit409+","+lift409+","+bite409+","+pieces);
        }
        Surface408(String op,double tight,double count){
            pieces=count;
            kind=op;seal=tight;outer=top407;inner=outer.below.lower;
            if(inner.liquid414>=0){melted=inner.liquid414;if(dynamic409)freshJ+=latent();}
            base=kind.equals("pour408")?null:bottom407;
            refresh();
        }
        double face(Body skin,Body food){
            return clamp01(skin.mass()*food.mm/(food.mass()*skin.mm));
        }
        Link407 edge(Body b,Body other){
            if(b.above!=null&&b.above.upper==other)return b.above;
            if(b.below!=null&&b.below.lower==other)return b.below;
            return null;
        }
        void refresh(){
            Link407 a=edge(outer,inner);
            cover=a==null?0:face(outer,inner);
            if(a!=null)a.contact=cover;
            if(base!=null){
                Link407 b=edge(base,bottomFood);
                double f=b==null?0:face(base,bottomFood);
                if(b!=null)b.contact=f;
                cover=min(cover,f);
            }
        }
        final Body bottomFood=bottom407.above==null?null:bottom407.above.upper;
        long liquid(Cell src,Cell dst,long request){
            long n=min(request,(long)max(0,min(src.mass()-1,src.q[W]-src.bound()-src.ice)));
            if(n<=0)return 0;
            double f=n/(double)src.q[W];
            saltCarry+=src.q[N]*f;sugarCarry+=src.dissolved()*f;
            move(src,dst,N,min(src.mass()-1-n,(long)saltCarry));
            Flow37.dissolved(src,dst,min(src.mass()-1-n,(long)sugarCarry));
            saltCarry-=floor(saltCarry);sugarCarry-=floor(sugarCarry);
            return move(src,dst,W,n);
        }
        void tick(Body bath,double h){
            Cell a=outer.shell,b=inner.shell;
            if(kind.equals("pour408")&&outer.below!=null&&outer.below.lower==inner){
                double dry=max(0,b.mass()-b.q[W]);
                double room=max(0,1.25*dry-b.q[W]);
                wick+=room*cover*rate(.055*h)*(1-.85*a.den);
                absorbed+=liquid(a,b,(long)wick);wick-=floor(wick);
            }
            if(!kind.equals("wrap408"))return;
            if(cover==0)broken=true;
            if(dynamic409)phase(h);
            double t=inner.core.t;
            double target=max(0,pressure(t)-pressure(20))*100*seal*cover*.28;
            if(dynamic409&&volume>0)
                target=max(0,gas*.4615*(273.15+t)/volume-100*pressure(20))*.28;
            kPa+=((broken?0:target)-kPa)*rate(h*(broken?3:.4));
            peak=max(peak,kPa);
            double radius=sqrt(inner.mass()/inner.mm/PI/pieces);
            double limit=2*outer.mm*(105+155*min(a.gel,base.shell.gel))*(.15+.85*seal*seal)/radius;
            limit409=limit;
            if(kPa>limit)broken=true;
            double gap=broken?.85:1-cover*seal;
            drip+=max(0,b.q[W]-b.bound()-b.ice)*rate(h*.052*gap*(1+kPa/15));
            double held=dynamic409?retained()*(1-melted):0;
            long request=(long)min(drip,max(0,inner.q(W)-held-gas));
            double fraction=dynamic409?max(0,retained()-held)/max(1,inner.q(W)-held):0;
            long drained=liquid(b,bath.shell,request);
            leaked+=drained;drip-=floor(drip);
            if(dynamic409){
                tagLeak+=fraction*drained;tagLost+=fraction*drained;
                previousW=inner.q(W);
            }
        }
        void report(){
            refresh();
            if(dynamic409&&kind.equals("wrap408"))report409();
            System.out.println("#surface408,"+kind+","+outer.layerId+","+inner.layerId+","+cover+","+kPa+","+peak+","+broken+","+leaked+","+absorbed+","+seal);
        }
    }
    final ArrayList<Link407> links=new ArrayList<>();
    Body bottom407,top407;
    final ArrayList<Body> order407=new ArrayList<>();
    void restack407(){
        require(!order407.isEmpty());
        // Preserve intact interfaces. Broken ones leave their transfers in the ledger.
        for(int i=1;i<order407.size();i++){
            Body a=order407.get(i-1),b=order407.get(i);
            if(a.above==null){
                require(b.below==null);
                links.add(new Link407(a,b));
            }else require(a.above.upper==b);
        }
        bottom407=order407.get(0);top407=order407.get(order407.size()-1);
    }
    void stack407(String id,boolean under){
        Body b=body(id);require(auto406&&b.mm>0&&b.layerId==null);
        b.layerId=id;
        int pos=under&&bottom407!=null?order407.indexOf(bottom407):order407.size();
        order407.add(pos,b);
        if(top407==null)bottom407=top407=b;
        else if(under){links.add(new Link407(b,bottom407));bottom407=b;}
        else {links.add(new Link407(top407,b));top407=b;}
    }
    void flip407(){
        require(top407!=null);
        for(Body b:all.values())if(b.layerId!=null){
            Link407 old=b.below;b.below=b.above;b.above=old;
        }
        for(Link407 l:links)if(l.active)l.reverse();
        Collections.reverse(order407);
        top407=order407.get(order407.size()-1);bottom407=top407;
        while(bottom407.below!=null)bottom407=bottom407.below.lower;
    }
    void shear407(double force){
        require(force>=0&&force<=1);
        for(Link407 l:links)if(l.active&&(force==1||force>l.strength))l.detach();
        for(Surface408 x:surfaces){
            x.refresh();
            if(x.kind.equals("wrap408")&&x.cover==0)x.broken=true;
        }
        // New additions land on the component containing the old top.
        bottom407=top407;
        while(bottom407!=null&&bottom407.below!=null)bottom407=bottom407.below.lower;
    }
    boolean spatial,auto406;
    // Keep material cells intact. Once co-located, a family has one shared
    // contact distribution and one thermally coupled surface.
    final ArrayList<Body[]> families=new ArrayList<>();
    int joined;
    double gasEnergy,returnedJ;
    long returned,emitted406,bridged,saltBridge,sugarBridge;
    void regroup(){
        for(Body[] family:families){
            if(family[0].placed<0)continue;
            double maxBias=0;
            for(Body b:family)maxBias=max(maxBias,b.bias);
            if(maxBias>.01)continue;
            for(Body b:family){b.bias=0;b.placed=-1;}
            joined++;
        }
    }
    void couple406(double h){
        for(Body[] family:families)if(family[0].placed<0){
            double heat=0,cap=0;
            for(Body b:family){double c=b.shell.cap();heat+=c*b.shell.t;cap+=c;}
            if(cap<=0)continue;
            // Mobile water per dry mg drives a conservative contact-film exchange.
            Body donor=null,receiver=null;
            double lo=Double.POSITIVE_INFINITY,hi=-1;
            for(Body b:family){
                Cell a=b.shell;
                double ratio=max(0,a.q[W]-a.bound()-a.ice)/max(1,a.mass()-a.q[W]);
                if(ratio>hi){donor=b;hi=ratio;}
                if(ratio<lo){receiver=b;lo=ratio;}
            }
            if(hi>lo){
                Cell a=donor.shell,b=receiver.shell;
                double u=max(1,a.mass()-a.q[W]),v=max(1,b.mass()-b.q[W]);
                double want=donor.bridgeCarry+(hi-lo)*u*v/(u+v)*rate(.10*h);
                donor.bridgeCarry=want-floor(want);
                long n=(long)min(want,max(0,min(a.mass()-1,a.q[W]-a.bound()-a.ice)));
                if(n>0){
                    double f=(double)n/a.q[W];
                    donor.saltCarry+=a.q[N]*f;
                    donor.sugarCarry+=a.dissolved()*f;
                    long salt=move(a,b,N,min((long)donor.saltCarry,a.mass()-1-n));
                    long sugar=Flow37.dissolved(a,b,min((long)donor.sugarCarry,a.mass()-1-n));
                    donor.saltCarry-=floor(donor.saltCarry);
                    donor.sugarCarry-=floor(donor.sugarCarry);
                    saltBridge+=salt;sugarBridge+=sugar;
                    bridged+=move(a,b,W,n);
                }
            }
            double mean=heat/cap;
            for(Body b:family)b.shell.heat((mean-b.shell.t)*b.shell.cap()*rate(h));
        }
    }
    void condense(Body[] groups,double h){
        double live=trapped+cloudMg;
        if(live<1)return;
        double partial=clamp01(cloudMg/(area29*.02*598000));
        if(partial<=pressure(0))return;
        double dew=64.848+1435.264/(4.6543-log10(partial))-273.15;
        double enthalpy=gasEnergy/live;
        double total=0;
        for(Body b:groups)total+=weight(b);
        for(Body b:groups){
            Cell a=b.shell;
            if((steam409?b.below!=null&&b.above!=null:b.above!=null)||a.mass()==0||a.t>=dew||cloudMg<1||enthalpy<=cp[W]*dew)continue;
            double area=weight(b)*min(.001,area29/total);
            double request=b.dewCarry+5500*area*h*max(0,partial-pressure(a.t));
            b.dewCarry=request-floor(request);
            long n=(long)min(min(request,cloudMg),a.cap()*(dew-a.t)/(enthalpy-cp[W]*dew));
            if(n<=0)continue;
            double q=n*enthalpy;
            if(tracker!=null)tracker.cloud.move(a.origin,W,n,(long)tracker.cloud.total(W));
            a.add(W,n,0);a.heat(q);
            cloudMg-=n;vapor-=n;gasEnergy-=q;vaporJ-=q;
            returned+=n;returnedJ+=q;b.condensate+=n;
            partial=clamp01(cloudMg/(area29*.02*598000));
            if(partial<=pressure(0))break;
            dew=64.848+1435.264/(4.6543-log10(partial))-273.15;
        }
    }
    final double[] demand=new double[3];
    // Area already includes the alpha2 shadow correction. Only restrict
    // additional crowding if local demand exceeds physical plate area.
    void distribute(Body[] groups,double footprint,double total,double packed,double flight,double stir,double h){
        Arrays.fill(demand,0);
        for(Body b:groups){
            double mobile=loose402(b,groups[0]);
            b.bias*=exp(-h*(stir+hz402*fraction402)*mobile);
            double base=footprint*weight(b)/total;
            double top=base*(1-mobile+mobile*packed);
            double lifted=base*mobile*packed*flight;
            b.contactArea=(top-lifted)*(b.below==null?1:1-b.below.contact);
            b.airArea=(top+lifted)*(b.above==null?1:1-b.above.contact);
            for(int i=0;i<3;i++){
                b.location[i]=(1-b.bias)*rings.load[i]+(b.placed==i?b.bias:0);
                demand[i]+=b.location[i]*b.contactArea;
            }
        }
    }
    void localize(Body b){
        double f=0;
        for(int i=0;i<3;i++){
            double weight=b.location[i]*min(1,area29*Rings404.w[i]/max(1e-20,demand[i]));
            rings.load[i]=weight;f+=weight;
        }
        b.localT=0;
        for(int i=0;i<3;i++){
            rings.load[i]/=f;
            b.localT+=rings.load[i]*rings.t[i];
        }
        b.airArea=max(0,b.airArea-b.contactArea*(1-f));
        b.contactArea*=f;
    }
    boolean iron404;
    double trapped,escaped;
    boolean meal40;
    // Independent switches for the paired alpha2/3 experiments.
    boolean plume,retain,renew;
    double coupling=1,liftSeconds,grossJ,rejectedJ,cloudMg,peakCloud,turns;
    long flash(Cell a){
        // Effective desorption resistance, not a measured boiling point.
        double delay=retain?10*a.bound()/a.q[W]:0;
        return min(a.q[W],(long)(max(0,a.t-boiling()-delay)*a.cap()/2.26));
    }
    double drying(Cell a){
        if(a.q[W]<=0)return 0;
        double mobility=retain?1-a.bound()/a.q[W]:1;
        // Excess vapour in a 2 cm mixing layer; subset of exported water.
        double back=plume?cloudMg/(area29*.02*598000):0;
        if(rings!=null)back=max(back,rings.back);
        return mobility*max(0,pressure(a.t)*a.activity()-.5*pressure(20)-back);
    }
    double hz402, fraction402, rise402;
    double elapsed402, base402, touch402, open402, airborne402;
    // Expected union of independently placed small pieces. Continuous bath
    // and intact slabs retain the old boundary. Bath depth damps lift.
    double loose402(Body b, Body bath){
        if(!meal40||b==bath||b.mm<=0)return 0;
        return clamp01((10-b.mm)/4)*clamp01(1-bath.q(W)*1e-9/(area29*b.mm*.001));
    }
    boolean covered37;
    double load36;
    double startT,area29,energyIn,lossJ,foodJ,surfaceHot;
    double[][] trace=new double[0][];
    void setup29(String metal,double preheat,double kg,double diameter){
        require(kg>=.2&&kg<=10&&diameter>=10&&diameter<=60);
        boolean iron=metal.equals("iron");
        require(iron||metal.equals("aluminum"));
        pan(kg,iron?6.55*4184/55.845:6.16*4184/26.9815386,preheat,0,0);
        iron404=iron;startT=panT;area29=PI*pow(diameter/200,2);
    }
    static double pressure(double t){
        double k=min(373,max(256,t+273.15));
        return pow(10,4.6543-1435.264/(k-64.848)); // bar, Stull
    }
    static double weight(Body b){
        // g per mm approximates projected area at unit density.
        if(b.thermal instanceof Material32 grid&&grid.deform)return .001*b.mass()/b.mm;
        return .001*b.mass()/max(3,b.mm);
    }
    void powerTick(Body[] groups,double watts,double stir,double h){
        if(auto406){condense(groups,h);regroup();couple406(h);}
        if(!links.isEmpty()){
            for(Surface408 x:surfaces)x.refresh();
            for(Link407 l:links)if(l.active)l.update(h,stir,hz402*fraction402);
            if(stir>.5||hz402*fraction402>.4)
                shear407(clamp01((stir-.5)*.55+.15*hz402*fraction402));
        }
        for(Surface408 x:surfaces)x.tick(groups[0],h);
        double priorGas=trapped+cloudMg,priorJ=vaporJ;
        double total=0;
        for(Body b:groups)total+=weight(b);
        require(total>0);
        double footprint=min(area29,total*.001);
        double loose=0;
        if(meal40)for(Body b:groups)loose+=weight(b)*loose402(b,groups[0]);
        double lambda=loose*.001/area29;
        double union=loose>0?-expm1(-lambda)/lambda:1;
        // Normalize against the old already capped area, avoiding double shading.
        double packed=min(1,union*total*.001/footprint);
        if(rings!=null)rings.back=clamp01(trapped/(area29*max(1e-9,.0015*lambda)*598000))*min(1,lambda);
        double flight=fraction402*min(1,hz402*sqrt(8*rise402*.001/9.80665));
        elapsed402+=h;base402+=h*footprint;
        long priorVapor=vapor;
        grossJ+=watts*h;
        double delivered=watts*coupling*(1-min(1,hz402*liftSeconds));
        rejectedJ+=(watts-delivered)*h;
        watts=delivered;
        double loss=4*(panT-20)*area29/.05;
        if(rings!=null){
            rings.advance(watts,h);
            loss=watts-(rings.mean()-panT)*panCap/h;
        }
        energyIn+=watts*h;lossJ+=loss*h;
        panT+=(watts-loss)*h/panCap;
        require(panT<=550);
        double initial=rings==null?panT:rings.contact(footprint/area29,stir),qsum=0;
        if(spatial)distribute(groups,footprint,total,packed,flight,stir,h);
        for(Body b:groups){
            Cell a=b.shell;
            if(a.mass()==0)continue;
            double area=footprint*weight(b)/total;
            double movable=loose402(b,groups[0]);
            double top=area*(1-movable+movable*packed);
            double lifted=area*movable*packed*flight;
            double exposed=top+lifted;
            double projected=area;
            area=top-lifted;
            if(spatial){
                localize(b);
                initial=b.localT;
                if(b.below!=null)b.localT=b.below.contact*b.below.lower.shell.t+(1-b.below.contact)*b.localT;
                area=b.contactArea;exposed=b.airArea;
                b.contactIntegral+=area*h;
            }
            if(steam409&&b!=groups[0]){
                area=0;b.localT=groups[0].shell.t;
                exposed=0;
            }
            b.contactDuty=projected>0?area/projected:0;
            touch402+=area*h;open402+=exposed*h;airborne402+=lifted*h;
            b.turnRate=renew?hz402*fraction402*movable:0;
            if(b.thermal instanceof Material32 grid&&grid.face!=null){
                if(!grid.face.equals(b.lastFace)){b.orientation=1;b.lastFace=grid.face;}
                b.orientation*=exp(-h*b.turnRate);
                boolean down=grid.face.equals("down");
                double share=.5+(down?.5:-.5)*(1-stir)*b.orientation;
                Cell cut=grid.cells[0];
                double cap=cut.cap();
                double input=(initial-cut.t)*cap*rate(h*area*share*1250*(.55+.65*stir)/cap);
                if(rings!=null)rings.transfer(cap*rate(h*area*share*1250*(.55+.65*stir)/cap),cut.t);
                cut.heat(input);qsum+=input;grid.cutJ+=input;grid.energy+=input;
                if(!covered37||cut.t>100)grid.vent(this,exposed*(1-share),h,stir);
                grid.project(b);
                area*=1-share;exposed*=meal40?share:1-share;
            }
            double conductance=area*1250*(.55+.65*stir);
            double cap=a.cap();
            double q=(initial-a.t)*cap*rate(h*conductance/cap);
            if(rings!=null)rings.transfer(cap*rate(h*conductance/cap),a.t);
            a.heat(q);qsum+=q;
            if(b.thermal!=null)b.thermal.energy+=q;
            b.evaporate(this);
            if(!covered37&&a.t>20&&a.q[W]>0){
                double drive=drying(a);
                double mg=exposed*drive*5500*(.6+.4*stir)*h;
                if(b.thermal instanceof Material32 m&&m.water!=null)
                    mg*=1-clamp01(groups[0].q(W)/(double)b.mass());
                long n=min(a.q[W],min((long)((a.t-20)*a.cap()/2.26),b.count(21,mg)));
                b.removeVapor(this,n);
            }
        }
        foodJ+=qsum;panT-=qsum/panCap;
        if(rings!=null)rings.finish(panT);
        panMode=true;
        Body bath=groups[0];
        if(calibrated411)season411(groups,stir,h);
        bath.step(this,null,panT,stir,h);
        for(int i=1;i<groups.length;i++){
            Body item=groups[reverse?groups.length-i:i];
            double prev=item.thermal==null?0:item.thermal.t[0];
            item.step(this,bath,spatial?item.localT:panT,stir,h);
            if(item.thermal instanceof PanLayers31 grid)grid.finish(item,h,prev);
        }
        if(meal40)bath.syncOil();
        if(plume){
            double tau=(steam409?18:.35)*(1+lambda)/(1+stir+hz402*fraction402);
            double emitted=vapor-priorVapor;
            if(rings!=null){
                // Two gas volumes: interstitial air and the ventilated layer above.
                double depth=.003*lambda;
                double poreVol=area29*depth*.5;
                double held=min(598000*poreVol,trapped+emitted);
                emitted+=trapped-held;
                double fraction=rate(h*(.0000399/max(1e-10,depth*depth)+stir+hz402*fraction402));
                double exchange=(held-cloudMg*poreVol/(area29*.02))*fraction/(1+poreVol/(area29*.02));
                trapped=held-exchange;
                emitted+=exchange;
            }
            cloudMg=min(area29*.02*598000,(cloudMg+min(0,emitted))*exp(-h/tau)+max(0,emitted));
            escaped=vapor-trapped-cloudMg;
            if(tracker!=null){
                long live=(long)tracker.cloud.total(W);
                tracker.cloud.move(tracker.out,W,max(0,live-round(trapped+cloudMg)),live);
            }
            if(auto406){
                long generated=vapor-priorVapor;
                emitted406+=generated;
                double pool=priorGas+generated;
                gasEnergy=pool>0?(gasEnergy+(vaporJ-priorJ))*((trapped+cloudMg)/pool):0;
                require(emitted406-returned==vapor&&gasEnergy>=-1e-6&&gasEnergy<=vaporJ+1e-5);
            }
            peakCloud=max(peakCloud,cloudMg);
        }
        if(renew)turns+=hz402*fraction402*h;
        if(dynamic409)for(Surface408 x:surfaces)if(x.kind.equals("wrap408"))x.track();
        reverse=!reverse;panMode=false;
        clock+=h;
        if(panT>=145)surfaceHot+=h;
    }
    void power29(double seconds,double watts,double stir,double dt){
        require(area29>0&&seconds>0&&seconds<=3600&&watts>=0&&watts<=10000&&stir>=0&&stir<=1);
        Body[] groups=all.values().toArray(Body[]::new);
        int n=(int)ceil(seconds/min(.025,dt/10));
        double h=seconds/n;
        trace=new double[min(n,120)+1][3];
        for(Body item:groups)if(item.thermal!=null)item.thermal.trace.clear();
        int j=0;
        for(int i=0;i<=n;i++){
            if(i==(int)round(j*(double)n/(trace.length-1))){
                trace[j++]=new double[]{clock,panT,vapor};
                for(Body item:groups)if(item.thermal instanceof PanLayers31 grid)grid.sample(item);
            }
            if(i<n)powerTick(groups,watts,stir,h);
        }
        require(abs(energyIn-lossJ-foodJ-panCap*(panT-startT))<1e-4);
        require(abs(balance())<.001);
    }
    void pan28(double seconds,double temp,double stir,double dt){
        require(seconds>0&&seconds<=20000&&temp>=-45&&temp<=500&&stir>=0&&stir<=1);
        Body bath=body("main");
        Body[] solids=all.values().stream().filter(b->b.mm>0).toArray(Body[]::new);
        int n=(int)ceil(seconds/(temp>105?dt/10:dt));
        double h=seconds/n;
        for(int i=0;i<n;i++){
            bath.step(this,null,temp,stir,h);
            for(int j=0;j<solids.length;j++)
                solids[reverse?solids.length-1-j:j].step(this,bath,temp,stir,h);
            reverse=!reverse;
        }
        clock+=seconds;
    }
    void command(String line,double dt){
        String[] p=line.trim().split("\\s+");
        switch(p[0]){
            case "vessel28"->create("main",0);
            case "grid30"->{
                Body b=body(p[1]);
                b.thermal=new Thermal30(b,Integer.parseInt(p[2]),Integer.parseInt(p[3]),num(p,4));
                if(tissue413)b.thermal.tissue(p[5],b);
            }
            case "env30"->{
                double seconds=num(p,1);
                for(Body b:all.values())if(b.thermal!=null)
                    b.thermal.advance(b,seconds,num(p,2),num(p,3),num(p,4));
                clock+=seconds;
            }
            case "split33"->{
                Body b=body(p[1]);
                require(b.thermal instanceof Material32);
                ((Material32)b.thermal).split(b,p[2]);
            }
            case "dynamics409"->{
                dynamic409=true;steam409=p[1].equals("steam");
                lift409=num(p,2);bite409=num(p,3);
            }
            case "wrap408","coat408","pour408"->surfaces.add(new Surface408(p[0],num(p,1),num(p,2)));
            case "layer407"->stack407(p[1],p[2].equals("under"));
            case "restack407"->restack407();
            case "flip407"->flip407();
            case "peel407"->shear407(num(p,1));
            case "tissue413"->tissue413=true;
            case "calibrate411"->calibrated411=true;
            case "trace411"->{
                require(auto406);tracker=new Matter411();
                Body main=body("main");
                main.notes411=new Matter411.Stock();main.shell.origin=new Matter411.Stock();
            }
            case "auto406"->{require(spatial);auto406=true;}
            case "scatter406"->{
                int n=Integer.parseInt(p[6]);
                require(auto406&&n>=2&&n<=3);
                Body[] family=new Body[n];
                for(int k=0;k<n;k++){
                    String id=p[1]+"_"+k;
                    addPart(id,p[2],num(p,3),num(p,4),num(p,5),k,n);
                    Body b=family[k]=body(id);
                    b.placed=k;b.bias=1;b.location[k]=1;b.family=families.size();
                }
                families.add(family);
            }
            case "spatial405"->{require(rings!=null);spatial=true;}
            case "place405"->{
                Body b=body(p[1]);
                int i=Integer.parseInt(p[2]);
                require(spatial&&b.mm>0&&i>=0&&i<3);
                b.placed=i;b.bias=1;
                Arrays.fill(b.location,0);b.location[i]=1;
            }
            case "rings404"->{
                require(meal40&&rings==null&&plume);
                rings=new Rings404(iron404,area29,panCap,panT,num(p,1),num(p,2),num(p,3));
            }
            case "model403"->{
                require(meal40);
                coupling=num(p,1);liftSeconds=num(p,2);
                require(coupling>=0&&coupling<=1&&liftSeconds>=0&&liftSeconds<=1);
                plume=num(p,3)==1;retain=num(p,4)==1;renew=num(p,5)==1;
            }
            case "toss402"->{
                hz402=num(p,1);fraction402=num(p,2);rise402=num(p,3);
                require(meal40&&!covered37&&hz402>=0&&hz402<=5&&fraction402>=0&&fraction402<=1&&rise402>=0&&rise402<=300);
            }
            case "meal40"->meal40=true;
            case "cover37"->covered37=true;
            case "press36"->{
                load36=num(p,1);require(load36>=0&&load36<=100);
                for(Body b:all.values())if(b.thermal instanceof Material32 m&&m.water!=null)
                    m.water.prepare(0,load36);
            }
            case "flow37","meat37","water36","muscle36","couple31","cells32","shape34","plane35","normal35"->{
                Body b=body(p[1]);
                require(area29>0&&b.mm>0&&b.thermal==null);
                b.thermal=!p[0].equals("couple31")?new Material32(b,Integer.parseInt(p[2])):new PanLayers31(b,Integer.parseInt(p[2]));
                if(b.thermal instanceof Material32 m){
                    if(calibrated411&&p.length>3){
                        m.sugar411=true;
                        m.pork411=p[3].equals("pork");
                    }
                    m.axis=p[0].equals("plane35")?1:p[0].equals("normal35")?2:0;
                    if(p[0].endsWith("36")||p[0].endsWith("37")){
                        if(tissue413&&p.length>3)m.tissue(p[3],b);
                        m.water=new Water36(m,b,p[0].equals("muscle36")||p[0].equals("meat37"));
                        if(p[0].endsWith("37"))m.water.flow=new Flow37(m.water,p[3]);
                        m.water.prepare(0,load36);
                        if(m.water.meat)m.axis=1;
                    }
                    m.deform=m.axis!=0||p[0].equals("shape34");
                }
            }
            case "setup29"->setup29(p[1],num(p,2),num(p,3),num(p,4));
            case "power29"->power29(num(p,1),num(p,2),num(p,3),dt);
            case "pan28"->pan28(num(p,1),num(p,2),num(p,3),dt);
            case "hold"->{body(p[1]).hold(num(p,2),num(p,3),num(p,4),dt);clock+=num(p,2);}
            case "bite"->body(p[1]).bite(num(p,2));
            case "seed"->{double seed=num(p,2);require(seed>=0&&seed<=1);body(p[1]).shell.seed=seed;}
            case "whip"->whip(body(p[1]),num(p,2));
            case "separate"->separate(body(p[1]),p[2]);
            case "strain"->strain(body(p[1]),p[2],num(p,3));
            case "press"->{
                Body b=body(p[1]);double r=num(p,2);require(r>=0&&r<=1);
                b.bubbles.escaped+=r*(b.bubbles.small+b.bubbles.medium+b.bubbles.large);
                b.bubbles.small*=1-r;b.bubbles.medium*=1-r;b.bubbles.large*=1-r;
                b.clumps+=(1-b.clumps)*r;
            }
            case "boil"->boil(body(p[1]),body(p[2]),num(p,3),dt);
            case "pan"->pan(num(p,1),num(p,2),num(p,3),num(p,4),num(p,5));
            case "fry"->fry(p[1],p[2],num(p,3),num(p,4),num(p,5),dt);
            case "dress"->dress(p[1],p[2],num(p,3));
            case "oven"->oven(p[1],num(p,2),num(p,3),dt);
            case "carry414"->import414(p);
            case "add"->{
                add(p[1],p[2],num(p,3),num(p,4),num(p,5));
                if(process!=null){
                    process.add(station.name,p[2],num(p,3));
                    transport.add(body(p[1]),p[2],num(p,3),p[6],p[7]);
                    craft.add(body(p[1]),p[2],p[6],p[7]);
                    structure.add(body(p[1]),p[2],p[6],p[7]);
                    extract.add(body(p[1]),p[2],num(p,3),p[6],p[7]);
                }
            }
            case "use435"->{
                if(station==null){
                    station=new Station435(this);process=new Process435(this);device=new Device435(this);
                    transport=new Transport436(this);
                    craft=new Craft43(this);
                    mill=new Mill50(this);
                    structure=new Structure50(this);
                    pieces=new Pieces52(this);
                    boil=new Boil51(this);
                    extract=new Extract43(this);
                }
                station.use(p[1],p.length==3?p[2]:"");device.select();
            }
            case "move435"->{process.move(p[1],p[2]);station.move(p[1],p[2]);}
            case "wash435"->station.wash(p[1]);
            case "drain435"->{process.drain(p[1],num(p,2));extract.drain(p[1],num(p,2));station.drain(p[1],num(p,2));}
            case "fiber43"->craft.fiber(p[1],p[2]);
            case "rub43"->{craft.rub(p[1],num(p,2),num(p,3));device.advance(num(p,3),dt,null);}
            case "coat43"->craft.coat(p[1],p[2],num(p,3),p[4]);
            case "process50"->{
                mill.process(p[1],p[2],num(p,3),dt);
                body(p[2]).product=switch(p[1]){
                    case "grind"->"mince";case "churn"->"butter";case "curdle"->"cheese";
                    case "press","strain"->"pomace";case "dry"->"dried";default->p[1];};
                switch(p[1]){
                    case "press"->body("main").product="juice";
                    case "strain"->body("main").product="puree";
                    case "churn"->body("main").product="skim";
                    case "curdle"->body("main").product="whey";
                }
                structure.product(body(p[2]),body(p[2]).product);
            }
            case "assemble50"->structure.assemble(p[1],num(p,2));
            case "coatfrom50"->craft.coatFrom(p[1],p[2],p[3]);
            case "gear43"->device.gear.configure(p[1],num(p,2));
            case "lid43"->device.gear.lid=p[1].equals("on");
            case "preheat43"->device.advance(num(p,1),dt,num(p,2));
            case "store43"->device.store(p[1],num(p,2),dt);
            case "flip435"->device.flip();
            case "burn436"->device.set(p[1],num(p,2),num(p,3));
            case "off436"->device.burners.remove(station.name);
            case "wait436"->device.advance(num(p,1),dt,null);
            case "cook435"->{
                device.set(p[1],num(p,3),num(p,4));
                device.advance(num(p,2),dt,null);
                device.burners.remove(station.name);
            }
            case "knead435"->{
                body("main").knead(num(p,3),num(p,1),num(p,2));
                process.knead(num(p,1),num(p,2));device.advance(num(p,2),dt,20.);
            }
            case "mature435"->{
                device.advance(num(p,2),dt,num(p,3));
                process.mature(p[1],num(p,2),num(p,3));
            }
            case "shape435"->{
                process.shape(p[1]);
                Body b=body("main");
                b.mm=switch(p[1]){case "noodle"->3;case "pizza"->6;default->26;};
                portion(b.shell,b.core,.7);
                all.put(p[2],b);all.put("main",new Body(0));
                b.product=p[1];
                structure.product(b,p[1]);
            }
            case "prep434"->prep434(p);
            case "move"->{
                Body a=body(p[1]),b=all.containsKey(p[2])?body(p[2]):create(p[2],a.mm);
                double f=num(p,3);require(a!=b&&f>0&&f<=1);a.mixTo(b,f);
            }
            case "cut"->{Body b=body(p[1]);double d=num(p,2);require(d>0&&d<=b.mm);b.damage=1-(1-b.damage)*d/b.mm;b.mm=d;}
            case "note"->{double a=num(p,3);require(a>=0&&a<=1e6);
                body(p[1]).notes[switch(p[2]){case "lim"->0;case "cit"->1;case "hex"->2;default->throw new IllegalArgumentException();}]+=a;}
            case "season"->{double x=num(p,2);require(x>=0);body(p[1]).aroma+=x;}
            case "knead"->{Body b=body(p[1]);double w=num(p,3),r=num(p,4);require(w>=0&&r>=0);b.knead(num(p,2),w,r);clock+=r;}
            case "gas"->{double ml=num(p,2);require(ml>=0);body(p[1]).gas(ml);}
            case "heat"->heat(p[1],p[2],num(p,3),num(p,4),num(p,5),dt);
            default->throw new IllegalArgumentException(line);
        }
        audit();
    }
    static double num(String[] p,int i){double x=Double.parseDouble(p[i]);require(Double.isFinite(x));return x;}
    void print(String name,int op){
        for(var ent:all.entrySet()){
            Body b=ent.getValue();if(b.mass()==0)continue;
            Cell a=b.shell,c=b.core;
            StringBuilder s=new StringBuilder(name+","+op+","+ent.getKey()+","+b.mass()+","+vapor);
            for(int k=0;k<K;k++)s.append(",").append(b.q(k));
            for(double d:new double[]{clock,a.t,b.mm==0?a.t:c.t,a.gel,c.gel,a.den,c.den,a.soft,a.brown,a.burn,b.evaporated,b.absorbed,b.coat,b.clumps,b.aroma,b.air,b.liquid.drops,b.liquid.cream,b.pores(),b.net,b.retro,c.q[N],b.lock,b.mm,b.film,b.patch,b.toast,b.charred,b.thick(),b.solids(),panT,b.stuck,b.inversion,b.viscosity,b.released,a.ice,a.bound(),max(0,a.q[W]-a.ice-a.bound()),a.activity(),a.ionic(),a.ph(),a.acidGel,a.crystal,a.diam,a.iv,a.v,a.network,a.modulus(),b.crust,b.crustAw,b.crisp(),b.hardness(),b.toughness(),b.damage22,a.energy,a.cb,a.q[W],a.acid,b.breakStrain(),b.elastic(),b.breakWork()})s.append(",").append(round(d*100000.)/100000.);
            System.out.println(s);
        }
    }
 }
 static final String HEADER="trial,op,id,mg,vapor_mg,water,fat,protein,starch,sugar,salt,other,time,surface,center,gel,coreGel,set,coreSet,soft,brown,burn,evap,oilIn,cover,clumps,aroma,air,drops,cream,pores,network,retro,coreSalt,locked,mm,film,patch,toast,charred,thick,solids,panT,stuck,inversion,viscosity,drip,ice,bound,mobile,aw,ionic,pH,acidGel,sucroseCrystal,diameter,IV,V,networkV,modulus,crust,crustAw,crisp,hardness,toughness,fracture,energyJ,cocoaFat,shellWater,acid,breakStrain,elastic,breakWork";
 static final String SENSE="trial,op,parts,mg,seconds,C,saltPct,msgPct,sucrosePct,vanillaPct,citricPct,caffeinePct,aroma100,hex25,lim25,crisp,hard,thick,soft,clumps,icePct,um,modulus,scope,intensity,liking";
 static double line(double x,double a,double b,double c){
    return x<=.6?a+(b-a)*(x-.3)/.3:b+(c-b)*(x-.6)/.3;
 }
 static void taste(Engine e,String name,int op,String parts){
    long m=0; double h=0,cap=0,n=0,ar=0,cr=0,ha=0,th=0,so=0,cl=0,ice=0,d=0,mod=0,un=0;
    double[] marker=new double[5];
    Set<String> seen=new HashSet<>();
    for(String id:parts.split(",")){
        Body b=e.body(id);require(seen.add(id)&&b.mass()>0);
        long w=b.mass();m+=w;n+=b.q(N);ar+=b.aroma;
        cr+=w*b.crisp();ha+=w*b.hardness();th+=w*b.thick();so+=w*b.shell.soft;cl+=w*b.clumps;
        for(Cell c:new Cell[]{b.shell,b.core}){
            cap+=c.cap();h+=c.cap()*c.t;ice+=c.ice;d+=c.ice*c.diam;un+=c.crystal;
            if(c.cb>0)mod+=c.mass()*c.modulus();
            for(int i=0;i<5;i++)marker[i]+=c.tr[i];
        }
    }
    double t=h/cap,x=n*100/m,g=marker[0]*100/m,s=marker[1]*100/m,v=marker[2]*100/m;
    double k=(1/298.15-1/(273.15+t))/8.314;
    String scope="physical";Double intensity=null,like=null;
    if(e.clean&&seen.size()==1&&e.all.size()==1&&un<.5){
        if((e.mask&8)!=0&&(e.mask&~56)==0&&abs(t-5)<.05&&s<=5&&v<=.75){
            scope="milk_100_9";intensity=18.1+10.5*s+5.11*v;
            like=4.40+.669*s+1.42*v+.198*s*v-.102*s*s-2.05*v*v;
        }else if((e.mask&~7)==0&&abs(t-23.7)<.05&&x>=.3&&x<=.9&&(g==0||abs(g-.3)<1e-6)){
            scope="salt_100_100";intensity=g==0?line(x,23.5,55.8,73.8):line(x,39.1,58.2,72.3);
            like=g==0?line(x,30.7,44.8,40.7):line(x,60.6,57.4,51.6);
        }else if(e.mask==17&&abs(s-13.628)<.005&&t>=4.999&&t<=30.001){
            scope="sweet_relative30";intensity=pow(10,.43*(t-30)/25);
        }
    }
    StringBuilder out=new StringBuilder(name+","+op+","+parts.replace(',','+')+","+m);
    for(double a:new double[]{e.clock,t,x,g,s,v,marker[3]*100/m,marker[4]*100/m,ar*1e5/m,exp(k*42500),exp(k*49500),cr/m,ha/m,th/m,so/m,cl/m,100*ice/m,ice>0?d/ice:0,mod/m}){
        require(Double.isFinite(a));out.append(",").append(round(a*1e6)/1e6);
    }
    System.out.println(out+","+scope+","+(intensity==null?"":round(intensity*1e5)/1e5)+","+(like==null?"":round(like*1e5)/1e5));
 }
 static final Map<String,double[]> tasteDB=new HashMap<>();
 static final Map<String,TreeMap<Double,Double>> panels=new HashMap<>();
 static double[] coeff;
 static double[] maltCurve;
 static double maltose(double progress){
    double x=4*clamp01(progress);int n=min(3,(int)x);
    return maltCurve[n]+(x-n)*(maltCurve[n+1]-maltCurve[n]);
 }
 static void load24()throws Exception{
    maltCurve=data("rice24.csv").stream().skip(1).mapToDouble(l->Double.parseDouble(l.split(",")[2])).toArray();
    // Pool the last two observations under a non-decreasing production constraint.
    maltCurve[3]=maltCurve[4]=(maltCurve[3]+maltCurve[4])/2;
    for(String l:data("tastants24.csv").stream().skip(1).toList()){
        String[] p=l.split(",");double[] v=new double[8];
        for(int i=0;i<8;i++)if(!p[i+1].isEmpty())v[i]=Double.parseDouble(p[i+1])/100000;
        tasteDB.put(p[0],v);
        // Only the three umami markers are shared. Keep MEXT sugars and acids.
        if(p.length>10)require(tasteDB.putIfAbsent(p[10],v.clone())==null);
    }
    for(String l:data("liking24.csv").stream().skip(1).toList()){
        String[] p=l.split(",");
        panels.computeIfAbsent(p[0],k->new TreeMap<>()).put(Double.valueOf(p[1]),Double.valueOf(p[2]));
    }
    coeff=data("coeff24.txt").stream().mapToDouble(Double::parseDouble).toArray();
 }
 // Parallel fracture of the crust-bearing outer fraction and the rest of each solid.
 // gain is a sensitivity setting, not a measured material constant.
 static final double GAIN=Double.parseDouble(System.getProperty("lab.fracture","0.5"));
 record Layer(double mass,double area,double outer,double rateRatio){
    static Layer of(Body b){
        double outer=b.shell.mass()/(double)b.mass()*clamp01(b.crust);
        double ratio=(1+GAIN*clamp01(b.crisp()))/(1+GAIN*clamp01(b.toughness()));
        return new Layer(b.mass(),b.mm*b.mm,outer,ratio);
    }
    double intact(double dose,double core){
        return core+outer*(exp(-dose*rateRatio)-core);
    }
 }
 static final boolean DETAIL=Boolean.getBoolean("lab.detail");
 static final String ORAL="trial,op,sec,chews,food_g,saliva_g,C,area_mm2,crisp,modulus,ice_pct,starch_used_mg,maltose_mg100,salt_pct,glutamate_mg100,imp_mg100,gmp_mg100,euc_g100,glucose_mg100,fructose_mg100,succinic_mg100,malic_mg100,citric_mg100,caffeine_mg100,sucrose_pct,lim,cit,hex,sweetPanel,likePanel";
 static String panel(Engine e,Cell c,double temp){
    if(!e.clean||e.all.size()!=1||e.all.values().iterator().next().mm>0||abs(temp-20)>.1)return ",";
    boolean cocoa=e.mask==(64|256|16);
    if(!cocoa&&(e.mask!=17||c.crystal>.5))return ",";
    double x=100*c.tr[1]/c.mass();if(cocoa)x=100-x;
    var m=panels.get(cocoa?"chocolate":"water");
    var a=m.floorEntry(x);var b=m.ceilingEntry(x);
    if(a==null||b==null)return ",";
    double s=a.getValue();
    if(!a.getKey().equals(b.getKey()))s+=(b.getValue()-s)*(x-a.getKey())/(b.getKey()-a.getKey());
    double y=coeff[0]+s*(coeff[1]+s*coeff[2])+(cocoa?coeff[3]:0);
    return s+","+round(y*1000)/1000.;
 }
 // A detached, proportional sample. Chemistry uses dish-scale mg to reduce rounding.
 static final boolean KITCHEN="1".equals(System.getenv("LAB_KITCHEN"));
 static void chew(Engine e,String id,int op,String[] p){
    require(p.length==7);
    double bite=Engine.num(p,2),hz=Engine.num(p,3),duration=Engine.num(p,4),flow=Engine.num(p,5),enzyme=Engine.num(p,6);
    require(bite>=.1&&bite<=100&&hz>=.2&&hz<=3&&duration>=1&&duration<=120&&flow>=0&&flow<=20&&enzyme>=0&&enzyme<=5);
    double brown=0,coreWater=0,soft=0,den=0;
    require(GAIN>=0&&GAIN<=2);
    List<Layer> layers=new ArrayList<>();
    double drySalt=0,freeSalt=0;
    double[] mobile=new double[3];
    double availableWater=0;
    Cell c=new Cell();double heat=0,cr=0,loss=0,area=0,lim=0,cit=0,hex=0,solid=0,gel=0;
    Set<String> seen=new HashSet<>();
    boolean whole=KITCHEN&&p[1].equals("*");
    double[] summary=new double[11];
    double pieces=0;
    if(whole)System.out.println("#step,"+e.vapor);
    if(whole&&e.station!=null){
        Station435 s=e.station;
        System.out.println("#station435,"+s.name+","+s.device+","+s.active()+","+s.parked()+","+s.discarded()+","+Arrays.stream(e.input).sum()+","+e.device.temp+","+e.device.flips);
        e.process.report();
        e.transport.report();
        e.device.report();
        e.structure.report();
    }
    if(whole&&e.area29>0){
        require(abs(e.balance())<.001);
        if(e.tracker!=null)e.tracker.write(e);
        if(!e.surfaces.isEmpty()){
            StringJoiner order=new StringJoiner(",");
            for(Body b:e.order407)order.add(b.layerId);
            System.out.println("#order408,"+order);
            for(Engine.Surface408 x:e.surfaces)x.report();
        }
        for(Engine.Link407 l:e.links)System.out.println("#link407,"+l.lower.layerId+","+l.upper.layerId+","+l.active+","+l.strength+","+l.joules+","+l.water+","+l.salt+","+l.sugar);
        if(e.auto406)System.out.println("#cycle406,"+e.families.size()+","+e.joined+","+e.emitted406+","+e.returned+","+e.returnedJ+","+e.gasEnergy+","+e.bridged+","+e.saltBridge+","+e.sugarBridge);
        if(e.rings!=null)System.out.println("#rings404,"+e.rings.t[0]+","+e.rings.t[1]+","+e.rings.t[2]+","+e.rings.peak+","+e.trapped+","+e.escaped);
        if(e.meal40)System.out.println("#source403,"+e.grossJ+","+e.rejectedJ+","+e.cloudMg+","+e.peakCloud+","+e.turns);
        if(e.meal40)System.out.println("#contact402,"+e.elapsed402+","+e.base402+","+e.touch402+","+e.open402+","+e.airborne402);
        System.out.println("#pan,"+e.panT+","+e.panCap+","+e.energyIn+","+e.lossJ+","+e.foodJ+","+e.surfaceHot+","+e.freshJ+","+e.storedJ()+","+e.vaporJ+","+e.balance());
        for(double[] v:e.trace)System.out.println("#point,"+v[0]+","+v[1]+","+v[2]);
        e.trace=new double[0][];
        StringBuilder totals=new StringBuilder("#input");
        for(long mg:e.input)totals.append(",").append(mg);
        System.out.println(totals);
    }
    for(String token:whole?e.all.keySet():Arrays.asList(p[1].split(","))){
        require(seen.add(token));Body b=e.body(token);long m=b.mass();
        if(whole&&m==0)continue;
        require(m>0);
        if(whole){
            Cell a=b.shell;
            StringBuilder line=new StringBuilder("#part,"+token);
            for(double v:new double[]{m,b.mm,b.thermal==null?a.t:b.thermal.surface,b.thermal!=null?b.thermal.t[0]:b.mm==0?a.t:b.core.t,b.q(W),b.q(F),b.q(N),
                    b.coat,b.clumps,a.brown,a.den,b.core.den,b.hotSeconds,b.notes[3],b.notes[4],b.notes[5],b.notes[6],b.patch,b.toast,b.charred,b.frySeconds})
                line.append(",").append(v);
            System.out.println(line);
            if(e.craft!=null)e.craft.report(token,b);
            if(e.structure!=null)e.structure.reportPart(b);
            if(!b.product.isEmpty())System.out.println("#product50,"+b.product);
            if(b.prepared)System.out.println("#prep434,"+b.shell.soft+","+b.core.soft+","+b.shell.q[N]+","+b.core.q[N]+","+b.prepWaterBath);
            if(e.auto406)System.out.println("#family406,"+b.family+","+b.condensate);
            if(e.spatial)System.out.println("#local405,"+b.location[0]+","+b.location[1]+","+b.location[2]+","+b.localT+","+b.contactIntegral+","+b.evaporated);
            if(e.area29>0)System.out.println("#umami37,"+(a.taste[0]+b.core.taste[0])+","+(a.taste[1]+b.core.taste[1])+","+(a.taste[2]+b.core.taste[2]));
            if(e.meal40)System.out.println("#matrix40,"+b.air+","+b.inversion+","+b.viscosity+","+b.liquid.drops+","+b.liquid.cream+","+b.net+","+b.crisp()+","+b.shell.crystal+","+b.simmer40);
            if(b.thermal!=null)b.thermal.output();
            if(e.area29>0||e.station!=null){
                StringBuilder quantities=new StringBuilder("#matter");
                for(int i=0;i<K;i++)quantities.append(",").append(b.shell.q[i]).append(",").append(b.core.q[i]);
                quantities.append(",").append(b.shell.gel).append(",").append(b.core.gel)
                    .append(",").append(b.shell.ice+b.core.ice);
                System.out.println(quantities);
            }
            summary[1]+=a.acid+b.core.acid;
            summary[2]+=a.acidGel*m;
            summary[3]+=b.clumps*m;
            for(int j=3;j<7;j++)summary[j+4]+=b.notes[j];
            pieces=max(pieces,b.hotSeconds);
        }
        // A pan's continuous phase can set into curds or a starch gel.
        // Provisional structure fraction, excluded from immediately mobile taste.
        double setShare=0;
        if(e.meal40&&b.mm==0){
            double dairy=b.shell.dairy;
            double curds=(b.q(P)-dairy)*b.shell.den+dairy*b.shell.acidGel;
            setShare=clamp01((curds+b.q(S)*b.shell.gel)*8./m);
            // A dilute dispersion is sampled as a liquid.
            if(setShare<.35)setShare=0;
            if(setShare>0){
                double piece=m*setShare;
                double size=9*(1+b.net);
                area+=piece*size;solid+=piece;
                layers.add(new Layer(piece,size,0,1));
            }
            availableWater+=b.q(W)*(1-setShare);
            for(int j=0;j<3;j++)mobile[j]+=b.shell.taste[j]*(1-setShare);
        }
        if(b.mm==0){
            if(b.q(W)>0)freeSalt+=b.q(N)*(1-setShare);else drySalt+=b.q(N)*(1-setShare);
        }
        brown+=b.shell.brown*b.shell.mass();
        coreWater+=b.core.q[W];soft+=b.shell.soft*m;
        den+=b.core.den*b.core.q[P]+b.shell.den*b.shell.q[P];
        cr+=m*b.crisp();loss+=m*b.crisp()*max(0,.15-b.breakStrain())/.025;
        if(b.mm>0){area+=m*b.mm*b.mm;solid+=m;layers.add(Layer.of(b));}
        lim+=b.notes[0];cit+=b.notes[1];hex+=b.notes[2];
        for(Cell a:new Cell[]{b.shell,b.core}){
            heat+=a.cap()*a.t;gel+=a.q[S]*a.gel;
            for(int k=0;k<K;k++)c.q[k]+=a.q[k];
            for(int j=0;j<5;j++)c.tr[j]+=a.tr[j];
            for(int j=0;j<8;j++)c.taste[j]+=a.taste[j];
            c.ice+=a.ice;c.cb+=a.cb;c.iv+=a.iv;c.v+=a.v;c.network+=a.network*a.cb;c.crystal+=a.crystal;
        }
    }
    long mass=c.mass();require(mass>0);
    if(whole){
        summary[0]=mass;summary[2]/=mass;summary[3]/=mass;
        summary[4]=gel/max(1,c.q[S]);summary[5]=heat/c.cap();
        summary[6]=den/max(1,c.q[P]);
    }
    if(KITCHEN)bite=min(bite,mass/1000.);require(bite*1000<=mass+.01);
    c.t=heat/c.cap();if(c.cb>0)c.network/=c.cb;
    c.gel=gel/max(1,c.q[S]);double initial=c.t;
    // Detached serving: remove sensible heat only. Never cool the pan itself.
    if(e.meal40&&duration>1){
        c.t=min(50,initial);
        System.out.println("#serve40,"+initial+","+c.t+","+(initial-c.t)*c.cap()+","+availableWater/mass);
    }
    String preference=panel(e,c,c.t);
    double scale=bite*1000/mass;
    double k=log(9/2.2)/30.3;
    double tauL=coeff[4]+coeff[5]/hz,tauC=coeff[6]+coeff[7]/hz;
    double[] reservoir={lim,cit,hex},nose=new double[3],exhaled=new double[3];
    double[] tau={tauL,tauC,10},dose=reservoir.clone();
    long added=0,used=0,newSugar=0;
    double exposure=0;
    int steps=(int)ceil(duration*10);
    for(int tick=0;tick<=steps;tick++){
        double t=min(duration,tick*.1),chews=t*hz,dt=t-(tick-1)*.1;
        if(tick>0){
            long next=round(t*flow/60*1000/scale);
            c.add(W,next-added,37);added=next;
            c.t+=(37-c.t)*rate(dt*.12*(1+chews/(8+chews)));
            c.freeze(.5,dt);
            double before=c.crystal;
            c.chemistry(dt,.5);
            // Fat-embedded sugar: exposed dissolution flux is additionally limited by surface access.
            if(c.cb>0&&before>0){
                double kr=Double.parseDouble(System.getProperty("mouth.k","0.01"));
                c.crystal=max(c.crystal,before*exp(-kr*dt));
            }
            double active=clamp01((c.t-5)/25)*clamp01((65-c.t)/20);
            exposure+=dt*active*enzyme*sqrt(hz/1.2)*min(1,flow/1.5);
            // Approximate 2 starch residues + water -> maltose, rounded cumulative mg.
            long target=round(gel*(maltose(exposure/25.25)-maltCurve[0])/36000*(324./342));
            long ds=target-used,sugar=round(target*342./324),water=sugar-newSugar-ds;
            if(c.q[W]-c.ice>=water&&c.q[S]>=ds){
                c.q[W]-=water;c.q[S]-=ds;c.q[U]+=sugar-newSugar;
                used=target;newSugar=sugar;
            }
            for(int j=0;j<3;j++){
                double speed=1/tau[j];
                if(j==2)speed*=exp(42500/8.314*(1/310.15-1/(273.15+c.t)));
                double f=rate(dt*speed),out=reservoir[j]*f,vent=nose[j]*f;
                reservoir[j]-=out;nose[j]+=out-vent;exhaled[j]+=vent;
                require(abs(reservoir[j]+nose[j]+exhaled[j]-dose[j])<1e-6);
            }
        }
        require(c.mass()==mass+added&&c.q[W]>=0&&c.q[S]>=0);
        if(tick%5!=0&&tick!=steps)continue;
        double fragments=rate(k*chews);
        double particleArea=area/max(1,solid)*exp(-k*chews);
        if(GAIN>0&&solid>0){
            double intactMass=0, areaSum=0, core=exp(-k*chews);
            for(Layer layer:layers){
                double still=layer.mass()*layer.intact(k*chews,core);
                intactMass+=still;
                areaSum+=still*layer.area();
            }
            fragments=clamp01(1-intactMass/solid);
            particleArea=areaSum/solid;
        }
        double access=1-solid/mass*(1-fragments);
        double salt=freeSalt+drySalt*rate(.16*t*min(1,flow/1.5))+(c.q[N]-freeSalt-drySalt)*fragments;
        double factor=100000.*access/c.mass();
        double g=c.taste[0]*factor,i=c.taste[1]*factor,j=c.taste[2]*factor;
        if(e.meal40){
            double per100=100000./c.mass();
            g=(mobile[0]+(c.taste[0]-mobile[0])*fragments)*per100;
            i=(mobile[1]+(c.taste[1]-mobile[1])*fragments)*per100;
            j=(mobile[2]+(c.taste[2]-mobile[2])*fragments)*per100;
            if(duration>1)System.out.println("#oral40,"+t+","+added*scale+","+used*scale+","+newSugar*scale+","+solid/mass);
        }
        double euc=g/1000*(1+1.218*(i+2.3*j));
        double broken=cr>0?cr/mass*exp(-floor(chews)*loss/cr):0;
        StringBuilder row=new StringBuilder(id+","+op);
        for(double v:new double[]{t,chews,bite,added*scale/1000,c.t,particleArea,broken,c.modulus(),100*c.ice/c.mass(),used*scale,(c.taste[5]*access+newSugar)*100000/c.mass(),salt*100/c.mass(),g,i,j,euc,c.taste[3]*factor,c.taste[4]*factor,c.taste[6]*factor,c.taste[7]*factor,c.tr[3]*factor,c.tr[4]*factor,c.tr[1]*factor/1000*(c.q[U]==0?0:c.dissolved()/c.q[U]),nose[0]*scale,nose[1]*scale,nose[2]*scale}){
            require(Double.isFinite(v));row.append(",").append(round(v*1e6)/1e6);
        }
        row.append(",").append(tick==steps?preference:",");
        if(DETAIL)for(double val:new double[]{brown/mass,c.q[F]/(double)mass,c.q[P]/(double)mass,
            (c.q[W]-added)/(double)mass,coreWater/mass,gel/mass,soft/mass,
            den/max(1,c.q[P]),c.tr[0]*factor/1000})row.append(",").append(val);
        if(KITCHEN){
            if(whole){
                for(double x:summary)row.append(",").append(x);
                row.append(",").append(pieces);
            }else{
            Body b=e.body(p[1]);
            Cell a=b.shell;
            for(double x:new double[]{mass,a.acid,a.acidGel,b.clumps,a.gel,a.t,a.den,
                    b.notes[3],b.notes[4],b.notes[5],b.notes[6],b.hotSeconds})row.append(",").append(x);
            }
        }
        System.out.println(row);
    }
 }
 static void execute(String file,double dt)throws Exception{
    String id="trial";Engine e=new Engine();int op=0;
    boolean sensory=file.endsWith(".taste");boolean oral=file.endsWith(".mouth");System.out.println(oral?ORAL+(DETAIL?",brown,fat,protein,water,coreWater,gelled,soft,den,addedMsg":"")+(KITCHEN?",mass_mg,lactic_mg,acidGel,clumps,gel,temp,denatured,pepper,clove,cinnamon,basil,hot_s":""):sensory?SENSE:HEADER);
    for(String raw:Files.readAllLines(Path.of(file))){
        String s=raw.strip();if(s.isEmpty()||s.startsWith("#"))continue;
        if(s.startsWith("@")){id=s.substring(1);require(id.matches("[a-zA-Z0-9_]+"));e=new Engine();op=0;continue;}
        try{++op;
            if(oral&&s.startsWith("chew "))chew(e,id,op,s.split("\\s+"));
            else if(sensory&&s.startsWith("taste "))taste(e,id,op,s.substring(6).trim());
            else {
                if((oral||sensory)&&!s.startsWith("add ")&&!s.startsWith("hold "))e.clean=false;
                e.command(s,dt);if(!sensory&&!oral)e.print(id,op);
            }}catch(Exception x){throw new IllegalArgumentException(id+" "+s,x);}
    }
 }
 static class Job{
    Engine e=new Engine();Body bath;Body[] items;double t,s;
    Job(int i){
        String[] ids={"rice","pork","potato","chicken","egg","wheat"};
        int k=i%6;
        e.add("a",ids[k],130,k==4?0:k==5?36:6,22);
        if(k<4){e.add("m",k<3?"oil":"water",k<2?12:300,0,k==3?95:160);bath=e.body("m");}
        if(k==5){e.add("a","water",80,36,22);e.body("a").knead(61.54,30,1200);e.body("a").gas(250);}
        if(k==0)e.add("m","egg",40,0,20);
        items=new Body[]{e.body("a")};s=k==0||k==4?.85:0;t=k==3?100:k==4?20:185;
    }
    double tick(){int n=t>105?2:1;for(int k=0;k<n;k++)e.tick(items,bath,t,s,.05/n);return items[0].shell.t+items[0].mass()+items[0].pores();}
 }
 static volatile double sink;
 static void bench30(){
    System.out.println("solids,layers,dt_s,p50_ms,p95_ms,p99_ms,max_ms");
    for(int layers:new int[]{8,16,32,64})for(int stride:new int[]{1,5}){
        Body[] batch=new Body[256];
        for(int i=0;i<batch.length;i++){
            Engine e=new Engine();e.add("x","potato",150,1,8.5);
            Body b=batch[i]=e.body("x");
            b.thermal=new Thermal30(b,3,layers,0);
        }
        double[] times=new double[500];
        for(int j=-200;j<times.length;j++){
            long start=System.nanoTime();
            for(int k=Math.floorMod(j,stride);k<batch.length;k+=stride){
                Body b=batch[k];b.thermal.advance(b,stride,100,3980,stride);
            }
            long ns=System.nanoTime()-start;
            if(j>=0)times[j]=ns/1e6;
        }
        for(Body b:batch){require(abs(b.thermal.elapsed-700)<1e-5);sink+=b.thermal.t[0];}
        Arrays.sort(times);
        System.out.println("256,"+layers+","+stride+","+times[249]+","+times[474]+","+times[494]+","+times[499]);
    }
 }
 static void bench29(){benchPan(29);}
 static Engine benchmarkVessel(int version,int count){
        Engine e=new Engine();
        e.setup29("iron",185,1.2,26);
        e.add("main","oil",12,0,20);e.add("main","egg",50,0,20);
        for(int k=0;k<count;k++)e.add("p"+k,k%2==0?"rice":"chicken",
            (k%2==0?360.:140.)/count,k%2==0?3:14,20);
        if(version==405||version==410){
            e.auto406=version==410;
            e.meal40=e.retain=e.renew=e.plume=e.spatial=true;
            e.rings=new Engine.Rings404(true,e.area29,e.panCap,185,3,.07,.78);
            for(int k=0;k<count;k++){
                Body b=e.body("p"+k);
                Material32 grid=new Material32(b,16);b.thermal=grid;
                grid.water=new Water36(grid,b,k%2==1);
                grid.water.flow=new Flow37(grid.water,k%2==0?"rice":"chicken");
                grid.water.prepare(0,0);
                if(k%2==1){grid.axis=1;grid.deform=true;}
                b.placed=k%3;b.bias=1;
            }
        }else if(version>=31)for(Body b:e.all.values())if(b.mm>0)b.thermal=version==32?new Material32(b,16):new PanLayers31(b,16);
        return e;
 }
 // Call once per world tick with a stable vessel index. Return false on deferred ticks.
 static boolean tick410(Engine engine,Body[] groups,long tick,int index,boolean economy,double watts,double stir){
    if(economy&&((tick^index)&1L)!=0)return false;
    if(economy)engine.powerTick(groups,watts,stir,.1);
    else for(int i=0;i<2;i++)engine.powerTick(groups,watts,stir,.025);
    return true;
 }
 static void bench410(){
    int version=410;
    System.out.println("hz,vessels,solids,pan_C,vapor_mg,p50_ms,p95_ms,p99_ms,max_ms");
    for(int count:new int[]{2,8})
    for(int n:new int[]{16,64,128})for(int stride:new int[]{1,2}){
        Engine[] engines=new Engine[n];Body[][] groups=new Body[n][];
        for(int j=0;j<n;j++){
            engines[j]=benchmarkVessel(version,count);
            groups[j]=engines[j].all.values().toArray(Body[]::new);
        }
        double[] times=new double[400];double sum=0;
        for(int i=-200;i<400;i++){
            long t=System.nanoTime();
            for(int j=0;j<n;j++){
                if(tick410(engines[j],groups[j],i+200,j,stride==2,1600,.85))sum+=engines[j].panT;
            }
            if(i>=0)times[i]=(System.nanoTime()-t)/1e6;
        }
        sink=sum;for(Engine e:engines){e.audit();require(abs(e.balance())<.001);}
        Arrays.sort(times);
        System.out.println((20/stride)+","+n+","+count+","+engines[0].panT+","+engines[0].vapor+","+times[199]+","+times[379]+","+times[395]+","+times[399]);
    }
 }
 static void benchPan(int version){
    boolean layered=version>=31;
    System.out.println("vessels,solids,p50_ms,p95_ms,p99_ms,max_ms");
    for(int count:layered?new int[]{2,8}:new int[]{2,8,32})
    for(int n:layered?new int[]{16,64}:new int[]{16,64,256}){
        Engine[] engines=new Engine[n];Body[][] groups=new Body[n][];
        for(int j=0;j<n;j++){
            engines[j]=benchmarkVessel(version,count);
            groups[j]=engines[j].all.values().toArray(Body[]::new);
        }
        double[] times=new double[1000];double sum=0;
        for(int i=-500;i<1000;i++){
            long t=System.nanoTime();
            for(int j=0;j<n;j++){
                Engine e=engines[j];
                e.powerTick(groups[j],1600,.85,.025);
                e.powerTick(groups[j],1600,.85,.025);
                sum+=e.panT;
            }
            if(i>=0)times[i]=(System.nanoTime()-t)/1e6;
        }
        sink=sum;for(Engine e:engines){e.audit();require(abs(e.balance())<.001);}
        Arrays.sort(times);
        System.out.println(n+","+count+","+times[499]+","+times[949]+","+times[989]+","+times[999]);
    }
 }
 static void bench(){
    System.out.println("vessels,stride,p50_ms,p95_ms,p99_ms,max_ms");
    for(int n:new int[]{64,256,1024})for(int stride:new int[]{1,4}){
        Job[] jobs=new Job[n];double[] time=new double[2000];double sum=0;
        for(int i=0;i<n;i++){jobs[i]=new Job(i);for(int j=0;j<i%300;j++)jobs[i].tick();}
        for(int i=-1000;i<time.length;i++){
            int a=Math.floorMod(i,stride);
            for(int j=a;j<n;j+=stride)if(jobs[j].e.clock>=120)jobs[j]=new Job(j);
            long t=System.nanoTime();for(int j=a;j<n;j+=stride)sum+=jobs[j].tick();
            long ns=System.nanoTime()-t;if(i>=0)time[i]=ns/1e6;
        }
        for(Job j:jobs)j.e.audit();
        sink=sum;Arrays.sort(time);
        System.out.println(n+","+stride+","+time[999]+","+time[1899]+","+time[1979]+","+time[1999]);
    }
 }
 static void benchPhases(){
    System.out.println("mode,vessels,p50_ms,p95_ms,p99_ms,max_ms");
    for(String name:new String[]{"freeze","crystals","gel","crust","mixed"})for(int n:new int[]{64,256,1024}){
        Engine[] es=new Engine[n];Body[] b=new Body[n];double[] times=new double[1200];double sum=0;
        int[] kind=new int[n];
        for(int i=0;i<n;i++){
            var e=es[i]=new Engine();kind[i]=switch(name){case "freeze"->0;case "crystals"->1;case "gel"->2;case "crust"->3;default->i%4;};
            switch(kind[i]){
                case 0->{e.add("x","milk",120,0,5);e.add("x","cream",50,0,5);e.add("x","sugar",30,0,5);e.body("x").hold(120,5,1,1);e.body("x").hold(220+i%60,-8,1,1);}
                case 1->{e.add("x","cocoaButter",32,0,28);e.add("x","sugar",40,0,28);e.add("x","cocoa",28,0,28);}
                case 2->{e.add("x","milk",200,0,25);e.add("x","sour",8,0,25);}
                case 3->{e.add("x","potato",100,8,98);e.body("x").crust=.9;e.body("x").crustWater=.02;}
            }
            b[i]=e.body("x");
        }
        for(int j=-600;j<times.length;j++){
            long start=System.nanoTime();
            for(int i=0;i<n;i++){
                Body z=b[i];
                switch(kind[i]){
                  case 0->z.hold(.05,-18,0,.05);
                  case 1->z.hold(.05,27,1,.05);
                  case 2->z.hold(.05,25,0,.05);
                  case 3->z.step(es[i],null,22,0,.05);
                }
                sum+=z.shell.t+z.hardness()+z.crisp();
            }
            long ns=System.nanoTime()-start;if(j>=0)times[j]=ns/1e6;
        }
        for(Engine e:es)e.audit();
        sink=sum;Arrays.sort(times);
        System.out.println(name+","+n+","+times[599]+","+times[1139]+","+times[1187]+","+times[1199]);
    }
 }
 static List<String> data(String file)throws IOException{
    if(Forge24.class.getPackageName().isEmpty())return Files.readAllLines(Path.of(file));
    try(var stream=Forge24.class.getResourceAsStream("/cooking/"+file)){
        if(stream==null)throw new FileNotFoundException(file);
        return new BufferedReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).lines().toList();
    }
 }
 private static boolean initialized;
 static synchronized void initialize()throws Exception{
    if(initialized)return;
    load24();
    Mechanics19.table=data("wheat19.csv").stream().skip(1).map(s->Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    for(String file:new String[]{"materials24.csv","mext27.csv"}){
        List<String> lines=data(file);
        boolean jp=file.equals("mext27.csv");
        for(String line:lines.subList(1,lines.size())){
            String[] p=line.split(",");
            double[] v=new double[jp?15:13];
            for(int i=0;i<v.length;i++)v[i]=Engine.num(p,i<9?i+1:i+2);
            require(abs(Arrays.stream(v,0,7).sum()-100)<1e-5&&Arrays.stream(v).min().getAsDouble()>=0);
            require(library.putIfAbsent(p[0],v)==null);
            if(jp){
                double[] taste=tasteDB.computeIfAbsent(p[0],key->new double[8]);
                for(int j=3;j<8;j++)taste[j]=Engine.num(p,j+14);
            }
        }
    }
    initialized=true;
 }
 public static void main(String[] args)throws Exception{
    if(args.length==2&&args[0].equals("--dispersion420")){Dispersion420.run(Long.parseLong(args[1]));return;}
    if(args.length==1&&args[0].equals("--phase419")){Phase419.test();return;}
    if(args.length==1&&args[0].equals("--slice416")){Vessel416.slice();return;}
    if(args.length==1&&args[0].equals("--fry415")){Fry415.run();return;}
    if(args.length==1&&args[0].equals("--extract414")){Extract414.run();return;}
    if(args.length==1 && args[0].equals("--retention35")){
        for(int pct=0;pct<=3;pct++)System.out.println(retentionFactor(pct));
        return;
    }
    if(args.length==1&&args[0].equals("--rings404")){
        for(boolean iron:new boolean[]{true,false})for(int i=0;i<=100;i++)for(int j=0;j<=100-i;j++){
            double area=PI*.127*.127;
            Engine.Rings404 r=new Engine.Rings404(iron,area,area*.003*(iron?7870*447:2700*903),20,3,i/100.,j/100.);
            for(int k=0;k<1000;k++)r.advance(1000,.025);
            System.out.println(iron+","+i+","+j+","+r.t[0]+","+r.t[1]+","+r.t[2]);
        }
        return;
    }
    initialize();
    if(args.length==1&&args[0].equals("reference411")){
        for(double t:new double[]{8,25,35}){
            double base=9.2e-10*exp(.018*(t-20));
            System.out.println(t+","+base+","+Material32.salt411(t,base)+","+(.7*base)+","+Material32.sucrose411(t,base));
        }
    }
    else if(args.length>0&&args[0].equals("bench410"))bench410();
    else if(args.length>0&&args[0].equals("bench405"))benchPan(405);
    else if(args.length>0&&args[0].equals("phasebench"))benchPhases();
    else if(args.length>0&&args[0].equals("bench31"))benchPan(31);
    else if(args.length>0&&args[0].equals("bench32"))benchPan(32);
    else if(args.length>0&&args[0].equals("bench30"))bench30();
    else if(args.length>0&&args[0].equals("bench29"))bench29();
    else if(args.length>0&&args[0].equals("bench"))bench();
    else {double dt=args.length>1?Double.parseDouble(args[1]):.25;require(dt>=.01&&dt<=1);execute(args.length>0?args[0]:"trials.ops",dt);}
 }
}
