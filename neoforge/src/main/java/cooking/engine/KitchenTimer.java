package cooking.engine;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Worktop timers use world ticks, including time spent outside loaded chunks. */
final class KitchenTimer {
    private static final int MAX_JOBS=8;
    private static final String ACTOR="kitchen timer";
    private static final String TAG="KitchenTimers";

    static final class Job {
        String kind,line,actor,fingerprint;
        List<String> tokens;
        int engineSeconds,remaining;
        long finish,last,checked=-1;
        boolean progressive,automatic;
        boolean store(){return kind.equals("store");}
        boolean proof(){return kind.equals("proof")||kind.equals("rise");}
    }

    private KitchenTimer(){}

    // Kitchen work uses the compressed simulation clock: forty engine seconds per real second.
    private static long ticks(int engineSeconds){return Math.max(1,(engineSeconds+1)/2L);}
    private static List<String> tokens(String value){return List.of(value.split(",",-1));}

    private static Job parse(String line){
        String[] w=line.strip().split(" +");
        Job job=null;
        try{
            switch(w[0]){
                case "dough" -> {
                    if(w.length==5&&w[2].equals("rest"))job=make("rest",line,tokens(w[1]),Integer.parseInt(w[3]),false);
                    else if(w.length==4&&w[2].equals("rise"))job=make("rise",line,tokens(w[1]),Integer.parseInt(w[3]),false);
                }
                case "proof" -> {
                    if(w.length==4)job=make("proof",line,tokens(w[1]),Integer.parseInt(w[2]),false);
                }
                case "rest" -> {
                    if(w.length==3)job=make("rest",line,tokens(w[1]),Integer.parseInt(w[2]),false);
                }
                case "soak" -> {
                    if(w.length==3)job=make("soak",line,tokens(w[1]),Integer.parseInt(w[2]),false);
                }
                case "process" -> {
                    if((w.length==3||w.length==4)&&switch(w[2]){
                        case "soak","natto","koji","miso","shoyu","ham" -> true;
                        default -> false;
                    }){
                        int seconds=w.length==4?Integer.parseInt(w[3]):Process590.duration(w[2]);
                        job=make("process",line,tokens(w[1]),seconds,false);
                    }
                }
                case "store" -> {
                    if(w.length==3)switch(w[1]){
                        case "freeze","chill","thaw","warm","room" -> job=make("store",line,List.of(),Integer.parseInt(w[2]),true);
                        default -> {}
                    }
                }
                default -> {}
            }
        }catch(NumberFormatException e){
            throw new IllegalArgumentException("時間を整数で指定してください");
        }
        return job;
    }

    private static Job make(String kind,String line,List<String> tokens,int seconds,boolean progressive){
        if(seconds<=0)throw new IllegalArgumentException("時間は1秒以上です");
        var job=new Job();
        job.kind=kind;
        job.line=line.strip();
        job.tokens=tokens;
        job.engineSeconds=job.remaining=seconds;
        job.progressive=progressive;
        return job;
    }

    private static void validate(KitchenEntity kitchen,String line){
        try{
            var meal=CurryModel.Meal.load(kitchen.shared().meal().save());
            var copy=new SharedTable(meal);
            KitchenActions.apply(copy,ACTOR,0,line);
        }catch(IllegalArgumentException|IllegalStateException e){
            throw e;
        }catch(Exception e){
            throw new IllegalStateException("時間のかかる操作を確認できません",e);
        }
    }

    private static String fingerprint(KitchenEntity kitchen,Job job){
        if(job.store()&&job.tokens.isEmpty())
            job.tokens=kitchen.meal().snapshot().parts().stream().map(CookingEngine.Part::token).toList();
        if(job.tokens.isEmpty())return "";
        var parts=job.tokens.stream().sorted().map(token->kitchen.meal().snapshot().parts().stream()
            .filter(p->p.token().equals(token)).findFirst().orElse(null)).toList();
        if(parts.stream().anyMatch(Objects::isNull))return "";
        var out=new StringBuilder();
        for(var p:parts)out.append(p.token()).append(':').append(p.massMg()).append(':')
            .append(Math.round(p.surfaceC()*1_000_000)).append(':').append(Math.round(p.centerC()*1_000_000)).append(':')
            .append(p.waterMg()).append(':').append(Math.round(p.breakdown()*1_000_000_000)).append(':')
            .append(Math.round(p.coreSet()*1_000_000_000)).append(':').append(p.product()).append(':')
            .append(String.join("+",p.inputs())).append(';');
        return out.toString();
    }

    private static boolean valid(KitchenEntity kitchen,Job job){
        return !job.fingerprint.isEmpty()&&job.fingerprint.equals(fingerprint(kitchen,job));
    }

