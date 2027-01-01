package cooking.engine;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class Hygiene {
    private static final Component DIRT=SupplyGuide.translated("使用済み · 流し台で洗浄");
    private static final Component LEGACY_DIRT=Component.literal("使用済み · 流し台で洗浄");
    private static final int WASH=100;
    static final int CAPACITY=3000;
    private int water;
    int water(){return water;}

    static void register(RegisterCapabilitiesEvent event){
        event.registerBlock(Capabilities.FluidHandler.BLOCK,(level,pos,state,entity,side)->
            entity instanceof KitchenEntity kitchen?kitchen.hygiene.inlet(kitchen):null,Worktops.block("sink"));
    }

    private IFluidHandler inlet(KitchenEntity kitchen){
        return new IFluidHandler(){
            public int getTanks(){return 1;}
            public int getTankCapacity(int tank){return CAPACITY;}
            public FluidStack getFluidInTank(int tank){return water==0?FluidStack.EMPTY:new FluidStack(Fluids.WATER,water);}
            public boolean isFluidValid(int tank,FluidStack fluid){return fluid.is(Fluids.WATER);}
            public FluidStack drain(int amount,FluidAction action){
                if(amount<=0||water<=0||kitchen.isRemoved())return FluidStack.EMPTY;
                int drained=Math.min(amount,water);
                if(action.execute()&&!kitchen.getLevel().isClientSide){
                    water-=drained;
                    kitchen.sync();
                }
                return new FluidStack(Fluids.WATER,drained);
            }
            public FluidStack drain(FluidStack fluid,FluidAction action){
                return fluid.is(Fluids.WATER)?drain(fluid.getAmount(),action):FluidStack.EMPTY;
            }
            public int fill(FluidStack fluid,FluidAction action){
                if(!isFluidValid(0,fluid)||kitchen.isRemoved())return 0;
                int amount=Math.min(CAPACITY-water,fluid.getAmount());
                if(amount>0&&action.execute()&&!kitchen.getLevel().isClientSide){
                    water+=amount;
                    kitchen.sync();
                }
                return amount;
            }
        };
    }
    private NonNullList<ItemStack> slots;
    private long[] since;

    private static boolean utensil(ItemStack stack){
        return stack.getItem() instanceof KitchenTools||stack.is(HandWork.item())||MeasureTools.isTool(stack);
    }
    static void soil(ItemStack stack){
        if(!utensil(stack))return;
        var lore=stack.getOrDefault(DataComponents.LORE,ItemLore.EMPTY);
        if(!lore.lines().contains(DIRT)&&!lore.lines().contains(LEGACY_DIRT)&&lore.lines().size()<ItemLore.MAX_LINES)
            stack.set(DataComponents.LORE,lore.withLineAdded(DIRT));
    }

    boolean use(KitchenEntity kitchen,Player player){
        String id=Worktops.id(kitchen.getBlockState());
        if(!id.equals("sink")&&!id.equals("rack"))return false;
        if(!kitchen.allowed(player))return true;
        var held=player.getMainHandItem();
        return finish(kitchen,player,id.equals("sink")?sink(player,held):storage(player,held,player.getInventory().selected,false));
    }

    boolean fridge(KitchenEntity kitchen,Player player,int slot){
        if(!kitchen.allowed(player))return true;
        return finish(kitchen,player,storage(player,player.getMainHandItem(),slot,true));
    }

    ItemStack stored(int slot){
        return slots==null?ItemStack.EMPTY:slots.get(slot);
    }

    private static boolean finish(KitchenEntity kitchen,Player player,String motion){
        if(motion!=null){
            kitchen.sync();
            KitchenMotion.play(player,kitchen.getBlockPos(),motion);
        }
        return true;
    }

    private static String hint(Player player,String text){
        player.displayClientMessage(SupplyGuide.translated(text),true);
        return null;
    }

    private String sink(Player player,ItemStack held){
        String motion;
        if(Carry.loaded(held))return hint(player,"食材を移してから洗ってください");
        if(HandWork.loaded(held))return hint(player,"持っている食材を置いてから流し台を使ってください");
        var potion=held.get(DataComponents.POTION_CONTENTS);
        boolean bottle=held.is(Items.POTION)&&potion!=null&&potion.is(Potions.WATER);
        if(bottle||"water".equals(Ingredients.id(held))){
            int amount=bottle?250:(int)Ingredients.available(held);
            if(water==CAPACITY||bottle&&water+amount>CAPACITY)return hint(player,"流し台の空きが足りません · "+water+" ml");
            amount=Math.min(amount,CAPACITY-water);
            if(amount==0)return hint(player,"補給には水が1 ml以上必要です");
            if(bottle){
                if(!player.isCreative())convertOne(player,held,new ItemStack(Items.GLASS_BOTTLE));
            }else Ingredients.consume(player,amount);
            water+=amount;
            motion="pour";
        }else if(held.is(Items.BUCKET)||held.is(Items.GLASS_BOTTLE)){
            int amount=held.is(Items.BUCKET)?1000:250;
            if(water<amount)return hint(player,"水が足りません · "+amount+" ml必要 · 残り "+water+" ml");
            convertOne(player,held,held.is(Items.BUCKET)?new ItemStack(Items.WATER_BUCKET)
                :PotionContents.createItemStack(Items.POTION,Potions.WATER));
            water-=amount;
            motion="scoop";
        }else if(held.is(CookingMod.DISH.get())){
            try{
                var meal=PortableMeal.read(held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
                if(occupied(meal))return hint(player,"中身を移すか食べ終えてから洗ってください");
                if(!meal.dirtyWare().contains(meal.ware()))return hint(player,"この器はきれいです");
                if(water<WASH)return hint(player,"洗浄には水が"+WASH+" ml必要です");
                meal.apply("washware "+meal.ware().name());
                PortableMeal.write(held,KitchenEntity.afterWash(meal));
            }catch(Exception e){
                return hint(player,"器を洗えません: "+e.getMessage());
            }
            water-=WASH;
            motion="wash";
        }else if(portableCookware(held)){
            try{
                var data=held.get(DataComponents.BLOCK_ENTITY_DATA);
                if(data==null||!data.contains("CookingTable"))return hint(player,"この調理器具はきれいです");
                var table=SharedTable.load(data.copyTag().getByteArray("CookingTable"));
                var meal=table.meal();
                if(occupied(meal))return hint(player,"中身を移すか食べ終えてから洗ってください");
                if(!meal.dirtyWare().contains(meal.ware()))return hint(player,"この調理器具はきれいです");
                if(water<WASH)return hint(player,"洗浄には水が"+WASH+" ml必要です");
                meal.apply("washware "+meal.ware().name());
                var bytes=table.withMeal(KitchenEntity.afterWash(meal)).save();
                CustomData.update(DataComponents.BLOCK_ENTITY_DATA,held,tag->tag.putByteArray("CookingTable",bytes));
            }catch(Exception e){
                return hint(player,"調理器具を洗えません: "+e.getMessage());
            }
            water-=WASH;
            motion="wash";
        }else{
            var lore=held.getOrDefault(DataComponents.LORE,ItemLore.EMPTY);
            if(!utensil(held)||!lore.lines().contains(DIRT)&&!lore.lines().contains(LEGACY_DIRT))
                return hint(player,"バケツや瓶で出し入れ、使用済みの道具で洗浄");
            if(water<WASH)return hint(player,"水入りバケツで補給してください");
            var lines=new ArrayList<>(lore.lines());
            lines.remove(DIRT);
            lines.remove(LEGACY_DIRT);
            if(lines.isEmpty())held.remove(DataComponents.LORE);
            else held.set(DataComponents.LORE,new ItemLore(lines));
            water-=WASH;
            motion="wash";
        }
        player.displayClientMessage(Component.translatable("message.cooking_engine.sink_water",water,CAPACITY),true);
        return motion;
    }

    private static void convertOne(Player player,ItemStack held,ItemStack result){
        if(held.getCount()>1){
            held.shrink(1);
            player.getInventory().placeItemBackInInventory(result);
        }else player.setItemInHand(InteractionHand.MAIN_HAND,result);
    }

    private static boolean occupied(CurryModel.Meal meal){
        return meal.snapshot().activeMg()!=0||meal.holding()||meal.gripped()!=null||meal.lifted()!=null||!meal.sources().isEmpty();
    }

    private static boolean portableCookware(ItemStack stack){
        return stack.getItem() instanceof BlockItem item&&item.getBlock() instanceof KitchenBlock
            &&Worktops.portable(Worktops.id(item.getBlock().defaultBlockState()));
    }

    private String storage(Player player,ItemStack held,int slot,boolean fridge){
        var label=SupplyGuide.translated(fridge?(slot<3?"冷凍庫 −18℃":"冷蔵庫 4℃"):"道具棚").append(" #"+(slot+1)+" · ");
        long now=player.level().getGameTime();
        ItemStack stored=stored(slot);
        String preservative=Ingredients.id(held);
        boolean salt="salt".equals(CookingEngine.role(preservative==null?"":preservative));
        boolean vinegar="vinegar".equals(CookingEngine.role(preservative==null?"":preservative));
        if(fridge&&!stored.isEmpty()&&(salt||vinegar)){
            Freshness.update(stored,player,slot<3?100:5);
            if(!Freshness.perishable(stored)||Freshness.spoiled(stored))return hint(player,"新鮮な生鮮食材か料理を選んでください");
            int amount=salt?10:5;
            if(Ingredients.available(held)*held.getCount()<amount)return hint(player,"調味料が足りません："+amount+"g必要です");
            Ingredients.consume(player,amount);
            Freshness.preserve(stored,salt?"salt":"vinegar");
            player.displayClientMessage(label.append(SupplyGuide.translated(salt?"塩漬けしました":"酢漬けしました")),true);
            return "store";
        }
        if(!stored.isEmpty()){
            if(!held.isEmpty()){
                player.displayClientMessage(label.append(stored.getHoverName()).append(SupplyGuide.translated(" · 空手で取り出す")),true);
                return null;
            }
            if(fridge&&since!=null){
                long elapsed=Math.max(0,now-since[slot]);
                Freshness.update(stored,player,slot<3?100:5);
                // Packed meals carry their own physical temperature. Only raw stacks need a flag.
                Freshness.cool(stored,elapsed,slot<3);
                chill(player,stored,elapsed/20,slot<3);
                since[slot]=0;
            }
            slots.set(slot,ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND,stored);
            player.displayClientMessage(label.append(stored.getHoverName()).append(SupplyGuide.translated(" を取り出しました")),true);
            return "retrieve";
        }
        if(held.isEmpty()){
            player.displayClientMessage(label.append(SupplyGuide.translated("空き · 手に持って収納")),true);
            return null;
        }
        var data=held.get(DataComponents.BLOCK_ENTITY_DATA);
        boolean vessel=held.getItem() instanceof BlockItem block&&Worktops.hasFood(block.getBlock().defaultBlockState());
        if(held.has(DataComponents.CONTAINER)||held.has(DataComponents.BUNDLE_CONTENTS)
                ||data!=null&&(!vessel||data.contains("Items")||data.contains("Burners")))
            return hint(player,"収納容器は入れられません");
        boolean meal=data!=null&&data.contains("CookingTable")||portable(held)&&held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains("CookingMeal");
        if(fridge?(!meal&&Ingredients.id(held)==null&&!held.has(DataComponents.FOOD)):!utensil(held)){
            player.displayClientMessage(label.append(SupplyGuide.translated(fridge?"食材か料理の載った調理器具を収納できます":"調理道具を収納できます")),true);
            return null;
        }
        if(Carry.loaded(held))return hint(player,"食材を移してから収納してください");
        if(slots==null)slots=NonNullList.withSize(9,ItemStack.EMPTY);
        slots.set(slot,held);
        if(fridge){
            Freshness.deposit(held,player);
            if(since==null)since=new long[9];
            since[slot]=now;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        player.displayClientMessage(label.append(SupplyGuide.translated(fridge?"収納しました · 同じ場所を空手で選んで取り出す":"収納しました · 同じ番号の空手で取り出す")),true);
        return "store";
    }

    private static boolean portable(ItemStack stack){
        return stack.getItem() instanceof PortableMeal.Dish||stack.getItem() instanceof PortableMeal;
    }

    // Apply elapsed game time once, on retrieval. Never manufacture age for plain food items.
    private static void chill(Player player,ItemStack stack,long seconds,boolean freeze){
        if(seconds<1)return;
        int elapsed=(int)Math.min(seconds,604800);
        String mode=freeze?"freeze":"chill";
        try{
            if(portable(stack)){
                var meal=PortableMeal.read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
                if(meal.snapshot().activeMg()==0)return;
                meal.apply("store "+mode+" "+elapsed);
                var bytes=meal.save();
                Craft59.check(bytes.length<=256*1024,"調理履歴が長すぎます");
                CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putByteArray("CookingMeal",bytes));
                return;
            }
            var data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
            if(data==null||!data.contains("CookingTable"))return;
            var tag=data.copyTag();
            var table=SharedTable.load(tag.getByteArray("CookingTable"));
            if(table.snapshot().activeMg()==0)return;
            table.store(player.getStringUUID(),table.revision(),mode,elapsed);
            tag.putByteArray("CookingTable",table.save());
            tag.remove("Heating");
            stack.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tag));
        }catch(Exception e){
            LogUtils.getLogger().warn("Cannot chill stored dish",e);
            hint(player,"冷蔵処理ができなかったため元の状態で返しました");
        }
    }

    void save(CompoundTag tag,HolderLookup.Provider provider){
        if(water>0)tag.putInt("SinkWater",water);
        if(slots!=null&&slots.stream().anyMatch(s->!s.isEmpty())){
            ContainerHelper.saveAllItems(tag,slots,provider);
            if(since!=null)tag.putLongArray("StoredAt",since.clone());
        }
    }

    void load(CompoundTag tag,HolderLookup.Provider provider){
        water=Math.clamp(tag.getInt("SinkWater"),0,CAPACITY);
        slots=null;
        since=null;
        if(tag.contains("Items")){
            slots=NonNullList.withSize(9,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag,slots,provider);
            long[] times=tag.getLongArray("StoredAt");
            if(times.length==9)since=times.clone();
        }
    }
}
