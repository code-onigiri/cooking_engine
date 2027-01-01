package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class SmokeChamberGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);
    private static Player cook(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        return player;
    }
    private static void click(GameTestHelper h,Player player,ItemStack stack){
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var pos=h.absolutePos(POS);
        h.useBlock(POS,player,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
    }
    private static long nonvolatile(CookingEngine.Snapshot meal){
        return meal.parts().stream().mapToLong(p->p.massMg()-p.waterMg()).sum();
    }
    private static long water(CookingEngine.Snapshot meal){
        return meal.parts().stream().mapToLong(CookingEngine.Part::waterMg).sum();
    }
    private static long cells(CurryModel.Meal meal,String token){
        return meal.blocks().stream().filter(b->token.equals(b.token())).mapToLong(b->b.w()*b.h()*b.d()).sum();
    }
    private static int aromaPercent(String effect){
        int start=effect.lastIndexOf("香り ")+3,end=effect.indexOf('%',start);
        return Integer.parseInt(effect.substring(start,end).trim());
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void smokeReloadMassFuelAndPreservation(GameTestHelper h)throws Exception{
        h.setBlock(POS,Worktops.block("smokehouse"));
        KitchenEntity kitchen=h.getBlockEntity(POS);
        var player=cook(h);

        click(h,player,new ItemStack(Items.BEEF));
        click(h,player,new ItemStack(Items.CHICKEN));
        long inputMg=(Ingredients.grams("beef")+Ingredients.grams("chicken"))*1000L;
        h.assertTrue(player.getMainHandItem().isEmpty()&&kitchen.meal().snapshot().activeMg()==inputMg,
            "beef and chicken enter through ordinary worktop actions");
        click(h,player,new ItemStack(Items.OAK_LOG));
        h.assertTrue(player.getMainHandItem().isEmpty(),"oak fuel is consumed once");

        click(h,player,ItemStack.EMPTY);
        var provider=h.getLevel().registryAccess();
        var started=kitchen.saveCustomOnly(provider);
        h.assertTrue(started.getBoolean("SmokeRunning")&&started.getString("SmokeToken").equals("p0,p1"),"batch starts with every solid");
        int total=started.getInt("SmokeTotalTicks");
        h.assertTrue(total>0&&started.getLong("SmokeFuelMillis")==2400_000,"one oak log is stored as fuel");
        long beforeGross=kitchen.meal().snapshot().grossMg();
        long beforeNonvolatile=nonvolatile(kitchen.meal().snapshot());
        long beforeWater=water(kitchen.meal().snapshot());

        // Even with a stale timestamp, a loaded chamber receives only the tick it actually runs.
        long now=h.getLevel().getGameTime();
        started.putLong("SmokeLastTick",now-total/2L);
        h.setBlock(POS,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(POS,Worktops.block("smokehouse"));
        KitchenEntity halfway=h.getBlockEntity(POS);
        halfway.loadCustomOnly(started,provider);
        halfway.smoker.tick(halfway);
        var middle=halfway.saveCustomOnly(provider);
        h.assertTrue(middle.getBoolean("SmokeRunning")&&middle.getInt("SmokeElapsedTicks")==1,
            "chunk unload and reload give no offline process credit");
        h.assertTrue(middle.getLong("SmokeFuelMillis")==2400_000-1000,"fuel burns only for the loaded tick");

        // Forge a consistent nearly-complete state, reload it, and let one real tick finish the batch.
        middle.putInt("SmokeElapsedTicks",total-1);
        middle.putLong("SmokeFuelMillis",2400_000-(total-1)*1000L);
        middle.putLong("SmokeLastTick",now-9999);
        h.setBlock(POS,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(POS,Worktops.block("smokehouse"));
        KitchenEntity loaded=h.getBlockEntity(POS);
        loaded.loadCustomOnly(middle,provider);
        loaded.smoker.tick(loaded);
        var finished=loaded.saveCustomOnly(provider);
        h.assertFalse(finished.getBoolean("SmokeRunning"),"last loaded tick finishes the batch");
        h.assertTrue(finished.getLong("SmokeFuelMillis")==2400_000-total*1000L,"unburned fuel remains exactly");

        var after=loaded.meal().snapshot();
        h.assertTrue(nonvolatile(after)==beforeNonvolatile,"nonvolatile food mass is conserved");
        h.assertTrue(after.grossMg()==beforeGross,"removed water remains in the mass ledger");
        h.assertTrue(water(after)<beforeWater,"smoking really dries the food");
        for(String token:new String[]{"p0","p1"}){
            var season=loaded.meal().qualitySurface().season.get(token);
            h.assertTrue(season!=null&&season.aroma()>.35&&season.compound()>.2,"smoke flavor persists on "+token);
        }
        h.assertTrue(loaded.smoker.preservation(loaded.meal()).equals("smoke"),"finished meal exposes smoke preservation");

        player.setShiftKeyDown(true);
        click(h,player,ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        var held=player.getMainHandItem();
        h.assertTrue(held.is(CookingMod.HAND_FOOD.get())&&Freshness.label(held).contains(SupplyGuide.local("燻製")),
            "direct empty-hand output is preserved smoked food");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void batchSmokeUsesOneClockAndPreservesPieces(GameTestHelper h)throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware tray");
        meal.apply("layer beef 150");
        meal.apply("layer chicken 120");
        var before=meal.snapshot();
        long beefCells=cells(meal,"p0"),chickenCells=cells(meal,"p1");
        long nv=nonvolatile(before),gross=before.grossMg();
        double clock=before.clockSeconds();
        meal.apply("smoke p0,p1 1800 oak vent");
        var after=meal.snapshot();
        h.assertTrue(after.clockSeconds()-clock==1800,"two pieces share one elapsed smoking clock");
        h.assertTrue(nonvolatile(after)==nv&&after.grossMg()==gross,"batch smoke conserves caloric mass and ledger mass");
        h.assertTrue(after.vaporMg()>0&&after.discardedMg()==0,"smoke drying evaporates water instead of discarding servings");
        var beef=after.parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow();
        var chicken=after.parts().stream().filter(p->p.token().equals("p1")).findFirst().orElseThrow();
        h.assertTrue(beef.inputs().equals(java.util.List.of("beef"))&&chicken.inputs().equals(java.util.List.of("chicken")),
            "pieces keep their individual ingredient identities");
        h.assertTrue(beef.massMg()<150000&&chicken.massMg()<120000&&beef.product().equals("dried")&&chicken.product().equals("dried"),
            "each piece dries independently");
        h.assertTrue(cells(meal,"p0")>0&&cells(meal,"p0")<beefCells&&cells(meal,"p1")>0&&cells(meal,"p1")<chickenCells,
            "each piece shrinks without losing its geometry");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void airflowChangesSmokeNotMass(GameTestHelper h)throws Exception{
        var open=CurryModel.Meal.empty();
        open.apply("ware tray");
        open.apply("layer beef 150");
        open.apply("smoke p0 3600 oak open");
        var closed=CurryModel.Meal.empty();
        closed.apply("ware tray");
        closed.apply("layer beef 150");
        closed.apply("smoke p0 3600 oak closed");
        var openPart=open.snapshot().parts().getFirst();
        var closedPart=closed.snapshot().parts().getFirst();
        h.assertTrue(openPart.massMg()-openPart.waterMg()==closedPart.massMg()-closedPart.waterMg(),
            "airflow does not create or destroy nonvolatile mass");
        h.assertTrue(closed.qualitySurface().season.get("p0").aroma()>open.qualitySurface().season.get("p0").aroma(),
            "closed airflow produces heavier smoke");
        h.assertTrue(open.snapshot().grossMg()==closed.snapshot().grossMg(),"same total mass ledger");
        h.assertTrue(aromaPercent(open.effect())<=100&&aromaPercent(closed.effect())<=100,
            "feedback reports actual aroma saturation rather than unbounded exposure");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void ventClickCyclesAirflow(GameTestHelper h){
        h.setBlock(POS,Worktops.block("smokehouse"));
        KitchenEntity kitchen=h.getBlockEntity(POS);
        var player=cook(h);
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var side=new BlockHitResult(Vec3.atCenterOf(POS),Direction.NORTH,POS,false);
        h.assertTrue(kitchen.smoker.use(kitchen,player,side),"side click is consumed");
        h.assertTrue(kitchen.smoker.vent()==2&&kitchen.smoker.hint(kitchen).contains("開放"),"first side click selects open airflow");
        kitchen.smoker.use(kitchen,player,side);
        h.assertTrue(kitchen.smoker.vent()==0&&kitchen.smoker.hint(kitchen).contains("密閉"),"second side click selects closed airflow");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void embersDoNotTrapWoodType(GameTestHelper h){
        h.setBlock(POS,Worktops.block("smokehouse"));
        KitchenEntity kitchen=h.getBlockEntity(POS);
        var player=cook(h);
        var tag=new CompoundTag();
        tag.putLong("SmokeFuelMillis",1000);
        tag.putString("SmokeWood","oak");
        kitchen.smoker.load(tag);
        click(h,player,new ItemStack(Items.BIRCH_PLANKS));
        var saved=kitchen.saveCustomOnly(h.getLevel().registryAccess());
        h.assertTrue(saved.getString("SmokeWood").equals("birch")&&saved.getLong("SmokeFuelMillis")==1200_000,
            "sub-ignition embers are discarded instead of trapping the wood type");
        h.succeed();
    }
}
