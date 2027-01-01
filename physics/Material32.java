/** One physical Cell per layer, ordered from centre to contact surface.
 * Body.core is only a projection for legacy consumers (including chew).
 */
class Material32 extends PanLayers31 {
    // A symmetric slab split along its mid-plane. Cells still contain the
    // combined inventory of both identical halves, ordered cut face -> skin.
    // Constant mean density, isotropic or fiber-weighted deformation in material coordinates.
    // radius is the reference path (also the whole path after splitting).
    boolean flowMode(){return water!=null&&water.flow!=null;}
    Water36 water;
    boolean pork411,sugar411;
    // Static brined loin at 8 C. Fade the low-temperature prior by 20 C.
    static double salt411(double t,double base){
        return base+(1.8e-10-base)*Forge24.clamp01((20-t)/12);
    }
    // Aqueous sucrose, rotating disk study. Cap extrapolation, preserve matrix factor.
    static double sucrose411(double t,double base){
        double temp=max(5,min(40,t))+273.15;
        double aqueous=5e-10*exp(36300/8.314462618*(1/298.15-1/temp));
        return aqueous*base/(9.2e-10*exp(.018*(min(100,t)-20)));
    }
    boolean deform;
    final long initialMg;
    int axis; // 1 fibers in pan plane, 2 fibers along thickness
    double transverse, longitudinal, areaScale=1;
    double scale=1;
    double path(){return radius*scale;}
    @Override void finish(Forge24.Body b,double dt,double prev){
        super.finish(b,dt,prev);
        if(!deform)return;
        double ratio=b.mass()/(double)initialMg;
        scale=cbrt(ratio);
        if(axis!=0){
            double cross=0,along=0;
            for(int i=0;i<n;i++){
                cross+=volume[i]*cells[i].den*Forge24.clamp01((cells[i].t-50)/15);
                along+=volume[i]*cells[i].den*Forge24.clamp01((cells[i].t-70)/5);
            }
            transverse=max(transverse,cross);
            longitudinal=max(longitudinal,along);
            // Relative log strain from beef block CSA and length. Normalize to
            // measured inventory volume, so denaturation never deletes mass.
            double x=-log1p(-.22*transverse),y=-log1p(-.25*longitudinal);
            if(x+y>0 && ratio<1)scale=pow(ratio,(axis==1?.5*x:y)/(x+y));
        }
        areaScale=axis==0?scale*scale:ratio/scale;
        b.mm=path()*(face==null?2000:1000);
        // k A / dx. Capacity already follows mass.
        for(int i=1;i<n;i++)
            conductance[i]=baseCapacity*alpha*(axis==0?scale:areaScale/scale)/(radius*radius*.5*(volume[i-1]+volume[i]));
    }
    String face;
    double cutTime, cutJ, vaporCarry;
    double[] dripCarry;
    long dripMg, vaporMg;
    final double[] saltCarry=new double[2];
    double[][] liquidCarry;
    void split(Forge24.Body b,String orientation){
        Forge24.require(face==null&&(orientation.equals("up")||orientation.equals("down")));
        face=orientation;dripCarry=new double[n];liquidCarry=new double[n][2];
        cutTime=elapsed;
        b.mm*=.5;
        hit=-1;
        trace.clear();
    }
    double midTemperature(){
        double x=0;
        for(int i=0;i<n;i++){
            double centre=x+.5*volume[i];
            if(centre>=.5){
                double left=x-.5*volume[i-1];
                return cells[i-1].t+(cells[i].t-cells[i-1].t)*(.5-left)/(centre-left);
            }
            x+=volume[i];
        }
        throw new IllegalStateException("empty profile");
    }
    // Evaporation and juice are distinct destinations. Preserve at least one
    // mg in the cell so the conduction matrix remains defined.
    void vent(Forge24.Engine e,double exposedArea,double dt,double stir){
        Forge24.Cell a=cells[0];
        if(a.q[0]==0||a.t<=20)return;
        double drive=e.drying(a);
        vaporCarry+=exposedArea*drive*5500*(.6+.4*stir)*dt;
        long request=max((long)vaporCarry,e.flash(a));
        vaporCarry-=floor(vaporCarry);
        long m=min(min(a.q[0],a.mass()-1),min(request,(long)((a.t-20)*a.cap()/2.26)));
        if(m<=0)return;
        a.heat(-2.26*m);
        e.vaporJ+=m*(2.26+Forge24.cp[0]*a.t);
        if(e.tracker!=null)a.origin.move(e.tracker.cloud,0,m,a.q[0]);
        a.q[0]-=m;e.vapor+=m;vaporMg+=m;
    }
    void contact(Forge24.Body b,Forge24.Cell bath,double dt,double stir){
        Forge24.Cell a=cells[0];
        double leak=1+2*Forge24.clamp01(b.prepDamage);
        if(bath.q[0]>0){
            double g=.001*b.mass()*b.active();
            Forge24.exchange(a,bath,g*.50*Forge24.clamp01(bath.q[0]/(.5*b.mass()+1))*(1+stir),dt);
            if(a.q[0]>0){
                double r=Forge24.rate(dt*(.005+.018*stir)*b.active()*leak);
                for(int j=0;j<2;j++){
                    int k=j==0?5:4;
                    double amount=(bath.q[k]*(double)a.q[0]-a.q[k]*(double)bath.q[0])/(a.q[0]+bath.q[0]);
                    if(k==4&&flowMode())amount=(bath.dissolved()*a.q[0]-a.dissolved()*bath.q[0])/(a.q[0]+bath.q[0]);
                    saltCarry[j]+=amount*r*(j==0?1:.72);
                    long mg=(long)saltCarry[j];saltCarry[j]-=mg;
                    if(k==4&&flowMode()){
                        if(mg>0)Flow37.dissolved(bath,a,mg);
                        if(mg<0)Flow37.dissolved(a,bath,-mg);
                        continue;
                    }
                    if(mg>0)Forge24.move(bath,a,k,mg);
                    if(mg<0)Forge24.move(a,bath,k,-mg);
                }
                a.diffuseTaste(bath,r);
            }
        }
        if(water!=null)return;
        // Drain the same physical depth regardless of mesh spacing.
        // The 1 mm active depth and 0.023/s rate are scenario parameters.
        double remaining=min(.7,.001/path());
        for(int i=0;i<n-1&&remaining>0;i++){
            double fraction=min(1,remaining/volume[i]);
            drain(i,fraction,b,bath,dt);
            remaining-=volume[i];
        }
    }
    void drain(int i,double fraction,Forge24.Body b,Forge24.Cell bath,double dt){
        Forge24.Cell a=cells[i];
        double muscle=Forge24.clamp01((a.q[2]/(double)a.mass()-.10)*12)*Forge24.clamp01(1-4.*a.q[3]/a.mass());
        double free=max(0,a.q[0]-a.bound());
        if(axis!=0)muscle*=Forge24.retentionFactor(100.*a.q[5]/a.mass());
        dripCarry[i]+=free*muscle*a.den*Forge24.rate(.023*dt*fraction*(1+2*Forge24.clamp01(b.prepDamage)));
        long water=min((long)free,(long)dripCarry[i]);
        dripCarry[i]-=floor(dripCarry[i]);
        if(water>0){
            for(int j=0;j<2;j++){
                int k=j==0?5:4;
                liquidCarry[i][j]+=(j==0?a.q[k]:a.dissolved())*water/a.q[0];
                long mg=(long)liquidCarry[i][j];liquidCarry[i][j]-=mg;
                dripMg+=Forge24.move(a,bath,k,mg);
            }
            long moved=Forge24.move(a,bath,0,water);
            dripMg+=moved;b.released+=moved;b.prepWaterBath+=moved;
        }
    }
    final Forge24.Cell[] cells;
    final double[][] carry;
    final double[] capacity;
    boolean reverse;
    Material32(Forge24.Body b,int layers){
        super(b,layers);
        initialMg=b.mass();
        cells=new Forge24.Cell[n];carry=new double[n][4];capacity=new double[n];
        cells[n-1]=b.shell;
        Forge24.Cell src=b.core;
        long[] initial=src.q.clone();
        for(int i=0;i<n-1;i++){
            Forge24.Cell c=cells[i]=new Forge24.Cell();
            for(int k=0;k<initial.length;k++){
                long cumulative=round(initial[k]*(i+1.)/(n-1));
                Forge24.move(src,c,k,cumulative-(initial[k]-src.q[k]));
            }
            Forge24.require(c.mass()>0);
            t[i]=c.t;
        }
        project(b);
    }
    void project(Forge24.Body b){
        Forge24.Cell core=b.core;
        Arrays.fill(core.q,0);Arrays.fill(core.tr,0);Arrays.fill(core.taste,0);
        double heat=0,gelMass=0,denMass=0,softMass=0;
        core.acid=core.ice=core.crystal=core.dairy=core.cb=core.iv=core.v=core.network=0;
        for(int i=0;i<n-1;i++){
            Forge24.Cell c=cells[i];
            for(int j=0;j<c.q.length;j++)core.q[j]+=c.q[j];
            for(int j=0;j<c.tr.length;j++)core.tr[j]+=c.tr[j];
            for(int j=0;j<c.taste.length;j++)core.taste[j]+=c.taste[j];
            heat+=c.cap()*c.t;gelMass+=c.q[3]*c.gel;denMass+=c.q[2]*c.den;
            softMass+=c.mass()*c.soft;
            core.acid+=c.acid;core.ice+=c.ice;core.crystal+=c.crystal;core.dairy+=c.dairy;
            core.cb+=c.cb;core.iv+=c.iv;core.v+=c.v;core.network+=c.network*c.cb;
        }
        if(core.cb>0)core.network/=core.cb;
        core.t=heat/max(1e-15,core.cap());
        core.gel=gelMass/max(1,core.q[3]);core.den=denMass/max(1,core.q[2]);
        core.soft=softMass/max(1,core.mass());
    }
    // Signed sub-mg carry belongs to the interface, not either cell.
    void flux(int i,int slot,int k,double mg){
        double x=carry[i][slot]+mg;
        long whole=(long)x;
        carry[i][slot]=x-whole;
        Forge24.Cell a=cells[i-1],b=cells[i];
        if(whole<0){Forge24.Cell swap=a;a=b;b=swap;}
        if(whole==0)return;
        long qty=min(abs(whole),max(0,a.mass()-1));
        if(flowMode()&&k==0)water.flow.transport(a,b,qty,i,whole<0?0:1);
        else if(flowMode()&&k==4)Flow37.dissolved(a,b,qty);
        else Forge24.move(a,b,k,qty);
    }
    void transfer(int i,double dt){
        Forge24.Cell a=cells[i-1],b=cells[i];
        double wa=a.q[0],wb=b.q[0],sum=wa+wb;
        double dx=path()*(volume[i-1]+volume[i])*.5;
        double D=9.2e-10*exp(.018*(min(100,(a.t+b.t)*.5)-20))*(1+.7*(a.soft+b.soft));
        // Interface distance is half the sum of neighbouring widths.
        // The normalized relaxation time also depends on both cell volumes.
        double dose=D*dt*(1/volume[i-1]+1/volume[i])/(path()*dx);
        if(wa>0&&wb>0){
            double mean=.5*(a.t+b.t);
            double saltDose=pork411?dose*salt411(mean,D)/D:dose;
            double sugarDose=sugar411?dose*sucrose411(mean,D)/D:.7*dose;
            if(flowMode()&&water.flow.A>0)
                saltDose*=Flow37.rootD(water.flow.A,water.flow.E,.5*(a.t+b.t))/D;
            flux(i,0,5,(a.q[5]*wb-b.q[5]*wa)/sum*Forge24.rate(saltDose));
            flux(i,1,4,(a.dissolved()*wb-b.dissolved()*wa)/sum*Forge24.rate(sugarDose));
            a.diffuseTaste(b,Forge24.rate(dose));
        }
        double u=volume[i-1],v=volume[i];
        double freeA=wa-a.bound()+.3*a.den*min(wa,a.q[2]*2.);
        double freeB=wb-b.bound()+.3*b.den*min(wb,b.q[2]*2.);
        if(water==null)flux(i,2,0,(freeA*v-freeB*u)/(u+v)*Forge24.rate(dose*2));
        else {
            double request=water.interior(i,dose);
            double available=request>0?wa-a.bound()-a.ice:wb-b.bound()-b.ice;
            flux(i,2,0,copySign(min(abs(request),max(0,floor(available))),request));
            water.excess[i-1]=a.q[0]-water.capacity[i-1];
            water.excess[i]=b.q[0]-water.capacity[i];
        }
        flux(i,3,1,(a.q[1]*v-b.q[1]*u)/(u+v)*Forge24.rate(.1*dose));
    }
    @Override void conduct(Forge24.Body b,double dt){
        double before=0;
        for(int i=0;i<n;i++){
            Forge24.Cell c=cells[i];
            t[i]=c.t;capacity[i]=c.cap();before+=capacity[i]*t[i];
            if(capacity[i]<=0)return;
        }
        for(int i=0;i<n;i++){
            double f=dt/capacity[i];
            lower[i]=f*conductance[i];
            double r=f*conductance[i+1];
            inverse[i]=1/(1+lower[i]+r-(i==0?0:lower[i]*upper[i-1]));
            upper[i]=r*inverse[i];
            t[i]=(t[i]+(i==0?0:lower[i]*t[i-1]))*inverse[i];
        }
        double after=0;
        for(int i=n-1;i>=0;i--){
            if(i<n-1)t[i]+=upper[i]*t[i+1];
            cells[i].t=t[i];after+=capacity[i]*t[i];
        }
        drift+=after-before;
        Forge24.require(abs(drift)<.001);
        for(int i=1;i<n;i++)transfer(reverse?n-i:i,dt);
        reverse=!reverse;
        for(int i=0;i<n-1;i++){
            Forge24.Cell c=cells[i];
            if(c.t>100&&c.q[0]>0){
                b.shell.heat((c.t-100)*c.cap());c.t=100;
            }
            c.freeze(0,dt);c.chemistry(dt,0);c.react(dt,b.prepDamage);
        }
        project(b);
    }
    @Override void sync(Forge24.Body b){
        for(int i=0;i<n;i++)t[i]=cells[i].t;
        surface=b.shell.t;
    }
    @Override void output(){
        super.output();
        if(water!=null)water.output();
        if(deform)System.out.println("#shape,"+scale+","+path()*(face==null?2000:1000)+","+initialMg*areaScale/(radius*2000)*(face==null?1:2)+","+initialMg);
        if(axis!=0)System.out.println("#fiber,"+axis+","+transverse+","+longitudinal+","+areaScale);
        if(face!=null)System.out.println("#cut,"+face+","+cutTime+","+midTemperature()+","+dripMg+","+vaporMg+","+cutJ);
        for(Forge24.Cell c:cells){
            c.validate();
            StringBuilder line=new StringBuilder("#cell");
            for(long mg:c.q)line.append(",").append(mg);
            System.out.println(line.append(",").append(c.t).append(",").append(c.gel)
                .append(",").append(c.den).append(",").append(c.soft).append(",").append(c.ice));
        }
    }
}
