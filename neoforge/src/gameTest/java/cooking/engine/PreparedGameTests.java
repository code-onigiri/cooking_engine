package cooking.engine;

import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class PreparedGameTests {
    @GameTest(template="kitchen")
    public static void preparedFoods(GameTestHelper h)throws Exception{
        var items=new HashMap<String,ItemStack>();
        PreparedFoods.items(stack->{
            var name=stack.getHoverName().getString();
            h.assertTrue(items.put(name,stack)==null,"duplicate prepared food: "+name);
        });
        for(var example:KitchenExamples.MEALS){
            var label=SupplyGuide.local(example.name());
            h.assertTrue(items.containsKey(label)&&items.get(label).is(CookingMod.DISH.get()),example.name());
        }
        var sushi=PortableMeal.read(items.get("Nigiri sushi").get(DataComponents.CUSTOM_DATA));
        h.assertTrue(sushi.snapshot().activeMg()==66000&&sushi.candidates().getFirst().name().equals("握り寿司"),"ready sushi");

        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(pos);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        var center=table.getBlockPos().getCenter();
        cook.setPos(center.add(1,0,0));
        var hit=new BlockHitResult(center,Direction.UP,table.getBlockPos(),false);
        var hand=InteractionHand.MAIN_HAND;
        var rice=items.get("Cooked rice");
        var ham=items.get(SupplyGuide.local("ロースハム"));
        cook.setItemInHand(hand,rice);
        table.getBlockState().useItemOn(rice,h.getLevel(),cook,hand,hit);
        var before=table.meal().snapshot();
        h.assertTrue(rice.isEmpty()&&before.activeMg()==120000&&before.parts().getFirst().inputs().contains("rice"),"cooked rice, not grain");
        var slice=PortableMeal.read(ham.get(DataComponents.CUSTOM_DATA));
        cook.setItemInHand(hand,ham);
        PreparedFoods.serve(table,cook,33);
        h.assertTrue(!ham.isEmpty()&&table.meal().snapshot().equals(before),"failed placement keeps both servings");
        table.getBlockState().useItemOn(ham,h.getLevel(),cook,hand,hit);
        var meal=SharedTable.load(table.shared().save()).meal();
        var top=meal.snapshot().parts().getLast();
        h.assertTrue(ham.isEmpty()&&meal.snapshot().activeMg()==145000&&top.inputs().contains("jp11176"),"cooked ham on rice, not raw leg");
        var original=slice.qualityBlocks().stream().filter(b->b.token()!=null).map(b->java.util.List.of(b.w(),b.d(),b.h())).toList();
        var plated=meal.qualityBlocks().stream().filter(b->top.token().equals(b.token())).map(b->java.util.List.of(b.w(),b.d(),b.h())).toList();
        h.assertTrue(!plated.isEmpty()&&plated.equals(original),"ham retains its slice");
        h.succeed();
    }
}
