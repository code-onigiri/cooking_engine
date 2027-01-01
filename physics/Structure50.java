import java.util.*;
import static java.lang.Math.*;

/** Assembly integrity, per-body protection, leakage/crumble, coating crispness and
 * per-solid breakdown/broth uptake. State follows Body identity so station moves keep
 * the structure attached; every material transfer uses Forge24.move. */
class Structure50 {
    static final double BREAK=.25;
    static final Set<String> FORMS=Set.of("wrap","roll","sandwich","stuff","stack","patty");

    final Forge24.Engine e;
    final IdentityHashMap<Forge24.Body,Part> parts=new IdentityHashMap<>();
    final IdentityHashMap<Forge24.Body,Assembly> memberOf=new IdentityHashMap<>();
    final List<Assembly> assemblies=new ArrayList<>();
    int assemblySeq;

    static final class Part {
        String key="",family="",role="",product="";
        final Set<String> keys=new LinkedHashSet<>(),families=new LinkedHashSet<>(),roles=new LinkedHashSet<>();
        double breakdown,brothMg,flavorMg;
        double crisp;
        double coatMg,uptakeCarry,leakCarry,crumbleCarry;
        boolean coated,hasPrev;
        double fragility=1;
        boolean noodle,mince,crumb,leaky;
        void classify(){
            noodle=isNoodle(this,null);
            mince=isMince(this);
            crumb=isCrumb(this);
            leaky=isLeaky(this);
            fragility=Structure50.fragility(this);
        }
        long prevW;
        double prevTaste;
    }

    static final class Assembly {
        int id;
        String form="none";
        double integrity=1;
        long leakMg;
        boolean broken;
        final List<Forge24.Body> members=new ArrayList<>();
        final Set<Forge24.Body> wrappers=Collections.newSetFromMap(new IdentityHashMap<>());
        final Set<Forge24.Body> enclosed=Collections.newSetFromMap(new IdentityHashMap<>());
        final IdentityHashMap<Forge24.Body,Double> exposure=new IdentityHashMap<>();
    }

