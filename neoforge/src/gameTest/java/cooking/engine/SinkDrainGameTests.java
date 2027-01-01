package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class SinkDrainGameTests {
    private static final BlockPos SINK=new BlockPos(2,1,2),PAN=SINK.east(),TABLE=new BlockPos(4,1,2);

    private static KitchenEntity sink(GameTestHelper h){
        h.setBlock(SINK,Worktops.block("sink"));
        return h.getBlockEntity(SINK);
    }

    private static ItemStack drop(GameTestHelper h,BlockPos pos){
        KitchenEntity kitchen=h.getBlockEntity(pos);
        return Block.getDrops(kitchen.getBlockState(),h.getLevel(),kitchen.getBlockPos(),kitchen).getFirst();
    }

    @GameTest(template="kitchen")
    public static void capabilityDrainsMeasuredWater(GameTestHelper h){
        KitchenEntity kitchen=sink(h);
        var pos=h.absolutePos(SINK);
        var pipe=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,pos,Direction.UP);
        h.assertTrue(pipe!=null&&pipe.fill(new FluidStack(Fluids.WATER,1500),FluidAction.EXECUTE)==1500,"fill sink");
        var simulated=pipe.drain(400,FluidAction.SIMULATE);
        h.assertTrue(simulated.getAmount()==400&&kitchen.hygiene.water()==1500,"simulated drain does not mutate");
        h.assertTrue(pipe.drain(new FluidStack(Fluids.LAVA,100),FluidAction.EXECUTE).isEmpty()
                &&kitchen.hygiene.water()==1500,"only water drains");
        var drained=pipe.drain(new FluidStack(Fluids.WATER,400),FluidAction.EXECUTE);
        h.assertTrue(drained.getAmount()==400&&kitchen.hygiene.water()==1100,"executed drain is measured");
        var rest=pipe.drain(2000,FluidAction.EXECUTE);
        h.assertTrue(rest.getAmount()==1100&&kitchen.hygiene.water()==0&&pipe.getFluidInTank(0).isEmpty(),
            "drain clamps at the stored amount");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void playersExtractBucketsAndBottles(GameTestHelper h){
        KitchenEntity kitchen=sink(h);
        var pos=h.absolutePos(SINK);
        var pipe=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,pos,Direction.UP);
        pipe.fill(new FluidStack(Fluids.WATER,1750),FluidAction.EXECUTE);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.above().getCenter());

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BUCKET));
        h.useBlock(SINK,player);
        h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET)&&kitchen.hygiene.water()==750,
            "empty bucket extracts exactly 1000 ml");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BUCKET));
        h.useBlock(SINK,player);
        h.assertTrue(player.getMainHandItem().is(Items.BUCKET)&&kitchen.hygiene.water()==750,
            "short sink does not delete or partially fill a bucket");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE,2));
        h.useBlock(SINK,player);
        boolean bottled=false;
        for(var stack:player.getInventory().items){
            var contents=stack.get(DataComponents.POTION_CONTENTS);
            bottled|=stack.is(Items.POTION)&&contents!=null&&contents.is(Potions.WATER);
        }
        h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE)&&player.getMainHandItem().getCount()==1
                &&bottled&&kitchen.hygiene.water()==500,"empty bottle extracts 250 ml without deleting the rest of the stack");
        h.succeed();
    }

    private static CurryModel.Meal panMeal(boolean dirty)throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware pan");
        meal.apply("layer potato 40");
        if(dirty)meal.dispatch("p0",40000);
        return meal;
    }

    private static ItemStack packedPan(GameTestHelper h,CurryModel.Meal meal){
        h.setBlock(PAN,Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(PAN);
        pan.replace(pan.shared().withMeal(meal));
        return drop(h,PAN);
    }

    private static CurryModel.Meal meal(ItemStack stack)throws Exception{
        return SharedTable.load(stack.get(DataComponents.BLOCK_ENTITY_DATA).copyTag().getByteArray("CookingTable")).meal();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void washEmptyPortablePanWithoutDeletingFood(GameTestHelper h)throws Exception{
        KitchenEntity kitchen=sink(h);
        var pos=h.absolutePos(SINK);
        var pipe=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,pos,Direction.UP);
        pipe.fill(new FluidStack(Fluids.WATER,250),FluidAction.EXECUTE);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.above().getCenter());

        var full=packedPan(h,panMeal(false));
        player.setItemInHand(InteractionHand.MAIN_HAND,full);
        h.useBlock(SINK,player);
        h.assertTrue(meal(player.getMainHandItem()).snapshot().activeMg()==40000&&kitchen.hygiene.water()==250,
            "washing never discards food in a portable pan");

        h.setBlock(PAN,Blocks.AIR);
        var dirty=packedPan(h,panMeal(true));
        h.assertTrue(meal(dirty).dirtyWare().contains(Ware526.PAN),"test pan starts dirty");
        player.setItemInHand(InteractionHand.MAIN_HAND,dirty);
        h.useBlock(SINK,player);
        var washed=meal(player.getMainHandItem());
        h.assertTrue(washed.dirtyWare().isEmpty()&&washed.ware()==Ware526.PAN&&washed.snapshot().activeMg()==0
                &&kitchen.hygiene.water()==150,"empty dirty pan washes with exactly 100 ml");
        h.useBlock(SINK,player);
        h.assertTrue(kitchen.hygiene.water()==150,"clean pan does not spend water");
        h.succeed();
    }

    private static BlockHitResult hitAt(KitchenEntity kitchen,BlockPos pos,int x,int z){
        var block=kitchen.meal().blocks().stream()
            .filter(b->b.token()!=null&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d())
            .max(java.util.Comparator.comparingInt(b->b.y()+b.h())).orElseThrow();
        var point=new Vec3(pos.getX()+kitchen.shiftX()+(x+.5)/32.,
            pos.getY()+1+Worktops.offset(kitchen.getBlockState())+(block.y()+.5)/32.,
            pos.getZ()+kitchen.shiftZ()+(z+.5)/32.);
        return new BlockHitResult(point,Direction.UP,pos,false);
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void loadedHandParcelIsNeverWashedAway(GameTestHelper h)throws Exception{
        KitchenEntity kitchen=sink(h);
        h.setBlock(TABLE,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(TABLE);
        var meal=CurryModel.Meal.empty();
        meal.apply("layer beef 60");
        meal.apply("size p0 8 5 3");
        table.replace(table.shared().withMeal(meal));

        var tablePos=h.absolutePos(TABLE);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(tablePos.above().getCenter());
        player.setXRot(-90);
        var glove=new ItemStack(HandWork.item());
        player.setItemInHand(InteractionHand.MAIN_HAND,glove);
        h.useBlock(TABLE,player,hitAt(table,tablePos,16,16));
        player.setPos(player.getX()+3.8,player.getY(),player.getZ());
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        h.assertTrue(HandWork.loaded(glove),"test starts with a real hand parcel");

        var pipe=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,h.absolutePos(SINK),Direction.UP);
        pipe.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
        Hygiene.soil(glove);
        var before=glove.get(DataComponents.CUSTOM_DATA).copyTag().copy();
        player.setPos(h.absolutePos(SINK).above().getCenter());
        h.useBlock(SINK,player);
        var after=glove.get(DataComponents.CUSTOM_DATA).copyTag();
        h.assertTrue(HandWork.loaded(glove)&&before.equals(after)&&glove.has(DataComponents.LORE)
                &&kitchen.hygiene.water()==1000,"sink refuses a loaded hand parcel without mutating food, tool, or water");
        h.succeed();
    }
}
