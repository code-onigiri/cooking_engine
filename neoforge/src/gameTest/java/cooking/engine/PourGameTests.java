package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class PourGameTests {
    private static net.minecraft.world.entity.player.Player pourer(GameTestHelper h,BlockPos pos){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(pos).above().getCenter());
        player.setXRot(90);
        player.setShiftKeyDown(true);
        return player;
    }
    private static ItemStack dishWith(String food,double grams)throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware bowl");
        meal.apply("pour "+food+" "+grams);
        return PortableMeal.pack(meal,true);
    }
    private static ItemStack solidDish()throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware bowl");
        meal.apply("layer beef 100");
        return PortableMeal.pack(meal,true);
    }
    private static ItemStack potWith(String food,double grams)throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware pot");
        meal.apply("pour "+food+" "+grams);
        var stack=new ItemStack(Worktops.block("saucepan").asItem());
        var tag=new CompoundTag();
        tag.putByteArray("CookingTable",new SharedTable(meal).save());
        stack.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tag));
        return stack;
    }
    private static long heldMg(ItemStack stack){
        try{
            var block=stack.get(DataComponents.BLOCK_ENTITY_DATA);
            if(block!=null&&block.contains("CookingTable"))
                return SharedTable.load(block.copyTag().getByteArray("CookingTable")).snapshot().activeMg();
            return PortableMeal.read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)).snapshot().activeMg();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private static void tickUse(net.minecraft.world.entity.player.Player player){
        var stack=player.getUseItem();
        if(!stack.isEmpty())Carry.useTick(new LivingEntityUseItemEvent.Tick(player,stack,72000));
    }
    private static void releaseUse(net.minecraft.world.entity.player.Player player){
        var stack=player.getUseItem();
        if(!stack.isEmpty())Carry.useStop(new LivingEntityUseItemEvent.Stop(player,stack,72000));
        player.stopUsingItem();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void dressingAtRest(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity bowl=h.getBlockEntity(pos);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(bowl.getBlockPos().above().getCenter());
        cook.setXRot(-90);
        var whisk=new ItemStack(KitchenTools.item("whisk"));
        cook.setItemInHand(InteractionHand.MAIN_HAND,whisk);
        var mixture=CurryModel.Meal.empty();
        mixture.apply("layer water 120");
        mixture.apply("layer oil 25");
        bowl.replace(bowl.shared().withMeal(mixture));
        var hit=new net.minecraft.world.phys.BlockHitResult(bowl.getBlockPos().getCenter(),net.minecraft.core.Direction.UP,bowl.getBlockPos(),false);
        KitchenToolGameTests.select(h,cook,whisk,1);
        h.useBlock(pos,cook,hit);
        h.assertTrue(Flow517.dose(bowl.meal(),90,10000).size()==2,"the whisk suspends both oil and water in one pour");
        cook.getCooldowns().removeCooldown(whisk.getItem());
        KitchenToolGameTests.select(h,cook,whisk,2);
        h.useBlock(pos,cook,hit);
        h.assertTrue(!bowl.timerJobs.isEmpty(),"oil separation takes time");
        KitchenTimerGameTests.age(bowl,600);
        h.assertTrue(Flow517.dose(bowl.meal(),90,10000).equals(java.util.Map.of("p1",10000L)),"after standing the oil pours first");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void replacedDestination(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity old=h.getBlockEntity(pos);
        var player=pourer(h,pos);
        var source=potWith("water",200);
        player.setItemInHand(InteractionHand.MAIN_HAND,source);
        h.assertTrue(Carry.beginPour(old,player,528),"begin pouring");
        h.destroyBlock(pos);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity replacement=h.getBlockEntity(pos);
        h.runAfterDelay(3,()->{
            tickUse(player);
            releaseUse(player);
            h.assertTrue(replacement.meal().snapshot().activeMg()==0&&heldMg(player.getMainHandItem())==200000,
                "a replaced container cannot intercept the stream");
            h.succeed();
        });
    }
    @GameTest(template="kitchen")
    public static void angleAndOverflow(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity sink=h.getBlockEntity(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(sink.getBlockPos().above().getCenter());
        var source=CurryModel.Meal.empty();
        source.apply("ware bowl");
        source.apply("pour water 200");
        player.setItemInHand(InteractionHand.MAIN_HAND,PortableMeal.pack(source,true));
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(MeasureTools.item("measuring_cup")));
        player.setXRot(-30);
        Carry.emptyInto(sink,player,528);
        h.assertTrue(sink.meal().snapshot().activeMg()==0,"liquid below rim stays in bowl");
        player.setXRot(30);
        Carry.emptyInto(sink,player,528);
        long slow=sink.meal().snapshot().activeMg();
        h.assertTrue(slow>0&&slow<45000,"shallow angle pours a partial dose");
        player.setXRot(90);
        Carry.emptyInto(sink,player,528);
        h.assertTrue(sink.meal().snapshot().activeMg()==slow+45000,"steep pour stops at selected dose");
        var glass=CurryModel.Meal.empty();
        glass.apply("ware glass");
        glass.apply("pour water 300");
        sink.replace(sink.shared().withMeal(glass));
        Carry.emptyInto(sink,player,528);
        var remaining=PortableMeal.read(player.getMainHandItem().get(DataComponents.CUSTOM_DATA));
        h.assertTrue(sink.meal().snapshot().activeMg()==320000&&remaining.snapshot().activeMg()==200000-slow-90000,
            "20g fits in the glass, 25g spills, and 45g leaves the bowl");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void sauceFromPan(GameTestHelper h)throws Exception{
        var panPos=new BlockPos(2,1,2);
        var serving=panPos.east();
        h.setBlock(panPos,Worktops.block("frying_pan"));
        h.setBlock(serving,CookingMod.TABLE.get());
        KitchenEntity pan=h.getBlockEntity(panPos),dish=h.getBlockEntity(serving);
        pan.meal().apply("pour ketchup 60");
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(panPos).above().getCenter());
        h.useBlock(panPos,player);
        var hand=player.getMainHandItem();
        player.getCooldowns().removeCooldown(hand.getItem());
        h.useBlock(serving,player);
        var panData=hand.get(DataComponents.BLOCK_ENTITY_DATA).copyTag();
        long film=SharedTable.load(panData.getByteArray("CookingTable")).snapshot().activeMg();
        h.assertTrue(film>0&&film<60000&&dish.meal().snapshot().activeMg()+film==60000,"sauce film stays in the held pan");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("rubber_spatula")));
        h.useBlock(serving,player);
        var empty=hand.get(DataComponents.BLOCK_ENTITY_DATA).copyTag();
        h.assertTrue(SharedTable.load(empty.getByteArray("CookingTable")).snapshot().activeMg()==0&&dish.meal().snapshot().activeMg()==60000,
            "the offhand spatula recovers all remaining sauce");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void continuousReleaseBeforeFirstCommit(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity sink=h.getBlockEntity(pos);
        var player=pourer(h,pos);
        player.setItemInHand(InteractionHand.MAIN_HAND,dishWith("water",200));
        var absolute=h.absolutePos(pos);
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(absolute),net.minecraft.core.Direction.UP,absolute,false);
        h.useBlock(pos,player,hit);
        var held=player.getMainHandItem();
        h.assertTrue(player.isUsingItem()&&Carry.pouring(player,held),"shift-hold on the receiving top starts a continuous pour");
        // Skim just above the lip angle (51 degrees), not a fully inverted vessel.
        player.setPos(absolute.getX()+.5,absolute.getY()+1.36-player.getEyeHeight(),absolute.getZ()-1.15);
        player.setXRot(12);
        h.onEachTick(()->tickUse(player));
        h.runAtTickTime(4,()->{
            h.assertTrue(sink.meal().snapshot().activeMg()==0&&player.isUsingItem(),"no premature chunk");
            releaseUse(player);
        });
        h.runAtTickTime(6,()->{
            long moved=sink.meal().snapshot().activeMg(),left=heldMg(player.getMainHandItem());
            h.assertTrue(moved>=10&&moved<1000,"releasing before the first ten-tick chunk still lands the partial stream");
            h.assertTrue(moved+left==200000,"partial continuous pour conserves mass without duplicating the held bowl");
            h.assertTrue(!Carry.pouring(player,held),"release removes the continuous pour session");
            h.succeed();
        });
    }

    @GameTest(template="kitchen")
    public static void dryBowlShiftTapStillTransfersWithoutUseLock(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity sink=h.getBlockEntity(pos);
        var player=pourer(h,pos);
        player.setItemInHand(InteractionHand.MAIN_HAND,solidDish());
        var absolute=h.absolutePos(pos);
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(absolute),net.minecraft.core.Direction.UP,absolute,false);
        h.useBlock(pos,player,hit);
        h.assertTrue(!player.isUsingItem()&&!Carry.pouring(player,player.getMainHandItem()),"a dry bowl uses the existing tap transfer rather than starting continuous use");
        h.assertTrue(sink.meal().snapshot().activeMg()==100000&&heldMg(player.getMainHandItem())==0,
            "the dry solid bowl still taps all of its food onto the table");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void continuousPotPourFollowsViscosity(GameTestHelper h)throws Exception{
        var firstPos=new BlockPos(2,1,2);
        var secondPos=firstPos.east();
        h.setBlock(firstPos,CookingMod.TABLE.get());
        h.setBlock(secondPos,CookingMod.TABLE.get());
        KitchenEntity first=h.getBlockEntity(firstPos),second=h.getBlockEntity(secondPos);
        var player=pourer(h,firstPos);
        var water=potWith("water",200);
        var honey=potWith("jp03022",60);
        player.setItemInHand(InteractionHand.MAIN_HAND,water);
        h.assertTrue(Carry.beginPour(first,player,528),"water pot starts pouring");
        h.onEachTick(()->tickUse(player));
        h.runAtTickTime(12,()->{
            releaseUse(player);
            player.setPos(h.absolutePos(secondPos).above().getCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND,honey);
            h.assertTrue(Carry.beginPour(second,player,528),"honey pot starts pouring");
        });
        h.runAtTickTime(24,()->releaseUse(player));
        h.runAtTickTime(26,()->{
            long waterMoved=first.meal().snapshot().activeMg(),honeyMoved=second.meal().snapshot().activeMg();
            h.assertTrue(waterMoved>0&&honeyMoved>0&&waterMoved>honeyMoved*3,"thin water pours much faster than honey over the same held time");
            h.assertTrue(waterMoved+heldMg(water)==200000,"pot block entity data keeps water mass exact");
            h.assertTrue(honeyMoved+heldMg(honey)==60000,"pot block entity data keeps honey mass exact");
            h.succeed();
        });
    }

    @GameTest(template="kitchen")
    public static void continuousPourStopsAtFullWithoutSpilling(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity sink=h.getBlockEntity(pos);
        var glass=CurryModel.Meal.empty();
        glass.apply("ware glass");
        glass.apply("pour water 319.95");
        sink.replace(sink.shared().withMeal(glass));
        var player=pourer(h,pos);
        player.setItemInHand(InteractionHand.MAIN_HAND,dishWith("water",200));
        h.assertTrue(Carry.beginPour(sink,player,528),"continuous pour starts below capacity");
        h.onEachTick(()->tickUse(player));
        h.runAtTickTime(13,()->{
            long inGlass=sink.meal().snapshot().activeMg(),left=heldMg(player.getMainHandItem());
            h.assertTrue(inGlass==320000,"continuous pouring stops exactly at glass capacity");
            h.assertTrue(inGlass+left==519950,"capacity clamp conserves every milligram");
            h.assertTrue(!player.isUsingItem()&&!Carry.pouring(player,player.getMainHandItem()),"a full receiving vessel stops the held pour");
            h.succeed();
        });
    }
}
