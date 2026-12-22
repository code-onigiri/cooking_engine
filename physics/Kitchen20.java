import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;

/** Units: seconds, mm, C, g, kJ/kg, equivalent ml. Each Zone represents a disjoint mass. */
public class Kitchen20 {
    static double clip(double x){return min(1,max(0,x));}
    static double rate(double x){return -expm1(-x);}
    static final class Dough {
        final double flour,water;
        final Mechanics19 m;
        final Bubble18 b=new Bubble18();
        double input;
        Dough(double f,double w){
            if(!(f>0&&w>0))throw new IllegalArgumentException();
            flour=f;water=w;m=new Mechanics19(w*100/f);
            input=(w+f)/1.14*.15/.85/.54;
            b.step(input,0,0,20,0,.54,.94);
        }
        Dough work(double kj,double rest){
            if(!(kj>=0&&rest>=0))throw new IllegalArgumentException();
            m.knead(kj);m.relax(rest);return this;
        }
        Dough supply(double seconds,double ml){
            if(!(seconds>0&&ml>=0))throw new IllegalArgumentException();
            int n=(int)ceil(seconds/10);
            double h=seconds/n;
            for(int i=0;i<n;i++){
                m.relax(h);
                b.step(ml/n,h/9000,h/10800*(.697+1.2*(1-m.measure().net())),20,0,.54,.94);
            }
            input+=ml;return this;
        }
        double fraction;
        Zone shape(double share,double stretch,double mm,double cover,double press){
            if(!(share>0&&fraction+share<=1.0000001&&mm>0&&cover>=0&&press>=0&&press<=1&&stretch>=0))throw new IllegalArgumentException();
            fraction+=share;
            return new Zone(this,share,stretch,mm,cover,press);
        }
    }
    record Heat(double ambient,boolean wet,double bath) {}
    static final class Zone {
        final Bubble18 gas=new Bubble18();
        final double size,initial,water0,dry0,cover0,gasIn,net,back;
        final boolean torn;
        double centerGain,centerMoist,dry,water,cover,lost,evap,taken,core=22,skin=22,peak=22,gel,set,lock,brown,burn,age,exposure,cooling;
        Zone(double solids,double w,double topWater,double mm,double skinT,double coreT,double strength,Bubble18 src){
            size=mm;cover0=cover=topWater;water=water0=w;dry=dry0=solids;initial=dry+water+cover;
            net=strength;back=0;torn=false;skin=skinT;core=coreT;
            gas.small=src.small;gas.medium=src.medium;gas.large=src.large;gas.pores=src.pores;
            gasIn=mobile();
        }
        Zone(Dough d,double f,double stretch,double mm,double topping,double press){
            var m=new Mechanics19(d.m.h);m.work=d.m.work;m.tension=d.m.tension;
            var p=m.pull(stretch,2);torn=p.torn();back=p.back();net=m.measure().net();
            size=mm;cover0=cover=topping*.92;
            dry=dry0=.88*d.flour*f+topping*.08;
            water=water0=(d.water+.12*d.flour)*f;
            initial=dry+water+cover;gasIn=f*d.input;
            double kept=f*(1-press)*(torn?.1:1);
            gas.small=d.b.small*kept;gas.medium=d.b.medium*kept;gas.large=d.b.large*kept;
            gas.escaped=gasIn-mobile();
        }
        double mobile(){return gas.small+gas.medium+gas.large;}
        double mass(){return dry+water+cover;}
        double volume(){return mass()/1.14+gas.pores+mobile()*.54*Bubble18.expand(min(core,99),.94)*exp(-cooling/60);}
        void step(Heat env,double dt){
            if(!(dt>0&&dt<=2&&env.ambient>=100&&env.ambient<=550))throw new IllegalArgumentException();
            age+=dt;
            double t=env.ambient;
            if(env.wet){
                skin+=(100-skin)*rate(dt*2);
                core+=(skin-core)*rate(dt/(1.6*size*size));
                double d=size*.001;
                exposure+=dt*1.41e-4*exp(-28900/(8.314*(273.15+t)))/(d*d);
                double target=dry0*11*exposure/(11+exposure);
                double uptake=min(max(0,env.bath-taken),max(0,target-taken));
                taken+=uptake;water+=uptake;
                // equal dry masses, radial redistribution of added water only
                centerGain+=(taken*.5-centerGain)*rate(dt/(45*size*size));
                double swollen=d*cbrt(1+taken/initial);
                double loss=min(dry, max(0,dry0*.00477/swollen*rate(7.67e-5*age)-lost));
                dry-=loss;lost+=loss;
            }else{
                // Lumped response, matched at 744 g / 90 mm. Thin sheets have a contact lag.
                double tau=300*pow(size/90,1.25)*pow(200/t,1.2)+5;
                double limit=min(99.5,skin+clip(10/size)*.13*(t-skin));
                core+=(limit-core)*rate(dt/tau*pow(clip(age/(1095*pow(size/90,2)*pow(200/t,1.2))),2));
                double shade=cover/(cover+.09*initial);
                double eq=22+(t-22)*(.40+.40*clip((size-16)/74)-.33*shade);
                double lag=clamp(18+2.3*size,18,190);
                skin+=(eq-skin)*rate(dt/lag);
                double v=min(water+cover,initial*dt*.000054*(t-90)/110*pow(90/size,.55)*clip((skin-40)/80));
                double c=min(cover,v);cover-=c;water-=v-c;evap+=v;
            }
            peak=max(peak,skin);
            double dryness=clip(evap/(cover0+.24*water0))*(cover>0?.1:1);
            brown+=dt*dryness*clip((skin-110)/60);
            burn+=dt*dryness*max(0,skin-170)/50;
            double inner=env.wet?water0+2*centerGain:water;
            centerMoist=inner/(inner+dry0);
            double wet=clip(inner/dry0/.95);
            gel+=(1-gel)*rate(.24*dt*clip((core-55)/35)*wet);
            set+=(1-set)*rate(.2*dt*clip((core-58)/25));
            double k=rate(dt*.028*clip((core-60)/6)*(.5*gel+.5*set));
            lock+=(1-lock)*k;
            gas.step(0,dt/3500,dt/20000*(1+max(0,core-75)/20+2*(1-net)),min(core,99),k,.54,.94);
        }
        void cool(double seconds,double room){
            if(!(seconds>=0))throw new IllegalArgumentException();
            cooling+=seconds;skin+=(room-skin)*rate(seconds/(5+size));
            core+=(room-core)*rate(seconds/(10+8*size));
        }
        void audit(){
            if(!(abs(initial+taken-mass()-lost-evap)<1e-7&&abs(gasIn-mobile()-gas.fixed-gas.escaped)<1e-7&&
                min(water,dry)>=0&&gel>=0&&gel<=1&&volume()>0))throw new AssertionError();
        }
    }
    record Run(Zone[] zones,Heat env,int sec,int cool,double room){}
    static Run noodle(double mm,int time,double rest){
        var d=new Dough(100,45).work(30,rest);
        return new Run(new Zone[]{d.shape(1,12,mm,0,.97)},new Heat(100,true,1800),time,30,15);
    }
    static Run disc(int time,double topping,double work){
        var d=new Dough(250/1.625,250-250/1.625).work(work,1200).supply(3600,470);
        return new Run(new Zone[]{d.shape(.7,22,3,topping,.90),d.shape(.3,5,16,0,.12)},new Heat(439,false,0),time,60,22);
    }
    static Run loaf(double t,double work,int sec){
        double f=744/1.612;
        var d=new Dough(f,744-f).work(work,1200).supply(10800,1774.11*744/315);
        return new Run(new Zone[]{d.shape(1,4,90,0,.04)},new Heat(t,false,0),sec,3600,22);
    }
    static double total(Run r){double v=0;for(Zone z:r.zones)v+=z.volume();return v;}
    static int cases;
    static void run(String name,Run r,double dt,boolean emit){
        double[][] at=new double[r.zones.length][3];for(double[] a:at)Arrays.fill(a,-1);int[] targets={90,95,98};
        for(double s=0;s<r.sec;s+=dt){
            for(Zone z:r.zones)z.step(r.env,dt);
            for(int j=0;j<r.zones.length;j++)for(int i=0;i<3;i++)if(at[j][i]<0&&r.zones[j].core>=targets[i])at[j][i]=(s+dt)/60;
        }
        for(int i=0;i<r.zones.length;i++){
            var z=r.zones[i];z.audit();
            double tc=z.core,ts=z.skin;
            z.cool(r.cool,r.room);z.audit();
            if(emit)System.out.printf(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%s,%.2f%n",
                name,i,r.sec,z.initial,z.mass(),z.taken,z.lost,z.evap,100*(z.water+z.cover)/z.mass(),tc,ts,z.core,z.gel,z.set,z.lock,z.volume()/z.mass(),z.brown,z.burn,at[i][0],at[i][1],at[i][2],z.torn,100*z.centerMoist);
        }
        if(emit)cases++;
    }
    static volatile double sink;
    static void bench(int count,int stride){
        Run[] a=new Run[count];double[] ns=new double[3000];
        // Cycle through staggered active appliances. Re-initialisation is outside the timer.
        int[] ages=new int[count];
        for(int i=0;i<count;i++) {
            a[i]=sample(i);
            ages[i]=(i*37)%a[i].sec;
            for(int s=0;s<ages[i];s++)for(Zone z:a[i].zones)z.step(a[i].env,1);
        }
        double sum=0;
        for(int tick=-1500;tick<ns.length;tick++){
            int start=Math.floorMod(tick,stride);
            for(int i=start;i<count;i+=stride)if(ages[i]>=a[i].sec){a[i]=sample(i);ages[i]=0;}
            long t=System.nanoTime();
            for(int i=start;i<count;i+=stride){
                Run r=a[i];
                for(Zone z:r.zones)z.step(r.env,1);
                ages[i]++;sum+=total(r);
            }
            long elapsed=System.nanoTime()-t;
            if(tick>=0)ns[tick]=elapsed/1e6;
        }
        sink=sum;Arrays.sort(ns);
        for(Run r:a)for(Zone z:r.zones)z.audit();
        System.out.printf(Locale.ROOT,"%d,%d,%.5f,%.5f,%.5f,%.5f%n",count,stride,ns[1499],ns[2849],ns[2969],ns[2999]);
    }
    static Run sample(int i){return switch(i%3){case 0->noodle(3,720,1200);case 1->disc(80,65,30);default->loaf(200,30,1800);};}
    // Numeric operation stream for the JSON adapter. No dish labels.
    static void pipeline(){
        Scanner in=new Scanner(System.in).useLocale(Locale.ROOT);
        if(!in.next().equals("wheat"))throw new IllegalArgumentException();
        Dough d=new Dough(in.nextDouble(),in.nextDouble());
        ArrayList<Zone> zs=new ArrayList<>();
        boolean heated=false;
        while(in.hasNext()){
            String op=in.next();
            switch(op){
                case "work"->{if(d.fraction!=0)throw new IllegalStateException();d.work(in.nextDouble(),in.nextDouble());}
                case "supply"->{if(d.fraction!=0)throw new IllegalStateException();d.supply(in.nextDouble(),in.nextDouble());}
                case "shape"->{if(heated)throw new IllegalStateException();zs.add(d.shape(in.nextDouble(),in.nextDouble(),in.nextDouble(),in.nextDouble(),in.nextDouble()));}
                case "heat"->{
                    if(abs(d.fraction-1)>1e-9)throw new IllegalStateException();
                    double t=in.nextDouble(),bath=in.nextDouble();int seconds=in.nextInt();
                    if(bath<0||seconds<1||seconds>86400||(bath>0&&(t!=100||zs.size()!=1)))throw new IllegalArgumentException();
                    Heat e=new Heat(t,bath>0,bath);
                    for(int i=0;i<seconds;i++)for(Zone z:zs)z.step(e,1);
                    heated=true;
                }
                case "cool"->{if(!heated)throw new IllegalStateException();double s=in.nextDouble(),t=in.nextDouble();for(Zone z:zs)z.cool(s,t);}
                default->throw new IllegalArgumentException(op);
            }
            for(int i=0;i<zs.size();i++){
                Zone z=zs.get(i);z.audit();
                long start=round(1000*z.initial),gain=round(z.taken*1000),loss=round(z.lost*1000),steam=round(z.evap*1000);
                System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%d,%d,%d,%.5f,%.5f,%.5f,%.5f,%.5f,%s%n",
                    op,i,start,gain,loss,steam,start+gain-loss-steam,z.core,z.skin,z.volume(),z.gel,z.brown,z.torn);
            }
        }
        if(!heated)throw new IllegalStateException();
    }
    public static void main(String[] args)throws Exception{
        Mechanics19.table=Mechanics19.read("wheat19.csv");
        if(args.length>0&&args[0].equals("pipe")){pipeline();return;}
        if(args.length>0&&args[0].equals("bench")){
            System.out.println("vessels,stride,p50_ms,p95_ms,p99_ms,max_ms");
            for(int n:new int[]{64,256,1024})for(int s:new int[]{1,4})bench(n,s);return;
        }
        System.out.println("trial,zone,sec,start_g,end_g,gain_g,solidsLost_g,evap_g,moisture_pct,core_C,skin_C,cooled_C,gel,set,locked,ml_g,brown,burn,t90_min,t95_min,t98_min,torn,coreWater_pct");
        for(double mm:new double[]{2.25,3,4})for(int sec:new int[]{300,600,900})for(int rest:new int[]{0,1200})
            run("udon_"+mm+"_"+rest,noodle(mm,sec,rest),1,true);
        for(int top:new int[]{0,65})for(int time:new int[]{60,80,100})for(int work:new int[]{5,30,75})
            run("pizza_"+top+"_"+work,disc(time,top,work),1,true);
        for(int t:new int[]{200,220,240})for(int work:new int[]{5,30,75})
            run("bread_"+t+"_"+work,loaf(t,work,1800),1,true);
        for(int i=0;i<3;i++){
            Run a=sample(i),b=sample(i);run("a",a,1,false);run("b",b,.25,false);
            System.err.println("dt 1 vs .25 relative volume difference "+abs(total(a)/total(b)-1));
        }
        for(int t:new int[]{200,220,240}) run("long_"+t,loaf(t,30,2160),1,true);
        System.err.println(cases+" processes passed");
    }
}
