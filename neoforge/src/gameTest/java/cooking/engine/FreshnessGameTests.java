package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class FreshnessGameTests {
    @GameTest(template="kitchen")
    public static void freezerToWorktop(GameTestHelper h){
        var pos=new BlockPos(2,1,2);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(pos).above().getCenter());
        h.setBlock(pos,Worktops.block("fridge"));
        h.setBlock(pos.east(),Worktops.block("cutting_board"));
        KitchenEntity fridge=h.getBlockEntity(pos),board=h.getBlockEntity(pos.east());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        fridge.hygiene.fridge(fridge,player,0);
        var registry=h.getLevel().registryAccess();
        var tag=fridge.saveCustomOnly(registry);
        var when=tag.getLongArray("StoredAt");
        when[0]=h.getLevel().getGameTime()-1200;
        tag.putLongArray("StoredAt",when);
        fridge.loadCustomOnly(tag,registry);
        fridge.hygiene.fridge(fridge,player,0);
        h.assertTrue(Freshness.frozen(player.getMainHandItem()),"stored meat must not instantly thaw on pickup");
        player.startUsingItem(InteractionHand.MAIN_HAND);
        h.assertFalse(player.isUsingItem(),"frozen meat cannot be eaten directly");
        h.assertTrue(Ingredients.whole(player.getMainHandItem())==null,"raw processing waits for thaw");
        h.useBlock(pos.east(),player);
        var meal=board.meal().snapshot();
        h.assertTrue(player.getMainHandItem().isEmpty()&&meal.activeMg()==150000&&meal.parts().getFirst().tempC()<0,
            "one frozen portion reaches the board below zero");
        board.advance();
        h.assertTrue(!KitchenTimer.hint(board).isEmpty(),"putting frozen meat on a worktop starts thawing");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void interruptedCooling(GameTestHelper h){
        var stack=Ingredients.sample("beef");
        Freshness.cool(stack,700,true);
        h.assertFalse(Freshness.frozen(stack),"partial freezing does not lock food");
        Freshness.cool(stack,200,false);
        Freshness.cool(stack,700,true);
        h.assertTrue(Freshness.frozen(stack),"cold time follows the same stack across shelves");
        Freshness.cool(stack,1199,false);
        h.assertTrue(Freshness.frozen(stack),"not yet thawed");
        Freshness.cool(stack,1,false);
        h.assertTrue(!Freshness.frozen(stack)&&Ingredients.whole(stack).equals("beef"),"fully thawed food is usable");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void spoilageAndPreservation(GameTestHelper helper) {
        var spoiled=Ingredients.sample("beef");
        Freshness.elapsed(spoiled,8L*24000,1,8L*24000);
        helper.assertTrue(Freshness.spoiled(spoiled),"unpreserved meat spoils");
        helper.assertTrue(Ingredients.id(spoiled)==null,"spoiled food cannot be consumed as an ingredient");

        var preserved=Ingredients.sample("beef");
        Freshness.preserve(preserved,"salt");
        Freshness.elapsed(preserved,8L*24000,1,8L*24000);
        helper.assertTrue(!Freshness.spoiled(preserved),"salt slows spoilage");
        var clock=new Freshness();
        helper.assertTrue(clock.running(100,false)==100&&clock.running(9000,true)==100&&clock.running(9020,true)==120,"disabled time is excluded");
        var frozen=Ingredients.sample("beef");
        Freshness.elapsed(frozen,90L*24000,100,90L*24000);
        helper.assertFalse(Freshness.spoiled(frozen),"freezer protects meat");
        helper.succeed();
    }
}
