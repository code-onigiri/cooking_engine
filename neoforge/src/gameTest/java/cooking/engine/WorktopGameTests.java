package cooking.engine;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class WorktopGameTests {
    @GameTest(template="kitchen")
    public static void equipmentRecipes(GameTestHelper h){
        var level=h.getLevel();
        var recipes=level.getRecipeManager();
        var gear=new ArrayList<ItemLike>();
        Worktops.items(gear::add);
        ProcessingBlock.items(gear::add);
        CookingMod.tools(gear::add);
        var chefKnife=(ShapedRecipe)recipes.byKey(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"chef_knife")).orElseThrow().value();
        h.assertTrue(chefKnife.getIngredients().stream().filter(i->i.test(new ItemStack(Items.FLINT))).count()==2
                &&chefKnife.getIngredients().stream().anyMatch(i->i.test(new ItemStack(Items.STICK)))
                &&chefKnife.getIngredients().stream().noneMatch(i->i.test(new ItemStack(Items.IRON_INGOT))),
            "two flints and a stick keep the chef knife distinct from a single-flint knife");
        var woodenSpatula=(ShapedRecipe)recipes.byKey(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"wooden_spatula")).orElseThrow().value();
        h.assertTrue(woodenSpatula.getIngredients().stream().anyMatch(i->i.test(new ItemStack(Items.OAK_PLANKS)))
                &&woodenSpatula.getIngredients().stream().anyMatch(i->i.test(new ItemStack(Items.STICK)))
                &&woodenSpatula.getIngredients().stream().noneMatch(i->i.test(new ItemStack(Items.BAMBOO))),
            "wooden spatula should not require bamboo");
        for(var item:gear){
            var id=BuiltInRegistries.ITEM.getKey(item.asItem());
            var recipe=(ShapedRecipe)recipes.byKey(id).orElseThrow(()->new AssertionError(id)).value();
            var stacks=recipe.getIngredients().stream().map(i->i.isEmpty()?ItemStack.EMPTY:i.getItems()[0]).toList();
            var input=CraftingInput.of(recipe.getWidth(),recipe.getHeight(),stacks);
            var matches=recipes.getRecipesFor(RecipeType.CRAFTING,input,level);
            h.assertTrue(matches.size()==1&&matches.getFirst().value().assemble(input,level.registryAccess()).is(item.asItem()),
                id+" conflicts with "+matches.stream().map(RecipeHolder::id).toList());
        }
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void unloadMachine(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,Worktops.block("mixer"));
        KitchenEntity mixer=h.getBlockEntity(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var centre=mixer.getBlockPos().getCenter();
        player.setPos(centre.add(0,1,0));
        var hit=new BlockHitResult(centre,Direction.UP,mixer.getBlockPos(),false);
        var hand=InteractionHand.MAIN_HAND;
        mixer.meal().apply("layer tofu 60");
        mixer.meal().apply("pour water 210");
        var small=CurryModel.Meal.empty();
        small.apply("ware teacup");
        var cup=PortableMeal.pack(small,true);
        player.setItemInHand(hand,cup);
        mixer.getBlockState().useItemOn(cup,h.getLevel(),player,hand,hit);
        h.assertTrue(mixer.meal().snapshot().activeMg()==270000&&player.getMainHandItem()==cup,
            "a second part that won't fit leaves the whole batch in the mixer");
        var bowl=CurryModel.Meal.empty();
        bowl.apply("ware noodle_bowl");
        player.setItemInHand(hand,PortableMeal.pack(bowl,true));
        mixer.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,hand,hit);
        var packed=PortableMeal.read(player.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        h.assertTrue(packed.ware()==Ware526.NOODLE_BOWL&&packed.snapshot().activeMg()==270000
            &&mixer.meal().snapshot().activeMg()==0,"solid and liquid transferred once to the chosen bowl");
        h.setBlock(pos.east(),Worktops.block("small_pot"));
        KitchenEntity pot=h.getBlockEntity(pos.east());
        var next=new BlockHitResult(pot.getBlockPos().getCenter(),Direction.UP,pot.getBlockPos(),false);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("rubber_spatula")));
        pot.getBlockState().useItemOn(player.getMainHandItem(),h.getLevel(),player,hand,next);
        h.assertTrue(pot.meal().snapshot().activeMg()==270000&&pot.meal().snapshot().parts().size()==2,
            "a scraped bowl transfers the batch intact to a different vessel");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void saveDuringKitchenReload(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(pos);
        var provider=h.getLevel().registryAccess();
        table.meal().apply("layer beef 95");
        table.meal().apply("pan all sear 70 150");
        var saved=table.saveCustomOnly(provider);
        table.loadCustomOnly(saved,provider);
        h.assertTrue(java.util.Arrays.equals(saved.getByteArray("CookingTable"),table.saveCustomOnly(provider).getByteArray("CookingTable")),
            "unloading before the worker returns keeps the original bytes");
        var other=CurryModel.Meal.empty();
        other.apply("layer tomato 55");
        var replacement=new net.minecraft.nbt.CompoundTag();
        replacement.putByteArray("CookingTable",new SharedTable(other).save());
        table.loadCustomOnly(replacement,provider);
        h.assertTrue(table.meal().snapshot().equals(other.snapshot()),"newer replacement takes precedence");
        table.advance();
        h.assertTrue(table.meal().snapshot().equals(other.snapshot()),"old replay cannot publish over a newer load");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void autosaveDuringHeat(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(pos);
        var provider=h.getLevel().registryAccess();
        pan.meal().apply("layer beef 150");
        var raw=pan.meal().snapshot();
        pan.heat(pan.shared(),"pan all sear 10 180");
        var checkpoint=pan.saveCustomOnly(provider);
        h.assertTrue(SharedTable.load(checkpoint.getByteArray("CookingTable")).snapshot().equals(raw),
                "autosave must not force publication of the in-flight step");
        var cooked=pan.meal().snapshot();
        h.assertTrue(cooked.clockSeconds()>raw.clockSeconds(),"worker cooked the serving");
        var complete=pan.saveCustomOnly(provider);
        pan.loadCustomOnly(checkpoint,provider);
        pan.loadCustomOnly(pan.saveCustomOnly(provider),provider);
        h.assertTrue(pan.meal().snapshot().equals(cooked),"resave during restore retains exactly one step");
        pan.loadCustomOnly(pan.saveCustomOnly(provider),provider);
        h.assertTrue(pan.meal().snapshot().equals(cooked),"no second heat on another reload");
        pan.loadCustomOnly(checkpoint,provider);
        pan.loadCustomOnly(complete,provider);
        h.assertTrue(pan.meal().snapshot().equals(cooked),"replacement supersedes the queued step");
        pan.loadCustomOnly(checkpoint,provider);
        var packed=new ItemStack(pan.getBlockState().getBlock());
        pan.pack(packed,provider);
        var data=packed.get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA).copyTag();
        h.assertTrue(!data.contains("PendingHeat")&&SharedTable.load(data.getByteArray("CookingTable")).snapshot().equals(cooked),
                "packed pan is self-contained, even during recovery");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void heatWhileTracking(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(pos);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        var other=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(pan.getBlockPos().above().getCenter());
        other.setPos(pan.getBlockPos().east().getCenter());
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        other.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EGG));
        long first=pan.version();
        h.assertTrue(pan.perform(cook,first,"harvest"),"first cook adds beef");
        long before=pan.version();
        var raw=pan.meal().snapshot();
        pan.heat(pan.shared(),"pan all sear 10 180");
        var during=roundTrip(h,net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.STREAM_CODEC,pan.getUpdatePacket()).getTag();
        h.assertTrue(during.getLong("Revision")==before&&CurryModel.Meal.load(during.getByteArray("MealView")).snapshot().equals(raw),
            "a joining observer sees a coherent frame during heating");
        pan.heatPower=2;
        var control=roundTrip(h,net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.STREAM_CODEC,pan.getUpdatePacket()).getTag();
        h.assertTrue(!control.contains("MealView")&&control.getInt("HeatPower")==2,"control-only update omits unchanged food");
        var joining=pan.getUpdateTag(h.getLevel().registryAccess());
        h.assertTrue(CurryModel.Meal.load(joining.getByteArray("MealView")).snapshot().equals(raw),"fresh chunk view remains self-contained");
        var delayed=new KitchenNetwork(pan.getBlockPos(),before,pan.stationVersion(),"harvest");
        roundTrip(h,KitchenNetwork.CODEC,delayed).receive(other);
        var after=roundTrip(h,net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.STREAM_CODEC,pan.getUpdatePacket()).getTag();
        var cooked=CurryModel.Meal.load(after.getByteArray("MealView")).snapshot();
        h.assertTrue(after.getLong("Revision")==pan.version()&&cooked.equals(pan.meal().snapshot())
            &&cooked.clockSeconds()>raw.clockSeconds()&&other.getMainHandItem().is(Items.EGG),"both cooks see the same result");
        h.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(pos,Worktops.block("frying_pan"));
        KitchenEntity replacement=h.getBlockEntity(pos);
        h.assertFalse(replacement.perform(other,first,"harvest"),"a delayed click cannot mutate a replacement pan");
        h.assertTrue(replacement.meal().snapshot().activeMg()==0&&other.getMainHandItem().is(Items.EGG),"no inventory loss on replacement");
        h.succeed();
    }

    private static <T> T roundTrip(GameTestHelper h,net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,T> codec,T packet){
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),h.getLevel().registryAccess(),
            net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try{
            codec.encode(buf,packet);
            return codec.decode(buf);
        }finally{buf.release();}
    }

    @GameTest(template="kitchen")
    public static void twoDinersLastServing(GameTestHelper h)throws Exception{
        var at=new BlockPos(2,1,2);
        h.setBlock(at,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(at);
        var pos=table.getBlockPos();
        var first=h.makeMockPlayer(GameType.SURVIVAL);
        var second=h.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(pos.west().getCenter());second.setPos(pos.east().getCenter());
        String a=first.getStringUUID(),b=second.getStringUUID();
        h.assertFalse(a.equals(b),"independent diner identities");
        first.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        h.assertTrue(table.perform(first,table.version(),"harvest"),"place one portion");
        var request=new KitchenNetwork(pos,table.version(),table.stationVersion(),"eat all 150");
        roundTrip(h,KitchenNetwork.CODEC,request).receive(second);
        roundTrip(h,KitchenNetwork.CODEC,request).receive(first);
        roundTrip(h,KitchenNetwork.CODEC,request).receive(second);
        var registry=h.getLevel().registryAccess();
        var late=table.getUpdateTag(registry);
        h.assertTrue(CurryModel.Meal.load(late.getByteArray("MealView")).snapshot().activeMg()==0,"late join sees empty dish");
        var saved=table.saveCustomOnly(registry);
        h.setBlock(at,net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(at,CookingMod.TABLE.get());
        KitchenEntity restored=h.getBlockEntity(at);
        restored.loadCustomOnly(saved,registry);
        roundTrip(h,KitchenNetwork.CODEC,request).receive(first);
        h.assertTrue(restored.shared().intake(a).massMg()==0&&restored.shared().intake(b).massMg()==150000
                &&restored.meal().snapshot().activeMg()==0,"one credit despite concurrent, repeated and post-reload packets");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void twoDishesOnePosition(GameTestHelper h)throws Exception{
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,CookingMod.PLACED_DISH.get());
        KitchenEntity root=h.getBlockEntity(pos);
        var thin=CurryModel.Meal.empty();
        thin.apply("ware glass");
        root.replace(root.shared().withMeal(thin));
        root.centre=0xf8;
        var other=CurryModel.Meal.empty();
        other.apply("ware glass");
        root.addDish(8,other);
        var left=h.makeMockPlayer(GameType.SURVIVAL);
        var right=h.makeMockPlayer(GameType.SURVIVAL);
        left.setPos(root.getBlockPos().west().getCenter());
        right.setPos(root.getBlockPos().east().getCenter());
        left.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        right.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        var tracking=roundTrip(h,net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.STREAM_CODEC,root.getUpdatePacket()).getTag();
        long version=tracking.getList("OtherDishes",10).getCompound(0).getLong("Revision");
        var request=new KitchenNetwork(root.getBlockPos(),version,0,"portion pour 45 16 16");
        roundTrip(h,KitchenNetwork.CODEC,request).receive(right);
        roundTrip(h,KitchenNetwork.CODEC,request).receive(left);
        h.assertTrue(root.meal().snapshot().activeMg()==0&&root.others.getFirst().meal().snapshot().activeMg()==45000,
            "same-position simultaneous requests update only the intended glass once");
        h.assertTrue(Ingredients.available(right.getMainHandItem())==955&&left.getMainHandItem().is(Items.WATER_BUCKET),
            "the losing cook keeps the whole bucket");
        long previous=tracking.getLong("Revision");
        root.removeDish();
        roundTrip(h,KitchenNetwork.CODEC,new KitchenNetwork(root.getBlockPos(),previous,0,"portion pour 45 16 16")).receive(left);
        h.assertTrue(root.meal().snapshot().activeMg()==45000&&left.getMainHandItem().is(Items.WATER_BUCKET),
            "a packet for a removed dish never retargets its neighbour");
        h.succeed();
    }
    @GameTest(template="kitchen")
    public static void twoCooks(GameTestHelper h) throws Exception {
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(pos);
        var center=pan.getBlockPos().getCenter();
        var hit=new BlockHitResult(center,Direction.UP,pan.getBlockPos(),false);
        var first=h.makeMockPlayer(GameType.SURVIVAL);
        var second=h.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(center.add(0,1,0));second.setPos(center.add(1,0,0));
        first.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("oil")));
        second.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EGG));
        long before=pan.version();
        pan.getBlockState().useItemOn(first.getMainHandItem(),h.getLevel(),first,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(pan.meal().ware()==Ware526.PAN&&pan.meal().snapshot().activeMg()==5000&&Ingredients.available(first.getMainHandItem())==35,"pour only one dose");
        h.assertFalse(pan.perform(second,before,"harvest"),"reject stale egg");
        h.assertTrue(second.getMainHandItem().is(Items.EGG)&&pan.meal().snapshot().activeMg()==5000,"no loss on conflict");
        h.assertTrue(pan.perform(second,pan.version(),"harvest")&&pan.meal().snapshot().activeMg()==60000,"add egg to oiled pan");
        var update=pan.getUpdateTag(h.getLevel().registryAccess());
        var view=CurryModel.Meal.load(update.getByteArray("MealView"));
        h.assertTrue(view.blocks().equals(pan.meal().blocks())&&update.getLong("Revision")==pan.version(),"tracking player sees committed plate");
        first.setPos(center.add(15,0,0));
        h.assertFalse(pan.perform(first,pan.version(),"harvest"),"reach checked on every command");
        h.assertTrue(Ingredients.available(first.getMainHandItem())==35,"out-of-range action did not consume");
        h.succeed();
    }
}
