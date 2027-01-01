/** Reference-volume water balance. All inventories stay in Material32.cells.
 * The signed surface flux and the interior flux use the same water excess.
 */
class Water36 {
    Flow37 flow;
    final Material32 grid;
    final Forge24.Body body;
    final double[] initial, excess, capacity;
    final double[][] transitions;
    final double[] residual=new double[2];
    final boolean meat;
    final double starchDemand;
    double pressure;
    long incoming,outgoing;

    Water36(Material32 m,Forge24.Body b,boolean muscle){
        grid=m;
        body=b;
        meat=muscle;
        initial=new double[m.n];
        excess=new double[m.n];
        capacity=new double[m.n];
        transitions=new double[m.n][3];
        starchDemand=max(0,2.1*b.q(3)-b.q(0));
        for(int i=0;i<m.n;i++)initial[i]=m.cells[i].q[0];
        prepare(0,0);
    }
    static double salt(Forge24.Cell c){
        return min(.15,c.q[5]/(1.+c.q[0]));
    }
    void prepare(double dt,double kPa){
        pressure=kPa;
        for(int i=0;i<grid.n;i++){
            Forge24.Cell c=grid.cells[i];
            double[] z=transitions[i];
            if(meat){
                // DSC peaks are anchors, not measured kinetic constants.
                for(int j=0;j<3;j++){
                    double peak=j==0?54:j==1?65:77;
                    double target=Forge24.clamp01((c.t-peak+7)/14);
                    z[j]+=max(0,target-z[j])*Forge24.rate(dt/25);
                }
            }
            double squeeze=(.16*z[0]+.06*z[1]+.15*z[2])
                *Forge24.retentionFactor(100.*c.q[5]/max(1,c.mass()));
            if(grid.tissue!=null)
                squeeze=grid.tissue.step(i,c.t,dt)*Forge24.retentionFactor(100.*c.q[5]/max(1,c.mass()));
            if(!meat)squeeze+=.15*body.prepDamage*c.soft;
            double compression=.35*kPa/(10+kPa);
            double grain=min(.303*c.q[3],starchDemand*grid.volume[i]);
            double uptake=grain+(starchDemand*grid.volume[i]-grain)*c.gel;
            capacity[i]=max(c.bound(),(initial[i]*(1-squeeze)+uptake)*(1-compression));
            excess[i]=c.q[0]-capacity[i];
        }
    }
    // Salt difference is a bounded osmotic proxy, not an absolute pressure.
    double interior(int i,double dose){
        if(grid.tissue!=null)dose*=min(grid.tissue.permeability(i-1),grid.tissue.permeability(i));
        double u=grid.volume[i-1],v=grid.volume[i];
        double osm=2*(salt(grid.cells[i])-salt(grid.cells[i-1]));
        return ((excess[i-1]*v-excess[i]*u)+osm*(initial[i-1]*v+initial[i]*u)*.5)
            /(u+v)*Forge24.rate(2*dose);
    }
    void surface(int i,Forge24.Cell bath,double dt,Forge24.Body b){
        Forge24.Cell c=grid.cells[i];
        int side=i==0?0:1;
        double osm=bath.q[0]==0?0:2*(salt(bath)-salt(c));
        double drive=excess[i]+osm*initial[i];
        if(drive<0 && bath.q[0]==0)return;
        double k=.002+.006*Forge24.clamp01(starchDemand/grid.initialMg)+(.018*(1-exp(-pressure/10.)))+.014*Forge24.clamp01((c.t-35)/40);
        k*=1+2*Forge24.clamp01(b.prepDamage);
        if(grid.tissue!=null)k*=grid.tissue.permeability(i);
        double dose=k*dt*.3/grid.volume[i];
        double request=residual[side]+drive*Forge24.rate(dose);
        long mg=(long)request;
        residual[side]=request-mg;
        if(mg>0){
            long available=max(0,min(c.mass()-1,(long)(c.q[0]-c.bound()-c.ice)));
            long sent=flow==null?Forge24.move(c,bath,0,min(mg,available)):
                flow.transport(c,bath,min(mg,available),i==0?0:grid.n,1);
            outgoing+=sent;
            b.released+=sent;b.prepWaterBath+=sent;
            if(i==0)grid.dripMg+=sent;
        }else if(mg<0){
            long take=min(-mg,max(0,(long)(bath.q[0]-bath.ice)));
            incoming+=flow==null?Forge24.move(bath,c,0,take):
                flow.transport(bath,c,take,i==0?0:grid.n,0);
        }
    }
    void step(Forge24.Body b,Forge24.Cell bath,double dt,double kPa){
        prepare(dt,kPa);
        if(flow!=null){
            flow.extract(grid.n-1,bath,dt);
            if(grid.face!=null)flow.extract(0,bath,dt);
        }
        surface(grid.n-1,bath,dt,b);
        if(grid.face!=null)surface(0,bath,dt,b);
        for(int i=0;i<grid.n;i++)excess[i]=grid.cells[i].q[0]-capacity[i];
    }
    void output(){
        if(grid.tissue!=null)grid.tissue.output(initial,grid.initialMg);
        if(flow!=null)flow.output();
        prepare(0,pressure);
        long bound=0,held=0,free=0;
        double[] mean=new double[3];
        for(int i=0;i<grid.n;i++){
            Forge24.Cell c=grid.cells[i];
            long w=c.q[0],a=min(w,round(c.bound())),h=min(w-a,max(0,round(capacity[i])-a));
            bound+=a;held+=h;free+=w-a-h;
            for(int j=0;j<3;j++)mean[j]+=grid.volume[i]*transitions[i][j];
        }
        System.out.println("#water36,"+bound+","+held+","+free+","+incoming+","+outgoing+","+pressure
            +","+mean[0]+","+mean[1]+","+mean[2]);
    }
}
