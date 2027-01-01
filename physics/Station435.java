import java.util.*;
import static java.lang.Math.*;

/** Multi-vessel inventory. The active station lives in e.all; inactive ones are parked.
 * Only inventory moves here: no heat, no time advance. */
class Station435 {
    static final String[] DEVICES={"pan","wok","clay","pressure","oven","steamer","fryer","pot","board","plate"};
    static final double WASH_STARCH=.002;
    final Forge24.Engine e;
    String name="",device="";
    final Map<String,Map<String,Forge24.Body>> parked=new LinkedHashMap<>();
    final Map<String,String> devices=new LinkedHashMap<>();
    final long[] sink=new long[Forge24.K];

    Station435(Forge24.Engine e){this.e=Objects.requireNonNull(e);}

    static void validId(String s){Forge24.require(s!=null&&s.matches("[a-zA-Z0-9_]+"));}
    static boolean isDevice(String d){for(String x:DEVICES)if(x.equals(d))return true;return false;}
    static boolean isSolid(String s){return s!=null&&s.matches("p\\d+");}
    static int solidIndex(String s){return Integer.parseInt(s.substring(1));}

    boolean has(String station){return station!=null&&(station.equals(name)||parked.containsKey(station));}

    Map<String,Forge24.Body> stationBodies(String station){
        if(station==null)return null;
        return station.equals(name)?e.all:parked.get(station);
    }
    Forge24.Body find(String station,String id){
        Map<String,Forge24.Body> m=stationBodies(station);
        return m==null?null:m.get(id);
    }
    Map<String,Forge24.Body> bodies(){return e.all;}
    Forge24.Body main(){return e.all.computeIfAbsent("main",k->new Forge24.Body(0));}
    Forge24.Body solid(String token){
        Forge24.require(!name.isEmpty()&&isSolid(token));
        Forge24.Body b=e.all.get(token);
        Forge24.require(b!=null&&b.mm>0);
        return b;
    }
    String nextSolid(){
        for(int i=0;;i++){String t="p"+i;if(!e.all.containsKey(t))return t;}
    }
    List<String> solidTokens(){
        List<String> out=new ArrayList<>();
        for(String k:e.all.keySet())if(isSolid(k))out.add(k);
        out.sort(Comparator.comparingInt(Station435::solidIndex));
        return out;
    }

    void park(){
        if(name.isEmpty())return;
        parked.put(name,new LinkedHashMap<>(e.all));
        e.all.clear();
    }

    void use(String next){use(next,"");}
    void use(String next,String nextDevice){
        validId(next);
        boolean resume=nextDevice==null||nextDevice.isEmpty();
        if(resume){
            Forge24.require(has(next));
            if(next.equals(name))return;
            park();
            Map<String,Forge24.Body> m=parked.remove(next);
            Forge24.require(m!=null);
            e.all.putAll(m);
            name=next;device=devices.get(next);
        }else{
            Forge24.require(isDevice(nextDevice));
            Forge24.require(!has(next)&&!devices.containsKey(next));
            Forge24.require(!name.isEmpty()||e.all.isEmpty());
            park();
            e.all.put("main",new Forge24.Body(0));
            name=next;device=nextDevice;devices.put(next,nextDevice);
        }
    }

    static long mainMass(Map<String,Forge24.Body> m){
        Forge24.Body b=m.get("main");
        return b==null?0:b.mass();
    }
    static long solidMass(Map<String,Forge24.Body> m){
        long n=0;
        for(var en:m.entrySet())if(isSolid(en.getKey()))n+=en.getValue().mass();
        return n;
    }
    static long selectedMass(Map<String,Forge24.Body> m,String selector){
        Forge24.require(selector!=null);
        switch(selector){
            case "all"->{return mainMass(m)+solidMass(m);}
            case "solids"->{return solidMass(m);}
            case "liquid"->{return mainMass(m);}
            default->{
                Forge24.require(isSolid(selector));
                Forge24.Body b=m.get(selector);
                Forge24.require(b!=null&&b.mm>0);
                return b.mass();
            }
        }
    }

    /** Merge source main into active main. Swap Body references when the target is empty
     * so a heated/chemically evolved bulk keeps its exact state and object identity. */
    long moveMain(Map<String,Forge24.Body> src,Forge24.Body dst){
        Forge24.Body sm=src.get("main");
        if(sm==null||sm.mass()==0)return 0;
        long moved=sm.mass();
        if(dst.mass()==0){
            src.put("main",new Forge24.Body(0));
            e.all.put("main",sm);
        }else{
            e.extract.merge(sm,dst);
            sm.mixTo(dst,1.);
            e.transport.merge(sm,dst);
            src.put("main",new Forge24.Body(0));
        }
        return moved;
    }
    long moveSolids(Map<String,Forge24.Body> src){
        List<String> tokens=new ArrayList<>();
        for(String k:src.keySet())if(isSolid(k))tokens.add(k);
        tokens.sort(Comparator.comparingInt(Station435::solidIndex));
        long moved=0;
        for(String k:tokens){
            Forge24.Body b=src.remove(k);
            if(b==null)continue;
            Forge24.require(e.all.putIfAbsent(k,b)==null);
            moved+=b.mass();
        }
        return moved;
    }

