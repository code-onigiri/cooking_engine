/** Radial finite volumes with a convective boundary. Lengths in m, time in s.
 * d=1 symmetric plate, 2 long cylinder, 3 sphere. No mass flux.
 */
class Thermal30 {
    final int n, d;
    final double rho, cp, k, alpha, radius;
    final double[] t, volume, conductance, lower, upper, inverse, gel, den;
    // Diagnostic only: relaxation toward two temperature-dependent yield
    // components. No removal from the sealed vessel or the mass ledger.
    Tissue413 tissue;
    double[] startWater;
    long startMass;
    void tissue(String key,Forge24.Body b){
        tissue=Tissue413.make(key,n);
        if(tissue==null)return;
        startMass=b.mass();
        startWater=new double[n];
        for(int i=0;i<n;i++)startWater[i]=volume[i]*b.q(0);
    }
    double lowDose, highDose, slowBase, slowSlope;
    double surface, energy, elapsed, hit=-1, drift;
    final List<double[]> trace=new ArrayList<>();

    Thermal30(Forge24.Body b,int dimension,int layers,double diameter){
        d=dimension;n=layers;
        Forge24.require(n>=2&&n<=64&&d>=1&&d<=3);
        double initial=b.shell.t;
        // Choi & Okos constituent fits at 50 C. R approximated as carbohydrate.
        double u=50, v=u*u;
        double[] densities={997.18+.0031439*u-.0037574*v,925.59-.41757*u,
            1329.9-.5184*u,1599.1-.31046*u,2423.8-.28063*u};
        double[] conductivity={.57109+.0017625*u-.0000067036*v,
            .18071-.00027604*u-.00000017749*v,.17881+.0011958*u-.0000027178*v,
            .20141+.0013874*u-.0000043312*v,.32962+.0014011*u-.0000029069*v};
        double[] masses={b.q(0),b.q(1),b.q(2),b.q(3)+b.q(4)+b.q(6),b.q(5)};
        double vol=0, mix=0;
        for(int i=0;i<masses.length;i++){
            double vi=masses[i]/densities[i];vol+=vi;mix+=vi*conductivity[i];
        }
        rho=b.mass()/vol;k=mix/vol;
        cp=(b.shell.cap()+b.core.cap())*1e6/b.mass();
        alpha=k/(rho*cp);
        radius=diameter==0?cbrt(3*vol*1e-6/(4*PI)):diameter*.0005;
        Forge24.require(radius>0&&(diameter>0||d==3));
        b.mm=radius*2000;
        t=new double[n];volume=new double[n];conductance=new double[n+1];
        lower=new double[n];upper=new double[n];inverse=new double[n];
        gel=new double[n];den=new double[n];
        surface=initial;
        for(int i=0;i<n;i++){
            double x=i/(double)n;
            volume[i]=pow((i+1.)/n,d)-pow(x,d);
            conductance[i]=d*pow(x,d-1)*alpha*n/(radius*radius);
            t[i]=initial;gel[i]=b.shell.gel;den[i]=b.shell.den;
        }
        conductance[0]=0;
        if(initial>=90)hit=0;
    }
    // Factor the implicit tridiagonal operator once per constant-boundary stage.
    void prepare(double dt,double h){
        conductance[n]=d/(rho*cp*radius)/(1/h+radius/(2*n*k));
        for(int i=0;i<n;i++){
            lower[i]=dt*conductance[i]/volume[i];
            double right=dt*conductance[i+1]/volume[i];
            inverse[i]=1/(1+lower[i]+right-(i==0?0:lower[i]*upper[i-1]));
            upper[i]=right*inverse[i];
        }
    }
    double mean(){
        double avg=0;
        for(int i=0;i<n;i++)avg+=volume[i]*t[i];
        return avg;
    }
    void advance(Forge24.Body b,double seconds,double ambient,double h,double maxStep){
        Forge24.require(seconds>0&&seconds<=20000&&ambient>=0&&ambient<=100&&h>0&&maxStep>0);
        int steps=(int)ceil(seconds/maxStep);
        double dt=seconds/steps,cap=b.shell.cap()+b.core.cap(),before=mean(),gain=0;
        prepare(dt,h);
        trace.clear();
        trace.add(new double[]{elapsed,surface,t[0],before});
        double hydrated=Forge24.clamp01(b.q(0)/(1.+1.4*b.q(3)));
        for(int j=1;j<=steps;j++){
            double prev=t[0];
            for(int i=0;i<n;i++)
                t[i]=(t[i]+(i==0?0:lower[i]*t[i-1]))*inverse[i];
            double next=ambient,low=0,high=0,base=0,slope=0;
            for(int i=n-1;i>=0;i--){
                t[i]+=upper[i]*next;
                next=t[i];
                double z=t[i];
                if(tissue!=null)tissue.step(i,z,dt);
                if(b.q(2)>0){
                    den[i]+=(1-den[i])*Forge24.setStep(z,b.q(5)/(1.+b.q(0)),dt);
                    // Separate empirical slow response. No claim of a
                    // measured protein reaction below the fast onset.
                    base+=volume[i]*Forge24.clamp01((z-45)/5);
                    slope+=volume[i]*Forge24.clamp01((z-50)/10);
                    low+=volume[i]*den[i]*Forge24.clamp01((z-45)/15);
                    high+=volume[i]*den[i]*Forge24.clamp01((z-60)/10);
                }
                if(z>55&&b.q(3)>0)
                    gel[i]+=(1-gel[i])*Forge24.rate(.14*dt*Forge24.clamp01((z-55)/28)*hydrated);
            }
            double relax=Forge24.rate(dt/2400);
            lowDose+=max(0,low-lowDose)*relax;
            highDose+=max(0,high-highDose)*relax;
            slowBase+=max(0,base-slowBase)*relax;
            slowSlope+=max(0,slope-slowSlope)*relax;
            gain+=cap*dt*conductance[n]*(ambient-t[n-1]);
            surface=ambient-(ambient-t[n-1])/(1+h*radius/(2*n*k));
            if(surface>=60)b.hotSeconds+=dt;
            if(hit<0&&prev<90&&t[0]>=90)hit=elapsed+dt*(90-prev)/(t[0]-prev);
            elapsed+=dt;
            if(j%((steps+119)/120)==0||j==steps)
                trace.add(new double[]{elapsed,surface,t[0],mean()});
        }
        energy+=gain;
        drift+=cap*(mean()-before)-gain;
        Forge24.require(abs(drift)<.001);
        // Project onto the existing mass ledger without treating centre temperature
        // as the average temperature of the entire inner 70%.
        double shellShare=b.shell.cap()/cap;
        for(int side=0;side<2;side++){
            Forge24.Cell a=side==0?b.core:b.shell;
            double weight=0,ts=0,gs=0,ds=0,left=1-shellShare;
            for(int i=0;i<n;i++){
                double inner=min(volume[i],max(0,left));left-=inner;
                double w=side==0?inner:volume[i]-inner;
                ts+=w*t[i];gs+=w*gel[i];ds+=w*den[i];weight+=w;
            }
            if(weight>1e-12){a.t=ts/weight;a.gel=gs/weight;a.den=ds/weight;}
        }
    }
    void output(){
        StringBuilder line=new StringBuilder("#thermal");
        for(double x:new double[]{d,n,radius*2000,rho,cp,k,alpha*1e6,energy,drift,hit})
            line.append(",").append(x);
        for(double x:t)line.append(",").append(x);
        System.out.println(line);
        if(tissue!=null&&!(this instanceof PanLayers31))tissue.output(startWater,startMass);
        if(!(this instanceof PanLayers31))System.out.println("#dose,"+lowDose+","+highDose+","+slowBase+","+slowSlope);
        for(double[] row:trace)
            System.out.println("#profile,"+row[0]+","+row[1]+","+row[2]+","+row[3]);
    }
}
