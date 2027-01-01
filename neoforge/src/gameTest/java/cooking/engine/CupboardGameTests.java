package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class CupboardGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);

    // Front face of a north-facing cabinet: u=16-x across, v=y up, both in pixels.
    private static BlockHitResult front(GameTestHelper h,int x,int y){
        var pos=h.absolutePos(POS);
        return new BlockHitResult(pos.getCenter().add((x-8)/16.,(y-8)/16.,-.5),Direction.NORTH,pos,false);
    }

    private static ItemStack knife(){
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"santoku")));
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cupboardDoorShelvesAndDrawer(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).north().getCenter());
        h.setBlock(POS,Worktops.block("cupboard"));
        KitchenEntity cupboard=h.getBlockEntity(POS);
        var hand=InteractionHand.MAIN_HAND;
        var shelf=front(h,8,12);
        var dish=new ItemStack(CookingMod.DISH.get());
        player.setItemInHand(hand,dish.copy());
        h.useBlock(POS,player,shelf);
        h.assertTrue(CabinetBlock.open(cupboard.getBlockState())&&!player.getMainHandItem().isEmpty()
                &&cupboard.cupboard.item(1).isEmpty(),"first click only opens the door");
        h.useBlock(POS,player,shelf);
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(dish,cupboard.cupboard.item(1)),"dish stored on top shelf");
        h.useBlock(POS,player,shelf);
        h.assertTrue(ItemStack.matches(dish,player.getMainHandItem())&&cupboard.cupboard.item(1).isEmpty(),
                "empty-hand click on the same shelf retrieves the exact dish");
        h.useBlock(POS,player,shelf);
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(dish,cupboard.cupboard.item(1)),
                "same shelf accepts the returned dish");
        var knife=knife();
        player.setItemInHand(hand,knife);
        h.useBlock(POS,player,shelf);
        h.assertTrue(player.getMainHandItem().is(knife.getItem())&&ItemStack.matches(dish,cupboard.cupboard.item(1)),"occupied shelf never overwritten");
        h.useBlock(POS,player,front(h,8,8));
        h.assertTrue(player.getMainHandItem().isEmpty()&&ItemStack.matches(knife,cupboard.cupboard.item(4)),"tool stored on middle shelf");
        player.setItemInHand(hand,new ItemStack(Items.IRON_INGOT));
        h.useBlock(POS,player,front(h,4,12));
        h.assertTrue(player.getMainHandItem().is(Items.IRON_INGOT)&&cupboard.cupboard.item(2).isEmpty(),"only dishes and tools fit");
        player.setItemInHand(hand,ItemStack.EMPTY);
        var drawer=front(h,8,5);
        var handle=front(h,8,3);
        h.useBlock(POS,player,drawer);
        h.assertTrue(!cupboard.cupboard.drawer(),"closed drawer hides its slots");
        h.useBlock(POS,player,handle);
        h.assertTrue(cupboard.cupboard.drawer(),"empty hand on handle pulls drawer");
        var p=cupboard.getBlockPos();
        var ray=cupboard.getBlockState().getShape(h.getLevel(),p).clip(
            p.getCenter().add(0,1,-.65),p.getCenter().add(0,-1,-.65),p);
        h.assertTrue(ray!=null&&ray.getDirection()==Direction.UP&&CabinetBlock.control(cupboard.getBlockState(),ray)==7,
            "looking down into the extended drawer selects the middle slot");
        player.setItemInHand(hand,knife());
        h.useBlock(POS,player,ray);
        h.assertTrue(player.getMainHandItem().isEmpty()&&cupboard.cupboard.item(7).getCount()==1,"tool stored in drawer slot");
        h.useBlock(POS,player,handle);
        h.assertTrue(!cupboard.cupboard.drawer(),"second handle click pushes drawer back");
        h.useBlock(POS,player,drawer);
        h.assertTrue(cupboard.cupboard.item(7).getCount()==1&&player.getMainHandItem().isEmpty(),"shut drawer keeps contents inside");
        h.useBlock(POS,player,handle);
        h.useBlock(POS,player,drawer);
        h.assertTrue(player.getMainHandItem().is(knife().getItem())&&cupboard.cupboard.item(7).isEmpty(),"drawer returns the exact tool");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cupboardSurvivesSaveAndRemoval(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).north().getCenter());
        h.setBlock(POS,Worktops.block("cupboard"));
        KitchenEntity cupboard=h.getBlockEntity(POS);
        var hand=InteractionHand.MAIN_HAND;
        h.useBlock(POS,player,front(h,12,12));
        player.setItemInHand(hand,new ItemStack(CookingMod.DISH.get()));
        h.useBlock(POS,player,front(h,12,12));
        h.useBlock(POS,player,front(h,8,3));
        var knife=knife();
        player.setItemInHand(hand,knife);
        h.useBlock(POS,player,front(h,4,5));
        h.assertTrue(ItemStack.matches(new ItemStack(CookingMod.DISH.get()),cupboard.cupboard.item(0))
                &&ItemStack.matches(knife,cupboard.cupboard.item(8))&&cupboard.cupboard.drawer(),"loaded before save");
        var packed=Block.getDrops(cupboard.getBlockState(),h.getLevel(),h.absolutePos(POS),cupboard).getFirst();
        h.setBlock(POS,Blocks.AIR);
        h.setBlock(POS,Worktops.block("cupboard"));
        KitchenEntity restored=h.getBlockEntity(POS);
        restored.loadCustomOnly(packed.get(DataComponents.BLOCK_ENTITY_DATA).copyTag(),h.getLevel().registryAccess());
        h.assertTrue(restored.cupboard.drawer(),"drawer state survives packing");
        h.assertTrue(restored.cupboard.item(0).is(CookingMod.DISH.get())&&ItemStack.matches(knife,restored.cupboard.item(8)),"no item lost through removal");
        player.setItemInHand(hand,ItemStack.EMPTY);
        h.useBlock(POS,player,front(h,4,5));
        h.assertTrue(ItemStack.matches(knife,player.getMainHandItem()),"restored drawer still hands items back");
        player.setItemInHand(hand,ItemStack.EMPTY);
        h.useBlock(POS,player,front(h,12,12));
        h.useBlock(POS,player,front(h,12,12));
        h.assertTrue(player.getMainHandItem().is(CookingMod.DISH.get()),"restored shelf still hands items back");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void ovenControlRegions(GameTestHelper h){
        h.setBlock(POS,Worktops.block("oven"));
        KitchenEntity oven=h.getBlockEntity(POS);
        var state=oven.getBlockState();
        var pos=h.absolutePos(POS);
        // Legacy buttons keep their centers at u=3/8/13, mode and preheat sit between them.
        h.assertTrue(CabinetBlock.control(state,at(pos,8,13.12))==1,"start button at u8");
        h.assertTrue(CabinetBlock.control(state,at(pos,3,13.12))==0,"minus at u3");
        h.assertTrue(CabinetBlock.control(state,at(pos,13,13.12))==2,"plus at u13");
        h.assertTrue(CabinetBlock.control(state,at(pos,5.5,13.12))==4,"heater mode between minus and start");
        h.assertTrue(CabinetBlock.control(state,at(pos,10.5,13.12))==5,"preheat between start and plus");
        h.succeed();
    }

    private static BlockHitResult at(BlockPos pos,double u,double v){
        // u=16-x, so x=16-u; north face sits half a block in front of center.
        return new BlockHitResult(pos.getCenter().add((8-u)/16.,(v-8)/16.,-.5),Direction.NORTH,pos,false);
    }
}
