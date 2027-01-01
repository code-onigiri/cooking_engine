package cooking.engine;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class UdonGameTests {
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND,OFF=InteractionHand.OFF_HAND;
    private static void click(GameTestHelper h,Player player,BlockPos pos){
        var at=h.absolutePos(pos);
        var hit=new BlockHitResult(at.getCenter().add(0,-.375,0),Direction.UP,at,false);
        player.getCooldowns().removeCooldown(player.getMainHandItem().getItem());
        var event=NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,HAND,at,hit));
        if(!event.isCanceled())h.useBlock(pos,player,hit);
    }
    private static void dose(GameTestHelper h,Player player,BlockPos pos,ItemStack measure,ItemStack ingredient,int grams){
        player.setItemInHand(HAND,measure);
        player.setItemInHand(OFF,ItemStack.EMPTY);
        for(int n=0;n<32&&MeasureTools.amount(measure)!=grams;n++){
            measure.use(h.getLevel(),player,HAND);
            player.getCooldowns().removeCooldown(measure.getItem());
        }
        h.assertTrue(MeasureTools.amount(measure)==grams,"no preset for "+grams+"g");
        player.setItemInHand(OFF,measure);
        player.setItemInHand(HAND,ingredient);
        KitchenEntity bowl=h.getBlockEntity(pos);
        long mg=bowl.meal().snapshot().activeMg();
        click(h,player,pos);
        h.assertTrue(bowl.meal().snapshot().activeMg()==mg+grams*1000,"single click must deliver exactly "+grams+"g");
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void udonFromScratch(GameTestHelper h)throws Exception{
        var bowl=new BlockPos(2,1,2);
        var board=bowl.west();var stove=bowl.east();var pot=stove.above();
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(bowl).above().getCenter());player.setXRot(-90);
        h.setBlock(bowl,CookingMod.PLACED_DISH.get());
        h.setBlock(board,Worktops.block("cutting_board"));
        h.setBlock(stove,Worktops.block("stove"));
        h.setBlock(pot,Worktops.block("large_pot"));
        h.setBlock(pot.north(),Worktops.block("sink"));
        KitchenEntity mixing=h.getBlockEntity(bowl),cutting=h.getBlockEntity(board),kettle=h.getBlockEntity(pot);
        var empty=CurryModel.Meal.empty();empty.apply("ware bowl");
        mixing.replace(mixing.shared().withMeal(empty));
        var cup=new ItemStack(MeasureTools.item("measuring_cup"));
        var spoon=new ItemStack(MeasureTools.item("measuring_spoon"));
        dose(h,player,bowl,cup,Ingredients.sample("flour"),70);
        dose(h,player,bowl,cup,Ingredients.sample("wheat"),30);
        dose(h,player,bowl,cup,new ItemStack(Items.WATER_BUCKET),45);
        var water=player.getMainHandItem();
        dose(h,player,bowl,spoon,Ingredients.sample("salt"),5);
        player.setItemInHand(OFF,ItemStack.EMPTY);
        var pin=new ItemStack(KitchenTools.item("rolling_pin"));
        player.setItemInHand(HAND,pin);
        KitchenToolGameTests.select(h,player,pin,4);click(h,player,bowl);
        KitchenToolGameTests.select(h,player,pin,1);click(h,player,bowl);
        var mixed=mixing.meal().snapshot();
        h.assertTrue(mixed.parts().size()==1&&mixed.parts().getFirst().craft().blend().noodle(3).equals("うどん"),"udon hydration");
        player.setItemInHand(HAND,new ItemStack(Items.WHITE_WOOL));click(h,player,bowl);
        h.assertTrue(!KitchenTimer.hint(mixing).isEmpty(),"cloth starts a timed rest");
        dose(h,player,pot,cup,water,200);
        click(h,player,pot);
        dose(h,player,pot,cup,player.getMainHandItem(),100);
        player.setItemInHand(OFF,ItemStack.EMPTY);
        h.assertTrue(kettle.meal().snapshot().activeMg()==500000&&!KitchenTimer.hint(mixing).isEmpty(),"prepare the pot while the dough rests");
        KitchenTimerGameTests.age(mixing,900);
        h.assertTrue(mixing.meal().snapshot().clockSeconds()>=mixed.clockSeconds()+1800,"real timer commits rest");
        player.setItemInHand(HAND,ItemStack.EMPTY);click(h,player,bowl);click(h,player,board);
        h.assertTrue(cutting.meal().snapshot().activeMg()==150000,"move dough to board");
        player.setItemInHand(HAND,pin);
        KitchenToolGameTests.select(h,player,pin,0);click(h,player,board);
        var knife=new ItemStack(KitchenTools.item("santoku"));player.setItemInHand(HAND,knife);
        KitchenToolGameTests.select(h,player,knife,2);click(h,player,board);
        var noodles=cutting.meal().snapshot();
        h.assertTrue(noodles.parts().size()>1&&noodles.parts().stream().allMatch(p->Math.abs(p.mm()-3)<.01),"3mm udon on board");
        player.setItemInHand(HAND,ItemStack.EMPTY);click(h,player,board);click(h,player,pot);
        h.assertTrue(kettle.meal().snapshot().activeMg()==650000,"all strands entered water");
        player.setItemInHand(HAND,ItemStack.EMPTY);click(h,player,stove);
        h.assertTrue(kettle.heating,"stove lit");
        for(int i=0;i<20;i++){
            for(int tick=0;tick<20;tick++)kettle.advance();
            kettle.shared(); // Wait for this heat step before advancing simulated ticks.
        }
        var cooked=kettle.meal().snapshot();
        h.assertTrue(cooked.parts().stream().filter(Noodles529::noodle).mapToLong(CookingEngine.Part::massMg).sum()>150000,"noodles absorb hot water");
        if(kettle.heating)click(h,player,stove);
        player.setItemInHand(HAND,new ItemStack(KitchenTools.item("strainer")));player.setShiftKeyDown(true);click(h,player,pot);
        var drained=kettle.meal().snapshot();
        h.assertTrue(drained.activeMg()<cooked.activeMg()&&drained.activeMg()>150000&&drained.parts().stream().noneMatch(Noodles529::broth),
            "drain free broth without losing hydrated udon");
        h.succeed();
    }
}
