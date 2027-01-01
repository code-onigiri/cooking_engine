package cooking.engine;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** One authoritative station. The web host controls the clock; player packets never carry a snapshot. */
public final class Kitchen522 {
    public record Vessel(String name,String device,long massMg,double tempC,String burnerMethod,
                         double targetC,int capacityMl,long spilledMg,List<CookingEngine.Part> parts,
                         double viscosity,double boilingC,double charred) {}
    public record Frame(long revision,double time,int speed,boolean full,List<Vessel> vessels) {}
    private final Registry524 registry;
    private CookingEngine.Session session;
    private long revision=ThreadLocalRandom.current().nextLong(1L<<48);
    private int speed,created;
    private Frame full,delta;
    private static final int MAX_PARTS=256, MAX_SECONDS=7200;

    public Kitchen522(Registry524 registry)throws Exception {
        this.registry=Objects.requireNonNull(registry);
        session=CookingEngine.open();
        for(String name:List.of("pot","pan","board","plate1","plate2","hand"))
            session.use(name,name.startsWith("plate")||name.equals("hand")?"plate":name);
        publish();
    }
    private void publish(){
        var snapshot=session.snapshot();
        var parked=new HashMap<String,List<CookingEngine.Part>>();
        for(var p:session.parked(""))parked.computeIfAbsent(p.vessel(),k->new ArrayList<>()).add(p);
        var all=new ArrayList<Vessel>();var changed=new ArrayList<Vessel>();
        for(var v:snapshot.station().vessels()){
            String name=v.name();
            var parts=v.active()?snapshot.parts():List.copyOf(parked.getOrDefault(name,List.of()));
            double viscosity=0;
            for(var p:parts)if(p.main()){viscosity=Flow517.viscosity(p);break;}
            var view=new Vessel(name,v.device(),v.massMg(),v.tempC(),v.burnerMethod(),session.targetC(name),
                session.capacityMl(name),session.spilledMg(name),parts,viscosity,session.boilingC(v.device()),session.charred(name));
            if(full==null||all.size()>=full.vessels.size()||!view.equals(full.vessels.get(all.size())))changed.add(view);
            all.add(view);
        }
        revision++;
        full=new Frame(revision,snapshot.clockSeconds(),speed,true,List.copyOf(all));
        delta=new Frame(revision,full.time,speed,false,List.copyOf(changed));
    }
    public synchronized Frame state(long since){
        if(since==revision)return new Frame(revision,full.time,speed,false,List.of());
        return since==revision-1?delta:full;
    }
    private void expect(long expected){
        if(expected!=revision)throw new SharedKitchen.StaleRevisionException(expected,revision);
    }
    private static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    private void advance(int seconds){
        require(seconds>=1&&seconds<=600&&full.time+seconds<=MAX_SECONDS,"1回600秒、合計7200秒までです");
        session.tick(seconds*20);
    }
    public synchronized void pulse(){
        if(speed==0)return;
        try{advance(speed);}catch(IllegalArgumentException e){speed=0;}
        publish();
    }
    private static int growth(String[] words){
        return switch(words[0]){
            case "add" -> 1;
            case "slice" -> {require(words.length==5,"slice TOKEN CUT COUNT MM");int count=Integer.parseInt(words[3]);require(count>=2&&count<=64,"2〜64分割です");yield count-1;}
            case "portion","weigh" -> words.length==4&&Double.parseDouble(words[3])<1&&!words[1].equals("main")?1:0;
            default -> 0;
        };
    }
    public synchronized Frame action(String player,long expected,String name,String line) {
        expect(expected);
        require(player!=null&&player.matches("[a-zA-Z0-9_-]{1,64}"),"invalid player");
        var v=full.vessels.stream().filter(t->t.name.equals(name)).findFirst().orElseThrow(()->new IllegalArgumentException("unknown vessel"));
        require(line!=null&&line.length()<=512&&!line.contains("\n")&&!line.contains("\r")&&!line.contains("\0"),"1行で指定してください");
        var p=line.strip().split("\\s+");
        int growth=growth(p);
        require(created+growth<=MAX_PARTS,"投入・分割は累計256個までです");
        switch(p[0]){
            case "speed" -> {require(p.length==2&&Set.of("0","1","5","20").contains(p[1]),"speed 0|1|5|20");speed=Integer.parseInt(p[1]);}
            case "advance" -> {require(p.length==2,"advance SECONDS");advance(Integer.parseInt(p[1]));}
            case "create" -> {
                require(p.length==3,"create NAME DEVICE");
                var commands=registry.use(p[1],p[2]);
                require(session.commandCount()+commands.size()<=CookingEngine.MAX_COMMANDS,"操作数の上限です");
                session.execute(commands.getFirst());
                for(int i=1;i<commands.size();i++)session.execute(commands.get(i));
            }
            case "add" -> {
                require(p.length==3,"add FOOD GRAMS");
                session.executeAt(name,"bounded "+registry.add(p[1],Double.parseDouble(p[2])));
            }
            case "tilt" -> {
                require(p.length==3,"tilt DESTINATION DEGREES");
                var liquid=v.parts.stream().filter(CookingEngine.Part::main).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("液体がありません"));
                long mg=Flow517.tipped(liquid,Integer.parseInt(p[2]),v.capacityMl,v.massMg);
                session.executeAt(name,"bounded portion main "+p[1]+" "+mg/(double)liquid.massMg());
            }
            case "transfer" -> {
                require(p.length==4,"transfer TOKEN DESTINATION GRAMS|all");
                var source=v.parts.stream().filter(t->t.token().equals(p[1])).findFirst().orElseThrow(()->new IllegalArgumentException("食材を選んでください"));
                double grams=p[3].equals("all")?source.massMg()/1000.:Double.parseDouble(p[3]);
                long mg=Math.round(grams*1000);
                require(mg>0&&mg<=source.massMg(),"残量の範囲で指定してください");
                if(!source.main()&&mg<source.massMg())growth=1;
                require(created+growth<=MAX_PARTS,"投入・分割は累計256個までです");
                session.executeAt(name,"bounded portion "+source.token()+" "+p[2]+" "+mg/(double)source.massMg());
            }
            case "capacity" -> session.executeAt(name,"bounded "+line);
            case "place","slice","lid","gear","burn","off","flip" -> session.executeAt(name,line);
            default -> throw new IllegalArgumentException("使用できない操作です: "+p[0]);
        }
        created+=growth;
        publish();return delta;
    }
    public synchronized byte[] save()throws IOException{return SessionNbt.checked(session);}
    synchronized String script(){
        var script=session.save();return script.substring(script.indexOf('\n')+1)+"plate\n";
    }
    // Constrain replay work before running an uploaded log. The library's offline loader is independent.
    private static int validate(List<String> events){
        double seconds=0;int pieces=0;
        for(String event:events){
            String[] p=event.split("\\s+");
            if(p[0].equals("bounded"))p=Arrays.copyOfRange(p,1,p.length);
            require(p.length>=1,"empty event");
            switch(p[0]){
                case "tick","wait","cook" -> {
                    int i=p[0].equals("cook")?2:1;
                    require(p.length>i,"missing duration");double duration=Double.parseDouble(p[i]);
                    require(duration>0,"invalid duration");seconds+=p[0].equals("tick")?duration/20:duration;
                }
                case "use","add","place","portion","slice","lid","gear","burn","off","flip","capacity" -> {}
                default -> throw new IllegalArgumentException("キッチン非対応の保存形式: "+p[0]);
            }
            pieces+=growth(p);
            require(seconds<=MAX_SECONDS&&pieces<=MAX_PARTS,"保存データの調理量が上限を超えています");
        }
        return pieces;
    }
    public synchronized Frame load(long expected,byte[] data)throws IOException{
        expect(expected);
        int[] count={0};
        var replacement=SessionNbt.read(data,events->count[0]=validate(events));
        require(replacement.snapshot().station()!=null&&!replacement.snapshot().station().vessels().isEmpty(),"器具がありません");
        session=replacement;created=count[0];speed=0;full=null;publish();delta=full;return full;
    }
}
