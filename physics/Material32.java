/** One physical Cell per layer, ordered from centre to contact surface.
 * Body.core is only a projection for legacy consumers (including chew).
 */
class Material32 extends PanLayers31 {
    final Forge24.Cell[] cells;
    final double[][] carry;
    final double[] capacity;
    boolean reverse;
    Material32(Forge24.Body b,int layers){
        super(b,layers);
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
        if(whole!=0)Forge24.move(a,b,k,min(abs(whole),max(0,a.mass()-1)));
    }
    void transfer(int i,double dt){
        Forge24.Cell a=cells[i-1],b=cells[i];
        double wa=a.q[0],wb=b.q[0],sum=wa+wb;
        double dx=radius*(volume[i-1]+volume[i])*.5;
        double D=9.2e-10*exp(.018*(min(100,(a.t+b.t)*.5)-20))*(1+.7*(a.soft+b.soft));
        // Interface distance is half the sum of neighbouring widths.
        // The normalized relaxation time also depends on both cell volumes.
        double dose=D*dt*(1/volume[i-1]+1/volume[i])/(radius*dx);
        if(wa>0&&wb>0){
            flux(i,0,5,(a.q[5]*wb-b.q[5]*wa)/sum*Forge24.rate(dose));
            flux(i,1,4,(a.dissolved()*wb-b.dissolved()*wa)/sum*Forge24.rate(.7*dose));
            a.diffuseTaste(b,Forge24.rate(dose));
        }
        double u=volume[i-1],v=volume[i];
        double freeA=wa-a.bound()+.3*a.den*min(wa,a.q[2]*2.);
        double freeB=wb-b.bound()+.3*b.den*min(wb,b.q[2]*2.);
        flux(i,2,0,(freeA*v-freeB*u)/(u+v)*Forge24.rate(dose*2));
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
            c.freeze(0,dt);c.chemistry(dt,0);c.react(dt);
        }
        project(b);
    }
    @Override void sync(Forge24.Body b){
        for(int i=0;i<n;i++)t[i]=cells[i].t;
        surface=b.shell.t;
    }
    @Override void output(){
        super.output();
        for(Forge24.Cell c:cells){
            c.validate();
            StringBuilder line=new StringBuilder("#cell");
            for(long mg:c.q)line.append(",").append(mg);
            System.out.println(line.append(",").append(c.t).append(",").append(c.gel)
                .append(",").append(c.den).append(",").append(c.soft).append(",").append(c.ice));
        }
    }
}
