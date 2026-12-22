/** Symmetric slab with one well-mixed contact layer and n-1 core volumes.
 * Only the existing Cell ledger owns matter. The internal grid stores the
 * temperature profile about the core mean, never a second inventory.
 */
class PanLayers31 extends Thermal30 {
    final double baseCapacity;
    PanLayers31(Forge24.Body b,int layers){
        super(b,1,layers,b.mm);
        baseCapacity=b.core.cap()+b.shell.cap();
        Arrays.fill(volume,.7/(n-1));
        volume[n-1]=.3;
        for(int i=1;i<n;i++)
            conductance[i]=baseCapacity*alpha/(radius*radius*.5*(volume[i-1]+volume[i]));
        conductance[n]=0;
    }
    double innerMean(){
        double s=0;
        for(int i=0;i<n-1;i++)s+=t[i];
        return s/(n-1);
    }
    // Transfers of water, dissolved solids and fat change the core heat
    // capacity. Preserve the ledger's new mean without creating extrema.
    void sync(Forge24.Body b){
        double avg=innerMean(),scale=1;
        double target=b.core.t, ceiling=b.core.q[0]>0?100:550;
        for(int i=0;i<n-1;i++){
            double x=t[i]-avg;
            if(x>0)scale=min(scale,(ceiling-target)/x);
            if(x<0)scale=min(scale,-target/x);
        }
        for(int i=0;i<n-1;i++)t[i]=target+max(0,scale)*(t[i]-avg);
        surface=t[n-1]=b.shell.t;
    }
    void conduct(Forge24.Body b,double dt){
        sync(b);
        double core=b.core.cap(),outer=b.shell.cap();
        if(core<=0||outer<=0)return;
        double before=core*b.core.t+outer*b.shell.t;
        for(int i=0;i<n;i++){
            double factor=dt/(i==n-1?outer:core/(n-1));
            lower[i]=conductance[i]*factor;
            double right=conductance[i+1]*factor;
            inverse[i]=1/(1+lower[i]+right-(i==0?0:lower[i]*upper[i-1]));
            upper[i]=right*inverse[i];
            t[i]=(t[i]+(i==0?0:lower[i]*t[i-1]))*inverse[i];
        }
        for(int i=n-2;i>=0;i--)t[i]+=upper[i]*t[i+1];
        b.core.t=innerMean();
        b.shell.t=t[n-1];
        drift+=core*b.core.t+outer*b.shell.t-before;
        Forge24.require(abs(drift)<.001);
    }
    void finish(Forge24.Body b,double dt,double prev){
        sync(b);
        if(hit<0&&prev<90&&t[0]>=90)hit=elapsed+dt*(90-prev)/(t[0]-prev);
        elapsed+=dt;
    }
    void sample(Forge24.Body b){
        double a=b.shell.cap(),c=b.core.cap();
        if(a+c>0)trace.add(new double[]{elapsed,surface,t[0],(a*b.shell.t+c*b.core.t)/(a+c)});
    }
}