    void move(String source,String selector){
        Forge24.require(!name.isEmpty()&&source!=null&&!source.equals(name));
        Map<String,Forge24.Body> src=parked.get(source);
        Forge24.require(src!=null);
        Forge24.require(selectedMass(src,selector)>0);
        long moved=0;
        switch(selector){
            case "all"->{Forge24.Body dst=main();moved+=moveMain(src,dst);moved+=moveSolids(src);}
            case "solids"->moved+=moveSolids(src);
            case "liquid"->moved+=moveMain(src,main());
            default->{
                Forge24.Body b=src.remove(selector);
                Forge24.require(b!=null&&b.mm>0);
                Forge24.require(e.all.putIfAbsent(selector,b)==null);
                moved+=b.mass();
            }
        }
        Forge24.require(moved>0);
    }

    void take(String board,String selector){
        Forge24.require(!name.isEmpty()&&selector!=null);
        validId(board);
        Forge24.require(!board.equals(name));
        Forge24.require(selectedMass(e.all,selector)>0);
        String source=name;
        if(has(board)){
            Forge24.require("board".equals(devices.get(board)));
            park();
            Map<String,Forge24.Body> m=parked.remove(board);
            Forge24.require(m!=null);
            e.all.putAll(m);
            name=board;device=devices.get(board);
        }else{
            park();
            e.all.put("main",new Forge24.Body(0));
            name=board;device="board";devices.put(board,"board");
        }
        move(source,selector);
    }

    void drain(String kind,double fraction){
        Forge24.require(!name.isEmpty()&&kind!=null&&Double.isFinite(fraction)&&fraction>0&&fraction<=1);
        Forge24.Body b=main();
        Forge24.Cell c=b.shell;
        Forge24.Cell out=new Forge24.Cell();
        if(kind.equals("water")){
            double free=max(0.,c.q[Forge24.W]-c.ice-c.bound());
            Forge24.require(free>0);
            long water=min(c.q[Forge24.W],round(fraction*free));
            Forge24.require(water>0);
            long salt=min(c.q[Forge24.N],round(fraction*c.q[Forge24.N]));
            long sugar=min((long)c.dissolved(),round(fraction*c.dissolved()));
            double f=water/(double)c.q[Forge24.W];
            double ice=c.ice*f;
            Forge24.move(c,out,Forge24.W,water);
            if(ice>0){c.ice+=ice;out.ice-=ice;}
            Forge24.move(c,out,Forge24.N,salt);
            if(sugar>0)Flow37.dissolved(c,out,sugar);
        }else if(kind.equals("oil")){
            long oil=min(c.q[Forge24.F],round(fraction*c.q[Forge24.F]));
            Forge24.require(oil>0);
            Forge24.move(c,out,Forge24.F,oil);
            b.film=min(b.film,c.q[Forge24.F]);
        }else throw new IllegalArgumentException("invalid operation");
        for(int k=0;k<Forge24.K;k++)sink[k]+=out.q[k];
    }

    void wash(String token){
        Forge24.require(!name.isEmpty());
        Forge24.Body b=solid(token);
        long available=b.q(Forge24.S);
        Forge24.require(available>0);
        long total=min(available,max(1L,round(WASH_STARCH*available)));
        double frac=total/(double)available;
        Forge24.Cell out=new Forge24.Cell();
        long left=total;
        for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core}){
            if(left<=0)break;
            long part=min(left,min(c.q[Forge24.S],round(c.q[Forge24.S]*frac)));
            if(part>0){Forge24.move(c,out,Forge24.S,part);left-=part;}
        }
        for(Forge24.Cell c:new Forge24.Cell[]{b.shell,b.core}){
            if(left<=0)break;
            long part=min(left,c.q[Forge24.S]);
            if(part>0){Forge24.move(c,out,Forge24.S,part);left-=part;}
        }
        long moved=total-left;
        Forge24.require(moved>0);
        for(int k=0;k<Forge24.K;k++)sink[k]+=out.q[k];
    }
    void wash(){
        Forge24.require(!name.isEmpty());
        boolean any=false;
        for(String t:solidTokens()){
            Forge24.Body b=e.all.get(t);
            if(b!=null&&b.q(Forge24.S)>0){wash(t);any=true;}
        }
        Forge24.require(any);
    }

    long parked(){
        long n=0;
        for(Map<String,Forge24.Body> m:parked.values())for(Forge24.Body b:m.values())n+=b.mass();
        return n;
    }
    long discarded(){
        long n=0;for(long x:sink)n+=x;return n;
    }
    long active(){
        long n=0;for(Forge24.Body b:e.all.values())n+=b.mass();return n;
    }

    static void check(Forge24.Body b){
        b.shell.validate();b.core.validate();
        Forge24.require(Double.isFinite(b.core.t+b.shell.t+b.pores()+b.aroma+b.air));
    }
    void audit(){
        Set<Forge24.Body> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Forge24.Body b:e.all.values()){
            if(!seen.add(b))throw new AssertionError("duplicate body");
            check(b);
        }
        for(Map<String,Forge24.Body> m:parked.values())for(Forge24.Body b:m.values()){
            if(!seen.add(b))throw new AssertionError("duplicate body");
            check(b);
        }
        for(int k=0;k<Forge24.K;k++){
            Forge24.require(sink[k]>=0);
            long m=(k==Forge24.W?e.vapor:0)+sink[k];
            for(Forge24.Body b:seen)m+=b.q(k);
            if(m!=e.input[k])throw new AssertionError("component "+k+" diff "+(m-e.input[k]));
        }
    }
}
