package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class HandPanGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2);

    private static ItemStack loadedPan(GameTestHelper h,String script)throws Exception{
        h.setBlock(BENCH,Blocks.AIR);
        h.setBlock(BENCH,Worktops.block("frying_pan"));
        KitchenEntity kitchen=h.getBlockEntity(BENCH);
        var meal=CurryModel.Meal.empty();
        meal.apply("ware pan");
        for(String line:script.split(";"))if(!line.isBlank())meal.apply(line.strip());
        kitchen.replace(kitchen.shared().withMeal(meal));
        var stack=new ItemStack(Worktops.block("frying_pan"));
        kitchen.pack(stack,h.getLevel().registryAccess());
        return stack;
    }
    private static CurryModel.Meal meal(ItemStack stack)throws Exception{
        return SharedTable.load(stack.get(DataComponents.BLOCK_ENTITY_DATA).copyTag().getByteArray("CookingTable")).meal();
    }
    private static net.minecraft.world.entity.player.Player cook(GameTestHelper h,GameType type,ItemStack pan){
        var player=h.makeMockPlayer(type);
        player.setPos(h.absolutePos(BENCH).above(4).getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,pan);
        player.setXRot(-25);
        player.xRotO=player.getXRot();
        player.yRotO=player.getYRot();
        return player;
    }
    private static void click(net.minecraft.world.entity.player.Player player){
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player,InteractionHand.MAIN_HAND));
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void airGestureWorksInSurvivalAndCreative(GameTestHelper h)throws Exception{
        for(var type:new GameType[]{GameType.SURVIVAL,GameType.CREATIVE}){
            var pan=loadedPan(h,"scoop rice 120;size p0 12 10 3");
            long beforeMeal=meal(pan).revision();
            var player=cook(h,type,pan);
            click(player);
            var after=meal(pan);
            h.assertTrue(after.revision()>beforeMeal,"air click shakes the held pan in "+type);
            h.assertTrue(after.snapshot().activeMg()==120000,"shake preserves food mass in "+type);
            player.setShiftKeyDown(true);
            player.getCooldowns().removeCooldown(pan.getItem());
            long revision=after.revision();
            click(player);
            h.assertTrue(meal(pan).revision()==revision,"shift click only chooses the gesture in "+type);
            h.assertTrue(pan.get(DataComponents.CUSTOM_DATA).copyTag().getInt("cooking_engine:pan_mode")==1,
                "shift click selects tilt in "+type);
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void blockAimDoesNotHijackServingOrPlacement(GameTestHelper h)throws Exception{
        var pan=loadedPan(h,"scoop rice 80;size p0 10 8 3");
        long revision=meal(pan).revision();
        var player=cook(h,GameType.SURVIVAL,pan);
        player.setPos(h.absolutePos(BENCH).above(2).getCenter());
        player.setXRot(90);
        player.xRotO=90;
        var event=new PlayerInteractEvent.RightClickItem(player,InteractionHand.MAIN_HAND);
        NeoForge.EVENT_BUS.post(event);
        h.assertFalse(event.isCanceled(),"aimed block interaction remains available");
        h.assertTrue(meal(pan).revision()==revision,"aimed pan meal is unchanged");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void gestureResultSurvivesItemDataRoundTrip(GameTestHelper h)throws Exception{
        var pan=loadedPan(h,"layer beef 70;size p0 10 8 3");
        var player=cook(h,GameType.SURVIVAL,pan);
        player.yRotO=player.getYRot()-18;
        click(player);
        long mass=meal(pan).snapshot().activeMg();
        var registry=h.getLevel().registryAccess();
        var restored=ItemStack.parseOptional(registry,(net.minecraft.nbt.CompoundTag)pan.save(registry));
        h.assertTrue(ItemStack.matches(pan,restored),"loaded pan item round-trips exactly");
        var replayed=meal(restored);
        h.assertTrue(replayed.snapshot().activeMg()==mass&&replayed.qualityBlocks().equals(meal(pan).qualityBlocks()),
            "gesture replay survives item save");
        h.succeed();
    }
}
