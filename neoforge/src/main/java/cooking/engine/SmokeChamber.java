package cooking.engine;

import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/** Wood-fired batch chamber on a tray worktop. No inventory GUI: fuel, food and the vent all use clicks. */
final class SmokeChamber {
    // Slide vent order expected by the client model: closed, vent, open.
    private static final int CLOSED=0,VENT=1,OPEN=2;
    private static final long LOG_TICKS=2400,PLANK_TICKS=1200,IGNITION_MILLIS=200_000;
    private int airflow=VENT;
    private String wood="";
    private long fuelMillis;
    private boolean running;
    private int startAirflow=VENT;
    private String startWood="",tokens="";
    private int totalTicks,elapsedTicks;
    private long lastTick;
    private String preserved="",preservedFingerprint="";

    private static String airflowName(int value){
        return switch(value){case CLOSED->"closed";case VENT->"vent";case OPEN->"open";default->throw new IllegalArgumentException("airflow");};
    }
    private static String airflowLabel(int value){
        return switch(value){case CLOSED->"密閉";case VENT->"調整";case OPEN->"開放";default->"?";};
    }
    private static int burnMillis(int value){
        return switch(value){case CLOSED->700;case VENT->1000;case OPEN->1300;default->throw new IllegalArgumentException("airflow");};
    }
    private static long fuelTicks(ItemStack stack){
        if(stack.is(ItemTags.LOGS))return LOG_TICKS;
        if(stack.is(ItemTags.PLANKS))return PLANK_TICKS;
        return 0;
    }
    private static String woodKey(ItemStack stack){
        String key=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if(key.startsWith("stripped_"))key=key.substring(9);
        for(String suffix:new String[]{"_planks","_log","_wood","_stem","_hyphae","_block"})
            if(key.endsWith(suffix))return Smoke5272.canonicalWood(key.substring(0,key.length()-suffix.length()));
        return Smoke5272.canonicalWood(key);
    }
    private static String woodLabel(String key){
        return switch(key){
            case "oak"->"オーク";case "spruce"->"トウヒ";case "birch"->"シラカバ";case "jungle"->"ジャングル";
            case "acacia"->"アカシア";case "dark_oak"->"ダークオーク";case "mangrove"->"マングローブ";
            case "cherry"->"サクラ";case "bamboo"->"竹";case "crimson"->"真紅";case "warped"->"歪んだ";
            default->"木材";
        };
    }
    private static void tell(Player player,String text){
        player.displayClientMessage(Component.literal(text),true);
    }
    private void normalizeFuel(){
        if(running)return;
        if(fuelMillis<IGNITION_MILLIS){
            fuelMillis=0;
            wood="";
        }
    }

    boolean running(){return running;}
    int vent(){return running?startAirflow:airflow;}

    void save(CompoundTag tag){
        if(airflow!=VENT)tag.putInt("SmokeAirflow",airflow);
        if(fuelMillis>0)tag.putLong("SmokeFuelMillis",fuelMillis);
        if(!wood.isEmpty())tag.putString("SmokeWood",wood);
        if(running){
            tag.putBoolean("SmokeRunning",true);
            tag.putInt("SmokeStartAirflow",startAirflow);
            tag.putString("SmokeStartWood",startWood);
            tag.putString("SmokeToken",tokens);
            tag.putInt("SmokeTotalTicks",totalTicks);
            tag.putInt("SmokeElapsedTicks",elapsedTicks);
            tag.putLong("SmokeLastTick",lastTick);
        }
        if(!preserved.isEmpty()){
            tag.putString("SmokePreserved",preserved);
            tag.putString("SmokeFingerprint",preservedFingerprint);
        }
    }
    void load(CompoundTag tag){
        airflow=tag.contains("SmokeAirflow")?Math.clamp(tag.getInt("SmokeAirflow"),0,2):VENT;
        fuelMillis=Math.max(0,tag.getLong("SmokeFuelMillis"));
        wood=tag.getString("SmokeWood");
        running=tag.getBoolean("SmokeRunning");
        startAirflow=tag.contains("SmokeStartAirflow")?Math.clamp(tag.getInt("SmokeStartAirflow"),0,2):VENT;
        startWood=tag.getString("SmokeStartWood");
        tokens=tag.getString("SmokeToken");
        totalTicks=Math.clamp(tag.getInt("SmokeTotalTicks"),0,7200);
        elapsedTicks=Math.clamp(tag.getInt("SmokeElapsedTicks"),0,totalTicks);
        lastTick=tag.getLong("SmokeLastTick");
        preserved=tag.getString("SmokePreserved");
        preservedFingerprint=tag.getString("SmokeFingerprint");
        normalizeFuel();
    }

