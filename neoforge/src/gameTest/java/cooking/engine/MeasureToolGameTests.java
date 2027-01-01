package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class MeasureToolGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;

    private static Player player(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(POS).above().getCenter());
        player.setXRot(-90);
        return player;
    }
    private static KitchenEntity table(GameTestHelper h){
        h.setBlock(POS,CookingMod.TABLE.get());
        return h.getBlockEntity(POS);
    }
    private static BlockHitResult hit(GameTestHelper h){
        var pos=h.absolutePos(POS);
        return new BlockHitResult(pos.getCenter().add(0,-.45,0),Direction.UP,pos,false);
    }
    private static void click(GameTestHelper h,Player player){
        player.getCooldowns().removeCooldown(player.getMainHandItem().getItem());
        h.useBlock(POS,player,hit(h));
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cupDefaultsToSingleClick45g(GameTestHelper h){
        var kitchen=table(h);
        var player=player(h);
        player.setItemInHand(HAND,new ItemStack(Items.WATER_BUCKET));
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(MeasureTools.item("measuring_cup")));
        h.assertTrue(MeasureTools.amount(player.getOffhandItem())==45,"new cup defaults to 45 g");
        click(h,player);
        h.assertTrue(kitchen.meal().snapshot().activeMg()==45000,"one click measures 45 g water");
        h.assertTrue(kitchen.meal().snapshot().parts().size()==1,"one measured cup is one portion");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==955,"water remainder stays in hand");
        h.assertTrue(player.getInventory().countItem(Items.BUCKET)==1,"empty bucket returned");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void airClickCyclesMainHandPresetOnly(GameTestHelper h){
        table(h);
        var player=player(h);
        var cup=new ItemStack(MeasureTools.item("measuring_cup"));
        player.setItemInHand(HAND,cup);
        cup.use(h.getLevel(),player,HAND);
        h.assertTrue(MeasureTools.amount(cup)==50,"cup advances 45 to 50 g");
        player.setShiftKeyDown(true);
        cup.use(h.getLevel(),player,HAND);
        player.setShiftKeyDown(false);
        h.assertTrue(MeasureTools.amount(cup)==45,"shift cycles backwards");
        cup.use(h.getLevel(),player,InteractionHand.OFF_HAND);
        h.assertTrue(MeasureTools.amount(cup)==45,"offhand use does not accidentally cycle");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void scaleTareAndScaledPoursStopAtTarget(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        var player=player(h);
        String owner=player.getStringUUID();
        kitchen.shared().put(owner,kitchen.version(),"pour","water",20,16,16);

        var scale=new ItemStack(MeasureTools.item("kitchen_scale"));
        player.setItemInHand(HAND,scale);
        scale.useOn(new UseOnContext(player,HAND,hit(h)));
        kitchen.shared().put(owner,kitchen.version(),"pour","water",5,16,16);

        player.setItemInHand(HAND,new ItemStack(Items.WATER_BUCKET));
        player.setItemInHand(InteractionHand.OFF_HAND,scale);
        int initialParts=kitchen.meal().snapshot().parts().size();
        long last=0;
        for(int i=0;i<8;i++){
            click(h,player);
            long mass=kitchen.meal().snapshot().activeMg();
            h.assertTrue(mass>last,"scale pour adds a steady measured step");
            last=mass;
        }
        h.assertTrue(last==65000,"tare makes the added water exactly 45 g after the original 20 g");
        h.assertTrue(kitchen.meal().snapshot().parts().size()<=initialParts+8,"scaled dosing uses at most eight added portions");
        long version=kitchen.version();
        click(h,player);
        h.assertTrue(kitchen.version()==version&&kitchen.meal().snapshot().activeMg()==65000,"scale stops after reaching its target");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cupCapsAtVesselCapacityAndStops(GameTestHelper h){
        var kitchen=table(h);
        var player=player(h);
        kitchen.act(player,kitchen.version(),"ware glass");
        var cup=new ItemStack(MeasureTools.item("measuring_cup"));
        player.setItemInHand(HAND,cup);
        for(int i=0;i<4;i++)cup.use(h.getLevel(),player,HAND);
        h.assertTrue(MeasureTools.amount(cup)==200,"cup can select a full 200 g measure");
        player.setItemInHand(HAND,new ItemStack(Items.WATER_BUCKET));
        player.setItemInHand(InteractionHand.OFF_HAND,cup);
        click(h,player);
        h.assertTrue(kitchen.meal().snapshot().activeMg()==200000,"first cup reaches the selected amount");
        click(h,player);
        h.assertTrue(kitchen.meal().snapshot().activeMg()==320000,"second cup is capped by the 320 ml glass");
        long version=kitchen.version();
        click(h,player);
        h.assertTrue(kitchen.version()==version,"full vessel stops further pours");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void frozenPartialPortionStaysFrozenAndRequiresEmptyVessel(GameTestHelper h){
        var kitchen=table(h);
        var player=player(h);
        kitchen.act(player,kitchen.version(),"ware bowl");
        var milk=new ItemStack(Items.MILK_BUCKET);
        CustomData.update(DataComponents.CUSTOM_DATA,milk,tag->tag.putBoolean("cooking_engine:frozen",true));
        player.setItemInHand(HAND,milk);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(MeasureTools.item("measuring_cup")));
        click(h,player);
        h.assertTrue(kitchen.meal().snapshot().activeMg()==45000,"frozen milk can be measured into an empty bowl");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==205,"frozen remainder has expected mass");
        h.assertTrue(Freshness.frozen(player.getMainHandItem()),"partial frozen remainder stays frozen");

        long version=kitchen.version();
        click(h,player);
        h.assertTrue(kitchen.version()==version,"second frozen ingredient requires a newly empty vessel");
        h.succeed();
    }
}
