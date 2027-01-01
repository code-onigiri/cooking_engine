package cooking.engine;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class CarryGameTests {
    @GameTest(template="kitchen")
    public static void carrySteak(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());h.setBlock(pos.east(),CookingMod.TABLE.get());
        KitchenEntity from=h.getBlockEntity(pos),to=h.getBlockEntity(pos.east());
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(from.getBlockPos().above().getCenter());
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        for(String step:new String[]{"harvest","pan p0 sear 70 230"})
            h.assertTrue(from.perform(cook,from.version(),step),step);
        var original=from.meal().snapshot().parts().getFirst();
        var initial=from.meal().snapshot();
        var meat=from.meal().qualityBlocks().stream().filter(b->original.token().equals(b.token())).toList();
        var expected=SharedTable.load(from.shared().save());
        var nutrients=expected.eat("cook",expected.revision(),"all",1000).delta();
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("ladle")));
        long v=from.version();
        h.assertFalse(Carry.use(from,cook,16,16,31),"cannot ladle steak");
        h.assertTrue(from.version()==v&&!Carry.loaded(cook.getMainHandItem()),"reject without debit");
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("tongs")));
        h.assertTrue(Carry.use(from,cook,16,16,31),"lift cooked steak");
        var provider=h.getLevel().registryAccess();
        var tool=ItemStack.parseOptional(provider,(net.minecraft.nbt.CompoundTag)cook.getMainHandItem().save(provider));
        cook.setItemInHand(InteractionHand.MAIN_HAND,tool);
        var emptied=SharedTable.load(from.shared().save());
        h.assertTrue(Carry.heldBlocks(tool.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA)).equals(meat),
            "reloaded tongs display the same cooked steak, excluding rendered fat");
        h.assertTrue(Carry.loaded(tool)&&emptied.snapshot().activeMg()==initial.activeMg()-original.massMg()
            &&emptied.snapshot().parts().equals(initial.parts().subList(1,initial.parts().size()))
            &&emptied.meal().sources().isEmpty()&&emptied.intake(cook.getStringUUID()).massMg()==0,
            "the tongs own the steak but not the pan juices; no eating credit");
        byte[] unchanged=to.shared().save();
        h.assertFalse(Carry.use(to,cook,-1,16,31),"invalid destination");
        h.assertTrue(Carry.loaded(tool)&&Arrays.equals(unchanged,to.shared().save()),"reject keeps serving");
        h.assertTrue(Carry.use(to,cook,16,16,31)&&!Carry.loaded(tool),"release once");
        var plated=SharedTable.load(to.shared().save());
        h.assertTrue(plated.snapshot().parts().getFirst().equals(original),"heat, water, mass and cooked properties");
        h.assertTrue(plated.meal().qualityBlocks().stream().filter(b->original.token().equals(b.token())).map(b->List.of(b.w(),b.h(),b.d())).toList()
            .equals(meat.stream().map(b->List.of(b.w(),b.h(),b.d())).toList()),"tongs preserve the cooked shape");
        var juice=from.meal().qualityBlocks().stream().filter(b->b.name().equals("juices")).findFirst().orElseThrow();
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("ladle")));
        h.assertTrue(Carry.use(from,cook,juice.x(),juice.z(),31)&&Carry.use(to,cook,16,16,31),"serve the remaining pan juices separately");
        h.assertTrue(from.meal().snapshot().activeMg()==0,"no edible residue in pan");
        var dinner=SharedTable.load(to.shared().save());
        h.assertTrue(dinner.eat("cook",dinner.revision(),"all",1000).delta().equals(nutrients),"exact nutrient conservation");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void carryMilk(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());h.setBlock(pos.east(),CookingMod.TABLE.get());
        KitchenEntity from=h.getBlockEntity(pos),to=h.getBlockEntity(pos.east());
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(from.getBlockPos().above().getCenter());
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.MILK_BUCKET));
        h.assertTrue(from.perform(cook,from.version(),"portion pour 200 16 16"),"pour milk");
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("ladle")));
        h.assertTrue(Carry.use(from,cook,16,16,31)&&Carry.use(to,cook,16,16,31),"partial ladle");
        long left=from.meal().snapshot().activeMg();
        h.assertTrue(left>0&&left<200000&&left+to.meal().snapshot().activeMg()==200000,"no rounding loss");
        h.assertTrue(Carry.use(to,cook,16,16,31)&&Carry.use(from,cook,16,16,31),"return to occupied plate");
        h.assertTrue(to.meal().snapshot().activeMg()==0&&SharedTable.load(from.shared().save()).snapshot().activeMg()==200000,"round trip");
        for(String tool:List.of("small_ladle","large_ladle")){
            // Returned doses remain separate parts. Start each measure on a single full portion.
            cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.MILK_BUCKET));
            h.assertTrue(from.perform(cook,from.version(),"portion pour 200 16 16"),"fresh milk for "+tool);
            long before=from.meal().snapshot().activeMg();
            var held=new ItemStack(KitchenTools.item(tool));
            cook.setItemInHand(InteractionHand.MAIN_HAND,held);
            String token=from.meal().snapshot().parts().getLast().token();
            h.assertTrue(Carry.use(from,cook,16,16,31,token,InteractionHand.MAIN_HAND)&&Carry.heldMg(held)==(tool.equals("small_ladle")?20000:120000),tool+" bowl volume");
            h.assertTrue(Carry.use(from,cook,16,16,31)&&from.meal().snapshot().activeMg()==before,"return the full measure");
        }
        h.succeed();
    }
}
