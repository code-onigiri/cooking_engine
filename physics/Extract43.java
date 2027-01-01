import java.util.*;
import static java.lang.Math.*;

/** Reusable oil aging/flavour carry and water-contact stock extraction.
 * Oil state follows Body identity, not station tokens, so moving a blank or
 * filled main between vessels preserves it. Taste stays in Forge24.Cell.taste;
 * no mass component is moved here, so Transport436's mg ledger and R loss are
 * not duplicated.
 */
class Extract43 {
    final Forge24.Engine e;
    final IdentityHashMap<Forge24.Body,State> states=new IdentityHashMap<>();

    static final class State {
        double ox,ar;        // intensive oil oxidation / carried aroma, 0..1
        double oilMg;        // last tracked oil mass in this body
        double flavorMg;     // aroma precursor reservoir waiting to enter oil
        double extractedUmami;// stock umami transferred into this body by water contact, mg
        String key="",family="",role="";
        final Set<String> sources=new LinkedHashSet<>();
    }

    Extract43(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    State state(Forge24.Body b){
        State s=states.get(b);
        if(s==null){s=new State();states.put(b,s);}
        return s;
    }

    boolean covered(){return e.device!=null&&e.device.covered();}

    static boolean oilPhase(Forge24.Body b){
        double oil=b.q(Forge24.F);
        if(oil<=0)return false;
        double water=b.q(Forge24.W);
        return water<=0||oil>=.05*water;
    }

    // Only a continuous phase (mm==0) has free oil. Solid fat is tissue, not fry oil.
    void syncOil(Forge24.Body b,State s){
        if(b.mm!=0)return;
        double oil=b.q(Forge24.F);
        if(oil<=0){s.oilMg=0;s.ox=0;s.ar=0;return;}
        if(s.oilMg<=0){
            s.oilMg=oil;s.ox=0;s.ar=0;
        }else if(oil>s.oilMg+1){
            // Fresh oil dilutes the old oxidized/aromatic fraction.
            double keep=s.oilMg/oil;
            s.ox*=keep;s.ar*=keep;s.oilMg=oil;
        }else if(oil<s.oilMg-1){
            // Oil leaving (absorption/drain) carries the same fraction with it.
            s.oilMg=oil;
        }else s.oilMg=oil;
        s.ox=Forge24.clamp01(s.ox);s.ar=Forge24.clamp01(s.ar);
    }

    static boolean hasAny(String s,String... words){
        if(s==null)return false;
        for(String w:words)if(s.contains(w))return true;
        return false;
    }

    static boolean isKelp(String key,String role){
        return "kelp".equals(key)||"kelp".equals(role)||hasAny(key,"kelp","konbu","kombu");
    }

    static boolean isBonito(String key,String role){
        return "jp10091".equals(key)||"jp10091".equals(role)
            ||hasAny(key,"katsuobushi","bonito","katsuo")||hasAny(role,"katsuobushi","bonito");
    }

    static boolean isBone(String key,String family,String role){
        return "ribs".equals(key)||"jp10391".equals(key)||hasAny(key,"bone","rib")
            ||hasAny(role,"rib","bone")||("meat".equals(family)&&"beef".equals(role)&&"ribs".equals(key));
    }

    static boolean isVeg(String family,String role){
        return "vegetable".equals(family)||"tuber".equals(family)||"mushroom".equals(family)
            ||hasAny(role,"onion","leek","chive","garlic","ginger","carrot","daikon","potato","tomato","cabbage");
    }

    static boolean isSpice(String key,String role){
        if(hasAny(key,"jp17063","jp17062","jp17067","jp17077","jp06238","pepper","clove","cinnamon","basil"))
            return true;
        return hasAny(role,"pepper","clove","cinnamon","basil","spice","herb");
    }

    static boolean isOnionLike(String key,String role){
        return hasAny(key,"onion","leek","chive","garlic","ginger","shallot")
            ||hasAny(role,"onion","leek","chive","garlic","ginger","shallot");
    }

    static boolean isFat(String key,String family,String role){
        return "fat".equals(family)||"oil".equals(key)||"oil".equals(role)
            ||"butter".equals(key)||"cocoaButter".equals(key);
    }

    static double flavorStrength(String key,String family,String role){
        if(isSpice(key,role))return .50;
        if(isOnionLike(key,role))return .12;
        if(isFat(key,family,role))return .02;
        if(isVeg(family,role))return .025;
        if("fish".equals(family)||"meat".equals(family)||"egg".equals(family)||"dairy".equals(family))
            return .015;
        return .01;
    }

    // Tastants24 has no rows for several fish/meat/bone IDs. Use the documented
    // katsuobushi dashi upper-limit proxy for jp10091; for other missing fish/meat
    // derive a modest marker from protein using the chicken/beef/pork ratios.
    static double[] proxyTaste(String key,String family,double[] v){
        if("jp10091".equals(key))return new double[]{60.0,750.0,0.0};
        if(!"fish".equals(family)&&!"meat".equals(family))return null;
        if(v==null||v.length<3)return null;
        double protein=max(0,v[2]);
        if(protein<=0)return null;
        return new double[]{.64*protein,7.5*protein,.17*protein};
    }

    static void addTaste(Forge24.Cell c,double[] markers,String key){
        for(int j=0;j<3;j++){
            double d=markers[j];
            if(d<=0)continue;
            c.taste[j]+=d;
            if(c.origin!=null)c.origin.add("extract43@"+key,7+j,d);
        }
    }

    void seedTaste(Forge24.Body b,String key,double grams,String family){
        if(b.mm<=0)return;
        double[] existing=Forge24.tasteDB.get(key);
        if(existing!=null&&(existing[0]>0||existing[1]>0||existing[2]>0))return;
        double[] v=Forge24.library.get(key);
        double[] per100=proxyTaste(key,family,v);
        if(per100==null)return;
        double[] total=new double[3];
        for(int j=0;j<3;j++)total[j]=grams*per100[j]/100.0;
        if(b.mm==0){
            addTaste(b.shell,total,key);
        }else{
            double[] shell=new double[3],core=new double[3];
            for(int j=0;j<3;j++){shell[j]=total[j]*.3;core[j]=total[j]-shell[j];}
            addTaste(b.shell,shell,key);addTaste(b.core,core,key);
        }
    }

    /** After every regular add. */
    void add(Forge24.Body b,String key,double grams,String family,String role){
        if(b==null||!(grams>0)||!Double.isFinite(grams))return;
        State s=state(b);
        if(s.key.isEmpty()||b.mm==0){s.key=key;s.family=family;s.role=role;}
        syncOil(b,s);
        seedTaste(b,key,grams,family);
        double strength=flavorStrength(key,family,role);
        if(strength>0)s.flavorMg+=grams*1000.0*strength;
    }

    static double transferTaste(Forge24.Cell src,Forge24.Cell dst,double f){
        if(f<=0)return 0;
        f=min(1,f);
        double umami=0;
        for(int j=0;j<8;j++){
            double old=src.taste[j];
            if(old<=0)continue;
            double d=old*f;
            if(j<3&&src.origin!=null){
                if(dst.origin==null)dst.origin=new Matter411.Stock();
                Matter411.exchange(src.origin,dst.origin,7+j,d,old,dst.taste[j]);
            }
            src.taste[j]=max(0,old-d);
            dst.taste[j]+=d;
            if(j<3)umami+=d;
        }
        return umami;
    }

    static double extractionRate(String key,String family,String role,double temp,double mm,
                                 double stir,double damage,double prepDamage){
        double heat=.08+.92*Forge24.clamp01((temp-15)/80);
        double base;
        if(isKelp(key,role))base=.0025;
        else if(isBonito(key,role))base=.0045;
        else if(isBone(key,family,role))base=.0004;
        else if(isVeg(family,role))base=.0008;
        else if("fish".equals(family)||"meat".equals(family)||"egg".equals(family)||"dairy".equals(family))
            base=.00055;
        else base=.0004;
        double surf=min(3.0,1.0+4.0/max(1.0,mm));
        double dmg=1.0+1.2*Forge24.clamp01(prepDamage)+Forge24.clamp01(damage);
        double st=.55+.45*Forge24.clamp01(stir);
        return base*heat*surf*dmg*st;
    }

    // Water-contact taste transfer from a solid into the broth. Uses remaining
    // Cell.taste only, so taste moved earlier by Transport436 water movement is
    // not counted a second time.
    void extractTaste(Forge24.Body b,Forge24.Body bath,State bs,double stir,double dt){
        if(bath==null||bath==b||bath.mass()==0)return;
        double bw=bath.q(Forge24.W);
        if(bw<=0||bw<.02*bath.mass()||bath.q(Forge24.F)>=bw)return;
        double temp=max(b.shell.t,bath.shell.t);
        double f=Forge24.rate(dt*extractionRate(bs.key,bs.family,bs.role,
            temp,b.mm,stir,b.damage,b.prepDamage));
        if(f<=0)return;
        double umami=transferTaste(b.shell,bath.shell,f);
        if(b.core.mass()>0)umami+=transferTaste(b.core,bath.shell,f);
        if(umami>0){
            State stock=state(bath);
            stock.extractedUmami+=umami;
            stock.sources.add(bs.key);
        }
    }

    /** After each transport.step for a solid. bath is null in steam. */
    void step(Forge24.Body b,Forge24.Body bath,double stir,double dt){
        if(b==null||b.mass()==0||!(dt>0)||!Double.isFinite(dt))return;
        State bs=state(b);
        if(bath!=null&&bath!=b&&bath.mass()>0){
            extractTaste(b,bath,bs,stir,dt);
            if(oilPhase(bath)&&bath.mm==0){
                State os=state(bath);
                syncOil(bath,os);
                double temp=max(b.shell.t,bath.shell.t);
                double heat=Forge24.clamp01((temp-35)/65);
                if(heat>0){
                    double st=.5+.5*Forge24.clamp01(stir);
                    double dmg=1.0+1.0*Forge24.clamp01(b.damage)+1.0*Forge24.clamp01(b.prepDamage);
                    // Food aromatics enter the oil, and oil-borne aroma/notes enter the food.
                    double fin=Forge24.rate(dt*.0035*heat*st*dmg);
                    if(bs.flavorMg>0&&fin>0){
                        double moved=bs.flavorMg*fin;
                        bs.flavorMg-=moved;os.flavorMg+=moved;
                    }
                    double fout=Forge24.rate(dt*.0030*heat*st*dmg);
                    if(os.ar>0&&fout>0){
                        double moved=os.ar*fout;
                        os.ar=max(0,os.ar-moved);
                        b.aroma+=moved*.5;
                    }
                    for(int j=3;j<7;j++){
                        double moved=bath.notes[j]*fout;
                        if(moved>0){bath.notes[j]-=moved;b.notes[j]+=moved;}
                    }
                    if(os.ox>0)b.aroma*=exp(-dt*.0012*os.ox*heat);
                }
            }
        }
    }

    /** After bath.step / transport.bulk for the active main. */
    void bulk(Forge24.Body bath,double stir,double dt){
        if(bath==null||bath.mass()==0||!(dt>0)||!Double.isFinite(dt))return;
        State s=state(bath);
        if(bath.mm==0)syncOil(bath,s);
        double oil=bath.q(Forge24.F);
        if(oil<=0){s.ox=0;s.ar=0;s.oilMg=0;s.flavorMg*=exp(-dt*1e-6);return;}
        if(!oilPhase(bath))return;
        double temp=bath.shell.t;
        double heat=Forge24.clamp01((temp-30)/70);
        boolean cov=covered();
        double oxygen=cov?.28:1.0;
        double stirF=.45+.55*Forge24.clamp01(stir);
        double waterF=1.0+.5*Forge24.clamp01(bath.q(Forge24.W)/(double)max(1.0,oil));
        // Effective barrier is a model sensitivity knob, not a measured constant.
        double arr=exp(-70000.0/(8.3144626*max(250.0,min(600.0,temp+273.15))));
        double k=3.0e5*arr*oxygen*stirF*waterF;
        double kBase=2.0e-9*oxygen*(.4+.6*Forge24.clamp01((temp-20)/80));
        s.ox=Forge24.clamp01(s.ox+(1-s.ox)*Forge24.rate(dt*(k+kBase)));
        if(heat>0&&s.flavorMg>0){
            double take=s.flavorMg*Forge24.rate(dt*.0015*heat*(.5+Forge24.clamp01(stir)));
            s.flavorMg-=take;
            double drive=take*400.0/max(1.0,oil);
            s.ar=Forge24.clamp01(s.ar+(1-s.ar)*Forge24.rate(drive));
        }
        s.ar*=exp(-dt*.00018*heat*(cov?.35:1.0));
        s.ar=Forge24.clamp01(s.ar);s.ox=Forge24.clamp01(s.ox);
    }

    /** Before mixTo in Station435.moveMain. Transfers all tracked state. */
    void merge(Forge24.Body src,Forge24.Body dst){
        if(src==null||dst==null||src==dst)return;
        State a=states.remove(src);
        if(a==null)return;
        State b=states.get(dst);
        double so=src.q(Forge24.F),doil=dst.q(Forge24.F),total=so+doil;
        if(b==null){
            if(total>0){
                a.ox*=so/total;a.ar*=so/total;a.oilMg=total;
            }
            states.put(dst,a);
            return;
        }
        if(total>0){
            b.ox=(a.ox*so+b.ox*doil)/total;
            b.ar=(a.ar*so+b.ar*doil)/total;
            b.oilMg=total;
        }
        b.flavorMg+=a.flavorMg;
        b.extractedUmami+=a.extractedUmami;
        b.sources.addAll(a.sources);
    }

    /** Before Station435.drain. Scales oil-borne state for the removed fraction. */
    void drain(String kind,double fraction){
        Forge24.Body main=e.all.get("main");
        if(main==null||!(fraction>0)||!Double.isFinite(fraction))return;
        State s=states.get(main);
        if(s==null)return;
        double f=Forge24.clamp01(fraction);
        if("oil".equals(kind)){
            double oil=main.q(Forge24.F);
            double remain=oil*(1-f);
            s.flavorMg*=(1-f);
            if(remain<=.5){s.oilMg=0;s.ox=0;s.ar=0;}
            else s.oilMg=remain;
        }else if("water".equals(kind)){
            // Dissolved aroma reservoir loses the drained share; oil phase stays.
            if(main.q(Forge24.F)<=0)s.flavorMg*=(1-f);
            double w=main.q(Forge24.W);
            double free=max(0.0,w-main.shell.ice-main.shell.bound());
            long removed=round(f*free);
            double remain=max(0.0,w-removed);
            s.extractedUmami*=w>0?remain/w:0;
            if(s.extractedUmami==0)s.sources.clear();
        }
    }

    /** Active main oil oxidation, 0..1. */
    double oxidation(){
        Forge24.Body main=e.all.get("main");
        if(main==null||main.mm!=0||!oilPhase(main))return 0;
        State s=states.get(main);
        if(s==null)return 0;
        syncOil(main,s);
        return Forge24.clamp01(s.ox);
    }

    /** Active main carried oil aroma, 0..1. */
    double aroma(){
        Forge24.Body main=e.all.get("main");
        if(main==null||main.mm!=0||!oilPhase(main))return 0;
        State s=states.get(main);
        if(s==null)return 0;
        syncOil(main,s);
        return Forge24.clamp01(s.ar);
    }

    String sources(){
        State s=states.get(e.all.get("main"));
        return s==null||s.extractedUmami==0?"":String.join(" ",s.sources);
    }

    /** Active main extracted stock umami (Glu + IMP + GMP) in mg. */
    double umami(){
        Forge24.Body main=e.all.get("main");
        if(main==null||main.mass()==0)return 0;
        State s=states.get(main);
        return s==null?0:max(0,s.extractedUmami);
    }
}
