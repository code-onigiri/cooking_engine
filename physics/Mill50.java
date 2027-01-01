import java.util.*;
import static java.lang.Math.*;

/** Physical food processing: comminution, dairy separation, expression, drying,
 * crumbing and dough/slurry forming. Component transfers use Forge24.move/portion
 * so the mg ledger and Body identity survive station moves. */
class Mill50 {
    static double clamp01(double x){return Forge24.clamp01(x);}
    final Forge24.Engine e;

    Mill50(Forge24.Engine e){
        this.e=Objects.requireNonNull(e);
    }

    static long mobileWater(Forge24.Cell c){
        return max(0,c.q[Forge24.W]-(long)ceil(c.bound())-(long)ceil(c.ice));
    }
    static long mobileWater(Forge24.Body b){
        return mobileWater(b.shell)+mobileWater(b.core);
    }
    static long liquidWater(Forge24.Cell c){
        return max(0,c.q[Forge24.W]-(long)ceil(c.ice));
    }
    static long liquidWater(Forge24.Body b){
        return liquidWater(b.shell)+liquidWater(b.core);
    }

    static long moveLiquidFrom(Forge24.Cell c,Forge24.Cell dst,long want){
        if(want<=0)return 0;
        long take=min(want,liquidWater(c));
        if(take<=0)return 0;
        double ice=c.ice*(take/(double)c.q[Forge24.W]);
        long m=Forge24.move(c,dst,Forge24.W,take);
        if(ice>0){
            c.ice+=ice;dst.ice-=ice;
            if(dst.ice<0)dst.ice=0;
        }
        return m;
    }
    static long moveLiquidWater(Forge24.Body src,Forge24.Cell dst,long want){
        long moved=0;
        for(Forge24.Cell c:new Forge24.Cell[]{src.shell,src.core}){
            if(want<=0)break;
            long m=moveLiquidFrom(c,dst,want);
            moved+=m;want-=m;
        }
        return moved;
    }
    static long moveMobileWater(Forge24.Body src,Forge24.Cell dst,long want){
        long moved=0;
        for(Forge24.Cell c:new Forge24.Cell[]{src.shell,src.core}){
            if(want<=0)break;
            long take=min(want,mobileWater(c));
            if(take<=0)continue;
            double ice=c.ice*(take/(double)c.q[Forge24.W]);
            long m=Forge24.move(c,dst,Forge24.W,take);
            if(ice>0){
                c.ice+=ice;dst.ice-=ice;
                if(dst.ice<0)dst.ice=0;
            }
            moved+=m;want-=m;
        }
        return moved;
    }
    static long moveFrom(Forge24.Body src,Forge24.Cell dst,int k,long want){
        if(want<=0)return 0;
        long m=Forge24.move(src.shell,dst,k,min(want,src.shell.q[k]));
        want-=m;
        if(want>0)m+=Forge24.move(src.core,dst,k,min(want,src.core.q[k]));
        return m;
    }

    static double timeFactor(double seconds,double tau){
        return seconds>0?Forge24.rate(seconds/max(.001,tau)):1;
    }
    static double temp(Forge24.Body b){
        double m=b.mass();
        if(m<=0)return b.shell.t;
        return (b.shell.t*b.shell.mass()+b.core.t*b.core.mass())/m;
    }
    static double soft(Forge24.Body b){
        double m=b.mass();
        return m<=0?0:(b.shell.soft*b.shell.mass()+b.core.soft*b.core.mass())/m;
    }
    static double set(Forge24.Body b){
        double p=b.q(Forge24.P);
        return p<=0?0:(b.shell.acidGel*b.shell.q[Forge24.P]+b.core.acidGel*b.core.q[Forge24.P])/p;
    }
    static double gel(Forge24.Body b){
        double s=b.q(Forge24.S);
        return s<=0?0:(b.shell.gel*b.shell.q[Forge24.S]+b.core.gel*b.core.q[Forge24.S])/s;
    }
    static double den(Forge24.Body b){
        double p=b.q(Forge24.P);
        return p<=0?0:(b.shell.den*b.shell.q[Forge24.P]+b.core.den*b.core.q[Forge24.P])/p;
    }

