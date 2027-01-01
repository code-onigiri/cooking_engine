package cooking.engine;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.player.Player;

/** Owned by one block entity, exclusively on the server thread. */
final class Station {
    private static final List<String> DEFAULTS=List.of("pot","pan","board","plate");
    private static final int MAX_TICKS=7200*20,MAX_PIECES=256;
    private CookingEngine.Session session;
    private long revision=ThreadLocalRandom.current().nextLong(1L<<48);
    private int pending,elapsed,pieces;
    private boolean heating;

    long revision(){return revision;}
    boolean running(){return heating&&elapsed<MAX_TICKS;}
    private void update(){
        heating=session!=null&&session.snapshot().station().vessels().stream().anyMatch(v->!v.burnerMethod().isEmpty());
        revision++;
    }
    private static void require(boolean ok,String message){
        if(!ok)throw new IllegalArgumentException(message);
    }
    private void flush(){
        if(pending==0)return;
        session.tick(pending);
        elapsed+=pending;
        pending=0;
    }
    boolean tick(){
        if(!running()||++pending<Math.min(20,MAX_TICKS-elapsed))return false;
        return suspend();
    }
    // No wall clock: only ticks delivered while the block is loaded can cook food.
    boolean suspend(){
        if(pending==0)return false;
        flush();
        update();
        return true;
    }
    private boolean pristine(){return session==null||session.commandCount()==DEFAULTS.size();}
    byte[] save()throws IOException{
        if(pristine())return new byte[0];
        flush();
        return SessionNbt.checked(session);
    }
    static Station load(byte[] data)throws IOException{
        var result=new Station();
        if(data.length==0)return result;
        try{
            result.session=SessionNbt.read(data,events->{
                for(int i=0;i<DEFAULTS.size();i++){
                    String name=DEFAULTS.get(i);
                    require(events.get(i).equals("use "+name+" "+name),"初期器具がありません");
                }
                for(String line:events){
                    String[] args=line.replaceFirst("^bounded ","").split(" ");
                    if(args[0].equals("tick")){
                        int ticks=Integer.parseInt(args[1]);
                        require(ticks>0&&ticks<=MAX_TICKS-result.elapsed,"調理時間の上限です");
                        result.elapsed+=ticks;
                    }else if(!args[0].equals("use"))result.pieces+=growth(args);
                    require(result.pieces<=MAX_PIECES,"食材の上限です");
                }
            });
            require(result.session.snapshot().station().vessels().size()<=12,"器具の上限です");
        }catch(IllegalArgumentException|IndexOutOfBoundsException e){throw new IOException("Invalid station",e);}
        result.update();
        return result;
    }
    List<String> inspect(){
        if(pristine())return List.of("pot · pan · board · plate");
        var s=session.snapshot();
        var lines=new ArrayList<String>();
        lines.add(Math.round(s.clockSeconds())+" s · 蒸発 "+s.vaporMg()/1000.+" g · 廃棄 "+s.discardedMg()/1000.+" g"+(elapsed==MAX_TICKS?" · 時間上限":""));
        var parked=session.parked("");
        for(var v:s.station().vessels()){
            lines.add((v.active()?"> ":"")+v.name()+" ("+v.device()+") "+v.massMg()/1000.+" g · "+Math.round(v.tempC())+"°C"+
                (v.burnerMethod().isEmpty()?"":" · "+v.burnerMethod()+" → "+Math.round(session.targetC(v.name()))+"°C"));
            for(var p:v.active()?s.parts():parked)if(p.vessel().equals(v.name())){
                String food=p.product();
                if((food==null||food.isEmpty())&&!p.inputs().isEmpty())food=p.inputs().getFirst();
                lines.add("  "+p.token()+" "+food+" "+p.massMg()/1000.+" g · 中心 "+Math.round(p.centerC())+"°C");
            }
        }
        return lines;
    }
    // Count cumulative growth, not remaining pieces: replaying a sliced then discarded batch still costs work.
    private static int growth(String[] args){
        return switch(args[0]){
            case "add","portion","shape" -> 1;
            case "slice" -> {
                require(args.length==5,"slice TOKEN CUT COUNT MM");
                int count=Integer.parseInt(args[3]);
                require(count>=2&&count<=64,"2〜64分割です");
                yield count-1;
            }
            case "process" -> {
                require(args.length==2&&!args[1].equals("dry"),"加工方法を確認してください");
                yield 1;
            }
            case "burn","off","move","drain","capacity","place","lid","gear","flip","fiber","assemble","coatfrom" -> 0;
            default -> throw new IllegalArgumentException("この調理操作は使えません");
        };
    }
    SharedTable act(Player player,long expected,String line,SharedTable table)throws Exception{
        if(expected!=revision)throw new SharedKitchen.StaleRevisionException(expected,revision);
        require(line!=null&&line.length()<=128&&line.matches("station +[a-zA-Z0-9_. -]+"),"調理操作を確認してください");
        String[] words=line.strip().split(" +",3);
        require(words.length>=2,"器具を指定してください");
        if(session==null){
            var fresh=CookingEngine.open();
            for(String name:DEFAULTS)fresh.use(name,name);
            session=fresh;
        }
        String name=words[1];
        if(name.equals("serve"))return serve(player,table,words.length==3?words[2]:session.snapshot().station().name());
        require(words.length==3,"操作を指定してください");
        String[] args=words[2].split(" +");
        // Leave log space for stopping every burner, selecting the dish and eating it.
        require(session.commandCount()<(args[0].equals("off")?1550:1500),"操作数の上限です。盛り付けてください");
        if(name.equals("use")){
            require(args.length==2&&!Set.of("serve","use","inspect","plating").contains(args[0]),"station use NAME DEVICE");
            require(session.snapshot().station().vessels().size()<12,"器具の上限です");
            flush();
            session.use(args[0],args[1]);
        }else{
            int growth=growth(args);
            require(pieces+growth<=MAX_PIECES,"食材の上限です");
            if(args[0].equals("add"))add(player,name,args);
            else{
                require(!args[0].equals("burn")||elapsed+pending<MAX_TICKS,"調理時間の上限です");
                flush();
                String prefix=args[0].equals("portion")||args[0].equals("capacity")?"bounded ":"";
                session.executeAt(name,prefix+words[2]);
            }
            pieces+=growth;
        }
        update();
        return table;
    }
    private void add(Player player,String name,String[] args)throws Exception{
        var stack=player.getMainHandItem();
        Freshness.update(stack,player,1);
        String id=Ingredients.id(stack);
        require(id!=null&&!stack.isEmpty(),"主手に食材を持ってください");
        require(!Freshness.frozen(stack),"空の器に置いて解凍してください");
        require(args.length==1||args.length==2&&args[1].matches("[0-9]{1,5}(\\.[0-9]{1,3})?"),"add [GRAMS]");
        double grams=Ingredients.measure(stack,args.length==1?Ingredients.available(stack):Double.parseDouble(args[1]));
        flush();
        String checkpoint=session.save();
        session.executeAt(name,"bounded add "+id+" "+CookingEngine.fmt(grams));
        try{Ingredients.consume(player,grams);}
        catch(Exception e){session=CookingEngine.load(checkpoint);throw e;}
    }
    private SharedTable serve(Player player,SharedTable table,String name)throws Exception{
        var previous=table.meal();
        require(table.snapshot().activeMg()==0&&previous.sources().isEmpty()&&!previous.holding()&&previous.dirtyWare().isEmpty(),"空の清潔な食器が必要です");
        var frame=session.snapshot();
        require(frame.activeMg()+frame.parkedMg()>0&&frame.station().vessels().stream().anyMatch(v->v.name().equals(name)&&(v.massMg()>0||name.equals("plate"))),"盛り付ける器具を選んでください");
        flush();
        String checkpoint=session.save();
        SharedTable served;
        try{
            for(var v:session.snapshot().station().vessels())if(!v.burnerMethod().isEmpty())session.executeAt(v.name(),"off");
            var source=session.use(name);
            session.use("plating","plate");
            served=table.withMeal(new CurryModel.Meal(session));
            for(var part:source.parts()){
                String action=Liquids511.liquid(part)?"pour":"layer";
                served.take(player.getStringUUID(),served.revision(),action,name,part.token(),part.massMg()/1000.,16,16);
            }
            require(served.snapshot().activeMg()==source.activeMg()&&served.snapshot().grossMg()==source.grossMg(),"盛り付けの重量が一致しません");
        }catch(Exception|AssertionError e){session=CookingEngine.load(checkpoint);throw e;}
        // Meal owns the whole batch, including the other vessels as plating sources.
        session=null;
        pieces=elapsed=0;
        update();
        return served;
    }
}