    private static void conflicts(KitchenEntity kitchen,Job job){
        if(kitchen.timerJobs.size()>=MAX_JOBS)throw new IllegalArgumentException("同時に進められる時間作業は"+MAX_JOBS+"件までです");
        for(var old:kitchen.timerJobs){
            if(old.store()||job.store())throw new IllegalArgumentException("保存中のため別の時間作業を始められません");
            if(!Collections.disjoint(old.tokens,job.tokens))
                throw new IllegalArgumentException("同じ食材の時間作業が既に進行中です");
        }
    }

    static boolean start(KitchenEntity kitchen,Player player,String line){
        var job=parse(line);
        if(job==null)return false;
        if(job.store()&&(kitchen.heating||kitchen.residualTicks>0||kitchen.stationRunning()))
            throw new IllegalArgumentException("加熱を止めてから保存してください");
        validate(kitchen,line);
        conflicts(kitchen,job);
        if(!job.store())for(String token:job.tokens)for(var part:kitchen.meal().snapshot().parts())
            if(part.token().equals(token)&&(part.centerC()<=0||part.surfaceC()<=0))
                throw new IllegalArgumentException("凍った食材は解凍してから加工してください");
        long now=kitchen.getLevel().getGameTime();
        job.actor=player.getStringUUID();
        job.last=now;
        job.finish=now+ticks(job.engineSeconds);
        job.fingerprint=fingerprint(kitchen,job);
        job.checked=kitchen.version();
        kitchen.timerJobs.add(job);
        kitchen.sync();
        player.displayClientMessage(Component.literal(label(job)+"を開始 ・ 約"+Math.ceilDiv(ticks(job.engineSeconds),20L)+"秒"),true);
        return true;
    }

    /** Starts room-temperature thawing for a frozen exposed dish. Returns true when a job is active. */
    static boolean thaw(KitchenEntity kitchen){
        var level=kitchen.getLevel();
        if(level==null||level.isClientSide||kitchen.isRemoved()||kitchen.heating||kitchen.residualTicks>0
                ||kitchen.stationRunning()||!kitchen.timerJobs.isEmpty()||kitchen.getBlockState().getBlock() instanceof CabinetBlock
                ||!kitchen.mealLoaded())return false;
        var meal=kitchen.meal();
        if(meal==null||meal.snapshot().activeMg()==0||meal.holding()||meal.lifted()!=null)return false;
        long revision=kitchen.version();
        if(revision==kitchen.thawScanRevision)return false;
        kitchen.thawScanRevision=revision;
        boolean frozen=false;
        for(var p:meal.snapshot().parts())if(p.centerC()<=0||p.surfaceC()<=0){frozen=true;break;}
        if(!frozen)return false;
        var job=make("store","store thaw 3600",List.of(),3600,true);
        job.automatic=true;
        job.actor=ACTOR;
        job.last=level.getGameTime();
        job.finish=job.last+ticks(job.engineSeconds);
        job.fingerprint=fingerprint(kitchen,job);
        job.checked=kitchen.version();
        kitchen.timerJobs.add(job);
        kitchen.sync();
        return true;
    }

    private static void apply(KitchenEntity kitchen,Job job,String line)throws Exception{
        var table=kitchen.shared();
        KitchenActions.apply(table,job.actor,table.revision(),line);
    }

    private static void finish(KitchenEntity kitchen,Job job){
        if(job.proof()){
            kitchen.lastTarget=job.tokens.isEmpty()?"":job.tokens.getFirst();
            KitchenMotion.completed(kitchen);
        }
    }

    private static void cancel(KitchenEntity kitchen,Job job){
        kitchen.timerJobs.remove(job);
        kitchen.sync();
    }

