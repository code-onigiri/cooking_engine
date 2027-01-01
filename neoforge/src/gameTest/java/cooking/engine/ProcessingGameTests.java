package cooking.engine;

import cooking.engine.SupplyGuide.Station;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class ProcessingGameTests {
    private static final BlockPos POS=new BlockPos(2,1,2);
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static Player cook(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(POS).above().getCenter());
        return p;
    }
    private static void click(GameTestHelper h,Player p,ItemStack stack){
        p.setItemInHand(HAND,stack);
        h.useBlock(POS,p);
    }
    @GameTest(template="kitchen")
    public static void preserveBatch(GameTestHelper h){
        var p=cook(h);
        h.setBlock(POS,ProcessingBlock.block(Station.SMOKE_OVEN));
        ProcessingBlock.Bin oven=h.getBlockEntity(POS);
        var provider=h.getLevel().registryAccess();
        for(String method:List.of("dry","smoke")){
            p.getInventory().clearContent();
            click(h,p,new ItemStack(CookingMod.BOOK.get()));
            if(method.equals("smoke"))click(h,p,new ItemStack(CookingMod.BOOK.get()));
            click(h,p,Ingredients.sample("beef"));
            click(h,p,ItemStack.EMPTY);
            var tag=oven.saveCustomOnly(provider);
            h.assertTrue(tag.getLong("Ready")>h.getLevel().getGameTime(),"preservation starts");
            tag.putLong("Ready",h.getLevel().getGameTime()-1);
            oven.loadCustomOnly(tag,provider);
            click(h,p,ItemStack.EMPTY);
            var result=p.getInventory().items.stream().filter(s->s.is(Ingredients.item("beef"))).findFirst().orElseThrow();
            h.assertTrue(Freshness.label(result).contains(SupplyGuide.local(method.equals("dry")?"乾燥":"燻製")),"distinct preservation");
            Freshness.elapsed(result,24000L*30,1,24000L*30);
            h.assertFalse(Freshness.spoiled(result),"long storage");
        }
        h.succeed();
    }
    private static void take(GameTestHelper h,Player p,Item item){
        var inv=p.getInventory();
        int index=inv.findSlotMatchingItem(new ItemStack(item));
        h.assertTrue(index>=0,"missing "+item);
        var unit=inv.removeItem(index,1);
        var previous=inv.removeItemNoUpdate(inv.selected);
        click(h,p,unit);
        if(!previous.isEmpty())inv.placeItemBackInInventory(previous);
    }
    @GameTest(template="kitchen",timeoutTicks=390,skyAccess=true)
    public static void paddyToDinner(GameTestHelper h){
        var p=cook(h);
        var crop=(CropBlock)BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"crop_rice"));
        h.setBlock(POS.below(),Blocks.MUD);
        h.setBlock(POS,crop.getStateForAge(7));
        h.useBlock(POS,p);
        var harvest=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(POS)).inflate(1),e->e.getItem().is(Ingredients.item("jp01080"))).getFirst();
        h.setBlock(POS,ProcessingBlock.block(Station.MILL));
        click(h,p,harvest.getItem().copy());harvest.discard();
        h.useBlock(POS,p);
        h.runAfterDelay(65,()->{
            h.useBlock(POS,p);
            h.assertTrue(p.getInventory().countItem(Ingredients.item("jp01161"))==1,"rice bran recovered");
            h.setBlock(POS,ProcessingBlock.block(Station.BATCH_KETTLE));
            take(h,p,Ingredients.item("grain"));
            click(h,p,new ItemStack(Items.WATER_BUCKET));
            h.useBlock(POS,p);
            h.runAfterDelay(245,()->{
                h.useBlock(POS,p);
                h.assertTrue(p.getInventory().countItem(Items.BUCKET)==1,"cooking water returns a bucket");
                h.setBlock(POS,CookingMod.TABLE.get());
                take(h,p,Ingredients.item("rice"));
                KitchenEntity table=h.getBlockEntity(POS);
                h.assertTrue(table.meal().snapshot().activeMg()==Ingredients.grams("rice")*1000,"serve harvested rice");
                p.getFoodData().setFoodLevel(3);
                table.act(p,table.version(),"eat all 1000");
                h.assertTrue(p.getFoodData().getFoodLevel()>3&&!table.meal().dirtyWare().isEmpty(),"eat cooked rice");
                click(h,p,new ItemStack(Items.WATER_BUCKET));
                h.assertTrue(Worktops.clearForWare(table.meal()),"clean plate after dinner");
                h.succeed();
            });
        });
    }

    @GameTest(template="kitchen")
    public static void processBatches(GameTestHelper h){
        var provider=h.getLevel().registryAccess();
        var p=cook(h);
        for(var batch:SupplyGuide.batches.values()){
            var device=batch.station();
            if(device==null)continue;
            p.getInventory().clearContent();
            h.setBlock(POS,ProcessingBlock.block(device));
            for(String id:batch.inputs().reversed()){
                Item input=id.equals("nigari")?Brine.NIGARI.get():id.equals("brine")?Brine.brine():Ingredients.vanilla(id);
                click(h,p,new ItemStack(input==null?Ingredients.item(id):input));
                h.assertTrue(p.getMainHandItem().isEmpty(),"ingredient refused "+id+" for "+batch.output());
            }
            ProcessingBlock.Bin bin=h.getBlockEntity(POS);
            for(int i=0;i<30&&!bin.saveCustomOnly(provider).getString("Product").equals(batch.output());i++)
                click(h,p,new ItemStack(CookingMod.BOOK.get()));
            click(h,p,ItemStack.EMPTY);
            var tag=bin.saveCustomOnly(provider);
            h.assertTrue(tag.getLong("Ready")==h.getLevel().getGameTime()+20L*device.seconds,"duration "+batch.output());
            h.useBlock(POS,p);
            h.assertTrue(p.getInventory().isEmpty(),"early collection");
            // Simulate reloading the saved station after time elapsed outside the chunk.
            tag.putLong("Ready",h.getLevel().getGameTime()-1);
            bin.loadCustomOnly(tag,provider);
            h.useBlock(POS,p);
            h.useBlock(POS,cook(h));
            h.assertTrue(p.getInventory().countItem(Ingredients.item(batch.output()))==batch.count(),"collect exactly once: "+batch.output());
            if(batch.bonus()!=null)h.assertTrue(p.getInventory().countItem(Ingredients.item(batch.bonus()))==1,"missing byproduct "+batch.output());
            if(batch.output().equals("salt"))h.assertTrue(p.getInventory().countItem(Brine.NIGARI.get())==1,"salt crystallization leaves nigari");
        }
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void rejectAndRecover(GameTestHelper h){
        var p=cook(h);
        h.setBlock(POS,ProcessingBlock.block(Station.PRESS));
        click(h,p,new ItemStack(Ingredients.item("jp04052")));
        click(h,p,new ItemStack(Ingredients.item("salt")));
        h.assertTrue(p.getMainHandItem().is(Ingredients.item("salt")),"salt cannot substitute for nigari");
        click(h,p,new ItemStack(Brine.NIGARI.get()));
        h.useBlock(POS,p);
        h.setBlock(POS,Blocks.AIR);
        h.assertItemEntityPresent(Ingredients.item("jp04052"),POS,2);
        h.assertItemEntityPresent(Brine.NIGARI.get(),POS,2);
        h.succeed();
    }
}