    static void blend(Forge24.Body b,double f){
        f=Forge24.clamp01(f);
        if(f<=0||b.mass()==0)return;
        Forge24.Cell tmp=new Forge24.Cell();
        Forge24.portion(b.shell,tmp,f);
        Forge24.portion(b.core,b.shell,f);
        for(int k=0;k<Forge24.K;k++)Forge24.move(tmp,b.core,k,tmp.q[k]);
    }

    static void carrySurface(Forge24.Body a,Forge24.Body b){
        double m=a.mass();
        if(m<=0)return;
        double s=(a.shell.soft*a.shell.mass()+a.core.soft*a.core.mass())/m;
        double br=(a.shell.brown*a.shell.mass()+a.core.brown*a.core.mass())/m;
        double bu=(a.shell.burn*a.shell.mass()+a.core.burn*a.core.mass())/m;
        b.shell.soft=b.core.soft=Forge24.clamp01(s);
        b.shell.brown=b.core.brown=Forge24.clamp01(br);
        b.shell.burn=b.core.burn=Forge24.clamp01(bu);
    }

    static void carry(Forge24.Body a,Forge24.Body b,double f){
        f=Forge24.clamp01(f);
        if(f<=0)return;
        double keep=1-f;
        b.prepared|=a.prepared;
        b.crust=a.crust;b.crustWater=a.crustWater;b.crustAw=a.crustAw;
        b.damage22=a.damage22;
        b.previousLoss+=a.previousLoss*f;a.previousLoss*=keep;
        b.damage=a.damage;b.prepDamage=a.prepDamage;
        b.coat=a.coat;b.clumps=a.clumps;b.retro=a.retro;
        b.patch=a.patch;b.toast=a.toast;b.charred=a.charred;
        b.net=a.net;b.lock=a.lock;b.tension=a.tension;b.viscosity=a.viscosity;
        b.whipped=a.whipped;b.inversion=a.inversion;
        b.work+=a.work*f;a.work*=keep;
        b.emul+=a.emul*f;a.emul*=keep;
        b.aroma+=a.aroma*f;a.aroma*=keep;
        b.air+=a.air*f;a.air*=keep;
        if(a.notes411!=null){
            if(b.notes411==null)b.notes411=new Matter411.Stock();
            for(int j=3;j<7;j++)
                if(a.notes411.total(7+j)>0)a.notes411.marker(b.notes411,7+j,f);
        }
        for(int j=0;j<a.notes.length;j++){
            b.notes[j]+=a.notes[j]*f;a.notes[j]*=keep;
        }
        b.released+=a.released*f;a.released*=keep;
        b.evaporated+=a.evaporated*f;a.evaporated*=keep;
        b.coverWater+=a.coverWater*f;a.coverWater*=keep;
        b.film+=a.film*f;a.film*=keep;
        b.absorbed+=a.absorbed*f;a.absorbed*=keep;
        b.bubbles.small+=a.bubbles.small*f;a.bubbles.small*=keep;
        b.bubbles.medium+=a.bubbles.medium*f;a.bubbles.medium*=keep;
        b.bubbles.large+=a.bubbles.large*f;a.bubbles.large*=keep;
        b.bubbles.pores+=a.bubbles.pores*f;a.bubbles.pores*=keep;
        b.bubbles.fixed+=a.bubbles.fixed*f;a.bubbles.fixed*=keep;
        b.bubbles.escaped+=a.bubbles.escaped*f;a.bubbles.escaped*=keep;
        b.liquid.drops+=a.liquid.drops*f;a.liquid.drops*=keep;
        b.liquid.cream+=a.liquid.cream*f;a.liquid.cream*=keep;
        long prep=round(a.prepWaterBath*f);
        b.prepWaterBath+=prep;a.prepWaterBath-=prep;
        long aw=round(a.aspicWater*f);
        b.aspicWater+=aw;a.aspicWater-=aw;
        long ap=round(a.aspicProtein*f);
        b.aspicProtein+=ap;a.aspicProtein-=ap;
    }