    static void tick(KitchenEntity kitchen){
        var level=kitchen.getLevel();
        if(level==null||level.isClientSide||kitchen.isRemoved())return;
        thaw(kitchen);
        if(kitchen.timerJobs.isEmpty())return;
        long now=level.getGameTime();
        boolean changed=false;
        for(int i=kitchen.timerJobs.size()-1;i>=0;i--){
            var job=kitchen.timerJobs.get(i);
            long revision=kitchen.version();
            if(job.checked!=revision){
                if(!valid(kitchen,job)){cancel(kitchen,job);continue;}
                job.checked=revision;
            }
            if(job.store()&&(kitchen.heating||kitchen.residualTicks>0||kitchen.stationRunning())){cancel(kitchen,job);continue;}
            if(job.progressive){
                long totalTicks=Math.max(1,job.finish-job.last);
                long elapsed=Math.max(0,now-job.last);
                int stage=Math.ceilDiv(job.engineSeconds,6);
                int due=now>=job.finish?job.engineSeconds:
                    (int)((elapsed*(long)job.engineSeconds)/totalTicks)/stage*stage;
                int step=Math.min(job.remaining,due-(job.engineSeconds-job.remaining));
                if(step<=0)continue;
                if(!valid(kitchen,job)){cancel(kitchen,job);continue;}
                try{
                    apply(kitchen,job,job.line.substring(0,job.line.lastIndexOf(' ')+1)+step);
                }catch(Exception e){
                    cancel(kitchen,job);
                    continue;
                }
                job.remaining-=step;
                changed=true;
                if(job.remaining<=0){
                    kitchen.timerJobs.remove(job);
                    finish(kitchen,job);
                }else{
                    job.fingerprint=fingerprint(kitchen,job);
                    job.checked=kitchen.version();
                }
            }else if(now>=job.finish){
                if(!valid(kitchen,job)){cancel(kitchen,job);continue;}
                try{
                    apply(kitchen,job,job.line);
                    kitchen.timerJobs.remove(job);
                    finish(kitchen,job);
                    changed=true;
                }catch(Exception e){
                    cancel(kitchen,job);
                }
            }
        }
        if(changed)kitchen.sync();
    }

    private static String label(Job job){
        if(job.store()){
            var words=job.line.split(" +");
            return switch(words.length>1?words[1]:""){
                case "freeze" -> "冷凍";
                case "chill" -> "冷蔵";
                case "thaw" -> "解凍";
                case "warm" -> "保温";
                default -> "常温保存";
            };
        }
        return switch(job.kind){
            case "proof","rise" -> "発酵";
            case "rest" -> job.line.startsWith("dough ")?"生地休め":"静置";
            case "soak" -> "浸し";
            case "process" -> switch(job.line.split(" +")[2]){
                case "soak" -> "浸水";
                case "ham","miso","shoyu" -> "熟成";
                default -> "発酵";
            };
            default -> "時間作業";
        };
    }

    private static long leftTicks(Job job,long now){
        return Math.max(0,job.finish-now);
    }

    static String hint(KitchenEntity kitchen){
        if(kitchen.timerJobs.isEmpty()||kitchen.getLevel()==null)return "";
        long now=kitchen.getLevel().getGameTime();
        Job next=null;
        for(var job:kitchen.timerJobs)if(next==null||leftTicks(job,now)<leftTicks(next,now))next=job;
        long left=next==null?0:leftTicks(next,now);
        return label(next)+(next.automatic?"（常温）":"")+" ・ あと"+Math.max(1,Math.ceilDiv(left,20L))+"秒";
    }

    static void save(KitchenEntity kitchen,CompoundTag tag){
        if(kitchen.timerJobs.isEmpty())return;
        var list=new ListTag();
        for(var job:kitchen.timerJobs){
            var data=new CompoundTag();
            data.putString("Command",job.line);
            data.putString("Actor",job.actor);
            data.putString("Fingerprint",job.fingerprint);
            data.putInt("Remaining",job.remaining);
            data.putLong("Finish",job.finish);
            data.putLong("Last",job.last);
            data.putBoolean("Automatic",job.automatic);
            var ids=new ListTag();
            for(String token:job.tokens)ids.add(StringTag.valueOf(token));
            data.put("Tokens",ids);
            list.add(data);
        }
        tag.put(TAG,list);
    }

    static void load(KitchenEntity kitchen,CompoundTag tag){
        kitchen.timerJobs.clear();
        if(!tag.contains(TAG,Tag.TAG_LIST))return;
        for(var entry:tag.getList(TAG,Tag.TAG_COMPOUND)){
            var data=(CompoundTag)entry;
            if(kitchen.timerJobs.size()>=MAX_JOBS)break;
            String command=data.getString("Command");
            if(command.length()>512)continue;
            Job job;
            try{job=parse(command);}catch(IllegalArgumentException badCommand){continue;}
            if(job==null)continue;
            job.actor=data.getString("Actor");
            job.fingerprint=data.getString("Fingerprint");
            job.remaining=Math.clamp(data.getInt("Remaining"),0,job.engineSeconds);
            job.finish=data.getLong("Finish");
            job.last=data.getLong("Last");
            job.automatic=data.getBoolean("Automatic");
            var ids=new ArrayList<String>();
            for(var token:data.getList("Tokens",Tag.TAG_STRING))ids.add(token.getAsString());
            job.tokens=List.copyOf(ids);
            if(job.remaining>0)kitchen.timerJobs.add(job);
        }
    }
}
