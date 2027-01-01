package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class HygieneGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);
    @GameTest(template="kitchen")
    public static void sinkInlet(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(POS);
        player.setPos(pos.above().getCenter());
        h.setBlock(POS,Worktops.block("sink"));
        KitchenEntity sink=h.getBlockEntity(POS);
        var hand=InteractionHand.MAIN_HAND;
        player.setItemInHand(hand,PotionContents.createItemStack(Items.POTION,Potions.WATER));
        h.useBlock(POS,player);
        h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE)&&sink.hygiene.water()==250,"water bottle and empty glass");
        player.setItemInHand(hand,new ItemStack(Ingredients.item("water")));
        h.useBlock(POS,player);
        h.assertTrue(player.getMainHandItem().isEmpty()&&sink.hygiene.water()==1250,"ingredient water");
        player.setItemInHand(hand,new ItemStack(Items.WATER_BUCKET));
        Ingredients.consume(player,50);
        h.useBlock(POS,player);
        h.assertTrue(sink.hygiene.water()==2200&&player.getMainHandItem().isEmpty(),"remaining bucket portion");
        var water=new FluidStack(Fluids.WATER,1000);
        for(var side:Direction.values()){
            var pipe=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,pos,side);
            h.assertTrue(pipe!=null&&pipe.fill(water,FluidAction.SIMULATE)==800&&sink.hygiene.water()==2200,"simulate "+side);
            h.assertTrue(pipe.fill(new FluidStack(Fluids.LAVA,100),FluidAction.EXECUTE)==0,"water only");
        }
        var inlet=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,pos,Direction.DOWN);
        h.assertTrue(inlet.fill(water,FluidAction.EXECUTE)==800&&inlet.fill(water,FluidAction.EXECUTE)==0,"pipe capacity");
        player.setItemInHand(hand,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(POS,player);
        h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET)&&sink.getUpdateTag(h.getLevel().registryAccess()).getInt("SinkWater")==3000,"full sink retains bucket and syncs");
        var knife=new ItemStack(KitchenTools.item("santoku"));
        Hygiene.soil(knife);
        player.setItemInHand(hand,knife);
        h.useBlock(POS,player);
        h.assertTrue(inlet.getFluidInTank(0).getAmount()==2900&&!knife.has(DataComponents.LORE),"wash with piped water");
        player.setItemInHand(hand,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(POS,player);
        h.assertTrue(Ingredients.available(player.getMainHandItem())==900&&sink.hygiene.water()==3000,"keep unused water");
        knife.set(DataComponents.LORE,net.minecraft.world.item.component.ItemLore.EMPTY.withLineAdded(
            net.minecraft.network.chat.Component.literal("使用済み · 流し台で洗浄")));
        player.setItemInHand(hand,knife);
        h.useBlock(POS,player);
        h.assertTrue(!knife.has(DataComponents.LORE)&&sink.hygiene.water()==2900,"wash pre-localization tool");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void washDishes(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        h.setBlock(POS,Worktops.block("sink"));
        KitchenEntity sink=h.getBlockEntity(POS);
        var hand=InteractionHand.MAIN_HAND;
        for(var ware:new Ware526[]{Ware526.PLATE,Ware526.BOWL}){
            var meal=CurryModel.Meal.empty();
            meal.apply("ware "+ware.name());
            meal.apply("layer potato 40");
            var full=PortableMeal.pack(meal,true);
            meal.dispatch("p0",40000);
            var dirty=PortableMeal.pack(meal,true);
            if(sink.hygiene.water()==0){
                player.setItemInHand(hand,dirty.copy());
                h.useBlock(POS,player);
                h.assertTrue(ItemStack.matches(player.getMainHandItem(),dirty),"dry sink keeps dirt");
                player.setItemInHand(hand,new ItemStack(Items.WATER_BUCKET));
                h.useBlock(POS,player);
            }
            int before=sink.hygiene.water();
            player.setItemInHand(hand,full.copy());
            h.useBlock(POS,player);
            h.assertTrue(ItemStack.matches(player.getMainHandItem(),full)&&sink.hygiene.water()==before,"do not discard food");
            player.setItemInHand(hand,dirty);
            h.useBlock(POS,player);
            h.useBlock(POS,player);
            var held=player.getMainHandItem();
            var clean=PortableMeal.read(held.get(DataComponents.CUSTOM_DATA));
            h.assertTrue(held.is(CookingMod.DISH.get())&&clean.ware()==ware&&Worktops.clearForWare(clean)
                    &&sink.hygiene.water()==before-100,"wash once and keep the vessel");
            clean.apply("layer potato 40");
            h.assertTrue(clean.snapshot().activeMg()==40000,"reuse washed dish");
        }
        h.succeed();
    }
    private static ItemStack drop(GameTestHelper h,BlockPos pos){
        KitchenEntity k=h.getBlockEntity(pos);
        return Block.getDrops(k.getBlockState(),h.getLevel(),k.getBlockPos(),k).getFirst();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void washAndRack(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        h.setBlock(POS,Worktops.block("sink"));
        h.setBlock(POS.east(),Worktops.block("rack"));
        var tool=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"santoku")));
        Hygiene.soil(tool);
        player.setItemInHand(InteractionHand.MAIN_HAND,tool);
        h.useBlock(POS,player);
        h.assertTrue(tool.has(DataComponents.LORE),"dry sink cannot clean a dirty knife");
        h.useBlock(POS.east(),player);
        h.assertTrue(player.getMainHandItem().isEmpty(),"rack accepts tool");
        var rack=drop(h,POS.east());
        h.setBlock(POS.east(),Blocks.AIR);
        h.setBlock(POS.east(),Worktops.block("rack"));
        KitchenEntity restored=h.getBlockEntity(POS.east());
        restored.loadCustomOnly(rack.get(DataComponents.BLOCK_ENTITY_DATA).copyTag(),h.getLevel().registryAccess());
        player.getInventory().selected=1;
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(POS,player);
        h.assertTrue(player.getInventory().countItem(Items.BUCKET)==1,"return one bucket");
        player.getInventory().selected=0;
        // The empty bucket can land in the first free hotbar slot.
        if(player.getMainHandItem().is(Items.BUCKET))player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        h.useBlock(POS.east(),player);
        h.assertTrue(ItemStack.matches(tool,player.getMainHandItem()),"rack drop preserves dirty knife");
        h.useBlock(POS,player);
        h.useBlock(POS,player);
        KitchenEntity sink=h.getBlockEntity(POS);
        h.assertTrue(!player.getMainHandItem().has(DataComponents.LORE)&&sink.saveCustomOnly(h.getLevel().registryAccess()).getInt("SinkWater")==900,"only a dirty tool costs water");
        h.succeed();
    }

    private static BlockHitResult front(GameTestHelper h,int x,int y){
        var pos=h.absolutePos(POS);
        return new BlockHitResult(pos.getCenter().add((x-8)/16.,(y-8)/16.,-.5),Direction.NORTH,pos,false);
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void coldStorage(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).north().getCenter());
        h.setBlock(POS,Worktops.block("fridge"));
        h.setBlock(POS.east(),Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(POS.east()),fridge=h.getBlockEntity(POS);
        var hand=InteractionHand.MAIN_HAND;
        player.setItemInHand(hand,new ItemStack(Items.BEEF));
        pan.act(player,pan.version(),"harvest");
        pan.act(player,pan.version(),"pan p0 sear 70 230");
        var cooked=pan.meal().snapshot();
        var dish=PortableMeal.pack(pan.meal(),true);
        var food=PortableMeal.pack(pan.meal(),false);
        var vessel=drop(h,POS.east());
        h.setBlock(POS.east(),Blocks.AIR);
        var top=front(h,12,13);
        var center=front(h,8,8);
        var bottom=front(h,4,3);
        var fruit=front(h,8,13);
        player.setItemInHand(hand,vessel);
        h.useBlock(POS,player,top);
        h.assertTrue(player.getMainHandItem()==vessel&&fridge.hygiene.stored(0).isEmpty(),"first click only opens door");
        h.useBlock(POS,player,top);
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(vessel,fridge.hygiene.stored(0)),"pan on upper left");
        player.setItemInHand(hand,dish);
        h.useBlock(POS,player,top);
        h.assertTrue(player.getMainHandItem()==dish&&ItemStack.matches(vessel,fridge.hygiene.stored(0)),"occupied shelf cannot be overwritten");
        h.useBlock(POS,player,center);
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(dish,fridge.hygiene.stored(4)),"dish in middle");
        player.setItemInHand(hand,food);
        h.useBlock(POS,player,bottom);
        h.assertTrue(fridge.cupboard.drawer(),"lower shelf pulls the vegetable bin out");
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(food,fridge.hygiene.stored(8)),"hand food on lower right");
        var nested=drop(h,POS);
        player.setItemInHand(hand,nested);
        h.useBlock(POS,player,fruit);
        h.assertTrue(player.getMainHandItem()==nested&&fridge.hygiene.stored(1).isEmpty(),"cannot nest a loaded fridge");
        player.setItemInHand(hand,new ItemStack(Items.APPLE,9));
        h.useBlock(POS,player,fruit);
        h.assertTrue(player.getMainHandItem().isEmpty(),"store whole stack");
        h.useBlock(POS,player,front(h,0,8));
        h.assertFalse(fridge.cupboard.drawer(),"closing the fridge seats the vegetable bin");
        h.useBlock(POS,player,fruit);
        h.assertTrue(player.getMainHandItem().isEmpty()&&!fridge.hygiene.stored(1).isEmpty(),"frame closes door; empty hand reopens without taking food");
        var packed=drop(h,POS);
        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("fridge"));
        KitchenEntity restored=h.getBlockEntity(POS);
        restored.loadCustomOnly(packed.get(DataComponents.BLOCK_ENTITY_DATA).copyTag(),h.getLevel().registryAccess());
        h.useBlock(POS,player,fruit);
        h.runAfterDelay(25,()->{
            h.useBlock(POS,player,fruit);
            h.assertTrue(player.getMainHandItem().is(Items.APPLE)&&player.getMainHandItem().getCount()==9&&!Freshness.spoiled(player.getMainHandItem()),"return the full fresh stack");
            player.getInventory().selected=1;
            h.useBlock(POS,player,fruit);
            h.assertTrue(player.getMainHandItem().isEmpty(),"stack cannot be retrieved twice");
            h.useBlock(POS,player,top);
            h.setBlock(POS.east(),Worktops.block("frying_pan"));
            KitchenEntity coldPan=h.getBlockEntity(POS.east());
            coldPan.loadCustomOnly(player.getMainHandItem().get(DataComponents.BLOCK_ENTITY_DATA).copyTag(),h.getLevel().registryAccess());
            var frame=coldPan.meal().snapshot();
            h.assertTrue(frame.activeMg()==cooked.activeMg()&&frame.clockSeconds()>=cooked.clockSeconds()+1,"chill pan without losing mass");
            for(var hit:new BlockHitResult[]{center,bottom}){
                player.getInventory().selected++;
                h.useBlock(POS,player,hit);
                try{
                    var meal=PortableMeal.read(player.getMainHandItem().get(DataComponents.CUSTOM_DATA)).snapshot();
                    h.assertTrue(meal.activeMg()==cooked.activeMg()&&meal.clockSeconds()==frame.clockSeconds(),"same elapsed chill for plated and handheld meals");
                }catch(Exception e){throw new AssertionError(e);}
            }
            h.succeed();
        });
    }
}
