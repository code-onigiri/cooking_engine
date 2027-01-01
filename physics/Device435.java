import java.util.*;
import static java.lang.Math.*;

/** Multi-station equipment and cooking approximation.
 * Vessel temperature is a first-order thermal node; food bodies still use Body.step.
 * No spatial cells or area29 are used. All evaporation goes through Body.removeVapor
 * so the mg ledger and Engine.vapor stay exact.
 */
class Device435 {
    static final double AMBIENT=20;
    static final String[] METHODS={"stir","simmer","fry","steam","bake","boil","sear","grill","rest","reduce"};

    final Forge24.Engine e;
    double temp=20,boiling=100;
    int flips;
    final Map<String,Double> savedTemp=new HashMap<>();
    final Map<String,Integer> savedFlips=new HashMap<>();
    final IdentityHashMap<Forge24.Body,Face> faces=new IdentityHashMap<>();
    final IdentityHashMap<Forge24.Body,double[]> vaporCarry=new IdentityHashMap<>();
    String activeName="";
    static class Gear {
        String material="steel";
        boolean lid;
        double mm=2,inertia=1,sticking,storage;
        void configure(String metal,double thickness){
            Forge24.require(thickness>=.5&&thickness<=20);
            material=metal;
            mm=thickness;
            inertia=mm/2*switch(metal){
                case "copper"->.62; case "steel"->1.; case "iron"->1.24; case "clay"->1.8;
                default->throw new IllegalArgumentException("unknown material");
            };
        }
    }
    final Map<String,Gear> settings=new HashMap<>();
    Gear gear;
    boolean covered(){return gear.lid;}

    // Work in short intervals for phase changes. Include latent heat in Cell.freeze.
    void store(String mode,double seconds,double dt){
        Forge24.require(seconds>=1&&seconds<=604800&&!burners.containsKey(e.station.name));
        double target=switch(mode){
            case "freeze"->-18.;case "chill"->4.;case "thaw"->10.;case "warm"->60.;case "room"->20.;
            default->throw new IllegalArgumentException("unknown storage mode");
        };
        gear.storage+=seconds;
        while(seconds>0){
            double span=min(seconds,86400);
            advance(span,dt,target,true);
            seconds-=span;
        }
    }
    void refrigerate(double seconds,double target){
        temp+=(target-temp)*Forge24.rate(seconds/(4*baseTau(e.station.device)*gear.inertia));
        savedTemp.put(e.station.name,temp);
        double tau=360+500*totalKg(e);
        for(Forge24.Body b:e.all.values()){
            if(b.mass()==0)continue;
            double initial=b.shell.t;
            cool(b.shell,target,seconds,tau);
            cool(b.core,target,seconds,tau+4*b.mm*b.mm);
            double transition=min(seconds,tau);
            b.age(transition,(initial+b.shell.t)/2);
            if(seconds>transition)b.age(seconds-transition,b.shell.t);
        }
    }
    static void cool(Forge24.Cell c,double target,double seconds,double tau){
        if(c.mass()==0)return;
        while(seconds>0){
            double h=min(90,seconds);
            c.t+=(target-c.t)*Forge24.rate(h/tau);
            c.freeze(0,h);
            c.chemistry(h,0);
            if(abs(target-c.t)<.001)break;
            seconds-=h;
        }
    }

