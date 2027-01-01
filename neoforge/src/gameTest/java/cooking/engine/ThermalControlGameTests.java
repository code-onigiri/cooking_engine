package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class ThermalControlGameTests {
    private static final BlockPos BASE=new BlockPos(2,1,2);

    private static long waterMg(CookingEngine.Snapshot frame){
        long water=0;
        for(var p:frame.parts())water+=p.waterMg();
        return water;
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void ovenPreheatPersistenceAndElements(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("oven"));
        KitchenEntity oven=h.getBlockEntity(BASE);
        h.assertFalse(Appliance.toggle(oven,player),"ordinary empty oven start still rejects");
        h.assertTrue(Appliance.ovenElement(oven,player,ThermalControl.UPPER),"select upper heat before saving");
        h.assertTrue(Appliance.preheat(oven,player),"explicit empty preheat");
        for(int i=0;i<80;i++)oven.advance();
        h.assertTrue(oven.thermal.cavityC()>30&&oven.meal().snapshot().activeMg()==0,"empty cavity actually preheats");
        h.assertTrue(oven.thermal.status(oven).contains("Preheating"),"preheat status is visible");
        oven.thermal.capturePreheat(oven.ovenC);
        var saved=oven.saveCustomOnly(h.getLevel().registryAccess());
        h.assertTrue(Appliance.preheat(oven,player)&&!oven.heating,"preheat toggles off");
        h.setBlock(BASE,Blocks.AIR);
        h.setBlock(BASE,Worktops.block("oven"));
        KitchenEntity restored=h.getBlockEntity(BASE);
        restored.loadCustomOnly(saved,h.getLevel().registryAccess());
        h.assertTrue(restored.thermal.preheating()&&restored.thermal.cavityC()>30
                &&restored.thermal.preheatBoost()>0&&restored.thermal.mode()==ThermalControl.UPPER,
            "preheat credit, cavity heat and mode persist");
        h.assertTrue(restored.thermal.status(restored).contains("Top heat"),"cold oven still reports its mode");

        BlockPos hotPos=BASE.west(2),coldPos=BASE.east(2);
        h.setBlock(hotPos,Worktops.block("oven"));
        h.setBlock(coldPos,Worktops.block("oven"));
        KitchenEntity hot=h.getBlockEntity(hotPos),cold=h.getBlockEntity(coldPos);
        h.assertTrue(Appliance.preheat(hot,player),"preheat continuing oven");
        for(int i=0;i<120;i++)hot.advance();
        Appliance.ovenDoorOpened(hot);
        hot.meal().apply("layer potato 80");
        cold.meal().apply("layer potato 80");
        h.assertTrue(Appliance.toggle(hot,player)&&Appliance.toggle(cold,player),"start preheated and cold ovens");
        for(int i=0;i<20;i++){
            hot.advance();
            cold.advance();
        }
        var hotFrame=hot.meal().snapshot();
        var coldFrame=cold.meal().snapshot();
        h.assertTrue(hotFrame.grossMg()==80000&&coldFrame.grossMg()==80000,"both oven steps preserve mass accounting");
        h.assertTrue(hotFrame.parts().getFirst().surfaceC()>coldFrame.parts().getFirst().surfaceC(),
            "preheat credit survives door opening and speeds the first bake");

        BlockPos lowerPos=BASE.north(2),upperPos=BASE.south(2);
        h.setBlock(lowerPos,Worktops.block("oven"));
        h.setBlock(upperPos,Worktops.block("oven"));
        KitchenEntity lower=h.getBlockEntity(lowerPos),upper=h.getBlockEntity(upperPos);
        for(var unit:new KitchenEntity[]{lower,upper}){
            h.assertTrue(Appliance.preheat(unit,player),"equalize oven cavity");
            for(int i=0;i<80;i++)unit.advance();
            Appliance.ovenDoorOpened(unit);
            unit.meal().apply("layer beef 80");
        }
        h.assertTrue(Appliance.ovenElement(lower,player,ThermalControl.LOWER)
                &&Appliance.ovenElement(upper,player,ThermalControl.UPPER),"select distinct elements");
        h.assertTrue(Appliance.toggle(lower,player)&&Appliance.toggle(upper,player),"start element comparison");
        for(int i=0;i<60;i++){
            lower.advance();
            upper.advance();
        }
        var lowerPart=lower.meal().snapshot().parts().getFirst();
        var upperPart=upper.meal().snapshot().parts().getFirst();
        h.assertTrue(lower.meal().snapshot().grossMg()==80000&&upper.meal().snapshot().grossMg()==80000,
            "element comparison preserves mass accounting");
        h.assertTrue(lowerPart.surfaceC()!=upperPart.surfaceC()||lowerPart.brown()!=upperPart.brown(),
            "upper and lower elements produce different heat distribution");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void contiguousStoveBankBurnersAreIndependent(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        var second=BASE.east();
        h.setBlock(BASE,Worktops.block("stove"));
        h.setBlock(second,Worktops.block("stove"));
        h.setBlock(BASE.above(),Worktops.block("frying_pan"));
        h.setBlock(second.above(),Worktops.block("frying_pan"));
        KitchenEntity lowStove=h.getBlockEntity(BASE),highStove=h.getBlockEntity(second);
        KitchenEntity low=h.getBlockEntity(BASE.above()),high=h.getBlockEntity(second.above());
        low.meal().apply("layer potato 80");
        high.meal().apply("layer potato 80");
        h.assertTrue(Appliance.power(lowStove,cook)&&low.heatPower==1,"left burner selects low power");
        h.assertTrue(high.heatPower==3,"right burner keeps its own power");
        h.assertTrue(Appliance.toggle(lowStove,cook)&&Appliance.toggle(highStove,cook),"ignite both burners");
        for(int i=0;i<20;i++){
            low.advance();
            high.advance();
        }
        var coolFrame=low.meal().snapshot();
        var hotFrame=high.meal().snapshot();
        h.assertTrue(coolFrame.grossMg()==80000&&hotFrame.grossMg()==80000,"both pan steps preserve mass accounting");
        h.assertTrue(hotFrame.parts().getFirst().surfaceC()>coolFrame.parts().getFirst().surfaceC(),
            "adjacent burners heat independently by power");
        h.assertTrue(Appliance.toggle(lowStove,cook)&&!low.heating&&high.heating,"one burner stops without stopping its neighbor");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void steamerStackConsumesLowerWater(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        KitchenEntity[] tiers=new KitchenEntity[4];
        for(int i=0;i<4;i++){
            h.setBlock(BASE.above(1+i),Worktops.block("steamer"));
            tiers[i]=h.getBlockEntity(BASE.above(1+i));
        }
        h.assertFalse(Appliance.toggle(stove,cook),"dry lower steamer refuses ignition");
        tiers[0].meal().apply("pour water 100");
        for(int i=1;i<4;i++)tiers[i].meal().apply("layer potato 40");
        long waterBefore=waterMg(tiers[0].meal().snapshot());
        long grossBefore=tiers[0].meal().snapshot().grossMg();
        h.assertTrue(Appliance.toggle(stove,cook),"light steamer-boiler stack");
        h.assertTrue(tiers[0].heating&&tiers[1].heating&&tiers[2].heating,"three linked tiers steam");
        h.assertFalse(tiers[3].heating,"fourth tier is outside the stack");
        for(int i=0;i<60;i++)for(int tier=0;tier<3;tier++)tiers[tier].advance();
        var lower=tiers[0].meal().snapshot();
        h.assertTrue(waterMg(lower)<waterBefore,"lower steamer water is consumed as steam");
        h.assertTrue(lower.grossMg()==grossBefore,"evaporated water remains accounted as vapor");
        h.assertTrue(tiers[1].meal().snapshot().parts().getFirst().tempC()
                >tiers[2].meal().snapshot().parts().getFirst().tempC(),"second tray receives cooler steam than first");
        h.assertTrue(tiers[1].meal().snapshot().grossMg()==40000&&tiers[2].meal().snapshot().grossMg()==40000,
            "upper food mass is not consumed as boiler water");

        var potPos=BASE.east(2);
        h.setBlock(potPos,Worktops.block("stove"));
        h.setBlock(potPos.above(),Worktops.block("small_pot"));
        h.setBlock(potPos.above(2),Worktops.block("steamer"));
        h.setBlock(potPos.above(3),Worktops.block("steamer"));
        KitchenEntity potStove=h.getBlockEntity(potPos),pot=h.getBlockEntity(potPos.above());
        KitchenEntity first=h.getBlockEntity(potPos.above(2)),second=h.getBlockEntity(potPos.above(3));
        pot.meal().apply("pour water 100");
        first.meal().apply("layer potato 40");
        second.meal().apply("layer potato 40");
        long potWaterBefore=waterMg(pot.meal().snapshot());
        h.assertTrue(Appliance.toggle(potStove,cook),"light pot-boiler steamer stack");
        h.assertTrue(pot.heating&&first.heating&&second.heating,"pot drives two stacked trays");
        for(int i=0;i<40;i++){
            pot.advance();
            first.advance();
            second.advance();
        }
        h.assertTrue(waterMg(pot.meal().snapshot())<potWaterBefore,"pot water is consumed as steam");
        h.assertTrue(first.meal().snapshot().parts().getFirst().tempC()
                >second.meal().snapshot().parts().getFirst().tempC(),"pot-driven trays keep their temperature gradient");

        String waterToken=pot.meal().snapshot().parts().getFirst().token();
        for(int i=0;i<10;i++)pot.meal().shape("reduce "+waterToken+" 180 145");
        h.assertTrue(waterMg(pot.meal().snapshot())<5000,"test boiler is transactionally exhausted");
        for(int i=0;i<20;i++)pot.advance();
        h.assertFalse(pot.heating||first.heating||second.heating,"steam stack cuts off when boiler water is exhausted");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void riceRatioCookingAndDirectKeepWarm(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("rice_cooker"));
        KitchenEntity cooker=h.getBlockEntity(BASE);
        cooker.meal().apply("scoop grain 100");
        cooker.meal().apply("pour water 50");
        h.assertFalse(Appliance.toggle(cooker,cook),"too little water for raw rice");
        cooker.meal().apply("pour water 70");
        h.assertTrue(Appliance.toggle(cooker,cook),"valid rice to water ratio starts cooking");
        h.assertTrue(cooker.thermal.riceStage()==ThermalControl.RICE_COOK,"cooking stage is active metadata");
        for(int i=0;i<20;i++)cooker.advance();
        var cooking=cooker.meal().snapshot();
        h.assertTrue(cooking.clockSeconds()==10&&cooking.grossMg()==220000,"rice cooking step preserves mass accounting");
        h.assertTrue(cooker.heating&&cooker.thermal.riceStage()==ThermalControl.RICE_COOK,"rice cooker remains in cook stage");
        boolean rested=false;
        for(int i=0;i<1800&&cooker.thermal.riceStage()!=ThermalControl.RICE_WARM;i++){
            cooker.advance();
            if(i%20==19)cooker.shared();
            rested|=cooker.thermal.riceStage()==ThermalControl.RICE_REST;
        }
        var result=cooker.meal().snapshot();
        h.assertTrue(rested&&cooker.thermal.riceStage()==ThermalControl.RICE_WARM&&result.grossMg()==220000,
            "full rice cycle rests before holding warm");
        h.assertTrue(result.parts().size()==1&&result.parts().getFirst().product().equals("rice"),
            "water absorbed into cooked rice: "+result.parts().stream().map(p->p.inputs()+":"+p.massMg()+" at "+p.tempC()).toList());
        h.assertTrue(cooker.meal().blocks().stream().filter(b->b.token()!=null).allMatch(b->b.tile()==2),
            "plain water does not stain rice");

        var warmPos=BASE.east(2);
        h.setBlock(warmPos,Worktops.block("rice_cooker"));
        KitchenEntity warmer=h.getBlockEntity(warmPos);
        warmer.meal().apply("scoop rice 120");
        h.assertTrue(Appliance.toggle(warmer,cook),"cooked rice can use keep-warm directly");
        h.assertTrue(warmer.thermal.riceStage()==ThermalControl.RICE_WARM,"keep-warm stage is real state");
        for(int i=0;i<20;i++)warmer.advance();
        var held=warmer.meal().snapshot();
        h.assertTrue(held.clockSeconds()==10&&held.grossMg()==120000&&held.parts().getFirst().tempC()>20,
            "warm holding advances time and warms rice without changing mass");
        h.assertTrue(warmer.thermal.status(warmer).contains("Keeping warm"),"keep-warm status is visible");
        h.succeed();
    }
}
