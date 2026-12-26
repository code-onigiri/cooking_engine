/** Multiple non-overlapping wall sites in one heat graph. Each rupture is local. */
class Cluster422 extends Phase420 {
    static class Site extends Phase420 {
        String id;
        double limit;
        boolean opened;
        long vented;
        Site(String node,double ml,double k,double threshold){
            super(ml,k,.25);id=node;limit=threshold;
            gas.id="void/"+node;
            coupling=new Coupling421(0);
        }
        void rupture(Fry415 f){
            var c=f.inside.c;var v=gas.c;
            double h=c.cap()*c.t+pocket();
            long vapor=ug/1000,film=v.q[0]-vapor;
            if(vapor>0){
                v.origin.move(f.steam.c.origin,0,vapor,v.q[0]);
                f.steam.c.add(0,vapor,v.t);
                v.q[0]-=vapor;
            }
            if(film>0){
                v.origin.move(c.origin,0,film,film);
                c.q[0]+=film;v.q[0]=0;
            }
            c.t=(h-vapor*hv(v.t))/c.cap();
            vented=vapor;ug=0;work=0;opened=true;
            for(var e:f.edges)if(e.x==f.inside||e.y==f.inside)e.conductance*=.5;
        }
    }
    List<Site> sites=new ArrayList<>();
    Cluster422(){super(1,1,1);}
    @Override double pocket(){
        double e=0;
        for(var s:sites)e+=s.pocket();
        return e;
    }
    @Override void step(Fry415 f,double dt){
        var previous=f.inside;
        for(var s:sites)if(!s.opened){
            f.inside=f.nodes.get(s.id);
            s.step(f,dt);
            if(s.peakP>s.limit)s.rupture(f);
        }
        f.inside=previous;
    }
    @Override void report(){
        StringBuilder line=new StringBuilder("phase "+drift);
        for(var s:sites)line.append(" "+s.peakP+" "+s.ug+" "+s.vented+" "+(s.opened?1:0));
        System.out.println(line);
    }
}