    Forge24.Body main(){
        Forge24.Body b=e.all.get("main");
        if(b==null){
            b=new Forge24.Body(0);
            e.all.put("main",b);
        }
        Forge24.require(b.mm==0);
        return b;
    }
    Forge24.Body requireMain(){
        Forge24.Body b=main();
        Forge24.require(b.mass()>0);
        return b;
    }
    Forge24.Body solid(String token){
        Forge24.Body b=e.all.get(token);
        Forge24.require(b!=null&&b.mm>0&&b.mass()>0);
        return b;
    }
    static void checkNew(String token){
        Forge24.require(token!=null&&token.matches("[a-zA-Z0-9_]+"));
    }
    Forge24.Body create(String token,double mm){
        Forge24.require(!e.all.containsKey(token));
        Forge24.Body b=e.create(token,mm);
        e.transport.tracks.put(b,new Transport436.Track());
        return b;
    }

    /** One physical process. Only dry advances the shared clock/device; the others are
     *  instantaneous mechanical or separation steps (seconds optionally limits extent). */
    void process(String kind,String token,double seconds,double dt){
        Forge24.require(kind!=null&&Double.isFinite(seconds)&&seconds>=0);
        Forge24.Body input=switch(kind){
            case "grind","press","strain","dry","crumb"->solid(token);
            default->requireMain();
        };
        var p=e.structure.part(input);
        switch(kind){
            case "grind"->Forge24.require(p.families.contains("meat")||p.families.contains("fish"));
            case "churn","curdle"->Forge24.require(input.product.isEmpty()&&
                (p.roles.contains("milk")||p.keys.contains("cream")));
            case "wrapper","batter"->Forge24.require((p.roles.contains("flour")||p.roles.contains("wheat"))
                &&p.keys.contains("water")&&(!kind.equals("wrapper")||input.net>0));
            case "press","strain"->Forge24.require(Set.of("fruit","vegetable","tuber","legume").contains(p.family));
            case "crumb"->Forge24.require(input.product.equals("bread")||p.keys.contains("loaf"));
        }
        switch(kind){
            case "grind"->grind(solid(token),seconds);
            case "churn"->churn(token,seconds);
            case "curdle"->curdle(token,seconds);
            case "press"->press(solid(token),seconds);
            case "strain"->strain(solid(token),seconds);
            case "dry"->dry(solid(token),seconds,dt);
            case "crumb"->{
                crumb(input,seconds);
                Process435.State state=e.process.state(e.station.name);
                if(state.shape.equals("loaf")&&e.all.values().stream().noneMatch(
                    b->b!=input&&(b.product.equals("bread")||b.product.equals("loaf"))))state.shape="";
            }
            case "wrapper"->wrapper(token,seconds);
            case "batter"->batter(token,seconds);
            default->throw new IllegalArgumentException("unknown process: "+kind);
        }
    }

    // Comminution: break cell structure, increase surface damage, mix shell/core.
    void grind(Forge24.Body b,double seconds){
        double g=timeFactor(seconds,25.0+b.mm);
        if(g<=0)return;
        b.prepDamage=1-(1-b.prepDamage)*(1-0.35*g);
        b.damage=1-(1-b.damage)*(1-0.20*g);
        b.clumps*=1-0.50*g;
        b.net*=1-0.45*g;
        b.shell.soft=Forge24.clamp01(b.shell.soft+0.12*g);
        b.core.soft=Forge24.clamp01(b.core.soft+0.12*g);
        blend(b,0.50*g);
        double target=b.mm<=4.0?b.mm:4.0;
        b.mm+=(target-b.mm)*g;
    }