    private static String fingerprint(CurryModel.Meal meal){
        var out=new StringBuilder();
        meal.snapshot().parts().stream().sorted(Comparator.comparing(CookingEngine.Part::token)).forEach(p->
            out.append(p.token()).append(':').append(p.massMg()).append(':').append(p.waterMg()).append(':')
                .append(p.product()).append(':').append(String.join("+",p.inputs())).append(';'));
        return out.toString();
    }
    private boolean preserved(CurryModel.Meal meal){
        return !preserved.isEmpty()&&!preservedFingerprint.isEmpty()&&preservedFingerprint.equals(fingerprint(meal));
    }
    String preservation(CurryModel.Meal meal){
        return preserved(meal)?preserved:"";
    }

    private String status(){
        String base="気流"+airflowLabel(vent())+" ・ 燃料"+fuelMillis/20000+"秒"
            +(fuelMillis>0?" ・ "+woodLabel(wood):"");
        if(!running)return base;
        return "燻製中 ・ あと"+Math.ceilDiv(totalTicks-elapsedTicks,20)+"秒 ・ "+base;
    }

    private boolean start(KitchenEntity kitchen,Player player){
        var meal=kitchen.meal();
        var parts=meal.snapshot().parts();
        if(parts.stream().anyMatch(p->p.main()||Liquids511.liquid(p))){
            tell(player,"液体は入れずに固形食材を置いてください");
            return true;
        }
        var solids=parts.stream().filter(p->!p.main()&&!Liquids511.liquid(p)).toList();
        if(solids.isEmpty()||solids.size()!=parts.size()){
            tell(player,"燻製器には固形食材だけを置いてください");
            return true;
        }
        if(meal.holding()||meal.gripped()!=null||meal.lifted()!=null||!meal.sources().isEmpty()){
            tell(player,"道具や取り分け元を先に片付けてください");
            return true;
        }
        normalizeFuel();
        if(fuelMillis<IGNITION_MILLIS){
            tell(player,"燃料が足りません ・ 木材を追加してください");
            return true;
        }
        running=true;
        startAirflow=airflow;
        startWood=wood.isEmpty()?"wood":wood;
        tokens=String.join(",",solids.stream().map(CookingEngine.Part::token).toList());
        elapsedTicks=0;
        long largest=solids.stream().mapToLong(CookingEngine.Part::massMg).max().orElse(0);
        totalTicks=(1200+(int)Math.min(1800,largest/250))*switch(airflow){case OPEN->4;case VENT->5;default->6;}/5;
        lastTick=kitchen.getLevel().getGameTime();
        preserved=preservedFingerprint="";
        kitchen.sync();
        tell(player,"燻製開始 ・ "+airflowLabel(startAirflow)+"気流 ・ "+solids.size()+"個 ・ 約"+Math.ceilDiv(totalTicks,20)+"秒");
        return true;
    }

    private void finish(KitchenEntity kitchen,boolean complete){
        if(!running)return;
        int seconds=Math.max(1,elapsedTicks*2);
        String target=tokens,wood=startWood;
        int flow=startAirflow;
        running=false;tokens="";totalTicks=elapsedTicks=0;lastTick=0;
        normalizeFuel();
        try{
            var table=kitchen.shared();
            var staged=CurryModel.Meal.load(table.meal().save());
            var ids=List.of(target.split(",",-1));
            boolean present=!target.isEmpty()&&ids.stream().allMatch(id->staged.snapshot().parts().stream().anyMatch(p->p.token().equals(id)));
            if(!present)throw new IllegalStateException("Smoked ingredient missing: "+target);
            if(seconds>=20){
                staged.apply("smoke "+target+" "+Math.min(7200,seconds)+" "+wood+" "+airflowName(flow));
                if(staged.save().length>256*1024)throw new IllegalArgumentException("調理履歴が長すぎます");
                kitchen.replace(table.withMeal(staged));
                if(seconds>=1200){
                    preserved=flow==OPEN?"dry":"smoke";
                    preservedFingerprint=fingerprint(staged);
                }else preserved=preservedFingerprint="";
            }
        }catch(Exception|AssertionError e){
            preserved=preservedFingerprint="";
            kitchen.sync();
            com.mojang.logging.LogUtils.getLogger().warn("Smoking stopped at {}",kitchen.getBlockPos(),e);
            var pos=kitchen.getBlockPos();
            var player=kitchen.getLevel().getNearestPlayer(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,8,false);
            if(player!=null)tell(player,"燻製を中止しました: "+e.getMessage());
            return;
        }
        kitchen.sync();
        if(kitchen.getLevel()!=null){
            var player=kitchen.getLevel().getNearestPlayer(kitchen.getBlockPos().getX()+.5,kitchen.getBlockPos().getY()+.5,kitchen.getBlockPos().getZ()+.5,8,false);
            if(player!=null)tell(player,(complete?"燻製完了":"燻製を終了")+" ・ 空手Shift＋上で取り出し");
        }
    }

