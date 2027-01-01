import java.util.*;
import static java.lang.Math.*;

/** Abstract game chemistry carried per station: browning, deodorising, aromatic oil,
 * reduction, acid, fermentation, aging, gluten network, gas expansion and draining. */
class Process435 {
    static final class State {
        String shape="";
        double onionM,onionE;       // allium mass / caramelised extent
        double meatM,odorE;         // fish-meat mass / deodorised extent
        double oilM,aromM,aromE;    // free oil, aromatic solids, infused oil extent
        double waterM,liquidM,acidM;
        double reduction;
        double fermM,fermE,yeastM;
        double ageM,ageE;
        double flourM,netE;
        double gasM,gasE;
        double totalM,separation;
    }
    static final class Pending {
        final String source,selector;
        Pending(String s,String sel){source=s;selector=sel;}
    }
    final Forge24.Engine e;
    final Map<String,State> states=new LinkedHashMap<>();
    Pending pending;

    Process435(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    String current(){
        return e.station!=null&&e.station.name!=null&&!e.station.name.isEmpty()?e.station.name:"main";
    }
    State state(String t){return states.computeIfAbsent(t==null?"main":t,k->new State());}
    Forge24.Body mainBody(){
        Forge24.Body b=e.all.get("main");
        return b!=null&&b.mass()>0?b:null;
    }
    Forge24.Body doughBody(){
        Forge24.Body best=null;
        double score=0;
        for(Forge24.Body b:e.all.values()){
            if(b==null||b.mass()==0)continue;
            double s=b.q(Forge24.S)+b.q(Forge24.P)+b.q(Forge24.U);
            if(s>score){score=s;best=b;}
        }
        if(best!=null)return best;
        return mainBody();
    }
    List<Forge24.Body> activeBodies(){
        List<Forge24.Body> out=new ArrayList<>();
        for(Forge24.Body b:e.all.values())if(b!=null&&b.mass()>0)out.add(b);
        return out;
    }
    long activeMass(){
        long m=0;for(Forge24.Body b:e.all.values())if(b!=null)m+=b.mass();return m;
    }
    void each(java.util.function.Consumer<Forge24.Body> fn){
        for(Forge24.Body b:e.all.values())if(b!=null&&b.mass()>0)fn.accept(b);
    }
    void flush(){
        if(pending==null)return;
        Pending p=pending;pending=null;
        String dst=current();
        if(!dst.equals(p.source))doMove(p.source,p.selector,dst);
    }
    static double clampUnit(double x){return Double.isFinite(x)?min(1,max(0,x)):0;}
    static double ratio(double extent,double carrier){
        if(!(carrier>0)||!Double.isFinite(carrier)||!Double.isFinite(extent))return 0;
        return clampUnit(extent/carrier);
    }
    static double acidityOf(State s){
        if(!(s.acidM>0)||!Double.isFinite(s.acidM))return 0;
        double liquid=max(1,s.liquidM);
        return clampUnit(1-exp(-s.acidM/(0.006*liquid+5)));
    }
    static String low(String s){return s==null?"":s.toLowerCase(Locale.ROOT);}
    static boolean hasAny(String k,String... words){
        for(String w:words)if(k.contains(w))return true;
        return false;
    }
    static boolean isOnion(String k,double[] v){
        if(hasAny(k,"onion","leek","chive","shallot","scallion","garlic","negi","tamanegi","rakkyo"))return true;
        if(v==null)return false;
        return v[0]>80&&v[1]<1&&v[2]<2&&v[3]<5&&v[4]>1&&v[6]>2;
    }
    static boolean isMeat(String k,double[] v){
        if(hasAny(k,"fish","salmon","tuna","cod","meat","beef","pork","chicken","shrimp","prawn","ham","bacon","sausage","ribs","thigh","mince","lamb","duck","turkey","squid","octopus","mackerel","sardine","anchovy"))return true;
        if(v==null)return false;
        return v[2]>=14&&v[1]>=1&&v[3]<20&&v[0]>35&&v[9]<=0&&!k.contains("egg");
    }
    static boolean isOil(String k,double[] v){
        if(hasAny(k,"oil","butter","lard","ghee","margarine","shortening"))return true;
        return v!=null&&v[1]>=50;
    }
    static boolean isAromatic(String k,double[] v){
        if(hasAny(k,"herb","spice","pepper","garlic","ginger","cumin","basil","rosemary","thyme","clove","cinnamon","nutmeg","vanilla","lemon","zest","citrus","laurel","bay","oregano","paprika","chili","mustard","coriander","cardamom","anise","fennel","dill","parsley","mint","sansho","yuzu"))return true;
        return k.equals("jp17062")||k.equals("jp17063")||k.equals("jp17067")||k.equals("jp17077")||k.equals("jp06238");
    }
    static boolean isFlour(String k,double[] v){
        if(hasAny(k,"flour","wheat","dough","gluten","bread","pasta","noodle","semolina","rye","barley"))return true;
        return v!=null&&v[3]>=40&&v[2]>=7&&v[0]<45;
    }
    static boolean isCulture(String k,double[] v){
        if(hasAny(k,"yeast","starter","koji","ferment","miso","natto"))return true;
        return v!=null&&v[9]>0&&hasAny(k,"milk","cream","yogurt","yoghurt","cheese","kefir");
    }
    static boolean isDairy(String k,double[] v){
        if(hasAny(k,"milk","cream","cheese","butter","yogurt","yoghurt","kefir"))return true;
        return v!=null&&v[9]>0;
    }
    static double acidMg(String k,double[] v,double mg,double other){
        double a=0;
        if(v!=null){
            if(v.length>11)a+=other*v[11];
            if(v.length>14)a+=other*v[14]*0.5;
        }
        if(hasAny(k,"vinegar","wine","sake","mirin","lemon","lime","citrus","yuzu","sudachi","tomato","ketchup","yogurt","yoghurt","citric","acid")){
            if(k.contains("citric")||k.contains("citric"))a+=mg*.5;
            else if(hasAny(k,"vinegar","lemon","lime","citrus","yuzu","sudachi"))a+=mg*.045;
            else if(hasAny(k,"wine","sake","mirin"))a+=mg*.012;
            else if(hasAny(k,"tomato","ketchup"))a+=mg*.004;
            else if(hasAny(k,"yogurt","yoghurt"))a+=mg*.008;
        }
        return max(0,a);
    }
    static double[] fallback(String k){
        if(k.equals("water"))return new double[]{100,0,0,0,0,0,0,0,0,0,0,0,0};
        if(k.equals("oil"))return new double[]{0,100,0,0,0,0,0,0,0,0,0,0,0};
        if(k.equals("sugar"))return new double[]{0,0,0,0,100,0,0,0,0,0,0,0,0};
        if(k.equals("salt"))return new double[]{0,0,0,0,0,100,0,0,0,0,0,0,0};
        if(k.equals("citric"))return new double[]{0,0,0,0,0,0,100,0,0,0,0,0,0};
        return new double[]{60,5,10,10,5,1,9,0,0,0,0,0,0};
    }

    void add(String token,String key,double grams){
        flush();
        if(!(grams>0)||!Double.isFinite(grams))return;
        String t=token==null?current():token;
        String k=low(key);
        State s=state(t);
        double[] v=Forge24.library.get(key);
        if(v==null)v=fallback(k);
        double mg=grams*1000;
        double water=mg*v[0]/100,fat=mg*v[1]/100,protein=mg*v[2]/100,starch=mg*v[3]/100,sugar=mg*v[4]/100,other=mg*v[6]/100;
        double acid=acidMg(k,v,mg,other);
        double oldTotal=s.totalM,oldLiquid=s.liquidM;
        if(oldTotal>0)s.separation*=oldTotal/(oldTotal+mg);
        if(oldLiquid>0&&water+acid>0)s.reduction*=oldLiquid/(oldLiquid+water+acid);
        s.totalM+=mg;
        s.waterM+=water;
        s.liquidM+=water+acid;
        s.acidM+=acid;
        if(isOnion(k,v))s.onionM+=mg;
        if(isMeat(k,v))s.meatM+=mg;
        if(isOil(k,v))s.oilM+=fat>0?fat:mg;
        if(isAromatic(k,v)||isOnion(k,v)||k.equals("jp06223")||k.equals("jp06103"))s.aromM+=mg;
        s.fermM+=starch+sugar;
        s.gasM+=starch+sugar;
        if(isCulture(k,v))s.yeastM+=mg;
        if(isMeat(k,v)||isDairy(k,v)||isFlour(k,v))s.ageM+=protein+fat;
        if(isFlour(k,v))s.flourM+=mg;
    }

    static double pick(String m,double fallback,String... pairs){
        for(int i=0;i+1<pairs.length;i+=2)if(m.equals(pairs[i]))return Double.parseDouble(pairs[i+1]);
        return fallback;
    }
    double actualTemp(){
        double hot=20;long mass=0;
        for(Forge24.Body b:e.all.values()){
            if(b==null||b.mass()==0)continue;
            hot=max(hot,max(b.shell.t,b.core.t));mass+=b.mass();
        }
        if(mass>0)return hot;
        return e.device!=null?e.device.temp:20;
    }
    static double shapeGasFactor(State s){
        return switch(s.shape){case "loaf"->1.0;case "pizza"->0.55;case "noodle"->0.2;default->0.85;};
    }

    void cook(String method,double sec,long evaporated,double stir){
        flush();
        String m=low(method);
        double dt=clamp(sec,0,86400);
        if(!(dt>0)||!Double.isFinite(dt))return;
        double st=clampUnit(stir);
        double t=actualTemp();
        State s=state(current());
        if(s.totalM<=0)return;
        double moisture=clampUnit(s.waterM/s.totalM);
        double acid=acidityOf(s);

        // Caramelised onion / allium browning.
        if(s.onionM>0){
            double tf=clampUnit((t-95)/35)*clampUnit((210-t)/55);
            double mf=pick(m,0.4,"fry","1.3","sear","1.05","grill","1.05","bake","1.1","simmer","0.75","boil","0.5","reduce","0.9","steam","0.15","stir","0.6","rest","0");
            double oil=1+0.9*clampUnit(s.oilM/s.onionM);
            double dry=clampUnit(1.1-0.65*moisture);
            double drive=Forge24.rate(dt*0.0022*tf*mf*oil*dry*(0.75+0.35*st));
            double dE=(s.onionM-s.onionE)*drive;
            if(dE>0){
                s.onionE=min(s.onionM,s.onionE+dE);
                double dp=dE/s.onionM;
                each(b->{b.shell.brown=clampUnit(b.shell.brown+dp*0.18);b.toast=clampUnit(b.toast+dp*0.10);b.aroma=clampUnit(b.aroma+dp*0.25);});
                if(s.oilM>0)s.aromE=min(s.oilM,s.aromE+dE*0.12);
            }
        }
        // Deodorising fish and meat.
        if(s.meatM>0){
            double tf=clampUnit((t-50)/35)*clampUnit((205-t)/65);
            double mf=pick(m,0.4,"steam","1.4","boil","1.15","simmer","1.1","fry","1.0","sear","0.9","grill","0.85","bake","0.8","reduce","1.0","stir","0.9","rest","0");
            double wet=clampUnit(s.liquidM/(s.meatM*0.5+1));
            double acidBoost=1+0.9*clampUnit(s.acidM/(0.008*max(1,s.liquidM)));
            double aromBoost=1+0.6*clampUnit(s.aromM/(0.05*s.meatM+1));
            double drive=Forge24.rate(dt*0.0018*tf*mf*(0.65+0.35*wet)*acidBoost*aromBoost*(0.75+0.25*st));
            double dE=(s.meatM-s.odorE)*drive;
            if(dE>0){
                s.odorE=min(s.meatM,s.odorE+dE);
                double dp=dE/s.meatM;
                each(b->b.aroma=clampUnit(b.aroma+dp*0.2));
            }
        }
        // Aromatic oil transfer.
        if(s.oilM>0&&(s.aromM>0||s.onionE>0)){
            double tf=clampUnit((t-35)/30)*clampUnit((200-t)/45);
            double mf=pick(m,0.4,"simmer","1.15","fry","1.1","bake","1.0","reduce","1.0","boil","0.85","sear","0.7","grill","0.7","steam","0.4","stir","0.8","rest","0");
            double load=clampUnit(s.aromM/(0.25*s.oilM+s.aromM+1));
            if(s.onionE>0)load=max(load,0.35*clampUnit(s.onionE/max(1,s.onionM)));
            double drive=Forge24.rate(dt*0.006*tf*mf*load*(0.6+0.5*st));
            double dE=(s.oilM-s.aromE)*drive;
            if(dE>0){
                s.aromE=min(s.oilM,s.aromE+dE);
                double dp=dE/max(1,s.oilM);
                each(b->b.aroma=clampUnit(b.aroma+dp*0.3));
            }
        }
        // Concentration follows the same vapor sink as the inventory.
        if(evaporated>0){
            double delta=(1-s.reduction)*clampUnit(evaporated/max(1,s.waterM));
            s.reduction+=delta;
            s.waterM=max(0,s.waterM-evaporated);
            s.liquidM=max(s.acidM,s.liquidM-evaporated);
            s.totalM=max(0,s.totalM-evaporated);
            each(b->b.viscosity=clampUnit(b.viscosity+delta*.35));
        }
        // Acid changes: mild thermal degradation, acid tenderising.
        if(s.acidM>0){
            double heat=max(0,t-75);
            double mf=pick(m,0.5,"fry","1.5","sear","1.4","grill","1.3","reduce","1.2","simmer","1.0","boil","0.8","bake","0.8","steam","0.4","rest","0.2");
            s.acidM*=exp(-dt*heat*0.000015*mf);
            if(s.meatM>0){
                double dp=Forge24.rate(dt*0.0004*clampUnit((t-45)/40)*acid);
                if(dp>0)each(b->{b.shell.soft=clampUnit(b.shell.soft+dp*0.1);b.core.soft=clampUnit(b.core.soft+dp*0.1);});
            }
        }
        // Bake / fry crust and gas expansion.
        if(m.equals("bake")||m.equals("fry")||m.equals("sear")||m.equals("grill")){
            double tf=clampUnit((t-110)/70),dry=clampUnit(1.2-moisture);
            double mf=pick(m,0.5,"bake","1.2","fry","1.2","sear","1.1","grill","1.1");
            double crust=Forge24.rate(dt*0.0015*tf*dry*mf);
            if(crust>0)each(b->b.crust=clampUnit(b.crust+(1-b.crust)*crust*0.15));
        }
        if((m.equals("bake")||m.equals("steam"))&&s.gasM>0){
            double tf=clampUnit((t-60)/60);
            double add=(s.gasM*0.5-s.gasE)*Forge24.rate(dt*0.0012*tf)*shapeGasFactor(s);
            if(add>0)s.gasE=max(0,s.gasE+add);
        }
        Forge24.Body sauce=mainBody();
        if(sauce!=null && sauce.mass()>.35*activeMass() && sauce.q(Forge24.F)>.05*sauce.mass() && sauce.q(Forge24.W)>.15*sauce.mass()){
            double free=1-sauce.liquid.drops/sauce.q(Forge24.F);
            s.separation=clampUnit(free*Forge24.rate(dt/60)*(1-st));
        }
        if(acid>0){
            double gel=acid*0.02*clampUnit((t-50)/30);
            each(b->{if(b.shell.q[Forge24.P]>0)b.shell.acidGel=clampUnit(b.shell.acidGel+gel);});
        }
    }

    void knead(double work,double rest){
        flush();
        State s=state(current());
        Forge24.Body b=doughBody();
        if(s.flourM<=0&&b!=null&&b.q(Forge24.S)>0)s.flourM=b.mass();
        if(s.flourM<=0)return;
        double h=clamp(100*s.waterM/max(1,s.flourM)-14,32,70);
        double hyd=clampUnit((h-25)/20)*clampUnit((85-h)/20);
        double totalWork=max(0,work);
        if(b!=null)totalWork=max(totalWork,b.work);
        double u=totalWork/30;
        double target=clampUnit((.23+.77*u*exp(1-u))*hyd);
        if(b!=null&&b.net>0)target=max(target,clampUnit(b.net));
        double develop=Forge24.rate(max(0,work)*0.015+(rest>0?0.2:0));
        s.netE+=(target*s.flourM-s.netE)*develop;
        if(rest>0)s.netE*=(1-0.02*Forge24.rate(rest/3600.0));
        double prog=clampUnit(s.netE/max(1,s.flourM));
        double kneaded=Forge24.rate(max(0,work)/30);
        each(x->{
            x.net=max(x.net,prog);
            x.shell.soft=clampUnit(x.shell.soft+0.04*kneaded*prog);
            x.core.soft=clampUnit(x.core.soft+0.04*kneaded*prog);
            x.air=clampUnit(x.air+0.01*kneaded);
            x.clumps=clampUnit(x.clumps*(1-0.35*kneaded));
        });
    }

    void mature(String method,double sec,double temp){
        flush();
        String m=low(method);
        double dt=max(0,sec);
        if(!(dt>0)||!Double.isFinite(dt))return;
        State s=state(current());
        double acid=acidityOf(s);
        Forge24.Body b=doughBody();
        if(m.contains("ferment")||m.contains("proof")||m.contains("rise")){
            double tf=clampUnit((temp-10)/15)*clampUnit((45-temp)/10);
            if(s.fermM>0&&tf>0){
                double wet=clampUnit(s.waterM/(0.35*s.fermM+1));
                double yeast=1+1.5*clampUnit(s.yeastM/(0.02*s.fermM+1));
                double saltInhibit=1;
                if(b!=null){
                    double saltFrac=b.q(Forge24.N)/(double)max(1,b.mass());
                    saltInhibit=clampUnit(1.15-6*saltFrac);
                }
                double drive=Forge24.rate(dt*0.00035*tf*wet*(0.55+0.75*yeast)*saltInhibit*(1-0.35*acid)*shapeGasFactor(s));
                double dE=(s.fermM-s.fermE)*drive;
                if(dE>0){
                    s.fermE=min(s.fermM,s.fermE+dE);
                    double dp=dE/s.fermM;
                    double acidAdd=dE*0.0025;
                    s.acidM+=acidAdd;
                    double gasAdd=dE*0.85;
                    double cap=max(s.gasM,s.flourM)*6;
                    if(s.gasE+gasAdd>cap)gasAdd=max(0,cap-s.gasE);
                    s.gasE+=gasAdd;
                    double ml=gasAdd/1000;
                    if(b!=null){
                        if(ml>0)b.gas(ml);
                        b.air=clampUnit(b.air+dp*0.2);
                        b.shell.soft=clampUnit(b.shell.soft+dp*0.15);
                        b.core.soft=clampUnit(b.core.soft+dp*0.15);
                        b.aroma=clampUnit(b.aroma+dp*0.15);
                        b.shell.tr[3]+=acidAdd;
                        b.core.tr[3]+=acidAdd;
                        if(b.shell.q[Forge24.P]>0)b.shell.acidGel=clampUnit(b.shell.acidGel+dp*0.15);
                    }
                }
            }
        }else if(m.contains("age")||m.contains("cure")||m.contains("dry")){
            double tf=clampUnit(temp/18)*clampUnit((68-temp)/28);
            if(s.ageM>0&&tf>0){
                double drive=Forge24.rate(dt*0.00008*tf*(1+0.4*acid));
                double dE=(s.ageM-s.ageE)*drive;
                if(dE>0){
                    s.ageE=min(s.ageM,s.ageE+dE);
                    double dp=dE/s.ageM;
                    each(x->{
                        x.shell.soft=clampUnit(x.shell.soft+dp*0.25);
                        x.core.soft=clampUnit(x.core.soft+dp*0.25);
                        x.aroma=clampUnit(x.aroma+dp*0.2);
                        x.shell.brown=clampUnit(x.shell.brown+dp*0.05);
                    });
                }
            }
        }
    }

    void shape(String form){
        flush();
        String f=low(form);
        Forge24.require(f.equals("loaf")||f.equals("pizza")||f.equals("noodle"));
        State s=state(current());
        s.shape=f;
        double g=switch(f){case "loaf"->1.0;case "pizza"->0.6;case "noodle"->0.2;default->1.0;};
        s.gasE*=g;
        each(b->{
            switch(f){
                case "loaf"->{b.net=clampUnit(b.net+0.02);b.air=clampUnit(b.air+0.04);}
                case "pizza"->{b.net=clampUnit(b.net+0.03);b.air=clampUnit(b.air*0.8);b.crust=clampUnit(b.crust+0.03);}
                case "noodle"->{b.net=clampUnit(b.net+0.08);b.air=clampUnit(b.air*0.5);b.shell.soft=clampUnit(b.shell.soft+0.05);b.core.soft=clampUnit(b.core.soft+0.05);}
                default->{}
            }
        });
    }

    void move(String source,String selector){
        flush();
        if(source==null||selector==null)return;
        String cur=current();
        if(source.equals(cur)){
            pending=new Pending(source,selector);
            return;
        }
        doMove(source,selector,cur);
    }
    /** Optional direct take hook; Main may instead call move(current,selector) before take. */
    void take(String board,String selector){
        flush();
        if(board==null||selector==null)return;
        String src=current();
        if(!src.equals(board))doMove(src,selector,board);
    }
    void doMove(String source,String selector,String dst){
        if(source==null||dst==null||source.equals(dst))return;
        State a=state(source),b=state(dst);
        String sel=selector==null?"all":selector;
        double fOnion=0,fMeat=0,fOil=0,fAromSolid=0,fWater=0,fAcid=0,fFerm=0,fAge=0,fFlour=0,fGas=0;
        double dMass=0;
        boolean moveShape=false;
        if(sel.equals("all")){
            fOnion=fMeat=fOil=fAromSolid=fWater=fAcid=fFerm=fAge=fFlour=fGas=1;
            dMass=a.totalM;moveShape=true;
        }else if(sel.equals("solids")){
            fOnion=fMeat=fAromSolid=fFerm=fAge=fFlour=fGas=1;
            dMass=max(0,a.totalM-(a.waterM+a.oilM+a.acidM));moveShape=true;
        }else if(sel.equals("liquid")){
            fOil=fWater=fAcid=1;
            dMass=min(a.totalM,a.waterM+a.oilM+a.acidM);
        }else{
            Forge24.Body pb=e.station!=null?e.station.find(source,sel):null;
            if(pb==null||pb.mass()<=0){
                fOnion=fMeat=fAromSolid=fFerm=fAge=fFlour=fGas=1;
                dMass=max(0,a.totalM-(a.waterM+a.oilM+a.acidM));moveShape=true;
            }else{
                double solidCarrier=max(1,a.totalM-(a.waterM+a.oilM+a.acidM));
                double fs=clampUnit(pb.mass()/solidCarrier);
                fOnion=fMeat=fAromSolid=fFerm=fAge=fFlour=fGas=fs;
                fWater=clampUnit(pb.q(Forge24.W)/max(1,a.waterM));
                fOil=clampUnit(pb.q(Forge24.F)/max(1,a.oilM));
                fAcid=clampUnit(pb.q(Forge24.R)/max(1,a.acidM));
                dMass=min(a.totalM,(double)pb.mass());
                moveShape=fs>0.25;
            }
        }
        double oldALiquid=max(0,a.waterM+a.oilM+a.acidM);
        double oldBLiquid=max(0,b.waterM+b.oilM+b.acidM);
        double movedLiquid=min(oldALiquid,a.waterM*fWater+a.oilM*fOil+a.acidM*fAcid);
        double oldATotal=a.totalM,oldBTotal=b.totalM;
        double oldASep=a.separation,oldBSep=b.separation;
        double oldARed=a.reduction,oldBRed=b.reduction;

        double x;
        x=a.onionM*fOnion;a.onionM-=x;b.onionM+=x;
        x=a.onionE*fOnion;a.onionE-=x;b.onionE+=x;
        x=a.meatM*fMeat;a.meatM-=x;b.meatM+=x;
        x=a.odorE*fMeat;a.odorE-=x;b.odorE+=x;
        x=a.oilM*fOil;a.oilM-=x;b.oilM+=x;
        x=a.aromM*fAromSolid;a.aromM-=x;b.aromM+=x;
        x=a.aromE*fOil;a.aromE-=x;b.aromE+=x;
        x=a.waterM*fWater;a.waterM-=x;b.waterM+=x;
        x=a.acidM*fAcid;a.acidM-=x;b.acidM+=x;
        x=a.liquidM*clampUnit(movedLiquid/max(1,oldALiquid));a.liquidM-=x;b.liquidM+=x;
        x=a.fermM*fFerm;a.fermM-=x;b.fermM+=x;
        x=a.fermE*fFerm;a.fermE-=x;b.fermE+=x;
        x=a.yeastM*fFerm;a.yeastM-=x;b.yeastM+=x;
        x=a.ageM*fAge;a.ageM-=x;b.ageM+=x;
        x=a.ageE*fAge;a.ageE-=x;b.ageE+=x;
        x=a.flourM*fFlour;a.flourM-=x;b.flourM+=x;
        x=a.netE*fFlour;a.netE-=x;b.netE+=x;
        x=a.gasM*fGas;a.gasM-=x;b.gasM+=x;
        x=a.gasE*fGas;a.gasE-=x;b.gasE+=x;
        x=a.totalM*clampUnit(dMass/max(1,oldATotal));a.totalM-=x;b.totalM+=x;
        if(oldBTotal+dMass>0)b.separation=(oldBSep*oldBTotal+oldASep*dMass)/(oldBTotal+dMass);
        if(oldBLiquid+movedLiquid>0)b.reduction=(oldBRed*oldBLiquid+oldARed*movedLiquid)/(oldBLiquid+movedLiquid);
        if(oldATotal-dMass<=1e-6){a.reduction=0;a.separation=0;}
        if(moveShape&&!a.shape.isEmpty()){
            if(b.shape.isEmpty())b.shape=a.shape;
            if(fFlour>=0.999||fOnion>=0.999||sel.equals("all"))a.shape="";
        }
        cleanup(a);
        cleanup(b);
    }
    static void cleanup(State s){
        s.onionM=max(0,s.onionM);s.onionE=min(max(0,s.onionE),s.onionM);
        s.meatM=max(0,s.meatM);s.odorE=min(max(0,s.odorE),s.meatM);
        s.oilM=max(0,s.oilM);s.aromM=max(0,s.aromM);s.aromE=min(max(0,s.aromE),s.oilM);
        s.waterM=max(0,s.waterM);s.liquidM=max(0,s.liquidM);s.acidM=max(0,s.acidM);
        s.fermM=max(0,s.fermM);s.fermE=min(max(0,s.fermE),s.fermM);s.yeastM=max(0,s.yeastM);
        s.ageM=max(0,s.ageM);s.ageE=min(max(0,s.ageE),s.ageM);
        s.flourM=max(0,s.flourM);s.netE=min(max(0,s.netE),s.flourM);
        s.gasM=max(0,s.gasM);s.gasE=max(0,s.gasE);s.totalM=max(0,s.totalM);
        s.reduction=clampUnit(s.reduction);s.separation=clampUnit(s.separation);
    }

    void drain(String kind,double fraction){
        flush();
        String k=low(kind);
        double f=clampUnit(fraction);
        if(f<=0)return;
        State s=state(current());
        if(k.equals("water")){
            double lostW=s.waterM*f,lostA=s.acidM*f;
            s.waterM=max(0,s.waterM-lostW);
            s.acidM=max(0,s.acidM-lostA);
            s.liquidM=max(0,s.liquidM-lostW-lostA);
            s.fermM*=(1-0.35*f);s.fermE*=(1-0.35*f);
            s.gasM*=(1-0.35*f);s.gasE*=(1-0.35*f);
            s.totalM=max(0,s.totalM-lostW-lostA);
            s.reduction=clampUnit(s.reduction*(1-0.25*f));
        }else if(k.equals("oil")){
            double lostO=s.oilM*f,lostA=s.aromE*f;
            s.oilM=max(0,s.oilM-lostO);
            s.aromE=max(0,s.aromE-lostA);
            s.totalM=max(0,s.totalM-lostO);
            s.separation*=1-f;
        }
        cleanup(s);
    }

    static String fmt(double x){
        if(!Double.isFinite(x))x=0;
        double r=round(x*1e6)/1e6;
        if(r==0)r=0; // avoid -0
        return Double.toString(r);
    }
    void report(){
        flush();
        State s=state(current());
        cleanup(s);
        double onion=ratio(s.onionE,s.onionM);
        double odor=ratio(s.odorE,s.meatM);
        double aromatic=ratio(s.aromE,s.oilM);
        double reduction=clampUnit(s.reduction);
        double acidity=acidityOf(s);
        double fermentation=ratio(s.fermE,s.fermM);
        double aging=ratio(s.ageE,s.ageM);
        double network=ratio(s.netE,s.flourM);
        for(Forge24.Body b:e.all.values()){
            if(b!=null&&b.mass()>0&&(s.flourM>0||b.q(Forge24.S)>0))network=max(network,clampUnit(b.net));
        }
        double gasCarrier=s.gasM>0?s.gasM:s.flourM;
        double expansion=gasCarrier>0?1+max(0,s.gasE)/gasCarrier:1;
        if(!Double.isFinite(expansion))expansion=1;
        double separation=clampUnit(s.separation);
        System.out.println("#process435,"+s.shape+","+fmt(onion)+","+fmt(odor)+","+fmt(aromatic)+","+fmt(reduction)+","+fmt(acidity)+","+fmt(fermentation)+","+fmt(aging)+","+fmt(network)+","+fmt(expansion)+","+fmt(separation));
    }
}