    // Churning: coalesce milk fat into a plastic butter body; buttermilk/skim stays in main.
    void churn(String token,double seconds){
        checkNew(token);
        Forge24.Body src=requireMain();
        long total=src.mass(),fat=src.q(Forge24.F);
        Forge24.require(fat>0);
        double fatFrac=fat/(double)total,t=temp(src);
        double tempF=Forge24.clamp01((t+10)/20)*Forge24.clamp01((40-t)/18);
        double exposure=(1-0.20*Forge24.clamp01(den(src)))
            *(1-0.15*Forge24.clamp01(src.damage+src.prepDamage))
            *(1-0.10*Forge24.clamp01(set(src)));
        double tau=60*pow(0.40/max(0.02,fatFrac),0.35)/max(0.25,tempF);
        double tf=timeFactor(seconds,tau);
        double fatRec=Forge24.clamp01(0.88+0.07*Forge24.clamp01(fatFrac/0.35))*exposure*tf;
        long fatTake=round(fat*fatRec);
        if(fatTake<=0&&fatRec>0)fatTake=1;
        Forge24.require(fatTake>0&&fatTake<=fat);
        long waterWant=round(fatTake*(16.2/81.0));
        long waterTake=min(waterWant,mobileWater(src));
        long protTake=min(round(fatTake*(0.6/81.0)),src.q(Forge24.P));
        long otherTake=min(round(fatTake*(2.2/81.0)),src.q(Forge24.R));

        Forge24.Body butter=create(token,25);
        long moved=moveFrom(src,butter.shell,Forge24.F,fatTake);
        moved+=moveMobileWater(src,butter.shell,waterTake);
        moved+=moveFrom(src,butter.shell,Forge24.P,protTake);
        moved+=moveFrom(src,butter.shell,Forge24.R,otherTake);
        Forge24.require(moved>0);
        Forge24.portion(butter.shell,butter.core,0.7);
        for(Forge24.Cell c:new Forge24.Cell[]{butter.shell,butter.core}){
            c.cb=c.q[Forge24.F];
            c.iv=c.cb*0.55;
            c.v=c.cb*0.25;
            c.network=Forge24.clamp01(0.40+0.40*tempF);
        }
        carry(src,butter,moved/(double)total);
        carrySurface(src,butter);
        butter.shell.soft=butter.core.soft=Forge24.clamp01(0.12+0.20*Forge24.clamp01((t-5)/25));
    }