    Structure50(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    Part part(Forge24.Body b){return parts.computeIfAbsent(b,k->new Part());}

    static String low(String s){return s==null?"":s.toLowerCase(Locale.ROOT);}

    static boolean has(Part s,String... words){
        for(String w:words){
            if(s.key.contains(w)||s.role.contains(w)||s.family.contains(w)||s.product.contains(w))return true;
            for(String x:s.keys)if(x.contains(w))return true;
            for(String x:s.roles)if(x.contains(w))return true;
            for(String x:s.families)if(x.contains(w))return true;
        }
        return false;
    }

    void add(Forge24.Body b,String key,String family,String role){
        if(b==null)return;
        Part s=part(b);
        String k=low(key),f=low(family),r=low(role);
        if(!k.isEmpty()){if(s.key.isEmpty())s.key=k;s.keys.add(k);}
        if(!f.isEmpty()){if(s.family.isEmpty())s.family=f;s.families.add(f);}
        if(!r.isEmpty()){if(s.role.isEmpty())s.role=r;s.roles.add(r);}
        s.prevW=b.q(Forge24.W);s.prevTaste=tasteSum(b);s.hasPrev=true;
        s.classify();
    }

    void product(Forge24.Body b,String kind){
        if(b==null)return;
        Forge24.require(kind!=null&&!kind.isBlank());
        Part s=part(b);
        s.product=low(kind);
        s.classify();
        s.prevW=b.q(Forge24.W);s.prevTaste=tasteSum(b);s.hasPrev=true;
        if(s.product.equals("batter")||s.product.equals("crumb")||s.product.equals("wrapper"))s.coated=true;
    }

    void batter(Forge24.Body b,long mg){
        if(b==null)return;
        Forge24.require(mg>=0);
        if(mg==0)return;
        Part s=part(b);
        long old=(long)round(s.coatMg);
        s.coatMg+=mg;
        s.coated=true;
        if(s.coatMg>0)s.crisp*=(old/(double)s.coatMg);
    }

    static boolean isNoodle(Part s,Forge24.Body b){
        if(s.product.equals("wrapper")||s.product.equals("batter")||s.product.equals("crumb"))return false;
        if(has(s,"noodle","pasta","ramen","udon","soba","spaghetti","macaroni","vermicelli"))return true;
        return s.product.equals("dried");
    }

    static boolean isWrapperStrong(Part s){
        return s.product.equals("wrapper")
            ||has(s,"wrapper","dough","tortilla","nori","seaweed","cabbage","lettuce","leaf","pastry","piecrust","skin");
    }

    static boolean isWrapperMedium(Part s){
        return has(s,"flour","wheat","riceflour");
    }

    static boolean isBreadLike(Part s){
        if(has(s,"crumb","panko","batter"))return false;
        return has(s,"bread","loaf","bun","toast","baguette","brioche","pita","naan");
    }

    static boolean isHollow(Part s){
        return has(s,"pepper","bell","tomato","tofu","bun","potato","eggplant","aubergine","squash","cabbage","onion");
    }

    static boolean isMince(Part s){
        return s.product.equals("mince")||has(s,"mince","ground","patty","meatball","sausage","meatloaf");
    }

    static boolean isCrumb(Part s){
        return s.product.equals("crumb")||has(s,"crumb","panko","breadcrumb");
    }

    static boolean isMelt(Part s){
        return s.product.equals("butter")||s.product.equals("cheese")||s.product.equals("fat")
            ||s.product.equals("cream")||has(s,"butter","cheese","cream","fat");
    }

    static boolean isLeaky(Part s){
        return isMelt(s)||s.product.equals("juice")||s.product.equals("puree")||s.product.equals("soup")
            ||s.product.equals("sauce")||has(s,"juice","puree","soup","sauce");
    }

    void assemble(String form,double strength){
        Forge24.require(form!=null&&FORMS.contains(form));
        Forge24.require(Double.isFinite(strength)&&strength>=0&&strength<=1);
        List<Forge24.Body> solids=new ArrayList<>();
        for(Forge24.Body b:e.all.values())if(b!=null&&b.mm>0&&b.mass()>0)solids.add(b);
        Forge24.require(solids.size()>=(form.equals("patty")?1:2));
        for(Forge24.Body b:solids){
            Assembly old=memberOf.remove(b);
            if(old!=null){
                old.members.remove(b);old.wrappers.remove(b);old.enclosed.remove(b);old.exposure.remove(b);
                if(old.members.isEmpty())assemblies.remove(old);
            }
        }
        Assembly a=new Assembly();
        a.id=++assemblySeq;a.form=form;a.integrity=Forge24.clamp01(strength);
        a.members.addAll(solids);
        switch(form){
            case "wrap","roll"->{
                for(Forge24.Body b:solids)if(isWrapperStrong(part(b)))a.wrappers.add(b);
                if(a.wrappers.isEmpty())for(Forge24.Body b:solids)if(isWrapperMedium(part(b)))a.wrappers.add(b);
                if(a.wrappers.isEmpty()&&solids.size()>1)a.wrappers.add(solids.get(0));
                if(solids.size()==1&&isWrapperStrong(part(solids.get(0))))a.wrappers.add(solids.get(0));
            }
            case "sandwich"->{
                for(Forge24.Body b:solids)if(isBreadLike(part(b)))a.wrappers.add(b);
                if(a.wrappers.isEmpty()){
                    a.wrappers.add(solids.get(0));
                    if(solids.size()>=3)a.wrappers.add(solids.get(solids.size()-1));
                }
            }
            case "stuff"->{
                Forge24.Body outer=null;
                for(Forge24.Body b:solids)if(isWrapperStrong(part(b))){outer=b;break;}
                if(outer==null)for(Forge24.Body b:solids)if(isHollow(part(b))){outer=b;break;}
                if(outer==null){
                    outer=solids.get(0);
                    for(Forge24.Body b:solids)if(b.mass()>outer.mass())outer=b;
                }
                a.wrappers.add(outer);
            }
            case "stack","patty"->{}
        }
        if(!a.wrappers.isEmpty()&&!form.equals("stack")&&!form.equals("patty"))
            for(Forge24.Body b:solids)if(!a.wrappers.contains(b))a.enclosed.add(b);
        double base=switch(form){
            case "wrap"->.50;case "roll"->.58;case "stuff"->.42;case "sandwich"->.72;default->1;
        };
        double seal=Forge24.clamp01(strength),wrapInsu=0;
        if(!a.wrappers.isEmpty()){
            double wm=0,tm=0;
            for(Forge24.Body b:solids){tm+=b.mass();if(a.wrappers.contains(b))wm+=b.mass();}
            wrapInsu=Forge24.clamp01(wm/(.35*max(1,tm)));
        }
        for(Forge24.Body b:solids){
            double x=1;
            if(a.enclosed.contains(b)){
                x=base*(1-.18*seal)*(1-.10*wrapInsu);
                x=max(.12,min(1,x));
            }
            a.exposure.put(b,x);
            memberOf.put(b,a);
        }
        assemblies.add(a);
    }

    double exposure(Forge24.Body b){
        if(b==null)return 1;
        Assembly a=memberOf.get(b);
        if(a==null||a.broken||!together(a))return 1;
        Double raw=a.exposure.get(b);
        if(raw==null)return 1;
        double x=raw;
        if(a.integrity<.6){
            double t=Forge24.clamp01((.6-a.integrity)/.35);
            x=x+(1-x)*t;
        }
        if(a.integrity<BREAK)return 1;
        return Forge24.clamp01(x);
    }

    Map<String,Forge24.Body> vesselOf(Forge24.Body b){
        for(Forge24.Body x:e.all.values())if(x==b)return e.all;
        if(e.station!=null){
            for(Map<String,Forge24.Body> m:e.station.parked.values())
                for(Forge24.Body x:m.values())if(x==b)return m;
        }
        return null;
    }

    boolean together(Assembly a){
        Map<String,Forge24.Body> common=null;
        int n=0;
        for(Forge24.Body m:a.members){
            if(m==null)continue;
            n++;
            Map<String,Forge24.Body> v=vesselOf(m);
            if(v==null)return false;
            if(common==null)common=v;
            else if(common!=v)return false;
        }
        return n>0;
    }

    static double tasteSum(Forge24.Body b){
        double t=0;
        for(int j=0;j<8;j++)t+=b.shell.taste[j]+b.core.taste[j];
        return t;
    }

    static double softOf(Forge24.Body b){
        double m=b.mass();
        if(m<=0)return 0;
        return (b.shell.soft*b.shell.mass()+b.core.soft*b.core.mass())/m;
    }

    static double damageOf(Forge24.Body b){
        return Forge24.clamp01(1-(1-Forge24.clamp01(b.damage))*(1-Forge24.clamp01(b.prepDamage)));
    }

    static boolean waterBath(Forge24.Body bath,Forge24.Body b){
        return bath!=null&&bath!=b&&bath.mass()>0&&bath.q(Forge24.W)>0
            &&bath.q(Forge24.W)>=bath.q(Forge24.F);
    }

    static long moveFromBody(Forge24.Body b,Forge24.Cell dst,int k,long want){
        if(want<=0||dst==null)return 0;
        long moved=Forge24.move(b.shell,dst,k,min(want,b.shell.q[k]));
        want-=moved;
        if(want>0)moved+=Forge24.move(b.core,dst,k,min(want,b.core.q[k]));
        return moved;
    }

    Forge24.Body leakDest(Forge24.Body b,Forge24.Body bath){
        if(bath!=null&&bath!=b)return bath;
        Forge24.Body main=e.all.get("main");
        if(main!=null&&main!=b)return main;
        return null;
    }

    static double fragility(Part s){
        double f=1;
        if(isNoodle(s,null))f*=1.2;
        if(s.product.equals("wrapper")||has(s,"wrapper","dough","flour"))f*=1.1;
        if(isCrumb(s)||s.product.equals("batter"))f*=1.35;
        if(isLeaky(s))f*=1.4;
        if(isMince(s))f*=1.2;
        if(has(s,"vegetable","tuber","mushroom"))f*=1.1;
        if(has(s,"meat","fish","egg"))f*=.95;
        return f;
    }

    void updateBreakdown(Forge24.Body b,Part s,Forge24.Body bath,double temp,double stir,double dt){
        double soft=softOf(b),dmg=damageOf(b);
        double heat=Forge24.clamp01((temp-35)/65);
        double wet=Forge24.clamp01(b.q(Forge24.W)/(double)max(1,b.mass()));
        boolean wb=waterBath(bath,b);
        double bw=wb?Forge24.clamp01(bath.q(Forge24.W)/(double)max(1,bath.mass())):0;
        double k=(0.00006+0.0014*heat*(.25+.75*max(wet,bw))+0.0006*stir*heat+0.0005*dmg)*s.fragility;
        if(s.noodle&&wb&&heat>0)k+=0.0012*heat;
        s.breakdown+=(1-s.breakdown)*Forge24.rate(dt*k);
        double floor=Forge24.clamp01(.55*soft+.45*dmg);
        if(floor>s.breakdown)s.breakdown+=(floor-s.breakdown)*Forge24.rate(dt*0.08);
        s.breakdown=max(s.breakdown,Forge24.clamp01(.35*soft+.25*dmg));
        s.breakdown=Forge24.clamp01(s.breakdown);
    }

    void updateUptake(Forge24.Body b,Part s,Forge24.Body bath,double temp,double stir,double dt){
        if(!waterBath(bath,b))return;
        if(s.hasPrev){
            long dw=b.q(Forge24.W)-s.prevW;
            if(dw>0)s.brothMg+=dw;
            double dtaste=tasteSum(b)-s.prevTaste;
            if(dtaste>0)s.flavorMg+=dtaste;
        }
        if(!s.noodle)return;
        long capacity=(long)max(0.0,2.4*b.q(Forge24.S)+.55*b.q(Forge24.P)+.3*b.q(Forge24.U));
        long room=capacity-b.q(Forge24.W);
        if(room<=0)return;
        double warm=.25+.75*Forge24.clamp01((temp-15)/70);
        double surf=1+3.0/max(1.0,b.mm);
        double prod=s.product.equals("dried")?1.6:1.0;
        double k=.0028*surf*warm*(.55+.45*Forge24.clamp01(stir))*prod;
        s.uptakeCarry+=room*Forge24.rate(dt*k);
        if(s.uptakeCarry>room)s.uptakeCarry=room;
        long want=(long)s.uptakeCarry;
        if(want<=0)return;
        s.uptakeCarry-=want;
        want=min(want,min(room,bath.shell.q[Forge24.W]));
        if(want<=0)return;
        long bathW=bath.shell.q[Forge24.W];
        long bathN=bath.shell.q[Forge24.N];
        double bathDiss=bath.shell.dissolved();
        long bathR=bath.shell.q[Forge24.R];
        double beforeTaste=tasteSum(b);
        long moved=Forge24.move(bath.shell,b.shell,Forge24.W,want);
        if(moved<=0)return;
        s.brothMg+=moved;
        double dTaste=tasteSum(b)-beforeTaste;
        if(dTaste>0)s.flavorMg+=dTaste;
        double ratio=moved/(double)max(1,bathW);
        long salt=min(bathN,round(bathN*ratio));
        if(salt>0)s.flavorMg+=Forge24.move(bath.shell,b.shell,Forge24.N,salt);
        long sugarWant=min((long)floor(bathDiss),round(bathDiss*ratio));
        if(sugarWant>0)s.flavorMg+=Flow37.dissolved(bath.shell,b.shell,sugarWant);
        long acidWant=min(bathR,round(bathR*ratio*.5));
        if(acidWant>0)s.flavorMg+=Forge24.move(bath.shell,b.shell,Forge24.R,acidWant);
    }

    void updateCrisp(Forge24.Body b,Part s,Forge24.Body bath,double temp,double dt){
        boolean coated=s.coated||s.crumb;
        if(!coated)return;
        boolean oilBath=bath!=null&&bath.mass()>0&&bath.q(Forge24.F)>0&&bath.q(Forge24.F)>=bath.q(Forge24.W);
        double hotFat=0;
        // The thin oil film touching the hot pan heats before the water-rich interior.
        if(oilBath&&e.device!=null)temp=max(temp,e.device.temp);
        if(oilBath&&temp>100)hotFat=Forge24.clamp01((temp-105)/65);
        else if(b.q(Forge24.F)>0&&temp>100)hotFat=Forge24.clamp01((temp-105)/65)*Forge24.clamp01(b.q(Forge24.F)/(.02*b.mass()+1));
        boolean wetBath=bath!=null&&bath.mass()>0&&bath.q(Forge24.W)>0&&bath.q(Forge24.W)>bath.q(Forge24.F);
        double wet=0;
        if(wetBath&&temp>35)wet=Forge24.clamp01((temp-30)/60);
        if(e.steam409&&temp>35)wet=max(wet,Forge24.clamp01((temp-30)/60));
        if(hotFat>0){
            double k=.018*hotFat*(.5+.5*Forge24.clamp01((temp-110)/70));
            s.crisp+=(1-s.crisp)*Forge24.rate(dt*k);
        }
        if(wet>0)s.crisp*=exp(-dt*.012*wet);
        s.crisp=Forge24.clamp01(s.crisp);
    }

    void evolveAssembly(Assembly a,Forge24.Body bath,double stir,double dt){
        if(a==null)return;
        for(Forge24.Body m:a.wrappers)if(m.mass()==0)a.broken=true;
        int count=0;
        double temp=20,dmg=0,soft=0,wet=0,productStress=0;
        for(Forge24.Body m:a.members){
            if(m.mass()<=0)continue;
            count++;
            temp=max(temp,max(m.shell.t,m.core.t));
            dmg=max(dmg,damageOf(m));
            soft=max(soft,softOf(m));
            wet=max(wet,Forge24.clamp01(m.q(Forge24.W)/(double)max(1,m.mass())));
            if(part(m).leaky)productStress=1;
        }
        if(count==0)return;
        if(bath!=null&&bath.mass()>0){
            temp=max(temp,max(bath.shell.t,bath.core.t));
            wet=max(wet,Forge24.clamp01(bath.q(Forge24.W)/(double)max(1,bath.mass())));
        }
        double heat=Forge24.clamp01((temp-35)/65);
        double s=Forge24.clamp01(stir);
        double formFactor=switch(a.form){
            case "wrap"->1.0;case "roll"->1.05;case "stuff"->.95;case "sandwich"->.75;
            case "stack"->.55;case "patty"->.85;default->.7;
        };
        double k=.00005+.00055*heat*(.3+.7*wet)+.00035*s*heat*formFactor+.0012*dmg+.0006*productStress*heat;
        if(a.form.equals("patty"))k+=.00055*heat*(.2+.5*s)+.00045*s;
        k*=formFactor;
        double share=dt/max(1,count);
        a.integrity*=exp(-share*k);
        a.integrity=Forge24.clamp01(a.integrity);
        if(a.integrity<BREAK)a.broken=true;
    }

    void leak(Assembly a,Forge24.Body b,Part s,Forge24.Body bath,double temp,double stir,double dt){
        if(a==null||!together(a))return;
        boolean source=a.enclosed.contains(b)||a.form.equals("patty")||s.leaky;
        if(!source)return;
        double drive=Forge24.clamp01((.8-a.integrity)/.8);
        if(a.broken)drive=max(drive,.85);
        if(drive<=0)return;
        double heat=Forge24.clamp01((temp-30)/70);
        double wet=Forge24.clamp01(b.q(Forge24.W)/(double)max(1,b.mass()));
        double k=.0009*drive*(.25+heat+.5*wet)*(.55+.65*Forge24.clamp01(stir));
        if(a.form.equals("patty"))k*=.35;
        if(isLeaky(s))k*=1.4;
        if(k<=0)return;
        Forge24.Body dest=leakDest(b,bath);
        if(dest==null)return;
        int comp=b.q(Forge24.W)>0?Forge24.W:(b.q(Forge24.F)>0&&isMelt(s)?Forge24.F:-1);
        if(comp<0)return;
        long avail=comp==Forge24.W
            ?max(0,b.q(Forge24.W)-(long)ceil(b.shell.ice+b.core.ice))
            :b.q(Forge24.F);
        if(avail<=0)return;
        s.leakCarry+=avail*Forge24.rate(dt*k);
        long want=(long)s.leakCarry;
        if(want<=0)return;
        s.leakCarry-=want;
        want=min(want,avail);
        if(want<=0)return;
        long moved=moveFromBody(b,dest.shell,comp,want);
        if(moved>0)a.leakMg+=moved;
    }

    void crumble(Assembly a,Forge24.Body b,Part s,Forge24.Body bath,double temp,double stir,double dt){
        boolean patty=a!=null&&a.form.equals("patty");
        double sus=patty?1.0:(s.mince?.55:(s.crumb?.8:0));
        if(sus<=0)return;
        if(patty&&a!=null&&!together(a))return;
        double heat=Forge24.clamp01((temp-35)/65);
        double dmg=damageOf(b);
        double drive=(1-(a!=null?a.integrity:1))*.8+dmg*.5+heat*.2*Forge24.clamp01(stir);
        double k=.00055*sus*Forge24.clamp01(drive)*(.25+.75*heat)*(.15+.85*Forge24.clamp01(stir));
        if(k<=0)return;
        long mass=b.mass();
        if(mass<=1)return;
        s.crumbleCarry+=mass*Forge24.rate(dt*k);
        long shed=(long)s.crumbleCarry;
        if(shed<=0)return;
        s.crumbleCarry-=shed;
        shed=min(shed,mass/4);
        if(shed<=0)return;
        Forge24.Body dest=leakDest(b,bath);
        if(dest==null)return;
        double f=min(.25,shed/(double)mass);
        long before=mass;
        Forge24.portion(b.shell,dest.shell,f);
        Forge24.portion(b.core,dest.shell,f);
        long moved=before-b.mass();
        if(moved>0){
            if(a!=null)a.leakMg+=moved;
            s.breakdown=Forge24.clamp01(s.breakdown+Forge24.rate(moved/(double)max(1,mass)*4));
        }
    }

    void step(Forge24.Body b,Forge24.Body bath,double stir,double dt){
        if(b==null||b.mass()==0||!(dt>0)||!Double.isFinite(dt))return;
        Part s=part(b);
        double sEff=Forge24.clamp01(stir);
        double temp=max(b.shell.t,b.core.t);
        if(bath!=null&&bath.mass()>0)temp=max(temp,max(bath.shell.t,bath.core.t));
        updateBreakdown(b,s,bath,temp,sEff,dt);
        updateUptake(b,s,bath,temp,sEff,dt);
        updateCrisp(b,s,bath,temp,dt);
        Assembly a=memberOf.get(b);
        if(a!=null&&together(a)){
            evolveAssembly(a,bath,sEff,dt);
            leak(a,b,s,bath,temp,sEff,dt);
        }
        crumble(a,b,s,bath,temp,sEff,dt);
        s.prevW=b.q(Forge24.W);s.prevTaste=tasteSum(b);s.hasPrev=true;
    }

    boolean inActive(Forge24.Body b){
        for(Forge24.Body x:e.all.values())if(x==b)return true;
        return false;
    }

    Assembly activeAssembly(){
        Assembly best=null;
        long bestMass=0;
        for(Assembly a:assemblies){
            long m=0;
            for(Forge24.Body b:a.members)if(b!=null&&b.mass()>0&&inActive(b))m+=b.mass();
            if(m>0&&together(a)&&(m>bestMass||(m==bestMass&&(best==null||a.id>best.id)))){bestMass=m;best=a;}
        }
        return best;
    }

    double bodyCrisp(Forge24.Body b){
        Part s=parts.get(b);
        if(s!=null&&(s.coated||s.coatMg>0||isCrumb(s)||s.product.equals("batter")))return Forge24.clamp01(s.crisp);
        return Forge24.clamp01(b.crisp());
    }

    static String fmt(double x){
        if(!Double.isFinite(x))x=0;
        double r=round(x*1e6)/1e6;
        if(r==0)r=0;
        return Double.toString(r);
    }

    void report(){
        Assembly a=activeAssembly();
        String form="none";
        double integrity=1,leak=0;
        if(a!=null){form=a.form;integrity=Forge24.clamp01(a.integrity);leak=a.leakMg;}
        double w=0,c=0;
        if(a!=null){
            for(Forge24.Body b:a.members)
                if(b!=null&&b.mass()>0&&inActive(b)){w+=b.mass();c+=b.mass()*bodyCrisp(b);}
        }else{
            for(Forge24.Body b:e.all.values())
                if(b!=null&&b.mm>0&&b.mass()>0){w+=b.mass();c+=b.mass()*bodyCrisp(b);}
        }
        double crisp=w>0?c/w:0;
        System.out.println("#assembly50,"+form+","+fmt(integrity)+","+fmt(leak)+","+fmt(crisp));
    }

    void reportPart(Forge24.Body b){
        Part s=b==null?null:parts.get(b);
        double breakdown=0,broth=0,flavor=0;
        if(s!=null){
            breakdown=s.breakdown;broth=s.brothMg;flavor=s.flavorMg;
        }else if(b!=null){
            breakdown=Forge24.clamp01(.35*softOf(b)+.25*damageOf(b));
        }
        System.out.println("#interact50,"+fmt(breakdown)+","+fmt(broth)+","+fmt(flavor));
    }
}
