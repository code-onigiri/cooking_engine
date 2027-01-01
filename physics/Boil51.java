import java.util.*;
import static java.lang.Math.*;

/** Per-vessel boilover and neglect model. Foam is an accumulated volume driven by
 * steam, starch/protein stabilizers, stirring and lid condensate. Overflow transfers
 * the actual hot liquid into the station discard ledger so mass stays conserved.
 * Dry-pan charring is tracked as a fraction without re-adding browning to bodies. */
class Boil51 {
    static final int DEFAULT_CAPACITY_ML=4000;
    static final double MG_PER_ML=1000.;
    static final double MIN_CAPACITY_ML=50,MAX_CAPACITY_ML=100000;

    static final class Vessel {
        int capacityMl=DEFAULT_CAPACITY_ML;
        long spilled;
        double foam;
        double charred;
        final IdentityHashMap<Forge24.Body,Double> chars=new IdentityHashMap<>();
    }

    final Forge24.Engine e;
    final Map<String,Vessel> vessels=new HashMap<>();

    Boil51(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    String key(){
        return e.station!=null&&e.station.name!=null&&!e.station.name.isEmpty()?e.station.name:"";
    }

    Vessel current(){return vessels.computeIfAbsent(key(),k->new Vessel());}

    void capacity(int ml){
        Forge24.require(ml>=MIN_CAPACITY_ML&&ml<=MAX_CAPACITY_ML);
        current().capacityMl=ml;
    }

    int capacity(){return current().capacityMl;}
    long spilled(){return current().spilled;}
    double foam(){return current().foam;}
    double charred(){return current().charred;}

    /** Enforce vessel capacity after a pour or capacity change. */
    void overflow(String vessel){
        if(e.station==null)return;
        Map<String,Forge24.Body> bodies=e.station.stationBodies(vessel);
        if(bodies==null)return;
        Vessel v=vessels.computeIfAbsent(vessel,k->new Vessel());
        Forge24.Body bath=bodies.get("main");
        if(bath==null)return;
        long liq=liquid(bath),solids=0;
        for(var entry:bodies.entrySet())
            if(Station435.isSolid(entry.getKey())&&entry.getValue()!=null)solids+=entry.getValue().mass();
        double excess=liq+solids+v.foam*MG_PER_ML-v.capacityMl*MG_PER_ML;
        if(excess>0&&liq>0)v.spilled+=spill(v,bath,min((double)liq,excess));
        double head=max(0.,v.capacityMl*MG_PER_ML-solids-liquid(bath));
        if(v.foam*MG_PER_ML>head)v.foam=head/MG_PER_ML;
    }

    boolean covered(){
        return e.device!=null&&e.device.gear!=null&&e.device.gear.lid;
    }

    static long liquid(Forge24.Body b){
        return b==null?0:b.shell.q[Forge24.W]+b.shell.q[Forge24.F];
    }

    private static double charOne(Vessel v,Forge24.Body b,long m,double env,boolean dryPan,double dt){
        Double previous=v.chars.get(b);
        double f=previous==null?0:previous;
        if(!dryPan)return f;
        double dry=Forge24.clamp01(1-b.shell.q[Forge24.W]/(.25*m+1));
        double hot=Forge24.clamp01((env-150)/80);
        if(dry>0&&hot>0){
            f=Forge24.clamp01(f+(1-f)*Forge24.rate(dt*.07*hot*dry));
            v.chars.put(b,f);
        }
        return f;
    }

    void step(Forge24.Body bath,List<Forge24.Body> items,double temp,double stir,double dt){
        if(!(dt>0)||!Double.isFinite(dt))return;
        Vessel v=current();
        double s=Forge24.clamp01(stir);
        double capMg=v.capacityMl*MG_PER_ML;
        double liq=liquid(bath);

        // Neglected dry-pan food: only when the vessel has effectively lost its liquid,
        // so normal wet browning handled by Device435/Body is never counted twice.
        double foodMass=0,charMass=0;
        long bathMg=bath==null?0:bath.mass();
        double totalMass=max(liq,bathMg);
        if(items!=null)for(Forge24.Body b:items)if(b!=null)totalMass+=b.mass();
        boolean dryPan=bath==null||liq<=max(50.,.002*max(1.,totalMass));
        if(items!=null)for(Forge24.Body b:items){
            if(b==null)continue;
            long m=b.mass();
            if(m==0)continue;
            double env=max(b.shell.t,temp);
            double f=charOne(v,b,m,env,dryPan,dt);
            foodMass+=m;charMass+=m*f;
        }
        if(bathMg>0){
            double env=max(bath.shell.t,temp);
            double f=charOne(v,bath,bathMg,env,dryPan,dt);
            foodMass+=bathMg;charMass+=bathMg*f;
        }
        v.charred=foodMass>0?Forge24.clamp01(charMass/foodMass):0;

        // Foam accumulates only while the bath is actually boiling; starch/protein
        // stabilize it, stirring breaks it, and a lid returns condensate that knocks it down.
        double bp=e.boiling();
        double boil=bath!=null&&liq>0?Forge24.clamp01((bath.shell.t-(bp-2.))/2.):0;
        double stabilizer=0;
        if(boil>0&&bathMg>0){
            double m=bathMg;
            stabilizer=Forge24.clamp01(.04+18.*bath.q(Forge24.S)/m
                +20.*bath.q(Forge24.P)/m+2.*bath.q(Forge24.U)/m);
        }
        boolean steam=e.steam409;
        // Steam flux rises with burner power even after the liquid reaches its boiling point.
        double production=(30.+1.5*max(0,temp-bp))*boil*stabilizer
            *(steam?.15:1.)*(covered()?.35:1.)*(1.-.85*s);
        double collapse=v.foam*(.12+1.5*s+(covered()?.25:0)+(boil<=0?1.:0));
        v.foam=clamp(v.foam+(production-collapse)*dt,0,v.capacityMl*2.);

        // Overflow/boilover: foam occupies headspace, and once the combined level
        // exceeds capacity while boiling, hot liquid moves to the station sink.
        if(bath!=null&&boil>0&&liq>0&&e.station!=null){
            double fill=totalMass+v.foam*MG_PER_ML;
            if(fill>capMg){
                double spillVol=min((double)liq,fill-capMg);
                if(spillVol>=1.){
                    long moved=spill(v,bath,spillVol);
                    v.spilled+=moved;
                    totalMass-=moved;
                    liq=liquid(bath);
                }
                if(liq<=0)v.foam=0;
            }
        }
        if(bath!=null){
            double head=max(0.,capMg-totalMass);
            if(v.foam*MG_PER_ML>head)v.foam=head/MG_PER_ML;
        }
    }

    long spill(Vessel v,Forge24.Body bath,double volumeMg){
        Forge24.Cell s=bath.shell;
        long liq=s.q[Forge24.W]+s.q[Forge24.F];
        if(liq<=0)return 0;
        double f=min(1.,volumeMg/(double)liq);
        Forge24.Cell out=new Forge24.Cell();
        for(int k=0;k<Forge24.K;k++){
            if(k==Forge24.W||k==Forge24.F)continue;
            long n=min(s.q[k],round(s.q[k]*f));
            if(n>0)Forge24.move(s,out,k,n);
        }
        long want=min(liq,round(volumeMg));
        long water=min(s.q[Forge24.W],round(s.q[Forge24.W]*f));
        long fat=want-water;
        if(fat>s.q[Forge24.F]){fat=s.q[Forge24.F];water=min(s.q[Forge24.W],want-fat);}
        if(water>s.q[Forge24.W]){water=s.q[Forge24.W];fat=min(s.q[Forge24.F],want-water);}
        if(water>0)Forge24.move(s,out,Forge24.W,water);
        if(fat>0)Forge24.move(s,out,Forge24.F,fat);
        long moved=0;
        for(int k=0;k<Forge24.K;k++){
            long n=out.q[k];
            if(n>0){e.station.sink[k]+=n;moved+=n;}
        }
        return moved;
    }
}
