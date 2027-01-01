package cooking.engine;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** One food clock per world. Unloaded containers must not age while the rule is off. */
final class Freshness extends SavedData {
    static final String LIFE="cooking_engine:life", AT="cooking_engine:at", METHOD="cooking_engine:preserved";
    private static final long LIFE_TICKS=7*24000L;
    static final String COLD="cooking_engine:cold_ticks",FROZEN="cooking_engine:frozen";
    private static final int FREEZE_TICKS=1200;
    private static GameRules.Key<GameRules.BooleanValue> rule;
    private long paused,stop=-1;
    private static final Factory<Freshness> FACTORY=new Factory<>(Freshness::new,(tag,provider)->{
        var clock=new Freshness();clock.paused=tag.getLong("Paused");clock.stop=tag.getLong("Stop");return clock;
    });
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        tag.putLong("Paused",paused);tag.putLong("Stop",stop);return tag;
    }
    static void register(IEventBus bus){
        bus.addListener((FMLCommonSetupEvent event)->event.enqueueWork(()->{
            rule=GameRules.register("foodSpoilage",GameRules.Category.PLAYER,GameRules.BooleanValue.create(true,
                (server,value)->clock(server).running(server.overworld().getGameTime(),value.get())));
        }));
        NeoForge.EVENT_BUS.addListener(Freshness::tick);
        NeoForge.EVENT_BUS.addListener(Freshness::tooltip);
        NeoForge.EVENT_BUS.addListener((LivingEntityUseItemEvent.Start event)->{
            if(event.getEntity() instanceof Player player&&perishable(event.getItem())){
                var stack=event.getItem();
                if(!frozen(stack)&&!spoiled(stack,player))return;
                event.setCanceled(true);
                if(!player.level().isClientSide)player.displayClientMessage(Component.literal(frozen(stack)?"空の器に置いて解凍してください":"腐敗した食材は食べられません"),true);
            }
        });
    }
    private static Freshness clock(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY,"cooking_engine_food_clock");
    }
    long running(long time,boolean enabled){
        if(enabled&&stop>=0){paused+=Math.max(0,time-stop);stop=-1;setDirty();}
        if(!enabled&&stop<0){stop=time;setDirty();}
        return (enabled?time:stop)-paused;
    }
    private static long now(Player player){
        var server=player.getServer();
        return clock(server).running(server.overworld().getGameTime(),server.getGameRules().getBoolean(rule));
    }
    private static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.isCreative()||p.isSpectator()||p.tickCount%200!=0)return;
        if(!p.level().getGameRules().getBoolean(rule))return;
        long time=now(p);
        for(var stack:p.getInventory().items)update(stack,time,1);
        update(p.getOffhandItem(),time,1);
    }
    private static CompoundTag data(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();}
    static void update(ItemStack stack,Player player,double cooling){
        if(!stack.isEmpty()&&!player.level().isClientSide&&player.level().getGameRules().getBoolean(rule))update(stack,now(player),cooling);
    }
    private static void update(ItemStack stack,long now,double cooling){
        if(stack.isEmpty()||!perishable(stack))return;
        var tag=data(stack);
        if(!tag.contains(AT)){
            // Bucket new stacks together so collecting a harvest does not fill every inventory slot.
            long start=now-now%1200;
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.putLong(AT,start);t.putDouble(LIFE,LIFE_TICKS);});
        }else if(now>tag.getLong(AT)&&(cooling!=1||now-tag.getLong(AT)>=1200||now-tag.getLong(AT)>=tag.getDouble(LIFE)))
            elapsed(stack,now-tag.getLong(AT),cooling,now);
    }
    static void elapsed(ItemStack stack,long ticks,double cooling,long now){
        if(ticks<=0||!perishable(stack)||spoiled(stack))return;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            double life=t.contains(LIFE)?t.getDouble(LIFE):LIFE_TICKS;
            t.putDouble(LIFE,Math.max(0,life-ticks*rate(t)/cooling));t.putLong(AT,now);
        });
    }
    static boolean spoiled(ItemStack stack){var tag=data(stack);return tag.contains(LIFE)&&tag.getDouble(LIFE)<=0;}
    static boolean frozen(ItemStack stack){return data(stack).getBoolean(FROZEN);}
    // Thermal time follows world ticks even when the spoilage rule is disabled.
    static void cool(ItemStack stack,long ticks,boolean freezer){
        if(ticks<=0||Ingredients.rawId(stack)==null||!perishable(stack)||spoiled(stack))return;
        var tag=data(stack);
        boolean ice=tag.getBoolean(FROZEN);
        int old=tag.contains(COLD)?tag.getInt(COLD):ice?FREEZE_TICKS:0;
        int next=Math.clamp(old+(freezer?1:-1)*Math.min(ticks,FREEZE_TICKS),0,FREEZE_TICKS);
        if(next==old)return;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            if(next==0){t.remove(COLD);t.remove(FROZEN);}
            else{
                t.putInt(COLD,next);
                if(next==FREEZE_TICKS)t.putBoolean(FROZEN,true);
            }
        });
    }
    static void deposit(ItemStack stack,Player player){
        if(!player.level().getGameRules().getBoolean(rule)||!perishable(stack))return;
        long time=now(player);
        var tag=data(stack);
        if(tag.contains(AT))elapsed(stack,time-tag.getLong(AT),1,time);
        else CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.putLong(AT,time);t.putDouble(LIFE,LIFE_TICKS);});
    }
    // A rejected placement must leave the offered stack byte-for-byte intact.
    static boolean spoiled(ItemStack stack,Player player){
        var tag=data(stack);
        return spoiled(stack)||tag.contains(AT)&&!player.level().isClientSide&&player.level().getGameRules().getBoolean(rule)
            &&(now(player)-tag.getLong(AT))*rate(tag)>=tag.getDouble(LIFE);
    }
    private static double rate(CompoundTag tag){
        return switch(tag.getString(METHOD)){case "salt","vinegar" -> .25;case "dry","smoke" -> .1;default -> 1;};
    }
    static void preserve(ItemStack stack,String method){
        if(!perishable(stack)||spoiled(stack))return;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            if(method.equals("freeze")){t.putBoolean(FROZEN,true);t.putInt(COLD,FREEZE_TICKS);}
            else if(method.equals("thaw")){t.remove(FROZEN);t.remove(COLD);}
            else t.putString(METHOD,method);
        });
    }
    static boolean perishable(ItemStack stack){
        if(stack.isEmpty())return false;
        if(stack.is(CookingMod.HAND_FOOD.get())||stack.is(CookingMod.DISH.get()))return data(stack).getBoolean("cooking_engine:edible");
        String id=Ingredients.rawId(stack);
        if(id==null)return false;
        return switch(CookingEngine.family(id)){
            case "meat","fish","dairy","egg","vegetable","fruit","mushroom" -> true;
            default -> switch(CookingEngine.role(id)){case "tofu","milk","soyMilk","rice","egg","noodle" -> true;default -> false;};
        };
    }
    static String label(ItemStack stack){
        var tag=data(stack);
        if(spoiled(stack))return SupplyGuide.local("腐敗 ・ 調理不可");
        String mode=switch(tag.getString(METHOD)){
            case "salt" -> SupplyGuide.local("塩漬け");
            case "vinegar" -> SupplyGuide.local("酢漬け");
            case "dry" -> SupplyGuide.local("乾燥");
            case "smoke" -> SupplyGuide.local("燻製");
            default -> "";
        };
        if(frozen(stack))mode=mode.isEmpty()?SupplyGuide.local("冷凍 ・ 空の器で解凍"):SupplyGuide.local("冷凍")+" ・ "+mode;
        int cold=tag.getInt(COLD);
        if(cold>0&&cold<FREEZE_TICKS)mode=(frozen(stack)?SupplyGuide.local("解凍 ")+(FREEZE_TICKS-cold)*100/FREEZE_TICKS:SupplyGuide.local("冷却 ")+cold*100/FREEZE_TICKS)+"%"+(mode.isEmpty()?"":" ・ "+mode);
        return tag.contains(LIFE)?(mode.isEmpty()?"":mode+" ・ ")+SupplyGuide.local("鮮度 ")+(int)Math.ceil(tag.getDouble(LIFE)*100/LIFE_TICKS)+"%":mode;
    }
    private static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();
        if(!stack.has(DataComponents.CUSTOM_DATA))return;
        String text=label(stack);
        if(!text.isEmpty())event.getToolTip().add(Component.literal(text).withColor(spoiled(stack)?0xff7055:0x91c87d));
    }
}