    // Curdling: casein/fat curd into a new cheese body; whey/skim stays in main.
    void curdle(String token,double seconds){
        checkNew(token);
        Forge24.Body src=requireMain();
        long total=src.mass(),prot=src.q(Forge24.P);
        Forge24.require(prot>0);
        double protFrac=prot/(double)total,t=temp(src);
        double tempF=0.35+0.65*Forge24.clamp01((t-5)/20)*Forge24.clamp01((75-t)/30);
        double d=Forge24.clamp01(src.damage+src.prepDamage);
        double tau=60*sqrt(0.06/max(0.01,protFrac))/max(0.3,tempF);
        double tf=timeFactor(seconds,tau);
        double protRec=Forge24.clamp01(0.78+0.10*Forge24.clamp01(den(src))+0.08*Forge24.clamp01(set(src)))
            *(0.85+0.15*tempF)*(1-0.08*d)*tf;
        double fatRec=Forge24.clamp01(0.90+0.04*Forge24.clamp01(den(src)))
            *(0.88+0.12*tempF)*(1-0.06*d)*tf;
        long pTake=round(prot*protRec);
        if(pTake<=0&&protRec>0)pTake=1;
        Forge24.require(pTake>0&&pTake<=prot);
        long fTake=min(round(src.q(Forge24.F)*fatRec),src.q(Forge24.F));
        long rTake=round(src.q(Forge24.R)*0.45*tf);
        long uTake=round(src.q(Forge24.U)*0.07*tf);
        long nTake=round(src.q(Forge24.N)*0.35*tf);
        long sTake=round(src.q(Forge24.S)*0.15*tf);
        long nonWater=pTake+fTake+rTake+uTake+nTake+sTake;
        Forge24.require(nonWater>0);
        long waterTake=min(round(nonWater*(0.52/0.48)),mobileWater(src));

        Forge24.Body curd=create(token,25);
        long moved=moveFrom(src,curd.shell,Forge24.P,pTake);
        moved+=moveFrom(src,curd.shell,Forge24.F,fTake);
        moved+=moveFrom(src,curd.shell,Forge24.R,rTake);
        moved+=moveFrom(src,curd.shell,Forge24.U,uTake);
        moved+=moveFrom(src,curd.shell,Forge24.N,nTake);
        moved+=moveFrom(src,curd.shell,Forge24.S,sTake);
        moved+=moveMobileWater(src,curd.shell,waterTake);
        Forge24.require(moved>0);
        Forge24.portion(curd.shell,curd.core,0.7);
        double coag=Forge24.clamp01(0.25+0.65*protRec);
        for(Forge24.Cell c:new Forge24.Cell[]{curd.shell,curd.core})c.acidGel=max(c.acidGel,coag);
        carry(src,curd,moved/(double)total);
        carrySurface(src,curd);
        curd.shell.soft=curd.core.soft=Forge24.clamp01(0.20+0.25*tempF);
    }

    static long releasableWater(Forge24.Cell c,Forge24.Body b){
        long mobile=mobileWater(c);
        long liquid=liquidWater(c);
        long bound=max(0,liquid-mobile);
        double rel=Forge24.clamp01(0.10+0.35*c.soft+0.30*b.damage+0.25*b.prepDamage+0.25*c.gel+0.20*c.acidGel);
        return min(liquid,mobile+round(bound*rel));
    }

    // Pressing: express clear juice/serum into main, leaving compacted pomace in place.
    void press(Forge24.Body b,double seconds){
        Forge24.Body dst=main();
        double soft=soft(b),g=gel(b),st=set(b),d=clamp01(b.damage+b.prepDamage);
        double ease=clamp01(0.25+0.45*soft+0.25*b.damage+0.20*b.prepDamage+0.15*st+0.10*g
            -0.20*clamp01((b.mm-8)/20));
        double tf=timeFactor(seconds,45.0/max(0.15,ease));
        double hold=clamp01((b.q(Forge24.P)+b.q(Forge24.F)+b.q(Forge24.S)*g)/(double)max(1,b.mass()));
        double eff=min(0.92,tf*clamp01(0.60+0.25*soft+0.20*b.damage+0.15*b.prepDamage+0.10*st
            -0.20*clamp01((b.mm-10)/25))*(1-0.75*clamp01(hold/0.5)));
        if(eff<=0)return;
        Forge24.Cell[] cells={b.shell,b.core};
        long[] avail=new long[2],take=new long[2];
        long totalAvail=0,totalTake=0;
        for(int i=0;i<2;i++){
            avail[i]=releasableWater(cells[i],b);
            take[i]=min(round(avail[i]*eff),liquidWater(cells[i]));
            totalAvail+=avail[i];totalTake+=take[i];
        }
        if(totalTake==0&&totalAvail>0){
            for(int i=0;i<2;i++)if(avail[i]>0&&liquidWater(cells[i])>0){take[i]=1;totalTake=1;break;}
        }
        Forge24.require(totalTake>0);
        long waterMoved=0,solidMoved=0;
        long beforeWater=liquidWater(b);
        for(int i=0;i<2;i++){
            Forge24.Cell c=cells[i];
            if(take[i]<=0)continue;
            long lw=liquidWater(c);
            long m=moveLiquidFrom(c,dst.shell,take[i]);
            if(m<=0)continue;
            waterMoved+=m;
            double f=m/(double)max(1,lw);
            double turb=Forge24.clamp01(0.015+0.06*b.damage+0.05*soft+0.04*b.prepDamage);
            long u=min(c.q[Forge24.U],round(c.q[Forge24.U]*f*0.92));
            long n=min(c.q[Forge24.N],round(c.q[Forge24.N]*f*0.95));
            long r=min(c.q[Forge24.R],round(c.q[Forge24.R]*f*0.85));
            long p=min(c.q[Forge24.P],round(c.q[Forge24.P]*f*turb));
            long s=min(c.q[Forge24.S],round(c.q[Forge24.S]*f*turb));
            long fa=min(c.q[Forge24.F],round(c.q[Forge24.F]*f*turb));
            solidMoved+=Forge24.move(c,dst.shell,Forge24.U,u);
            solidMoved+=Forge24.move(c,dst.shell,Forge24.N,n);
            solidMoved+=Forge24.move(c,dst.shell,Forge24.R,r);
            solidMoved+=Forge24.move(c,dst.shell,Forge24.P,p);
            solidMoved+=Forge24.move(c,dst.shell,Forge24.S,s);
            solidMoved+=Forge24.move(c,dst.shell,Forge24.F,fa);
        }
        Forge24.require(waterMoved>0);
        double juiceFrac=clamp01(waterMoved/(double)max(1,beforeWater));
        double aroma=b.aroma*clamp01(juiceFrac*0.5);
        b.aroma-=aroma;dst.aroma+=aroma;
        b.clumps=Forge24.clamp01(b.clumps+0.15*eff*(1-b.clumps));
    }

