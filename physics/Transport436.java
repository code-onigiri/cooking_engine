import java.util.*;
import static java.lang.Math.*;

/** Station-mode mass transport beyond Body.step.
 * All extraction/uptake uses Forge24.move so the mg ledger stays exact. Body identity
 * (not station token) carries the tracked state across moves. Parked stations are never
 * iterated; the roux score only reflects bodies in the active station.
 */
class Transport436 {
    final Forge24.Engine e;
    final IdentityHashMap<Forge24.Body,Track> tracks=new IdentityHashMap<>();
    long juiceMg,vegetableMg,infusedMg,penetratedMg;

    static final class Track {
        double meatMg,vegMg;
        double rouxMg,rouxLumps;
        double otherAddedMg,extractedMg;
        double vegCarry,extractCarry,bulkExtractCarry,saltCarry;
        double prevReleased,lastTemp;
        boolean hasTemp;
    }

    Transport436(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    boolean heatOn(){return e.device.burners.containsKey(e.station.name);}

    void add(Forge24.Body b,String key,double grams,String family,String role){
        double[] v=Forge24.library.get(key);
        Track t=tracks.computeIfAbsent(b,k->new Track());
        double tempBefore=t.hasTemp?t.lastTemp:b.shell.t;
        double mg=grams*1000;
        if(family.equals("meat")||family.equals("fish"))t.meatMg+=mg;
        if(family.equals("vegetable")||family.equals("tuber")||family.equals("mushroom"))t.vegMg+=mg;
        boolean roux=role.equals("curryRoux");
        if(!roux&&v!=null&&v.length>6&&v[6]>0)t.otherAddedMg+=mg*v[6]/100;
        if(roux){
            double rouxWater=v!=null&&v.length>0?round(mg*v[0]/100):0;
            double existingWater=b.q(Forge24.W)-rouxWater;
            double hot=0;
            if(existingWater>max(1000,.1*mg))hot=Forge24.clamp01((tempBefore-60)/35);
            if(t.rouxMg<=0){t.rouxMg=mg;t.rouxLumps=hot;}
            else{
                t.rouxLumps=(t.rouxLumps*t.rouxMg+hot*mg)/(t.rouxMg+mg);
                t.rouxMg+=mg;
            }
        }
        t.lastTemp=b.shell.t;t.hasTemp=true;
    }

    /** Immediately after a solid Body.step. bath may be null (steam) or empty (dry vessel). */
    void step(Forge24.Body b,Forge24.Body bath,double stir,double dt){
        if(b==null||b.mass()==0||!(dt>0)||!Double.isFinite(dt))return;
        Track t=tracks.get(b);
        double s=Forge24.clamp01(stir);

        // Meat juice is already transferred by Body.step (released water); count the actual
        // delta once per identity, without moving it a second time.
        double drel=b.released-t.prevReleased;
        t.prevReleased=b.released;
        if(drel>0&&t.meatMg>0)juiceMg+=Math.round(drel);

        if(t.vegMg>0)exudate(b,bath,t,s,dt);
        if(bath!=null&&bath!=b&&bath.mass()>0&&(bath.q(Forge24.W)>0||bath.q(Forge24.F)>0))
            extractSolid(b,bath,t,s,dt);
        if(bath!=null&&bath!=b&&bath.mass()>0)seasonSolid(b,bath,t,s,dt);
        if(t.rouxMg>0)evolveRoux(t,b,s,dt,heatOn());

        t.lastTemp=b.shell.t;t.hasTemp=true;
    }

    /** After bath.step. Handles roux in the bulk and aromatics/spices added directly to it. */
    void bulk(Forge24.Body bath,double stir,double dt){
        if(bath==null||!(dt>0)||!Double.isFinite(dt))return;
        if(bath.mass()==0)return;
        double s=Forge24.clamp01(stir);
        Track t=tracks.computeIfAbsent(bath,k->new Track());
        if(t.rouxMg>0)evolveRoux(t,bath,s,dt,heatOn());
        if(bath.mm==0)extractBulk(bath,t,s,dt);
        t.lastTemp=bath.shell.t;t.hasTemp=true;
    }

    long moveFrom(Forge24.Body b,Forge24.Cell dst,int k,long want){
        if(want<=0||dst==b.shell||dst==b.core)return 0;
        long moved=Forge24.move(b.shell,dst,k,min(want,b.shell.q[k]));
        want-=moved;
        if(want>0)moved+=Forge24.move(b.core,dst,k,min(want,b.core.q[k]));
        return moved;
    }

    void exudate(Forge24.Body b,Forge24.Body bath,Track t,double s,double dt){
        double heat=Forge24.clamp01((b.shell.t-45)/50);
        double saltTerm=0;
        if(bath!=null&&bath.mass()>0){
            long bw=bath.q(Forge24.W);
            if(bw>0)saltTerm=Forge24.clamp01(bath.q(Forge24.N)/(double)bw/.02);
            else saltTerm=Forge24.clamp01(bath.q(Forge24.N)/(double)max(1,bath.mass())/.05);
        }
        double drive=heat+.06*saltTerm;
        if(drive<=0)return;
        double dmg=1+2*Forge24.clamp01(b.prepDamage)+Forge24.clamp01(b.damage);
        double k=.00045*drive*dmg*(.7+.8*s);
        if(bath!=null&&bath.q(Forge24.F)>0&&bath.q(Forge24.W)==0)k*=.35;
        long mobile=max(0,b.q(Forge24.W)-(long)ceil(b.shell.bound()+b.core.bound())
            -(long)ceil(b.shell.ice+b.core.ice));
        if(mobile<=0)return;
        t.vegCarry+=mobile*Forge24.rate(dt*k);
        long want=(long)t.vegCarry;
        if(want<=0)return;
        t.vegCarry-=want;
        if(want>mobile){want=mobile;t.vegCarry=0;}
        Forge24.Body vessel=bath!=null?bath:e.all.get("main");
        Forge24.Cell dest=vessel!=null?vessel.shell:e.juice();
        long moved=moveFrom(b,dest,Forge24.W,want);
        if(moved>0)vegetableMg+=moved;
    }

    void extractSolid(Forge24.Body b,Forge24.Body bath,Track t,double s,double dt){
        double remaining=.35*max(0,t.otherAddedMg)-t.extractedMg;
        if(remaining<=1){t.extractCarry=0;return;}
        long available=b.q(Forge24.R);
        if(available<=0)return;
        double T=max(b.shell.t,bath.shell.t);
        double heat=Forge24.clamp01((T-30)/60);
        if(heat<=0)return;
        double medium=bath.q(Forge24.F)>0&&bath.q(Forge24.W)==0?1.15:1;
        double dmg=1+1.5*Forge24.clamp01(b.prepDamage)+Forge24.clamp01(b.damage);
        double surf=1+4.0/max(1,b.mm);
        double k=.00012*heat*(.5+s)*medium*dmg*surf;
        double pool=max(0,t.otherAddedMg-t.extractedMg);
        t.extractCarry+=pool*Forge24.rate(dt*k);
        long want=(long)t.extractCarry;
        if(want<=0)return;
        want=(long)min(want,min(remaining,(double)available));
        t.extractCarry-=want;
        if(want<=0){t.extractCarry=0;return;}
        long moved=moveFrom(b,bath.shell,Forge24.R,want);
        if(moved>0){infusedMg+=moved;t.extractedMg+=moved;}
    }

    void extractBulk(Forge24.Body bath,Track t,double s,double dt){
        double remaining=.35*max(0,t.otherAddedMg)-t.extractedMg;
        if(remaining<=1){t.bulkExtractCarry=0;return;}
        if(bath.shell.q[Forge24.R]<=0)return;
        if(!(bath.q(Forge24.W)>0||bath.q(Forge24.F)>0))return;
        double heat=Forge24.clamp01((bath.shell.t-30)/60);
        if(heat<=0)return;
        double medium=bath.q(Forge24.F)>0&&bath.q(Forge24.W)==0?1.15:1;
        double k=.00012*heat*(.5+s)*medium;
        double pool=max(0,t.otherAddedMg-t.extractedMg);
        t.bulkExtractCarry+=pool*Forge24.rate(dt*k);
        long want=(long)t.bulkExtractCarry;
        if(want<=0)return;
        want=(long)min(want,min(remaining,(double)bath.shell.q[Forge24.R]));
        t.bulkExtractCarry-=want;
        if(want<=0){t.bulkExtractCarry=0;return;}
        // Dissolution changes availability, not the mass or location of this mixed phase.
        t.extractedMg+=want;
        infusedMg+=want;
        bath.aroma+=want/(double)bath.mass();
    }

    void seasonSolid(Forge24.Body b,Forge24.Body bath,Track t,double s,double dt){
        long bathN=bath.shell.q[Forge24.N];
        if(bathN<=0)return;
        long solidW=b.q(Forge24.W);
        if(solidW<=0)return;
        double T=max(b.shell.t,bath.shell.t);
        double heat=Forge24.clamp01((T-20)/80);
        double dmg=1+Forge24.clamp01(b.prepDamage)+Forge24.clamp01(b.damage);
        long bathW=bath.q(Forge24.W);
        if(bathW>0){
            double sum=bathW+(double)solidW;
            double eq=(bathN*(double)solidW-b.q(Forge24.N)*(double)bathW)/sum;
            if(eq<=0){t.saltCarry=0;return;}
            double saltD=9.2e-10*exp(.018*(min(100,T)-20));
            double k=saltD*1e6*6.0/max(1.0,b.mm*b.mm)*(.5+.5*s)*dmg;
            t.saltCarry+=eq*Forge24.rate(dt*k);
        }else{
            // Dry rub/salt: surface moisture dissolves a small amount even without a water bath.
            double k=.00002*(.5+.5*s)*dmg*(.4+.6*heat);
            t.saltCarry+=solidW*Forge24.rate(dt*k);
        }
        long want=(long)t.saltCarry;
        if(want<=0)return;
        long before=want;
        want=min(want,bathN);
        t.saltCarry-=before;
        if(want>=bathN)t.saltCarry=0;
        if(want<=0){t.saltCarry=0;return;}
        long moved=Forge24.move(bath.shell,b.shell,Forge24.N,want);
        if(moved>0)penetratedMg+=moved;
    }

    void evolveRoux(Track t,Forge24.Body b,double s,double dt,boolean heatOn){
        if(t.rouxMg<=0)return;
        // Stirring breaks lumps; heat off removes fresh gelatinisation so later mixing wins.
        double breakRate=.012*(heatOn?1:1.5)*s;
        if(breakRate>0)t.rouxLumps*=exp(-dt*breakRate);
        if(heatOn){
            double hot=Forge24.clamp01((b.shell.t-55)/45);
            if(hot>0&&s<.999){
                double form=Forge24.rate(dt*.0012*hot*(1-s));
                t.rouxLumps+=(1-t.rouxLumps)*form;
            }
        }
        t.rouxLumps=Forge24.clamp01(t.rouxLumps);
    }

    void merge(Forge24.Body source,Forge24.Body target){
        Track src=tracks.remove(source);
        Track dst=tracks.computeIfAbsent(target,k->new Track());
        dst.lastTemp=target.shell.t;dst.hasTemp=true;
        if(src==null)return;
        if(src.rouxMg>0){
            double total=dst.rouxMg+src.rouxMg;
            dst.rouxLumps=(dst.rouxLumps*dst.rouxMg+src.rouxLumps*src.rouxMg)/total;
            dst.rouxMg=total;
        }
        dst.otherAddedMg+=src.otherAddedMg;
        dst.extractedMg+=src.extractedMg;
    }

    static String fmt(double x){
        if(!Double.isFinite(x))x=0;
        double r=round(x*1e6)/1e6;
        if(r==0)r=0;
        return Double.toString(r);
    }

    void report(){
        double lumps=0,weight=0;
        for(Forge24.Body b:e.all.values()){
            if(b==null||b.mass()==0)continue;
            Track t=tracks.get(b);
            if(t!=null&&t.rouxMg>0){
                lumps+=t.rouxLumps*t.rouxMg;
                weight+=t.rouxMg;
            }
        }
        System.out.println("#transfer436,"+juiceMg+","+vegetableMg+","+infusedMg+","+penetratedMg+","+
            fmt(weight>0?lumps/weight:0));
    }
}
