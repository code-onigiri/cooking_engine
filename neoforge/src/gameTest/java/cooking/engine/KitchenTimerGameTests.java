package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class KitchenTimerGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);

    static void age(KitchenEntity kitchen,long ticks){
        for(var job:kitchen.timerJobs){
            job.last-=ticks;
            job.finish-=ticks;
        }
        kitchen.advance();
    }

    private static KitchenEntity board(GameTestHelper h){
        h.setBlock(POS,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(POS,Worktops.block("cutting_board"));
        return h.getBlockEntity(POS);
    }
    private static net.minecraft.world.entity.player.Player cook(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        player.setXRot(-90);
        return player;
    }
    private static void put(net.minecraft.world.entity.player.Player player,KitchenEntity kitchen,String method,String food,double grams,int x,int z)throws Exception{
        kitchen.shared().put(player.getStringUUID(),kitchen.version(),method,food,grams,x,z);
    }

    @GameTest(template="kitchen")
    public static void doughRestSurvivesReload(GameTestHelper h)throws Exception{
        var kitchen=board(h);
        var player=cook(h);
        put(player,kitchen,"layer","wheat",100,12,16);
        put(player,kitchen,"pour","water",55,20,16);
        h.assertTrue(kitchen.perform(player,kitchen.version(),"knead p0,p1 60"),"knead dough");
        h.assertTrue(kitchen.perform(player,kitchen.version(),"dough p0 rest 60 20"),"rest starts as a timer");
        h.assertTrue(kitchen.timerJobs.size()==1&&!KitchenTimer.hint(kitchen).isEmpty(),"rest is pending with HUD text");
        h.assertTrue(!kitchen.shared().effect().contains("休ませた"),"rest does not apply instantly");
        h.assertTrue(!kitchen.perform(player,kitchen.version(),"dough p0 rest 60 20"),"duplicate rest is rejected");
        var saved=kitchen.saveCustomOnly(h.getLevel().registryAccess());
        kitchen=board(h);
        kitchen.loadCustomOnly(saved,h.getLevel().registryAccess());
        h.assertTrue(kitchen.timerJobs.size()==1,"timer survives reload");
        age(kitchen,1000);
        h.assertTrue(kitchen.timerJobs.isEmpty()&&kitchen.shared().effect().contains("休ませた"),"elapsed clock finishes rest after reload");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void soakingAllowsOtherWorkButNotTargetMutation(GameTestHelper h)throws Exception{
        var kitchen=board(h);
        var player=cook(h);
        put(player,kitchen,"layer","jp04023",40,10,16);
        put(player,kitchen,"pour","water",60,20,16);
        h.assertTrue(kitchen.perform(player,kitchen.version(),"process p0,p1 soak 90"),"soak starts as a timer");
        h.assertTrue(!partProduct(kitchen,"p0").equals("soaked"),"soak is not instant");
        put(player,kitchen,"layer","salt",2,27,16);
        kitchen.advance();
        h.assertTrue(kitchen.timerJobs.size()==1,"unrelated work keeps the timer running");
        kitchen.shared().shape(player.getStringUUID(),kitchen.version(),"divide p0 2 x");
        age(kitchen,1000);
        h.assertTrue(kitchen.timerJobs.isEmpty()&&!partProduct(kitchen,"p0").equals("soaked"),"changed target cancels stale soaking");
        h.succeed();
    }
    private static String partProduct(KitchenEntity kitchen,String token){
        return kitchen.meal().snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow().product();
    }

    @GameTest(template="kitchen")
    public static void frozenSideDishStartsThawOnFirstAdvance(GameTestHelper h)throws Exception{
        h.setBlock(POS,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(POS,CookingMod.PLACED_DISH.get());
        KitchenEntity root=h.getBlockEntity(POS);
        var meal=CurryModel.Meal.empty();
        meal.apply("layer beef 100 16 16");
        meal.apply("store freeze 3600");
        root.addDish(0x0808,meal);
        var dish=root.others.getFirst();
        root.advance();
        h.assertTrue(dish.timerJobs.size()==1&&!KitchenTimer.hint(dish).isEmpty(),"first tick starts thaw on an attached dish");
        age(dish,4000);
        var part=dish.meal().snapshot().parts().getFirst();
        h.assertTrue(part.centerC()>0&&part.surfaceC()>0,"timed thaw warms frozen beef above zero");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void roomStorageAgesInRealTime(GameTestHelper h)throws Exception{
        var kitchen=board(h);
        var player=cook(h);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        kitchen.act(player,kitchen.version(),"harvest");
        double before=kitchen.meal().snapshot().clockSeconds();
        h.assertTrue(kitchen.perform(player,kitchen.version(),"store room 60"),"room storage starts as a timer");
        h.assertTrue(kitchen.meal().snapshot().clockSeconds()==before,"room storage is not instant");
        age(kitchen,1000);
        h.assertTrue(kitchen.timerJobs.isEmpty()&&kitchen.meal().snapshot().clockSeconds()>=before+59,"room storage applies elapsed aging");
        h.succeed();
    }
}