    void tick(KitchenEntity kitchen){
        var level=kitchen.getLevel();
        if(!running||level==null||level.isClientSide||kitchen.isRemoved())return;
        long now=level.getGameTime();
        if(now<=lastTick){lastTick=now;return;}
        // One loaded tick gives at most one process tick: no offline or packed catch-up credit.
        long delta=Math.min(1,now-lastTick);
        lastTick=now;
        int rate=burnMillis(startAirflow);
        long affordable=fuelMillis/rate;
        int left=totalTicks-elapsedTicks;
        long advance=Math.min(delta,Math.min(affordable,left));
        if(advance>0){
            fuelMillis-=advance*rate;
            elapsedTicks+=(int)advance;
            kitchen.setChanged();
        }
        if(elapsedTicks>=totalTicks)finish(kitchen,true);
        else if(advance<delta)finish(kitchen,false);
        else if(elapsedTicks%20==0)kitchen.sync();
    }

    private boolean collect(KitchenEntity kitchen,Player player){
        if(running){
            tell(player,status()+" ・ 空手で途中仕上げ");
            return true;
        }
        if(kitchen.meal().snapshot().activeMg()==0){
            tell(player,status()+" ・ 食材がありません");
            return true;
        }
        boolean mark=preserved(kitchen.meal());
        String method=preserved;
        PortableMeal.lift(kitchen,player,false);
        var held=player.getItemInHand(InteractionHand.MAIN_HAND);
        if(mark&&!held.isEmpty())Freshness.preserve(held,method);
        if(kitchen.meal().snapshot().activeMg()==0)preserved=preservedFingerprint="";
        kitchen.sync();
        return true;
    }

    /** Consumes chamber-specific clicks. Food clicks pass through so the ordinary worktop deposit remains authoritative. */
    boolean use(KitchenEntity kitchen,Player player,BlockHitResult hit){
        var level=kitchen.getLevel();
        if(level==null)return false;
        var held=player.getMainHandItem();
        if(!held.isEmpty()){
            long fuel=fuelTicks(held);
            if(fuel>0){
                if(level.isClientSide)return true;
                if(!kitchen.canAccess(player))return true;
                String next=woodKey(held);
                normalizeFuel();
                if(fuelMillis>0&&!wood.equals(next)){
                    tell(player,"残りの"+woodLabel(wood)+"を使い切ってください");
                    return true;
                }
                if(fuelMillis==0)wood=next;
                fuelMillis+=fuel*1000;
                if(!player.isCreative())held.shrink(1);
                kitchen.sync();
                tell(player,woodLabel(next)+"を投入 ・ 燃料"+fuelMillis/20000+"秒");
                return true;
            }
            if(running){
                if(!level.isClientSide)tell(player,status()+" ・ 完了まで開けられません");
                return true;
            }
            return false;
        }
        if(level.isClientSide)return true;
        if(!kitchen.canAccess(player))return true;
        boolean side=hit.getDirection().getAxis().isHorizontal();
        if(side){
            if(running)tell(player,"運転中は気流を変更できません ・ "+status());
            else{
                airflow=(airflow+1)%3;
                kitchen.sync();
                tell(player,"気流："+airflowLabel(airflow)+" ・ 開放は速く淡く、密閉は遅く節約で濃厚");
            }
            return true;
        }
        if(player.isShiftKeyDown())return collect(kitchen,player);
        if(running){
            finish(kitchen,false);
            return true;
        }
        return start(kitchen,player);
    }

    String hint(KitchenEntity kitchen){
        if(running)return status()+" ・ 空手：途中仕上げ";
        String base=status();
        if(kitchen.mealLoaded()&&kitchen.meal()!=null&&kitchen.meal().snapshot().activeMg()>0)
            return base+" ・ 空手：開始 ・ 側面：気流 ・ Shift＋上：取り出し";
        return base+" ・ 木材：燃料 ・ 食材を置く ・ 側面：気流";
    }
}
