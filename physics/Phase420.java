/** One sealed compliant cavity. gas owns both the vapour and its sub-mg film. */
class Phase420 extends Phase419 {
    Coupling421 coupling;
    long ug,up,down,maximum;
    double stretch,input,cooling,reaction,initial,drift,work,breakAt,damage;
    boolean started;
    Phase420(double ml,double modulus,double limit){
        super(ml,modulus);
        breakAt=limit;
    }
    double pocket(){
        return gas.c.q[0]*.00418*gas.c.t+ug*.001*latent(gas.c.t)+work;
    }
    double energy(Fry415 f){
        double sum=pocket()+f.steam.c.q[0]*hv(f.steam.c.t);
        for(var n:f.nodes.values())sum+=n.c.cap()*n.c.t;
        return sum+f.oil.c.cap()*f.oil.c.t+f.leak.c.cap()*f.leak.c.t;
    }
    void start(Fry415 f){
        if(!started){initial=energy(f);started=true;}
    }
    void check(Fry415 f){
        drift=max(drift,abs(energy(f)-initial-input-cooling-reaction));
    }
    double expansion(double p){
        double b=101.325-stiffness;
        return max(0,min(.6,(sqrt(b*b+4*stiffness*p)-b)/(2*stiffness)-1));
    }
    @Override void step(Fry415 f,double dt){
        var c=f.inside.c;var v=gas.c;
        double t=c.t,k=t+273.15,air=101.325*k/298.15;
        double h=c.cap()*t+pocket();
        double sat=c.awAt(c.q[0])*saturation(t);
        double b=101.325-stiffness-sat;
        double x=max(1,min(1.6,(sqrt(b*b+4*stiffness*air)-b)/(2*stiffness)));
        double target=sat*volume*x/(.46152*k);
        // Finite exchange time (2 s). Keep a continuous residual below one microgram.
        double delta=(target*1000-ug)*Forge24.rate(dt/2)+residual;
        long d=round(delta);residual=delta-d;
        long available=min(c.mass()-1,(long)max(0,c.q[0]-c.bound()));
        long next=max(0,min(ug+d,1000*(v.q[0]+available)));
        next=min(next,ug+(long)(max(0,t)*c.cap()*500/latent(t)));
        long m=(next+999)/1000-v.q[0];
        if(m>0)c.origin.move(v.origin,0,m,c.q[0]);
        if(m<0)v.origin.move(c.origin,0,-m,v.q[0]);
        v.q[0]+=m;c.q[0]-=m;
        up+=max(0,next-ug);down+=max(0,ug-next);ug=next;
        maximum=max(maximum,ug);
        double p=air+ug*.001*.46152*k/volume;
        stretch=expansion(p);
        work=volume*.001*(101.325*stretch+.5*stiffness*stretch*stretch);
        peakP=max(peakP,p/(1+stretch)-101.325);
        peakStretch=max(peakStretch,stretch);
        // Irreversible interface damage reduces heat contact, not stock.
        double old=damage;
        damage=max(old,min(.9,max(0,stretch-breakAt)*2));
        if(damage>old)for(var e:f.edges)if(e.x==f.inside&&e.y.id.startsWith("w"))
            e.conductance*=(1-damage)/(1-old);
        if(coupling!=null)coupling.update(f,this,dt);
        c.t=v.t=(h-work-.001*ug*2.48524)/(c.cap()+v.cap()-.00000228*ug);
        error=max(error,abs(h-c.cap()*c.t-pocket()));
        Forge24.require(ug>=0&&ug<=1000*v.q[0]&&Double.isFinite(c.t));
    }
    double residual;
    @Override void report(){
        System.out.println("phase "+ug+" "+(1000*gas.c.q[0]-ug)+" "+maximum+" "+up+" "+down+" "+peakP+" "+peakStretch+" "+damage+" "+input+" "+cooling+" "+reaction+" "+work+" "+drift+" "+error+(coupling==null?"":" "+coupling.d.small/1000.0+" "+coupling.d.medium/1000.0+" "+coupling.d.large/1000.0+" "+coupling.factor));
    }
    void save(DataOutputStream w)throws IOException{
        for(double v:new double[]{volume,stiffness,breakAt,residual,stretch,input,cooling,reaction,initial,drift,work,damage,peakP,peakStretch,error,externalJ})w.writeDouble(v);
        w.writeBoolean(started);
        for(long v:new long[]{ug,up,down,maximum})w.writeLong(v);
    }
    static Phase420 read(DataInputStream r)throws IOException{
        var a=new Phase420(r.readDouble(),r.readDouble(),r.readDouble());
        return readInto(r,a);
    }
    static Phase420 readInto(DataInputStream r,Phase420 a)throws IOException{
        a.residual=r.readDouble();a.stretch=r.readDouble();a.input=r.readDouble();a.cooling=r.readDouble();
        a.reaction=r.readDouble();a.initial=r.readDouble();a.drift=r.readDouble();a.work=r.readDouble();
        a.damage=r.readDouble();a.peakP=r.readDouble();a.peakStretch=r.readDouble();a.error=r.readDouble();a.externalJ=r.readDouble();
        a.started=r.readBoolean();a.ug=r.readLong();a.up=r.readLong();a.down=r.readLong();a.maximum=r.readLong();
        return a;
    }
}