    // Straining: pass soft tissue through a mesh as puree, leaving coarse pomace in place.
    void strain(Forge24.Body b,double seconds){
        Forge24.Body dst=main();
        double soft=soft(b),g=gel(b),st=set(b);
        double ease=clamp01(0.25+0.45*soft+0.25*b.damage+0.20*b.prepDamage+0.15*st+0.10*g
            -0.20*clamp01((b.mm-8)/20));
        double tf=timeFactor(seconds,45.0/max(0.15,ease));
        double pass=min(0.92,tf*clamp01(0.25+0.45*soft+0.25*b.damage+0.15*b.prepDamage+0.20*g+0.15*st
            -0.20*clamp01((b.mm-8)/20)));
        if(pass<=0)return;
        double fw=min(0.95,pass*(0.65+0.35*soft));
        double fp=min(0.95,pass*(0.35+0.55*soft+0.15*b.damage+0.10*g));
        double fs=min(0.95,pass*(0.35+0.50*g+0.15*soft+0.15*b.damage));
        double ff=min(0.95,pass*(0.40+0.50*soft+0.15*b.damage));
        double fu=min(0.95,pass*(0.70+0.30*soft));
        double fr=min(0.95,pass*(0.50+0.40*soft));
        long moved=0;
        for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core}){
            if(c.mass()==0)continue;
            long w=moveLiquidFrom(c,dst.shell,round(liquidWater(c)*fw));
            moved+=w;
            moved+=Forge24.move(c,dst.shell,Forge24.U,round(c.q[Forge24.U]*fu));
            moved+=Forge24.move(c,dst.shell,Forge24.N,round(c.q[Forge24.N]*fu));
            moved+=Forge24.move(c,dst.shell,Forge24.R,round(c.q[Forge24.R]*fr));
            moved+=Forge24.move(c,dst.shell,Forge24.P,round(c.q[Forge24.P]*fp));
            moved+=Forge24.move(c,dst.shell,Forge24.S,round(c.q[Forge24.S]*fs));
            moved+=Forge24.move(c,dst.shell,Forge24.F,round(c.q[Forge24.F]*ff));
        }
        if(moved==0){
            for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core})
                if(liquidWater(c)>0){moved=moveLiquidFrom(c,dst.shell,1);break;}
        }
        Forge24.require(moved>0);
        double aroma=b.aroma*clamp01(pass*0.5);
        b.aroma-=aroma;dst.aroma+=aroma;
        b.damage=1-(1-b.damage)*(1-0.08*pass);
    }

    // Drying: advance the station/clock once, then remove water through Body.removeVapor
    // with latent heat supplied from the device so the shell does not collapse in temperature.
    void dry(Forge24.Body b,double seconds,double dt){
        Forge24.require(Double.isFinite(seconds)&&seconds>0&&seconds<=86400);
        Forge24.require(Double.isFinite(dt)&&dt>0);
        if(e.device!=null&&e.station!=null&&e.station.name!=null&&!e.station.name.isEmpty())
            e.device.advance(seconds,dt,null);
        else e.clock+=seconds;
        evaporate(b,seconds);
    }

    // The whole rack shares one device interval, but each surface loses its own water.
    void evaporate(Forge24.Body b,double seconds){
        long available=liquidWater(b);
        if(available<=0)return;
        double T=e.device!=null?e.device.temp:20;
        double aw=b.shell.activity();
        double awEq=0.10+0.40*Forge24.clamp01((55-T)/40);
        if(aw<=awEq)return;
        double drive=Forge24.clamp01((aw-awEq)/(1-awEq));
        double tempF=0.08+0.92*Forge24.clamp01((T-5)/95);
        double sizeF=max(0.35,min(2.0,8.0/max(1.0,b.mm)));
        double surfaceF=(1+0.60*Forge24.clamp01(b.damage)+0.60*Forge24.clamp01(b.prepDamage))
            *(1-0.55*Forge24.clamp01(b.crust));
        double matrix=Forge24.clamp01(0.5*gel(b)+0.5*den(b));
        double k=0.0012*tempF*sizeF*surfaceF*(1-0.25*matrix);
        double frac=min(0.92,Forge24.rate(seconds*k*drive));
        long want=round(available*frac);
        if(want<=0)return;
        long shellLiquid=liquidWater(b.shell);
        if(want>shellLiquid){
            long need=want-shellLiquid;
            moveLiquidFrom(b.core,b.shell,min(need,liquidWater(b.core)));
            want=min(want,liquidWater(b.shell));
        }
        if(want<=0)return;
        b.shell.heat(want*2.26);
        b.removeVapor(e,want);
    }

    // Crumbing: fracture a baked/dried matrix into small porous crumbs in place.
    void crumb(Forge24.Body b,double seconds){
        double g=timeFactor(seconds,15.0+b.mm*0.5);
        if(g<=0)return;
        double water=b.q(Forge24.W)/(double)max(1,b.mass());
        double dryness=Forge24.clamp01(1-water/0.45);
        double bake=Forge24.clamp01(max(max(b.crust,b.shell.brown),max(b.toast,b.shell.gel)));
        double structure=Forge24.clamp01(0.25+0.45*bake+0.30*dryness);
        double target=min(b.mm,1.0+1.5*(1-dryness));
        b.mm+=(target-b.mm)*g;
        b.prepDamage=1-(1-b.prepDamage)*(1-0.50*g*structure);
        b.damage=1-(1-b.damage)*(1-0.35*g*structure);
        b.net*=1-0.70*g*structure;
        b.clumps=Forge24.clamp01(b.clumps+(1-structure)*0.40*g);
        b.shell.soft=Forge24.clamp01(b.shell.soft*(1-0.50*g*structure));
        b.core.soft=Forge24.clamp01(b.core.soft*(1-0.50*g*structure));
        blend(b,0.40*g);
    }

    // Wrapper: roll kneaded dough into a thin cohesive sheet; excess water/dry stays in main.
    void wrapper(String token,double seconds){
        checkNew(token);
        Forge24.Body src=requireMain();
        long total=src.mass(),dry=total-src.q(Forge24.W);
        Forge24.require(dry>0);
        double h=src.q(Forge24.W)/(double)dry;
        double hydr=Forge24.clamp01((h-0.18)/0.30);
        double net=Forge24.clamp01(max(src.net,0.60*src.tension));
        double knead=Forge24.clamp01(0.55+0.35*net+0.10*Forge24.clamp01(src.work/30.0));
        double tau=30.0/max(0.25,hydr*(0.50+0.50*net+0.20));
        double tf=timeFactor(seconds,tau);
        double form=Forge24.clamp01(knead*(0.15+0.85*hydr)*tf);
        long[] take=new long[Forge24.K];
        long dryMoved=0;
        for(int k=0;k<Forge24.K;k++)if(k!=Forge24.W){
            take[k]=round(src.q(k)*form);
            dryMoved+=take[k];
        }
        Forge24.require(dryMoved>0);
        long waterTake=min(round(dryMoved*0.62),mobileWater(src));
        Forge24.Body sheet=create(token,1.2);
        long moved=0;
        for(int k=0;k<Forge24.K;k++)if(k!=Forge24.W)
            moved+=moveFrom(src,sheet.shell,k,take[k]);
        moved+=moveMobileWater(src,sheet.shell,waterTake);
        Forge24.require(moved>0);
        Forge24.portion(sheet.shell,sheet.core,0.7);
        carry(src,sheet,moved/(double)total);
        carrySurface(src,sheet);
        sheet.net=Forge24.clamp01(max(src.net,0.20+0.55*form*hydr));
        sheet.tension=Forge24.clamp01(max(src.tension,0.10+0.25*form));
        sheet.shell.soft=sheet.core.soft=Forge24.clamp01(0.15+0.25*form);
    }

    // Batter: hydrate dispersed dry matter into a smooth slurry; excess liquid stays in main.
    void batter(String token,double seconds){
        checkNew(token);
        Forge24.Body src=requireMain();
        long total=src.mass(),dry=total-src.q(Forge24.W);
        Forge24.require(dry>0);
        double h=src.q(Forge24.W)/(double)dry;
        double hydr=Forge24.clamp01((h-0.15)/0.35);
        double clumps=Forge24.clamp01(src.clumps);
        double tau=20.0/max(0.30,0.40+0.60*hydr);
        double tf=timeFactor(seconds,tau);
        double form=Forge24.clamp01((0.55+0.45*tf)*(1-0.30*clumps)*(0.25+0.75*hydr));
        long[] take=new long[Forge24.K];
        long dryMoved=0;
        for(int k=0;k<Forge24.K;k++)if(k!=Forge24.W){
            take[k]=round(src.q(k)*form);
            dryMoved+=take[k];
        }
        Forge24.require(dryMoved>0);
        long waterTake=min(round(dryMoved*1.38),mobileWater(src));
        Forge24.Body slurry=create(token,1.0);
        long moved=0;
        for(int k=0;k<Forge24.K;k++)if(k!=Forge24.W)
            moved+=moveFrom(src,slurry.shell,k,take[k]);
        moved+=moveMobileWater(src,slurry.shell,waterTake);
        Forge24.require(moved>0);
        Forge24.portion(slurry.shell,slurry.core,0.7);
        carry(src,slurry,moved/(double)total);
        carrySurface(src,slurry);
        slurry.net=Forge24.clamp01(src.net*0.50);
        slurry.tension=Forge24.clamp01(src.tension*0.50);
        slurry.viscosity=Forge24.clamp01(0.25+0.55*Forge24.clamp01(dryMoved/(double)max(1,moved))
            +0.15*Forge24.clamp01(src.work/60));
        slurry.clumps=Forge24.clamp01(slurry.clumps*(1-0.40*form));
        slurry.shell.soft=slurry.core.soft=Forge24.clamp01(0.35+0.35*form);
    }
}
