import java.util.*;
import static java.lang.Math.*;

/** Preparation craft: coating order/adhesion/shedding, oil uptake, fibre direction and
 * salt-rub osmotic dehydration. All material transfers use Forge24.move so the engine
 * mass ledger remains exact. State is owned by Body identity across station moves. */
class Craft43 {
    final Forge24.Engine e;
    final IdentityHashMap<Forge24.Body,State> states=new IdentityHashMap<>();
    int tempSeq;

    static final class State {
        String fiber="none";
        final List<Character> layers=new ArrayList<>();
        double adhesion;
        long shedMg,oilMg,exudedMg;
        final long[] coatQ=new long[Forge24.K];
        double oilCarry,shedCarry;
        double saltRubMg;
    }

    Craft43(Forge24.Engine e){
        this.e=Objects.requireNonNull(e);
    }

    State state(Forge24.Body b){
        return states.computeIfAbsent(b,k->new State());
    }

    static String layerType(String key,String role){
        String k=key==null?"":key;
        String r=role==null?"":role;
        if(k.equals("crumb")||k.equals("jp01079")||r.equals("crumb"))return "crumb";
        if(k.equals("flour")||k.equals("jp01015")||r.equals("flour")||r.equals("wheat"))return "flour";
        if(k.equals("egg")||r.equals("egg"))return "egg";
        return "";
    }

    void add(Forge24.Body b,String key,String family,String role){
        if(b!=null&&b.mass()>0)state(b);
    }

    void addLayer(State s,String type){
        char c=type.equals("flour")?'F':type.equals("egg")?'E':type.equals("crumb")?'C':'O';
        s.layers.add(c);
        boolean hasF=s.layers.contains('F'),hasE=s.layers.contains('E'),hasC=s.layers.contains('C');
        int iF=s.layers.indexOf('F'),iE=s.layers.indexOf('E'),iC=s.layers.indexOf('C');
        double a=.12;
        if(hasF)a+=.18;
        if(hasE)a+=.22;
        if(hasC)a+=.18;
        if(hasF&&hasE&&iF<iE)a+=.08;
        if(hasE&&hasC&&iE<iC)a+=.08;
        if(hasF&&hasC&&iF<iC)a+=.04;
        if(hasF&&hasE&&iF>iE)a-=.20;
        if(hasE&&hasC&&iE>iC)a-=.20;
        if(hasF&&hasC&&iF>iC)a-=.10;
        s.adhesion=min(.82,Forge24.clamp01(a));
    }

    Forge24.Body findSolid(String token){
        Forge24.Body b=e.all.get(token);
        Forge24.require(b!=null&&b.mass()>0&&b.mm>0);
        return b;
    }

    String tempId(){
        String id;
        do{id="_craft43_"+(++tempSeq);}while(e.all.containsKey(id));
        return id;
    }

    static long moveFrom(Forge24.Body b,Forge24.Cell dst,int k,long want){
        if(want<=0)return 0;
        long moved=Forge24.move(b.shell,dst,k,min(want,b.shell.q[k]));
        want-=moved;
        if(want>0)moved+=Forge24.move(b.core,dst,k,min(want,b.core.q[k]));
        return moved;
    }

    static long mobileWater(Forge24.Cell c){
        return max(0,c.q[Forge24.W]-(long)ceil(c.bound())-(long)ceil(c.ice));
    }

    static long mobileWater(Forge24.Body b){
        return mobileWater(b.shell)+mobileWater(b.core);
    }

