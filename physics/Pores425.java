/** Optional porous boundary. An interrupted fry keeps the same stocks and edge carries. */
class Pores425 {
    final int first,gap;
    final boolean sorption;
    final double mu;
    long dried;
    double retention(Forge24.Cell c){
        return retained(c)+(mu>0?.5*c.q[2]*max(0,min(1,(180-c.t)/80)):0);
    }
    // Mean of maize and Cyperus GAB parameters. Potato held out.
    static double retained(Forge24.Cell c){
        double x=.675*min(1,101.325/Phase419.saturation(c.t));
        return c.q[3]*.08925*16.5*x/((1-x)*(1+15.5*x));
    }
    final double radius,connected,saltD;
    final Fry415.Node film=new Fry415.Node("oilfilm");
    final Map<Fry415.Edge,Double> salt=new IdentityHashMap<>();
    long evaporated,hotOil,coldOil,water0;
    double voidMl,porosity,carry,drain,minimum,afterRest,initial;
    Pores425(String[] a){
        mu=a.length>8?Double.parseDouble(a[8]):0;
        sorption=a.length>7 && Boolean.parseBoolean(a[7]);
        first=Integer.parseInt(a[1]);gap=Integer.parseInt(a[2]);
        radius=Double.parseDouble(a[3]);connected=Double.parseDouble(a[4]);saltD=Double.parseDouble(a[5]);initial=Double.parseDouble(a[6]);
    }
    boolean hot(Fry415 f,double t){
        return t<first||(t>=first+gap&&t<f.seconds+gap);
    }
    void transport(Fry415.Edge e,double dt){
        var a=e.x.c;var b=e.y.c;
        double u=a.q[0],v=b.q[0];
        if(min(u,v)<1)return;
        double rate=Forge24.rate(2*dt*saltD/pow(.0005*(e.x.mm+e.y.mm),2));
        double delta=salt.getOrDefault(e,0.)+rate*(a.q[5]*v-b.q[5]*u)/(u*e.ny+v*e.nx);
        var src=delta>0?a:b;
        long moved=Forge24.move(src,src==a?b:a,5,(long)abs(delta));
        salt.put(e,delta-copySign(moved,delta));
        // Taste compounds follow aqueous gradients, aroma follows fat.
        for(int i=7;i<14;i++){
            int phase=i<10?0:1;
            double x=a.q[phase],y=b.q[phase];
            if(min(x,y)<1)continue;
            double l=a.origin.total(i),r=b.origin.total(i);
            double d=rate*(i<10?.55:.12)*(l*y-r*x)/(x*e.ny+y*e.nx);
            if(d>0)a.origin.marker(b.origin,i,d/l);
            if(d<0)b.origin.marker(a.origin,i,-d/r);
        }
    }
    void update(Fry415 f,double dt,double t,boolean heating){
        var s=f.surface.c;
        double volume=f.area*f.surface.mm*1000; // m² * mm -> mL
        if(t==0)water0=s.q[0];
        voidMl=min(.8*volume,max(initial,.08)*volume+evaporated*.00065);
        porosity=voidMl/volume;
        if(abs(t+dt-first)<dt*.5)minimum=s.q[0];
        if(abs(t+dt-first-gap)<dt*.5)afterRest=s.q[0];
        if(!f.mode.fat)return;
        var oil=film.c;
        if(heating){
            long target=round(mu>0?f.area*920e6*.00018:f.area/.014*2324.2478);
            Forge24.move(f.oil.c,oil,1,max(0,target-oil.q[1]));
        }
        double occupied=(hotOil+coldOil)/920.+max(0,s.q[0]-max(0,water0-evaporated))*.001;
        double available=max(0,voidMl*connected-occupied);
        // Washburn scaling. Effective wetting and cooling multipliers are hypotheses.
        double rate=radius*1e-6*.03*.03/(2*.045*pow(.001*f.surface.mm,2));
        if(mu>0){
            available=min(available,max(0,(dried*.10628542859718254-hotOil-coldOil)/920.));
            rate*=.045/mu;
        }
        carry+=min(oil.q[1],available*920)*Forge24.rate(dt*rate*(heating?.08:1));
        long added=Forge24.move(oil,s,1,min((long)carry,(long)(available*920)));
        carry-=floor(carry);
        if(heating)hotOil+=added;
        else{
            coldOil+=added;
            if(mu>0){
                double h=oil.q[1]/(920e6*f.area);
                drain+=oil.q[1]*(1-1/sqrt(1+2*920*9.81*dt*h*h/(3*mu*.05)));
            }else drain+=oil.q[1]*Forge24.rate(.035*dt);
            Forge24.move(oil,f.oil.c,1,(long)drain);
            drain-=floor(drain);
        }
    }
    void finish(Fry415 f){
        long residue=film.c.q[1];
        Forge24.move(film.c,f.surface.c,1,residue);
        System.out.println("phase "+evaporated+" "+porosity+" "+hotOil+" "+coldOil+" "+residue+" "+minimum+" "+afterRest);
    }
}
