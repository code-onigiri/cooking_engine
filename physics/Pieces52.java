import java.util.*;
import static java.lang.Math.*;

/** Real pieces: true mass/state-conserving splitting, placement, portioning and
 * pairwise contact conduction. State is keyed by Body identity so moving a body
 * between active and parked stations keeps its cut, coordinates and contact work.
 */
class Pieces52 {
    static final double AMBIENT=20.0, CONTACT=0.20, CONTACT_K=18.0;
    record Info(String cut,double x,double y,double contactJ){}
    static final class Slot {
        String cut="none";double x,y,contactJ;
    }
    final Forge24.Engine e;
    final IdentityHashMap<Forge24.Body,Slot> slots=new IdentityHashMap<>();

    Pieces52(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    Info info(Forge24.Body b){
        Slot s=b==null?null:slots.get(b);
        return s==null?new Info("none",0,0,0):new Info(s.cut,s.x,s.y,s.contactJ);
    }

    private boolean used(String token){
        if(e.all.containsKey(token))return true;
        if(e.station!=null)for(Map<String,Forge24.Body> m:e.station.parked.values())
            if(m.containsKey(token))return true;
        return false;
    }

    static double cutDamage(String cut){
        return switch(cut){
            case "slice" -> .12;
            case "dice" -> .23;
            case "mince" -> .68;
            case "julienne" -> .32;
            case "wedge" -> .08;
            case "roll" -> .16;
            case "grate" -> .85;
            case "tear" -> .42;
            default -> throw new IllegalArgumentException("unknown cut: "+cut);
        };
    }

    /** First piece keeps its token; split cells and their ledgers before applying new cuts. */
    void slice(String token,String cut,int count,double mm,List<String> newTokens){
        Forge24.require(token!=null&&cut!=null&&newTokens!=null);
        Forge24.require(count>=2&&count<=64);
        Forge24.require(Double.isFinite(mm)&&mm>0&&mm<=200);
        Forge24.Body src=e.all.get(token);
        Forge24.require(src!=null&&src.mm>0&&src.mass()>0);
        Forge24.require(src.thermal==null);
        double damage=cutDamage(cut);
        Forge24.require(src.mass()>=count);
        Forge24.require(newTokens.size()==count-1);
        Set<String> seen=new HashSet<>();
        for(String t:newTokens)
            Forge24.require(t!=null&&t.matches("[a-zA-Z0-9_]+")&&!t.equals(token)&&seen.add(t)&&!used(t));
        List<Forge24.Body> pieces=new ArrayList<>(count);
        pieces.add(src);
        for(int k=0;k<count-1;k++){
            Forge24.Body dst=new Forge24.Body(mm);
            e.all.put(newTokens.get(k),dst);
            double f=1.0/(count-k);
            src.mixTo(dst,f);
            Forge24.require(dst.mass()>0&&src.mass()>0);
            splitInto(src,dst,f,1.0,true,true);
            pieces.add(dst);
        }
        src.mm=mm;
        double spacing=min(0.25,1.6/(count-1));
        for(int k=0;k<count;k++){
            Forge24.Body b=pieces.get(k);
            Slot s=slots.get(b);
            if(s==null){s=new Slot();slots.put(b,s);}
            s.cut=cut;s.x=(k-(count-1)/2.0)*spacing;s.y=0;
            b.damage=1-(1-b.damage)*(1-damage);
            b.prepDamage=1-(1-b.prepDamage)*(1-damage);
            b.prepared=true;
        }
    }

    void place(String token,double x,double y){
        Forge24.require(token!=null&&Double.isFinite(x)&&Double.isFinite(y)&&x>=-1&&x<=1&&y>=-1&&y<=1);
        Forge24.Body b=e.all.get(token);
        Forge24.require(b!=null&&b.mm>0&&b.mass()>0);
        Slot s=slots.get(b);
        if(s==null){s=new Slot();slots.put(b,s);}
        s.x=x;s.y=y;
    }

    /** Local environment for a placed/sliced piece. Untouched bodies return env unchanged. */
    double environment(Forge24.Body b,double env,double stir){
        Slot s=b==null?null:slots.get(b);
        if(s==null)return env;
        double st=Forge24.clamp01(stir);
        if(st>=1.0)return env;
        double x=max(-1,min(1,s.x)),y=max(-1,min(1,s.y));
        double d=.04+.18*Forge24.clamp01(.5+.5*(x-y))+.06*Forge24.clamp01(x*x+y*y);
        double f=1-(1-st)*d;
        return AMBIENT+(env-AMBIENT)*f;
    }

    private static final double REACH=CONTACT*sqrt(-log(1e-4));
    // Placed coordinates are in [-1,1]. Four bins plus a one-cell border on each axis.
    private final BitSet[] bins=new BitSet[36];
    private final BitSet nearby=new BitSet();
    private static int bin(Slot s){return 7+(int)((s.x+1)/REACH)+6*(int)((s.y+1)/REACH);}
    /** Conservative pairwise shell conduction between pieces close on the pan grid. */
    void exchange(List<Forge24.Body> items,double seconds){
        if(slots.size()<2||items.size()<2)return;
        int n=items.size();
        boolean dense=n>=24;
        if(dense){
            for(var bin:bins)if(bin!=null)bin.clear();
            for(int i=0;i<n;i++){
                Slot s=slots.get(items.get(i));
                if(s==null)continue;
                int k=bin(s);
                if(bins[k]==null)bins[k]=new BitSet(n);
                bins[k].set(i);
            }
        }
        for(int i=0;i<n;i++){
            Forge24.Body a=items.get(i);
            Slot sa=slots.get(a);
            if(sa==null||a.mass()==0||a.mm<=0)continue;
            if(dense){
                nearby.clear();int k=bin(sa);
                for(int row=k-6;row<=k+6;row+=6)for(int j=row-1;j<=row+1;j++)
                    if(bins[j]!=null)nearby.or(bins[j]);
            }
            // Preserve lexicographic pair order: shell updates are not commutative.
            for(int j=dense?nearby.nextSetBit(i+1):i+1;j>=0&&j<n;j=dense?nearby.nextSetBit(j+1):j+1){
                Forge24.Body b=items.get(j);
                Slot sb=slots.get(b);
                if(sb==null||b==a||b.mm<=0)continue;
                double dx=sa.x-sb.x,dy=sa.y-sb.y,d2=dx*dx+dy*dy;
                if(d2>REACH*REACH||b.mass()==0)continue;
                double touch=exp(-d2/(CONTACT*CONTACT));
                if(touch<1e-4)continue;
                double ca=a.shell.cap(),cb=b.shell.cap();
                if(ca<=0||cb<=0)continue;
                double k=CONTACT_K*touch*cbrt(min(a.mass(),b.mass())/1000.0);
                double before=a.shell.t;
                Forge24.exchange(a.shell,b.shell,k,seconds);
                double q=abs(ca*(a.shell.t-before));
                sa.contactJ+=q;sb.contactJ+=q;
            }
        }
    }

    /** Move a portion of the active source into an existing parked vessel.
     * main merges into destination main; a full solid keeps its identity/token;
     * a partial solid becomes outToken in the destination. */
    void portion(String token,String destination,double fraction,String outToken){
        portion(token,destination,fraction,outToken,false);
    }
    void portion(String token,String destination,double fraction,String outToken,boolean weighed){
        Forge24.require(token!=null&&destination!=null&&Double.isFinite(fraction)&&fraction>0&&fraction<=1);
        Forge24.require(e.station!=null);
        Map<String,Forge24.Body> dstMap=e.station.parked.get(destination);
        Forge24.require(dstMap!=null&&!destination.equals(e.station.name));
        Forge24.Body src=e.all.get(token);
        Forge24.require(src!=null&&src.mass()>0);
        if(src.mm==0){
            Forge24.require(token.equals("main")&&(outToken==null||outToken.equals("main")));
            Forge24.Body dstMain=dstMap.get("main");
            if(dstMain==null){dstMain=new Forge24.Body(0);dstMap.put("main",dstMain);}
            if(fraction==1&&dstMain.mass()==0){
                e.all.put("main",new Forge24.Body(0));
                dstMap.put("main",src);
                return;
            }
            Forge24.require(src.thermal==null);
            double dstOilBefore=dstMain.q(Forge24.F),srcOilBefore=src.q(Forge24.F);
            double ratioBefore=dstMain.mass()/(double)(dstMain.mass()+src.mass()*fraction);
            if(fraction==1){
                if(e.extract!=null)e.extract.merge(src,dstMain);
                src.mixTo(dstMain,1.0);
                splitInto(src,dstMain,1.0,1.0,false,false);
                cleanup(src);
                e.all.put("main",new Forge24.Body(0));
            }else{
                src.mixTo(dstMain,fraction,weighed);
                splitInto(src,dstMain,fraction,ratioBefore,false,false);
                splitMainExtract(src,dstMain,fraction,dstOilBefore,srcOilBefore);
            }
            return;
        }
        Forge24.require(src.mm>0);
        if(fraction==1){
            Forge24.require(outToken==null||outToken.equals(token));
            Forge24.require(!dstMap.containsKey(token));
            e.all.remove(token);
            dstMap.put(token,src);
            return;
        }
        Forge24.require(src.thermal==null);
        Forge24.require(outToken!=null&&outToken.matches("[a-zA-Z0-9_]+")&&!outToken.equals(token));
        Forge24.require(!used(outToken)&&!dstMap.containsKey(outToken));
        Forge24.Body dst=new Forge24.Body(src.mm);
        dstMap.put(outToken,dst);
        src.mixTo(dst,fraction,weighed);
        splitInto(src,dst,fraction,1.0,true,false);
    }

    private void cleanup(Forge24.Body src){
        if(e.craft!=null)e.craft.states.remove(src);
        if(e.transport!=null)e.transport.tracks.remove(src);
        if(e.extract!=null)e.extract.states.remove(src);
        if(e.structure!=null){
            e.structure.parts.remove(src);
            Structure50.Assembly a=e.structure.memberOf.remove(src);
            if(a!=null){
                a.members.remove(src);a.wrappers.remove(src);a.enclosed.remove(src);a.exposure.remove(src);
                if(a.members.isEmpty())e.structure.assemblies.remove(a);
            }
        }
        if(e.device!=null){e.device.faces.remove(src);e.device.vaporCarry.remove(src);}
        slots.remove(src);
    }

    // ---- State conservation helpers -------------------------------------------------

    private static void copyRx(Reaction412 a,Reaction412 b){
        b.age=a.age;b.fast=a.fast;b.slow=a.slow;b.enzyme=a.enzyme;b.hydro=a.hydro;b.bound=a.bound;
    }
    private static void mixRx(Reaction412 a,Reaction412 b,double r){
        b.age+=r*(a.age-b.age);b.fast+=r*(a.fast-b.fast);b.slow+=r*(a.slow-b.slow);
        b.enzyme+=r*(a.enzyme-b.enzyme);b.hydro+=r*(a.hydro-b.hydro);b.bound+=r*(a.bound-b.bound);
    }

    private static void splitCell(Forge24.Cell a,Forge24.Cell b,double f,double mixRatio,boolean fresh){
        double en=a.energy*f;b.energy+=en;a.energy-=en;
        if(fresh){
            b.seed=a.seed;
            copyRx(a.rx,b.rx);
            if(a.ice==0)b.diam=a.diam;
            if(a.q[Forge24.W]==0)b.peakIce=a.peakIce;
            if(a.dairy==0)b.acidGel=a.acidGel;
            if(a.cb==0)b.network=a.network;
        }else mixRx(a.rx,b.rx,mixRatio);
        if(b.mass()==0)b.t=a.t;
    }

    private void splitStock(Matter411.Stock src,Forge24.Body dst,double f){
        if(src==null||src.rows.isEmpty())return;
        if(dst.notes411==null)dst.notes411=new Matter411.Stock();
        Matter411.Stock out=dst.notes411;
        for(var entry:src.rows.entrySet()){
            double[] a=entry.getValue(),b=out.row(entry.getKey());
            for(int k=0;k<a.length;k++){
                double m=a[k]*f;
                if(m!=0){b[k]+=m;a[k]-=m;}
            }
        }
    }

    private void splitInto(Forge24.Body src,Forge24.Body dst,double f,double mixRatio,boolean fresh,boolean joinAssembly){
        splitCell(src.shell,dst.shell,f,mixRatio,fresh);
        splitCell(src.core,dst.core,f,mixRatio,fresh);
        if(fresh){
            dst.hotSeconds=src.hotSeconds;dst.frySeconds=src.frySeconds;
            dst.contactDuty=src.contactDuty;dst.turnRate=src.turnRate;
            dst.orientation=src.orientation;dst.lastFace=src.lastFace;dst.otherPatch=src.otherPatch;
            dst.product=src.product;dst.liquid414=src.liquid414;dst.locked409=src.locked409;
            dst.simmer40=src.simmer40;dst.whipped=src.whipped;
            dst.inversion=src.inversion;dst.viscosity=src.viscosity;dst.stuck=src.stuck;
            dst.work=src.work;dst.tension=src.tension;dst.contactIntegral=src.contactIntegral;
            dst.bias=src.bias;dst.localT=src.localT;dst.contactArea=src.contactArea;dst.airArea=src.airArea;
            System.arraycopy(src.location,0,dst.location,0,src.location.length);
            dst.liquid.d=src.liquid.d;
            dst.liquid.water=dst.shell.q[Forge24.W];dst.liquid.oil=dst.shell.q[Forge24.F];dst.liquid.yolk=dst.emul;
            dst.bubbles.escaped=src.bubbles.escaped;dst.bubbles.fixed=src.bubbles.fixed;
        }
        long m;
        m=round(src.aspicWater*f);dst.aspicWater+=m;src.aspicWater-=m;
        m=round(src.aspicProtein*f);dst.aspicProtein+=m;src.aspicProtein-=m;
        m=round(src.condensate*f);dst.condensate+=m;src.condensate-=m;
        double x;
        x=src.dewCarry*f;dst.dewCarry+=x;src.dewCarry-=x;
        x=src.bridgeCarry*f;dst.bridgeCarry+=x;src.bridgeCarry-=x;
        x=src.saltCarry*f;dst.saltCarry+=x;src.saltCarry-=x;
        x=src.sugarCarry*f;dst.sugarCarry+=x;src.sugarCarry-=x;
        x=src.saltQuota411*f;dst.saltQuota411+=x;src.saltQuota411-=x;
        for(int j=0;j<src.residual.length;j++){
            x=src.residual[j]*f;dst.residual[j]+=x;src.residual[j]-=x;
        }
        splitStock(src.notes411,dst,f);
        splitCraft(src,dst,f,fresh);
        splitStructure(src,dst,f,fresh,joinAssembly);
        splitTransport(src,dst,f,fresh);
        splitDevice(src,dst,f,fresh);
        splitSlot(src,dst,f,fresh);
        if(fresh)splitExtract(src,dst,f);
    }

    private void splitCraft(Forge24.Body src,Forge24.Body dst,double f,boolean fresh){
        if(e.craft==null)return;
        Craft43.State s=e.craft.states.get(src);
        if(s==null)return;
        Craft43.State d=new Craft43.State();
        d.fiber=s.fiber;d.layers.addAll(s.layers);d.adhesion=s.adhesion;
        for(int k=0;k<Forge24.K;k++){
            long m=round(s.coatQ[k]*f);d.coatQ[k]=m;s.coatQ[k]-=m;
        }
        long m=round(s.shedMg*f);d.shedMg=m;s.shedMg-=m;
        m=round(s.oilMg*f);d.oilMg=m;s.oilMg-=m;
        m=round(s.exudedMg*f);d.exudedMg=m;s.exudedMg-=m;
        double x=s.saltRubMg*f;d.saltRubMg=x;s.saltRubMg-=x;
        x=s.oilCarry*f;d.oilCarry=x;s.oilCarry-=x;
        x=s.shedCarry*f;d.shedCarry=x;s.shedCarry-=x;
        Craft43.State ex=e.craft.states.get(dst);
        if(fresh||ex==null)e.craft.states.put(dst,d);
        else{
            for(int k=0;k<Forge24.K;k++)ex.coatQ[k]+=d.coatQ[k];
            ex.shedMg+=d.shedMg;ex.oilMg+=d.oilMg;ex.exudedMg+=d.exudedMg;ex.saltRubMg+=d.saltRubMg;
            ex.oilCarry+=d.oilCarry;ex.shedCarry+=d.shedCarry;
            if(ex.layers.isEmpty())ex.layers.addAll(d.layers);
            if(ex.fiber.equals("none"))ex.fiber=d.fiber;
            ex.adhesion=max(ex.adhesion,d.adhesion);
        }
    }

    private void splitStructure(Forge24.Body src,Forge24.Body dst,double f,boolean fresh,boolean joinAssembly){
        if(e.structure==null)return;
        Structure50.Part s=e.structure.parts.get(src);
        if(s!=null){
            Structure50.Part d=new Structure50.Part();
            d.key=s.key;d.family=s.family;d.role=s.role;d.product=s.product;
            d.keys.addAll(s.keys);d.families.addAll(s.families);d.roles.addAll(s.roles);
            d.breakdown=s.breakdown;d.crisp=s.crisp;
            d.coated=s.coated;d.hasPrev=s.hasPrev;d.fragility=s.fragility;
            d.noodle=s.noodle;d.mince=s.mince;d.crumb=s.crumb;d.leaky=s.leaky;
            double x;
            x=s.brothMg*f;d.brothMg=x;s.brothMg-=x;
            x=s.flavorMg*f;d.flavorMg=x;s.flavorMg-=x;
            x=s.coatMg*f;d.coatMg=x;s.coatMg-=x;
            x=s.uptakeCarry*f;d.uptakeCarry=x;s.uptakeCarry-=x;
            x=s.leakCarry*f;d.leakCarry=x;s.leakCarry-=x;
            x=s.crumbleCarry*f;d.crumbleCarry=x;s.crumbleCarry-=x;
            long m=round(s.prevW*f);d.prevW=m;s.prevW-=m;
            x=s.prevTaste*f;d.prevTaste=x;s.prevTaste-=x;
            Structure50.Part ex=e.structure.parts.get(dst);
            if(fresh||ex==null)e.structure.parts.put(dst,d);
            else{
                ex.brothMg+=d.brothMg;ex.flavorMg+=d.flavorMg;ex.coatMg+=d.coatMg;
                ex.uptakeCarry+=d.uptakeCarry;ex.leakCarry+=d.leakCarry;ex.crumbleCarry+=d.crumbleCarry;
                ex.prevW+=d.prevW;ex.prevTaste+=d.prevTaste;
                ex.breakdown=max(ex.breakdown,d.breakdown);ex.crisp=max(ex.crisp,d.crisp);
                ex.coated|=d.coated;ex.hasPrev|=d.hasPrev;
                ex.keys.addAll(d.keys);ex.families.addAll(d.families);ex.roles.addAll(d.roles);
                if(ex.key.isEmpty())ex.key=d.key;if(ex.family.isEmpty())ex.family=d.family;
                if(ex.role.isEmpty())ex.role=d.role;if(ex.product.isEmpty())ex.product=d.product;
            }
        }
        if(fresh&&joinAssembly){
            Structure50.Assembly a=e.structure.memberOf.get(src);
            if(a!=null){
                a.members.add(dst);
                if(a.wrappers.contains(src))a.wrappers.add(dst);
                if(a.enclosed.contains(src))a.enclosed.add(dst);
                Double exp=a.exposure.get(src);
                a.exposure.put(dst,exp==null?1:exp);
                e.structure.memberOf.put(dst,a);
            }
        }
    }

    private void splitTransport(Forge24.Body src,Forge24.Body dst,double f,boolean fresh){
        if(e.transport==null)return;
        Transport436.Track s=e.transport.tracks.get(src);
        if(s==null)return;
        Transport436.Track d=new Transport436.Track();
        double x;
        x=s.meatMg*f;d.meatMg=x;s.meatMg-=x;
        x=s.vegMg*f;d.vegMg=x;s.vegMg-=x;
        x=s.rouxMg*f;d.rouxMg=x;s.rouxMg-=x;
        d.rouxLumps=s.rouxLumps;
        x=s.otherAddedMg*f;d.otherAddedMg=x;s.otherAddedMg-=x;
        x=s.extractedMg*f;d.extractedMg=x;s.extractedMg-=x;
        x=s.vegCarry*f;d.vegCarry=x;s.vegCarry-=x;
        x=s.extractCarry*f;d.extractCarry=x;s.extractCarry-=x;
        x=s.bulkExtractCarry*f;d.bulkExtractCarry=x;s.bulkExtractCarry-=x;
        x=s.saltCarry*f;d.saltCarry=x;s.saltCarry-=x;
        x=s.prevReleased*f;d.prevReleased=x;s.prevReleased-=x;
        d.lastTemp=s.lastTemp;d.hasTemp=s.hasTemp;
        Transport436.Track ex=e.transport.tracks.get(dst);
        if(fresh||ex==null)e.transport.tracks.put(dst,d);
        else{
            if(d.rouxMg>0){
                double total=ex.rouxMg+d.rouxMg;
                ex.rouxLumps=(ex.rouxLumps*ex.rouxMg+d.rouxLumps*d.rouxMg)/total;
                ex.rouxMg=total;
            }
            ex.meatMg+=d.meatMg;ex.vegMg+=d.vegMg;ex.otherAddedMg+=d.otherAddedMg;ex.extractedMg+=d.extractedMg;
            ex.vegCarry+=d.vegCarry;ex.extractCarry+=d.extractCarry;ex.bulkExtractCarry+=d.bulkExtractCarry;
            ex.saltCarry+=d.saltCarry;ex.prevReleased+=d.prevReleased;
            ex.lastTemp=dst.shell.t;ex.hasTemp=true;
        }
    }

    private void splitExtract(Forge24.Body src,Forge24.Body dst,double f){
        if(e.extract==null)return;
        Extract43.State s=e.extract.states.get(src);
        if(s==null)return;
        Extract43.State d=new Extract43.State();
        d.ox=s.ox;d.ar=s.ar;d.key=s.key;d.family=s.family;d.role=s.role;
        d.sources.addAll(s.sources);
        double x=s.oilMg*f;d.oilMg=x;s.oilMg-=x;
        x=s.flavorMg*f;d.flavorMg=x;s.flavorMg-=x;
        x=s.extractedUmami*f;d.extractedUmami=x;s.extractedUmami-=x;
        e.extract.states.put(dst,d);
    }

    private void splitMainExtract(Forge24.Body src,Forge24.Body dst,double f,double dstOilBefore,double srcOilBefore){
        if(e.extract==null)return;
        Extract43.State s=e.extract.states.get(src);
        if(s==null)return;
        double movedOil=max(0,srcOilBefore-src.q(Forge24.F));
        double dstOilNow=dst.q(Forge24.F);
        double fm=s.flavorMg*f;s.flavorMg-=fm;
        double fu=s.extractedUmami*f;s.extractedUmami-=fu;
        s.oilMg=src.q(Forge24.F);
        Extract43.State d=e.extract.states.get(dst);
        if(d==null){
            d=new Extract43.State();
            d.ox=s.ox;d.ar=s.ar;d.key=s.key;d.family=s.family;d.role=s.role;
            d.sources.addAll(s.sources);
            d.oilMg=dstOilNow;d.flavorMg=fm;d.extractedUmami=fu;
            e.extract.states.put(dst,d);
        }else{
            if(dstOilNow>0){
                d.ox=(s.ox*movedOil+d.ox*dstOilBefore)/dstOilNow;
                d.ar=(s.ar*movedOil+d.ar*dstOilBefore)/dstOilNow;
            }
            d.oilMg=dstOilNow;d.flavorMg+=fm;d.extractedUmami+=fu;d.sources.addAll(s.sources);
            if(d.key.isEmpty()){d.key=s.key;d.family=s.family;d.role=s.role;}
        }
    }

    private void splitDevice(Forge24.Body src,Forge24.Body dst,double f,boolean fresh){
        if(e.device==null)return;
        Device435.Face sf=e.device.faces.get(src);
        if(sf!=null){
            Device435.Face df=new Device435.Face();
            df.downT=sf.downT;df.upT=sf.upT;
            df.downBrown=sf.downBrown;df.upBrown=sf.upBrown;
            df.downBurn=sf.downBurn;df.upBurn=sf.upBurn;
            df.downToast=sf.downToast;df.upToast=sf.upToast;
            df.downCharred=sf.downCharred;df.upCharred=sf.upCharred;
            df.baseBrown=sf.baseBrown;df.baseBurn=sf.baseBurn;
            df.baseToast=sf.baseToast;df.baseCharred=sf.baseCharred;
            if(fresh||!e.device.faces.containsKey(dst))e.device.faces.put(dst,df);
        }
        double[] sv=e.device.vaporCarry.get(src);
        if(sv!=null){
            double[] dv=new double[sv.length];
            for(int i=0;i<sv.length;i++){double x=sv[i]*f;dv[i]=x;sv[i]-=x;}
            double[] ex=e.device.vaporCarry.get(dst);
            if(fresh||ex==null)e.device.vaporCarry.put(dst,dv);
            else for(int i=0;i<ex.length&&i<dv.length;i++)ex[i]+=dv[i];
        }
    }

    private void splitSlot(Forge24.Body src,Forge24.Body dst,double f,boolean fresh){
        Slot s=slots.get(src);
        if(s==null)return;
        double cj=s.contactJ*f;s.contactJ-=cj;
        Slot d=new Slot();
        d.cut=s.cut;d.x=s.x;d.y=s.y;d.contactJ=cj;
        Slot ex=slots.get(dst);
        if(fresh||ex==null)slots.put(dst,d);
        else{
            ex.contactJ+=cj;
            if(ex.cut.equals("none")){ex.cut=d.cut;ex.x=d.x;ex.y=d.y;}
        }
    }
}