    static long moveMobileWater(Forge24.Body b,Forge24.Cell dst,long want){
        long moved=0;
        for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core}){
            if(want<=0)break;
            long take=min(want,mobileWater(c));
            if(take<=0||c.q[Forge24.W]<=0)continue;
            double ice=c.ice*(take/(double)c.q[Forge24.W]);
            long m=Forge24.move(c,dst,Forge24.W,take);
            if(ice>0){c.ice+=ice;dst.ice-=ice;}
            moved+=m;want-=m;
        }
        return moved;
    }

    static long coatTotal(State s){
        long n=0;for(long x:s.coatQ)n+=x;return n;
    }

    static long coatSolids(State s){
        long n=0;for(int k=0;k<Forge24.K;k++)if(k!=Forge24.W)n+=s.coatQ[k];return n;
    }

    void fiber(String token,String direction){
        Forge24.require("along".equals(direction)||"across".equals(direction));
        Forge24.Body b=findSolid(token);
        State s=state(b);
        s.fiber=direction;
        if(direction.equals("across")){
            b.shell.soft=Forge24.clamp01(b.shell.soft+.12);
            b.core.soft=Forge24.clamp01(b.core.soft+.12);
        }else{
            b.shell.soft=Forge24.clamp01(b.shell.soft*.88);
            b.core.soft=Forge24.clamp01(b.core.soft*.88);
        }
    }

    /** Salt rub: add real salt through a temporary Body, move it into the solid, then
     *  let osmosis draw mobile water into main. Does not advance e.clock. */
    void rub(String token,double saltGrams,double seconds){
        Forge24.require(Double.isFinite(saltGrams)&&saltGrams>=.01&&saltGrams<=100000);
        Forge24.require(Double.isFinite(seconds)&&seconds>=0&&seconds<=604800);
        Forge24.Body b=findSolid(token);
        State s=state(b);
        String id=tempId();
        e.add(id,"salt",saltGrams,0,max(0,min(300,b.shell.t)));
        Forge24.Body tmp=e.all.get(id);
        long saltMoved=Forge24.move(tmp.shell,b.shell,Forge24.N,tmp.shell.q[Forge24.N]);
        e.all.remove(id);
        s.saltRubMg+=saltMoved;
        if(saltMoved<=0||seconds<=0)return;
        long mobile=mobileWater(b);
        if(mobile<=0)return;
        double drive=Forge24.clamp01(s.saltRubMg/(.04*max(1.0,b.mass())));
        double frac=.22*drive*(1-exp(-seconds/600.0))*(.8+.4*Forge24.clamp01((b.shell.t-20)/60));
        long want=(long)round(frac*mobile);
        if(want<=0&&frac>0)want=1;
        long moved=moveMobileWater(b,e.body("main").shell,min(want,mobile));
        if(moved>0)s.exudedMg+=moved;
    }

    /** Apply a coating layer through a temporary Body in e.all, then move it onto the solid. */
    void coat(String token,String key,double grams,String role){
        Forge24.require(key!=null&&Forge24.library.containsKey(key));
        Forge24.require(Double.isFinite(grams)&&grams>=.01&&grams<=100000);
        Forge24.Body b=findSolid(token);
        State s=state(b);
        String id=tempId();
        e.add(id,key,grams,0,max(0,min(300,b.shell.t)));
        transfer(e.all.remove(id),b,s);
        addLayer(s,layerType(key,role));
    }

    void transfer(Forge24.Body tmp,Forge24.Body b,State s){
        Forge24.require(tmp.mass()>0);
        for(int k=0;k<Forge24.K;k++)s.coatQ[k]+=moveFrom(tmp,b.shell,k,tmp.q(k));
        b.aroma+=tmp.aroma;
        for(int j=0;j<b.notes.length;j++)b.notes[j]+=tmp.notes[j];
    }

    void coatFrom(String vessel,String target,String source){
        var src=e.station.parked.get(vessel);
        Forge24.require(src!=null&&src.containsKey(source));
        Forge24.Body from=src.get(source), b=findSolid(target);
        boolean batter=from.product.equals("batter");
        Forge24.require(batter||from.product.equals("crumb"));
        long mg=from.mass();
        State s=state(b);
        e.process.move(vessel,source);
        transfer(src.remove(source),b,s);
        if(batter){
            addLayer(s,"flour");
            addLayer(s,"egg");
            e.structure.batter(b,mg);
        }else addLayer(s,"crumb");
    }

    /** After Body.step/transport.step for each solid. bath is main, never null. */
    void step(Forge24.Body b,Forge24.Body bath,double stir,double dt){
        if(b==null||b.mass()==0||b.mm<=0||bath==null||!(dt>0)||!Double.isFinite(dt))return;
        State s=state(b);
        double sEff=Forge24.clamp01(stir);
        if(!s.fiber.equals("none")){
            double heat=Forge24.clamp01((max(b.shell.t,b.core.t)-25)/75);
            double f=Forge24.rate(dt*(.0008+.0022*heat));
            if(s.fiber.equals("across")){
                b.shell.soft+=(min(1.0,b.shell.soft+.20)-b.shell.soft)*f;
                b.core.soft+=(min(1.0,b.core.soft+.20)-b.core.soft)*f;
            }else{
                b.shell.soft+=(max(0.0,b.shell.soft-.05)-b.shell.soft)*f;
                b.core.soft+=(max(0.0,b.core.soft-.05)-b.core.soft)*f;
            }
        }
        if(bath.mass()>0&&bath.q(Forge24.F)>0)absorbOil(b,bath,s,sEff,dt);
        if(!s.layers.isEmpty()&&coatSolids(s)>0)shed(b,bath,s,sEff,dt);
    }

    void absorbOil(Forge24.Body b,Forge24.Body main,State s,double stir,double dt){
        double oilRatio=Forge24.clamp01(main.q(Forge24.F)/(double)max(1,main.mass()));
        double heat=Forge24.clamp01((max(b.shell.t,main.shell.t)-65)/100);
        if(oilRatio<=0||heat<=0)return;
        long coat=coatTotal(s);
        boolean crumb=s.layers.contains('C');
        boolean flourEgg=s.layers.contains('F')||s.layers.contains('E');
        double absorbency=coat>0?(crumb?1.0:flourEgg?.5:.25):.25;
        double capacity=coat>0?coat*(crumb?.55:flourEgg?.22:.08):b.mass()*.015;
        double remaining=capacity-s.oilMg;
        if(remaining<=1){s.oilCarry=0;return;}
        double k=.0022*absorbency*heat*oilRatio*(.35+.65*stir)*(.7+.3*Forge24.clamp01(s.adhesion));
        s.oilCarry+=remaining*Forge24.rate(dt*k);
        long want=(long)s.oilCarry;
        if(want<=0)return;
        s.oilCarry-=want;
        want=min(want,min((long)ceil(remaining),main.shell.q[Forge24.F]));
        if(want<=0)return;
        long moved=Forge24.move(main.shell,b.shell,Forge24.F,want);
        if(moved>0)s.oilMg+=moved;
    }

    void shed(Forge24.Body b,Forge24.Body main,State s,double stir,double dt){
        long solids=coatSolids(s);
        if(solids<=0)return;
        double heat=Forge24.clamp01((max(b.shell.t,main.shell.t)-40)/100);
        double loose=1-Forge24.clamp01(s.adhesion);
        double k=.0012*loose*loose*(.25+.75*stir)*(.5+.5*heat);
        s.shedCarry+=solids*Forge24.rate(dt*k);
        long want=(long)s.shedCarry;
        if(want<=0)return;
        s.shedCarry-=want;
        want=min(want,solids);
        long moved=0;
        int[] order={Forge24.S,Forge24.P,Forge24.R,Forge24.U,Forge24.N,Forge24.F};
        for(int kk:order){
            if(want<=0)break;
            long avail=min(s.coatQ[kk],b.q(kk));
            if(avail<=0){s.coatQ[kk]=0;continue;}
            long take=min(want,avail);
            long m=moveFrom(b,main.shell,kk,take);
            s.coatQ[kk]-=m;moved+=m;want-=m;
        }
        if(moved>0)s.shedMg+=moved;
    }

    static String fmt(double x){
        if(!Double.isFinite(x))x=0;
        double r=round(x*1e6)/1e6;
        if(r==0)r=0;
        return Double.toString(r);
    }

    void report(String token,Forge24.Body b){
        State s=b==null?null:states.get(b);
        String fiber=s==null?"none":s.fiber;
        double adhesion=s==null?0:s.adhesion;
        long shed=s==null?0:s.shedMg;
        long oil=s==null?0:s.oilMg;
        long exuded=s==null?0:s.exudedMg;
        double area=0;
        if(b!=null&&b.mm>0){
            double factor=1;
            if(s!=null)factor=s.fiber.equals("across")?1.16:s.fiber.equals("along")?.86:1;
            area=b.mass()/(double)b.mm*2*factor;
        }
        System.out.println("#craft43,"+(token==null?"main":token)+","+fiber+","+fmt(adhesion)+","+shed+","+oil+","+exuded+","+fmt(area));
    }
}
