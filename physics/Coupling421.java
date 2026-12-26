/** Non-owning gas size distribution in ng. Temperature, gas amount and shear drive
 * population shifts. Large voids reduce the effective wall contact. */
class Coupling421 {
    final double shear;
    double factor=1;
    final Dispersion420 d=new Dispersion420();
    Coupling421(double shear){Forge24.require(shear>=0&&shear<=10);this.shear=shear;}
    void update(Fry415 f,Phase420 p,double dt){
        long delta=1000*p.ug-d.total();
        if(delta>=0)d.small+=delta;
        else{
            long loss=-delta;
            long n=min(loss,d.small);d.small-=n;loss-=n;
            n=min(loss,d.medium);d.medium-=n;loss-=n;
            d.large-=loss;
        }
        double warm=Forge24.clamp01((f.inside.c.t-30)/65);
        d.evolve(dt,.08*warm,shear,0);
        Forge24.require(d.total()==1000*p.ug);
        double next=1-.6*p.stretch*d.large/max(1,1000*p.ug);
        for(var e:f.edges)if(e.x==f.inside&&e.y.id.startsWith("w"))
            e.conductance*=next/factor;
        factor=next;
    }
    void save(DataOutputStream w)throws IOException{
        w.writeDouble(shear);w.writeDouble(factor);
        w.writeLong(d.small);w.writeLong(d.medium);w.writeLong(d.large);
    }
    static Coupling421 read(DataInputStream r)throws IOException{
        var c=new Coupling421(r.readDouble());c.factor=r.readDouble();
        c.d.small=r.readLong();c.d.medium=r.readLong();c.d.large=r.readLong();
        return c;
    }
}
