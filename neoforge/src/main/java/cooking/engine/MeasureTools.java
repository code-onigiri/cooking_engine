package cooking.engine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.registries.DeferredItem;

/** Adjustable measuring utensils. The ingredient stays in the main hand and the measure in the offhand. */
final class MeasureTools extends Item {
    private static final Map<String,DeferredItem<MeasureTools>> TOOLS=new LinkedHashMap<>();
    private static final String TARGET="cooking_engine:target_mg",TARE="cooking_engine:tare_mg",TARE_POS="cooking_engine:tare_pos",TARE_DISH="cooking_engine:tare_dish";
    private final String name;
    private final int[] presets;
    private final int fallback;

    private MeasureTools(String name){
        super(new Item.Properties().stacksTo(1));
        this.name=name;
        presets=switch(name){
            case "measuring_spoon" -> new int[]{1000,5000,10000,15000,30000};
            case "measuring_cup" -> new int[]{5000,30000,35000,45000,50000,70000,100000,200000};
            case "kitchen_scale" -> new int[]{1000,5000,30000,35000,45000,50000,70000,100000};
            default -> throw new IllegalArgumentException(name);
        };
        fallback=name.equals("measuring_spoon")?1000:45000;
    }

    static void register(){
        for(String id:"measuring_cup measuring_spoon kitchen_scale".split(" "))
            TOOLS.put(id,CookingMod.ITEMS.register(id,()->new MeasureTools(id)));
    }
    static Item item(String id){return TOOLS.get(id).get();}
    static void items(Consumer<Item> add){TOOLS.values().forEach(tool->add.accept(tool.get()));}
    static boolean isTool(ItemStack stack){return stack.getItem() instanceof MeasureTools;}
    static String id(ItemStack stack){return stack.getItem() instanceof MeasureTools tool?tool.name:"";}

    private static MeasureTools tool(ItemStack stack){return stack.getItem() instanceof MeasureTools tool?tool:null;}
    static ItemStack held(Player player){
        var stack=player.getOffhandItem();
        return isTool(stack)?stack:ItemStack.EMPTY;
    }
    static boolean measures(Player player,String food){
        var stack=held(player);
        if(stack.isEmpty())return false;
        return id(stack).equals("kitchen_scale")||KitchenEntity.measurable(food);
    }

    /** Selected amount in grams. */
    static double amount(ItemStack stack){
        return targetMg(stack)/1000.;
    }
    private static int targetMg(ItemStack stack){
        var tool=tool(stack);
        if(tool==null)return 0;
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();
        int mg=data.getInt(TARGET);
        for(int preset:tool.presets)if(preset==mg)return mg;
        return tool.fallback;
    }

    private static void target(ItemStack stack,int mg){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(TARGET,mg));
    }
    private static void tare(ItemStack stack,KitchenEntity kitchen){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
            tag.putLong(TARE,kitchen.meal().snapshot().activeMg());
            tag.putLong(TARE_POS,kitchen.getBlockPos().asLong());
            tag.putInt(TARE_DISH,kitchen.centre);
        });
    }
    private static long tare(ItemStack stack,KitchenEntity kitchen,boolean create){
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();
        long now=kitchen.meal().snapshot().activeMg();
        if(data.contains(TARE)&&data.getLong(TARE_POS)==kitchen.getBlockPos().asLong()&&data.getInt(TARE_DISH)==kitchen.centre)return data.getLong(TARE);
        if(create)tare(stack,kitchen);
        return create?now:-1;
    }
    static long measuredMg(ItemStack stack,KitchenEntity kitchen){
        long base=tare(stack,kitchen,false);
        return base<0?0:Math.max(0,kitchen.meal().snapshot().activeMg()-base);
    }

    /** Zero means the pour is already at its target, the vessel is full, or the source is empty. */
    static double pourGrams(Player player,String food,KitchenEntity kitchen,double heldGrams){
        var stack=held(player);
        var measure=tool(stack);
        if(measure==null)return 0;
        long held=Math.round(heldGrams*1000);
        long active=kitchen.meal().snapshot().activeMg();
        long space=Math.max(0,kitchen.meal().ware().capacityMl*1000L-active);
        if(!measure.name.equals("kitchen_scale"))return Math.min(targetMg(stack),Math.min(held,space))/1000.;

        long base=tare(stack,kitchen,true);
        long poured=Math.max(0,active-base);
        int target=targetMg(stack);
        long remaining=target-poured;
        if(remaining<=0)return 0;
        long step=Math.max(1000,Math.ceilDiv(target,8));
        return Math.min(step,Math.min(remaining,Math.min(held,space)))/1000.;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND||player.pick(player.blockInteractionRange(),1,false).getType()!=HitResult.Type.MISS)
            return InteractionResultHolder.pass(stack);
        if(!level.isClientSide&&!player.isSpectator()){
            int current=targetMg(stack),index=0;
            for(int i=0;i<presets.length;i++)if(presets[i]==current)index=i;
            int next=presets[Math.floorMod(index+(player.isShiftKeyDown()?-1:1),presets.length)];
            target(stack,next);
            player.displayClientMessage(Component.translatable("item.cooking_engine."+name).append("  ・  "+next/1000.+" g"),true);
            player.getCooldowns().addCooldown(this,4);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context){
        var level=context.getLevel();var player=context.getPlayer();
        if(player==null||context.getHand()!=InteractionHand.MAIN_HAND||!name.equals("kitchen_scale")
                ||!(level.getBlockEntity(context.getClickedPos())instanceof KitchenEntity kitchen))
            return InteractionResult.PASS;
        kitchen=DishLayout.pick(kitchen,context.getClickLocation());
        if(!level.isClientSide&&kitchen.allowed(player)){
            tare(context.getItemInHand(),kitchen);
            player.displayClientMessage(SupplyGuide.translated("キッチンスケール 0 g ・ 風袋を引きました"),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("量： "+CookingEngine.fmt(amount(stack))+" g").withColor(0xF5C577));
        lines.add(Component.literal(name.equals("kitchen_scale")?"台で右：風袋 0 ・ 食材を主手に持って右：少しずつ注ぐ":"食材を主手・これを副手に持って右：量る").withColor(0xAAAAAA));
        lines.add(SupplyGuide.translated("空中で右クリック：量を変更").withColor(0xAAAAAA));
    }

    static String hint(Player player,KitchenEntity kitchen){
        if(player==null||kitchen==null)return "";
        var scale=player.getMainHandItem();
        if(isTool(scale)&&id(scale).equals("kitchen_scale"))
            return "キッチンスケール ・ 右：風袋を 0 g にする ・ 空中右：目標量変更";
        var tool=held(player);
        if(tool.isEmpty())return "";
        String food=Ingredients.id(player.getMainHandItem());
        if(food==null||!measures(player,food))return "";
        String label=Dish53.label(food),target=CookingEngine.fmt(amount(tool))+" g";
        if(id(tool).equals("kitchen_scale")){
            long measured=measuredMg(tool,kitchen);
            return label+" "+CookingEngine.fmt(measured/1000.)+" / "+target+
                (measured>=targetMg(tool)?" ・ 計量完了 ・ 次はゼロ合わせ":" ・ 右長押し：少しずつ入れる");
        }
        return label+" "+target+" ・ 右：量って入れる ・ 空中右：量変更";
    }
}