    Device435(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    record Burner(String method,double target,double stir){}
    final Map<String,Burner> burners=new HashMap<>();
    final Set<String> suspended=new HashSet<>();

    void set(String method,double target,double stir){
        String d=e.station.device;
        Forge24.require(isMethod(method)&&supports(d,method)&&target>=0&&target<=maxTemp(d)&&stir>=0&&stir<=1);
        burners.put(e.station.name,new Burner(method,target,stir));
    }

    // Each vessel sees the same interval, never the sum of the others' intervals.
    void advance(double seconds,double dt,Double chamber){
        advance(seconds,dt,chamber,false);
    }
    void advance(double seconds,double dt,Double chamber,boolean storing){
        if(seconds==0)return;
        Forge24.require(seconds>0&&seconds<=86400);
        double end=e.clock+seconds;
        String current=e.station.name;
        for(String name:e.station.devices.keySet()){
            if(suspended.contains(name))continue;
            if(!name.equals(e.station.name)){e.station.use(name);select();}
            Burner burner=burners.get(name);
            double ambient=name.equals(current)&&chamber!=null?chamber:AMBIENT;
            if(e.station.active()==0){
                double factor=chamber!=null&&name.equals(current)?1:4;
                temp+=(ambient-temp)*Forge24.rate(seconds/(factor*baseTau(e.station.device)*gear.inertia));
                savedTemp.put(name,temp);
                continue;
            }
            if(name.equals(current)&&storing){
                refrigerate(seconds,ambient);
                continue;
            }
            long before=e.vapor;
            if(burner!=null){
                cook(burner.method,seconds,burner.target,burner.stir,dt);
                e.process.cook(burner.method,seconds,e.vapor-before,burner.stir);
            }else{
                // Resolve the initial carryover before taking larger steps in a long rest.
                double first=min(seconds,300);
                cook("rest",first,ambient,0,1);
                if(seconds>first) cook("rest",seconds-first,ambient,0,seconds>3600?30:3);
            }
        }
        if(!current.equals(e.station.name)){e.station.use(current);select();}
        e.clock=end;
    }

    void report(){
        System.out.println("#clock436,"+e.clock);
        System.out.println("#gear43,"+gear.material+","+gear.mm+","+gear.lid+","+gear.sticking+","
            +e.extract.oxidation()+","+e.extract.aroma()+","+e.extract.umami()+","+gear.storage+","+e.extract.sources());
        for(var entry:e.station.devices.entrySet()){
            String name=entry.getKey();
            long mass=0;
            for(var b:e.station.stationBodies(name).values())mass+=b.mass();
            Burner heat=burners.get(name);
            System.out.println("#vessel436,"+name+","+entry.getValue()+","+savedTemp.getOrDefault(name,AMBIENT)+","+mass+","+(heat==null?"":heat.method));
        }
    }

    static final class Face {
        double downT=20,upT=20;
        double downBrown,upBrown,downBurn,upBurn,downToast,upToast,downCharred,upCharred;
        double baseBrown,baseBurn,baseToast,baseCharred;
    }

    static void requireDevice(String d){
        if(d==null||!Station435.isDevice(d))throw new IllegalArgumentException("unknown device: "+d);
    }
    static boolean isMethod(String m){
        for(String x:METHODS)if(x.equals(m))return true;
        return false;
    }
    static boolean supports(String device,String method){
        return switch(device){
            case "pan","wok"->!method.equals("bake");
            case "clay"->method.equals("stir")||method.equals("simmer")||method.equals("boil")
                ||method.equals("steam")||method.equals("sear")||method.equals("reduce")||method.equals("rest");
            case "pot"->method.equals("stir")||method.equals("simmer")||method.equals("boil")
                ||method.equals("steam")||method.equals("reduce")||method.equals("rest");
            case "pressure"->method.equals("boil")||method.equals("simmer")
                ||method.equals("steam")||method.equals("rest");
            case "oven"->method.equals("bake")||method.equals("grill")||method.equals("rest");
            case "steamer"->method.equals("steam")||method.equals("rest");
            case "fryer"->method.equals("fry")||method.equals("rest");
            case "board","plate"->method.equals("rest");
            default->false;
        };
    }
    static double maxTemp(String device){
        return switch(device){
            case "pan"->300; case "wok"->350; case "clay"->250; case "pressure"->130;
            case "oven"->350; case "steamer"->120; case "fryer"->220; case "pot"->250;
            case "board","plate"->100;
            default->throw new IllegalArgumentException("unknown device: "+device);
        };
    }
    static double boilingFor(String device){
        return device.equals("pressure")?120:100;
    }
    static double baseTau(String device){
        return switch(device){
            case "pan"->10; case "wok"->7; case "clay"->40; case "pressure"->30;
            case "oven"->45; case "steamer"->22; case "fryer"->70; case "pot"->16;
            case "board","plate"->45;
            default->30;
        };
    }
    static double loadTau(String device){
        return switch(device){
            case "pan"->10; case "wok"->8; case "clay"->90; case "pressure"->85;
            case "oven"->8; case "steamer"->75; case "fryer"->85; case "pot"->85;
            case "board","plate"->4;
            default->50;
        };
    }
    static boolean flatContact(String device,String method){
        if(method.equals("stir")||method.equals("bake")||method.equals("boil")
            ||method.equals("simmer")||method.equals("steam")||method.equals("reduce")
            ||method.equals("rest"))return false;
        return (device.equals("pan")||device.equals("wok")||device.equals("clay"))
            &&(method.equals("sear")||method.equals("fry")||method.equals("grill"))
            || device.equals("oven")&&method.equals("grill");
    }
    static double faceRate(String device,String method){
        if(device.equals("oven"))return .08;
        if(device.equals("fryer"))return .35;
        if(method.equals("steam"))return .20;
        if(method.equals("stir"))return .22;
        if(method.equals("rest"))return .025;
        if(device.equals("board")||device.equals("plate"))return .025;
        return .30;
    }
    static double totalKg(Forge24.Engine e){
        long mg=0;
        for(Forge24.Body b:e.all.values())mg+=b.mass();
        return mg*.000001;
    }

    /** Restore the saved temperature/flips after e.station.use switches vessels. */
    void select(){
        if(e.station==null)return;
        String n=e.station.name;
        if(n==null||n.isEmpty())return;
        activeName=n;
        gear=settings.computeIfAbsent(n,k->new Gear());
        temp=savedTemp.getOrDefault(n,20.0);
        flips=savedFlips.getOrDefault(n,0);
        String d=e.station.device;
        if(d!=null&&!d.isEmpty()){
            requireDevice(d);
            boiling=boilingFor(d);
        }
    }
    void syncActive(){
        if(e.station==null||e.station.name==null||e.station.name.isEmpty())return;
        if(!e.station.name.equals(activeName))select();
        String d=e.station.device;
        requireDevice(d);
        boiling=boilingFor(d);
    }

    void cook(String method,double seconds,double target,double stir,double dt){
        if(e.station==null||e.station.name==null||e.station.name.isEmpty())
            throw new IllegalArgumentException("no active station");
        syncActive();
        String name=e.station.name,device=e.station.device;
        if(!isMethod(method))throw new IllegalArgumentException("unknown cook method: "+method);
        if(!supports(device,method))
            throw new IllegalArgumentException("method "+method+" is not supported on "+device);
        Forge24.require(seconds>0&&seconds<=(method.equals("rest")?86400:3600));
        if(!(target>=0&&target<=350))throw new IllegalArgumentException("cook temperature must be 0..350 C");
        if(!(stir>=0&&stir<=1))throw new IllegalArgumentException("stir must be 0..1");
        if(!(dt>0)||!Double.isFinite(dt))throw new IllegalArgumentException("invalid time step");
        double cap=maxTemp(device);
        if(target>cap)throw new IllegalArgumentException("device "+device+" max temperature is "+cap+" C");

        boolean waterMethod=method.equals("boil")||method.equals("simmer")||method.equals("steam");
        // Reduction sets the burner, not the liquid's temperature. The bath already
        // spends excess enthalpy on vaporization at its boiling point.
        double effTarget=waterMethod?min(target,boiling):target;
        boolean rest=method.equals("rest");
        double sEff=rest?0:stir;
        if(method.equals("stir"))sEff=max(sEff,.5);
        if(method.equals("sear")||method.equals("grill")||method.equals("bake"))sEff=min(sEff,.3);

        double tau=(baseTau(device)*gear.inertia+loadTau(device)*totalKg(e))*(rest?4:1)*(covered()?(rest?1.6:.88):1);
        tau=max(.5,tau);

        Forge24.Body bath=e.body("main");
        // A dry pan can receive juice and markers before its first liquid input.
        if(e.tracker!=null){
            if(bath.notes411==null)bath.notes411=new Matter411.Stock();
            if(bath.shell.origin==null)bath.shell.origin=new Matter411.Stock();
        }
        List<Forge24.Body> items=new ArrayList<>();
        for(Forge24.Body b:e.all.values())if(b.mm>0&&b.mass()>0)items.add(b);

        boolean flat=flatContact(device,method);
        boolean steamMode=method.equals("steam")||method.equals("bake")||method.equals("grill");
        if(method.equals("sear")){
            boolean waterBath=bath!=null&&bath.mass()>0&&bath.q(Forge24.W)>bath.q(Forge24.F);
            steamMode=waterBath;
        }

        double step=(target>105||temp>105||effTarget>105)?dt/10:dt;
        int n=(int)ceil(seconds/step);
        if(n<1)n=1;
        double h=seconds/n;
        double response=Forge24.rate(h/tau);
        boolean prevSteam=e.steam409;

        for(int i=0;i<n;i++){
            temp+=(effTarget-temp)*response;
            if(temp< -18)temp=-18;
            if(temp>500)temp=500;

            e.steam409=steamMode;
            if(rest)bath.age(h,bath.shell.t);
            bath.step(e,null,temp,sEff,h);
            e.transport.bulk(bath,sEff,h);
            e.extract.bulk(bath,sEff,h);
            e.pieces.exchange(items,h);
            for(Forge24.Body b:items){
                if(b.mass()==0)continue;
                if(rest)b.age(h,b.shell.t);
                Face f=face(b);
                syncExternal(b,f);
                double local=e.pieces.environment(b,temp,sEff);
                double env=local;
                if(flat){
                    double denom=local-AMBIENT;
                    double share=abs(denom)<1e-6?1:Forge24.clamp01((f.downT-AMBIENT)/denom);
                    env=AMBIENT+denom*(.70+.30*share);
                }
                double contact=h*e.structure.exposure(b);
                var coating=e.craft.states.get(b);
                if(coating!=null&&!coating.layers.isEmpty())
                    contact/=1+4.*Craft43.coatTotal(coating)/max(1,b.mass());
                b.step(e,bath,env,sEff,contact);
                if(method.equals("fry")&&b.shell.t>=60&&temp>=145)b.frySeconds+=contact;
                if(method.equals("bake")&&b.product.equals("loaf")&&b.shell.t>=90)b.product="bread";
                e.transport.step(b,steamMode?null:bath,sEff,contact);
                e.extract.step(b,steamMode?null:bath,sEff,contact);
                e.craft.step(b,bath,sEff,contact);
                e.structure.step(b,bath,sEff,h);
                updateFaceTemps(b,f,device,method,local,flat,contact);
                // Surface browning follows each face temperature, not the bulk centre.
                // Cell.react's bulk brown/burn is replaced here for solids; the two-face
                // average reproduces the old single-face result when both faces are hot.
                Forge24.Cell a=b.shell;
                long shellMg=a.mass(),totalMg=shellMg+b.core.mass();
                double dry=Forge24.clamp01(1-a.q[Forge24.W]/(.65*shellMg+1));
                double comp=Forge24.clamp01((a.q[Forge24.P]+a.q[Forge24.S]+a.q[Forge24.U]*3.)
                    /(1+shellMg*.15));
                if((flat||method.equals("stir"))&&f.downT>110&&!steamMode){
                    double exposed=1-Forge24.clamp01((bath.q(Forge24.F)+b.film)/(.025*totalMg+1));
                    double stick=Forge24.clamp01((f.downT-110)/80)*(1-sEff)*comp;
                    gear.sticking+=(1-gear.sticking)*Forge24.rate(contact*.008*stick*exposed);
                }
                f.downBrown+=h*dry*Forge24.clamp01((f.downT-108)/55)*comp;
                f.upBrown+=h*dry*Forge24.clamp01((f.upT-108)/55)*comp;
                f.downBurn+=h*dry*max(0,f.downT-175)/65;
                f.upBurn+=h*dry*max(0,f.upT-175)/65;
                double exposed=Forge24.clamp01(b.evaporated/(.14*totalMg+1))*(1-.70*sEff);
                // Moist surfaces cool by evaporation. Oven air has less contact than a pan.
                exposed*=Forge24.clamp01((a.t-95)/55)*(method.equals("bake")?.25:1);
                f.downToast+=h*Forge24.clamp01((f.downT-110)/60)*exposed;
                f.upToast+=h*Forge24.clamp01((f.upT-110)/60)*exposed;
                f.downCharred+=h*max(0,f.downT-175)/50*exposed;
                f.upCharred+=h*max(0,f.upT-175)/50*exposed;
                b.shell.brown=f.baseBrown+.5*(f.downBrown+f.upBrown);
                b.shell.burn=f.baseBurn+.5*(f.downBurn+f.upBurn);
                b.toast=f.baseToast+.5*(f.downToast+f.upToast);
                b.charred=f.baseCharred+.5*(f.downCharred+f.upCharred);
                b.patch=f.downT;b.otherPatch=f.upT;
            }
            e.steam409=prevSteam;

            evaporateMethod(device,method,temp,sEff,h,bath,items);
            e.boil.step(bath,items,temp,sEff,h);
        }
        e.steam409=prevSteam;
        savedTemp.put(name,temp);
        savedFlips.put(name,flips);
        activeName=name;
    }

    Face face(Forge24.Body b){
        Face f=faces.get(b);
        if(f==null){
            f=new Face();
            f.downT=f.upT=b.shell.t;
            f.baseBrown=b.shell.brown;f.baseBurn=b.shell.burn;
            f.baseToast=b.toast;f.baseCharred=b.charred;
            faces.put(b,f);
        }
        return f;
    }
    static void syncExternal(Forge24.Body b,Face f){
        double expect=f.baseBrown+.5*(f.downBrown+f.upBrown);
        if(abs(b.shell.brown-expect)>1e-9)f.baseBrown+=b.shell.brown-expect;
        expect=f.baseBurn+.5*(f.downBurn+f.upBurn);
        if(abs(b.shell.burn-expect)>1e-9)f.baseBurn+=b.shell.burn-expect;
        expect=f.baseToast+.5*(f.downToast+f.upToast);
        if(abs(b.toast-expect)>1e-9)f.baseToast+=b.toast-expect;
        expect=f.baseCharred+.5*(f.downCharred+f.upCharred);
        if(abs(b.charred-expect)>1e-9)f.baseCharred+=b.charred-expect;
    }
    static void updateFaceTemps(Forge24.Body b,Face f,String device,String method,double temp,boolean flat,double h){
        if(flat){
            double dTarget=temp;
            double uTarget=AMBIENT;
            double dRate=.25,uRate=.045;
            if(device.equals("oven")){
                uTarget=AMBIENT+.6*(temp-AMBIENT);
                dRate=.18;uRate=.07;
            }
            f.downT+=(dTarget-f.downT)*Forge24.rate(h*dRate);
            f.upT+=(uTarget-f.upT)*Forge24.rate(h*uRate);
        }else{
            double response=Forge24.rate(h*faceRate(device,method));
            f.downT+=(temp-f.downT)*response;
            f.upT+=(temp-f.upT)*response;
        }
        if(!Double.isFinite(f.downT))f.downT=temp;
        if(!Double.isFinite(f.upT))f.upT=temp;
    }

    void evaporateMethod(String device,String method,double temp,double stir,double h,
                         Forge24.Body bath,List<Forge24.Body> items){
        if(device.equals("pressure")||device.equals("board")||device.equals("plate")
            ||device.equals("fryer"))return;
        double base=switch(method){
            case "reduce"->.00045;
            case "boil"->.00018;
            case "steam"->.00022;
            case "simmer"->.00008;
            case "stir"->.00005;
            default->0;
        };
        if(base<=0)return;
        double heat=Forge24.clamp01((temp-50)/50);
        double rate=base*heat*(.55+.75*stir)*(covered()?.12:1);
        if(rate<=0)return;
        if(method.equals("steam")){
            if(bath!=null)evapBody(bath,rate,h);
            return;
        }
        if(bath!=null&&bath.mass()>0)evapBody(bath,rate,h);
        if(method.equals("reduce")){
            for(Forge24.Body b:items)evapBody(b,rate*.25,h);
        }
    }
    void evapBody(Forge24.Body b,double rate,double h){
        Forge24.Cell a=b.shell;
        long mobile=max(0,a.q[Forge24.W]-(long)ceil(a.bound())-(long)ceil(a.ice));
        double[] carry=vaporCarry.computeIfAbsent(b,k->new double[1]);
        if(mobile<=0){carry[0]=0;return;}
        carry[0]+=mobile*Forge24.rate(h*rate);
        long mg=(long)carry[0];
        if(mg<=0)return;
        long avail=max(0,a.q[Forge24.W]-(long)ceil(a.bound())-(long)ceil(a.ice));
        long n=min(avail,mg);
        carry[0]-=n;
        if(n>0)b.removeVapor(e,n);
        if(avail<=n)carry[0]=0;
    }

    void flip(){
        if(e.station==null||e.station.name==null||e.station.name.isEmpty())
            throw new IllegalArgumentException("no active station");
        syncActive();
        String name=e.station.name;
        boolean any=false;
        for(Forge24.Body b:e.all.values()){
            if(b.mm<=0||b.mass()==0)continue;
            Face f=face(b);
            double t=f.downT;f.downT=f.upT;f.upT=t;
            double x;
            x=f.downBrown;f.downBrown=f.upBrown;f.upBrown=x;
            x=f.downBurn;f.downBurn=f.upBurn;f.upBurn=x;
            x=f.downToast;f.downToast=f.upToast;f.upToast=x;
            x=f.downCharred;f.downCharred=f.upCharred;f.upCharred=x;
            x=b.patch;b.patch=b.otherPatch;b.otherPatch=x;
            b.orientation=-b.orientation;
            b.lastFace="down".equals(b.lastFace)?"up":"down";
            any=true;
        }
        if(!any)throw new IllegalArgumentException("flip requires solid food");
        flips++;
        savedFlips.put(name,flips);
        activeName=name;
    }
}
