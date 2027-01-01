package cooking.engine;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class KitchenGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2);
    @GameTest(template="kitchen",skyAccess=true)
    public static void survival(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF,2));
        long before=k.version();
        k.act(player,before,"harvest");
        h.assertTrue(k.meal().snapshot().activeMg()==150000&&player.getMainHandItem().getCount()==1,"consume a real steak");
        k.act(player,before,"harvest");
        k.act(player,k.version(),"harvest 90 90");
        h.assertTrue(player.getMainHandItem().getCount()==1&&k.meal().snapshot().activeMg()==150000,"stale and invalid requests cannot consume");
        for(String step:List.of("size p0 12 10 7","pan p0 sear 70 230","pan p0 flip","pan p0 sear 70 230","section p0 x 16 4")){
            long v=k.version();k.act(player,v,step);h.assertTrue(k.version()!=v,step);
        }
        var provider=h.getLevel().registryAccess();
        var state=k.saveCustomOnly(provider);var geometry=k.meal().blocks();
        var drops=Block.getDrops(k.getBlockState(),h.getLevel(),k.getBlockPos(),k);
        h.assertTrue(drops.size()==1&&drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA),"portable table");
        h.setBlock(BENCH,Blocks.AIR);h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity loaded=h.getBlockEntity(BENCH);
        loaded.loadCustomOnly(state,provider);
        h.assertTrue(geometry.equals(loaded.meal().blocks())&&loaded.version()!=k.version(),"restore dish with fresh revision");
        player.getFoodData().setFoodLevel(5);
        loaded.act(player,loaded.version(),"eat all 1000");
        h.assertTrue(loaded.meal().snapshot().activeMg()==0&&player.getFoodData().getFoodLevel()>5,"eat once and credit hunger");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        loaded.act(player,loaded.version(),"washware plate");
        h.assertTrue(loaded.meal().dirtyWare().isEmpty()&&player.getInventory().contains(new ItemStack(Items.BUCKET)),"wash and return bucket");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==900,"only 100 ml used to wash");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CARROT));
        loaded.act(player,loaded.version(),"portion layer 30 16 16");
        h.assertTrue(loaded.meal().snapshot().parts().getFirst().token().equals("p0")&&loaded.meal().snapshot().grossMg()==30000,"new course starts fresh after washing");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void portions(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        long first=k.version();
        for(String op:List.of("example 0","portion pour 1100 16 16","portion pour 10 16 16 beef","portion pour 999.999 16 16","portion pour NaN 16 16"))
            k.act(player,first,op);
        h.assertTrue(k.version()==first&&player.getMainHandItem().is(Items.WATER_BUCKET),"invalid portions or creative commands must not mutate inventory or dish");
        k.act(player,first,"portion pour 150.5 16 16 water");
        h.assertTrue(k.meal().snapshot().activeMg()==150500&&Ingredients.available(player.getMainHandItem())==849.5,"return exact water remainder");
        h.assertTrue(player.getInventory().countItem(Items.BUCKET)==1,"return a single empty bucket");
        k.act(player,k.version(),"portion pour 50.5 16 16");
        h.assertTrue(k.meal().snapshot().activeMg()==201000&&Ingredients.available(player.getMainHandItem())==799&&player.getInventory().countItem(Items.BUCKET)==1,"portion cannot duplicate containers");
        var creative=h.makeMockPlayer(GameType.CREATIVE);
        creative.setPos(player.position());
        k.act(creative,k.version(),"example 0");
        h.assertTrue(k.meal().snapshot().activeMg()==201000,"preview cannot replace a meal");
        h.setBlock(BENCH.east(),CookingMod.TABLE.get());
        KitchenEntity demo=h.getBlockEntity(BENCH.east());
        demo.act(creative,demo.version(),"example 0");
        h.assertTrue(demo.meal().snapshot().activeMg()>0&&demo.meal().dish().name().contains("寿司"),"creative sushi preview");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void sideOfStack(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity kitchen=h.getBlockEntity(BENCH);
        var meal=kitchen.meal();
        for(String command:List.of("layer loaf 60","size p0 10 10 3","layer ham 20","size p1 10 10 1"))meal.apply(command);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=kitchen.getBlockPos();
        var centre=pos.getCenter().add(0,.64,0);
        player.setPos(centre.add(0,-player.getEyeHeight(),-1.75));
        var behind=new BlockHitResult(centre.add(0,0,1),Direction.NORTH,pos.south(),false);
        var food=FoodHit.aim(player,behind);
        h.assertTrue(food!=null&&food.token().equals("p0")&&food.y()==4,"side hits bread in front of background block");
        var wall=new BlockHitResult(centre.add(0,0,-1),Direction.NORTH,pos.north(),false);
        h.assertTrue(FoodHit.aim(player,wall)==null,"wall occludes meal");
        var sticks=KitchenTools.item("chopsticks");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(sticks));
        sticks.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,food.hit()));
        h.assertTrue(meal.snapshot().parts().getFirst().massMg()<60000&&meal.snapshot().parts().getLast().massMg()==20000,
                "chopsticks eat visible side rather than ham above");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void slurpAtTable(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.PLACED_DISH.get());
        KitchenEntity kitchen=h.getBlockEntity(BENCH);
        var meal=kitchen.meal();
        meal.apply("ware donburi");
        meal.apply("layer jp01048 115");
        meal.apply("pour stock409 350");
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(BENCH);
        player.setPos(pos.north().getCenter());
        var sticks=KitchenTools.item("chopsticks");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(sticks));
        var hit=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
        sticks.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(meal.snapshot().activeMg()==450000&&meal.qualityBlocks().stream().noneMatch(Noodles529::tool),
                "finished slurp leaves no suspended utensil");
        h.assertTrue(!meal.mouthful().isEmpty()&&CurryModel.Meal.load(meal.save()).blocks().equals(meal.blocks()),
                "animation retains bite and dish replays");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void sharedTabletop(GameTestHelper h)throws Exception{
        var level=h.getLevel();
        var floor=h.absolutePos(BENCH);
        var pos=floor.above();
        var hand=InteractionHand.MAIN_HAND;
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.north().getCenter());
        h.setBlock(BENCH,Blocks.OAK_PLANKS);
        h.setBlock(BENCH.east(),Blocks.OAK_PLANKS);
        var outer=net.minecraft.world.phys.Vec3.atLowerCornerOf(pos);
        var item=CookingMod.DISH.get();
        for(int i=0;i<4;i++){
            var meal=CurryModel.Meal.empty();
            meal.apply(i%2==0?"ware saucer":"ware glass");
            meal.apply("pour water "+(10+i));
            var hit=new BlockHitResult(outer.add(.25+.5*(i%2),0,.25+.5*(i/2)),Direction.UP,floor,false);
            player.setItemInHand(hand,PortableMeal.pack(meal,true));
            item.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));
            h.assertTrue(player.getMainHandItem().isEmpty(),"place four vessels, slot "+i);
        }
        KitchenEntity root=h.getBlockEntity(BENCH.above());
        var saved=root.saveCustomOnly(level.registryAccess());
        h.setBlock(BENCH.above(),Blocks.AIR);
        h.setBlock(BENCH.above(),CookingMod.PLACED_DISH.get());
        KitchenEntity loaded=h.getBlockEntity(BENCH.above());
        h.assertTrue(loaded.others.isEmpty()&&loaded.getLevel()==level,"fresh container");
        loaded.loadCustomOnly(saved,level.registryAccess());
        var target=outer.add(.75,.5,.75);
        var glass=DishLayout.pick(loaded,target);
        h.assertTrue(glass.cell(target)==528&&glass.meal().snapshot().activeMg()==13000,"click resolves glass after save");
        player.setItemInHand(hand,new ItemStack(item));
        var overlap=new BlockHitResult(outer.add(.5,0,.5),Direction.UP,floor,false);
        item.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,overlap));
        h.assertTrue(player.getMainHandItem().is(item)&&loaded.others.size()==3,"overlap rejected before consuming item");
        var across=new BlockHitResult(outer.add(1.25,0,.5),Direction.UP,floor.east(),false);
        item.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,across));
        h.assertTrue(player.getMainHandItem().is(item)&&level.isEmptyBlock(pos.east()),"neighbour overhang rejected");
        player.setItemInHand(hand,ItemStack.EMPTY);
        loaded.getBlockState().useWithoutItem(level,player,new BlockHitResult(target,Direction.UP,pos,false));
        var taken=PortableMeal.read(player.getMainHandItem().get(DataComponents.CUSTOM_DATA));
        h.assertTrue(taken.ware()==Ware526.GLASS&&taken.snapshot().activeMg()==13000&&loaded.others.size()==2,"individual pickup");
        player.setItemInHand(hand,ItemStack.EMPTY);
        loaded.getBlockState().useWithoutItem(level,player,new BlockHitResult(outer.add(.25,.18,.25),Direction.UP,pos,false));
        h.assertTrue(loaded.others.size()==1&&loaded.meal().snapshot().activeMg()==12000,"primary pickup preserves other meals");
        level.destroyBlock(floor,false);
        var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(.75),
                e->e.getItem().is(item));
        h.assertTrue(drops.size()==2,"support drops both remaining vessels");
        h.setBlock(BENCH,Blocks.OAK_PLANKS);
        player.setItemInHand(hand,new ItemStack(item));
        item.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,across));
        KitchenEntity spanning=h.getBlockEntity(BENCH.east().above());
        h.assertTrue(spanning.shiftX()==-.25&&spanning.footprint().bounds().minX<0,"plate spans a block boundary");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void placeDish(GameTestHelper h)throws Exception{
        var level=h.getLevel();
        var support=h.absolutePos(BENCH);
        var pos=support.above();
        var hand=InteractionHand.MAIN_HAND;
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.north().getCenter());
        h.setBlock(BENCH,Blocks.OAK_PLANKS);
        var hit=new BlockHitResult(support.getCenter().add(0,.5,0),Direction.UP,support,false);
        var dish=CookingMod.DISH.get();
        player.setItemInHand(hand,new ItemStack(dish));
        var side=new BlockHitResult(support.getCenter(),Direction.WEST,support,false);
        dish.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,side));
        h.assertTrue(player.getMainHandItem().is(dish)&&level.isEmptyBlock(support.west()),"no wall attachment");
        dish.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));
        h.assertTrue(player.getMainHandItem().isEmpty()&&level.getBlockState(pos).is(CookingMod.PLACED_DISH.get()),"empty plate on planks");
        KitchenEntity k=h.getBlockEntity(BENCH.above());
        k.meal().apply("ware ricebowl");
        k.meal().apply("scoop rice 120");
        k.meal().apply("spoon 16 16 2");k.meal().swallow();
        var remaining=k.meal().blocks();
        var saved=k.saveCustomOnly(level.registryAccess());
        h.setBlock(BENCH.above(),Blocks.AIR);
        h.setBlock(BENCH.above(),CookingMod.PLACED_DISH.get());
        KitchenEntity loaded=h.getBlockEntity(BENCH.above());
        loaded.loadCustomOnly(saved,level.registryAccess());
        var top=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
        loaded.getBlockState().useWithoutItem(level,player,top);
        h.assertTrue(level.isEmptyBlock(pos)&&player.getMainHandItem().is(dish),"pickup removes placed dish");
        var stack=player.getMainHandItem();
        h.assertTrue(PortableMeal.read(stack.get(DataComponents.CUSTOM_DATA)).blocks().equals(remaining),"pickup retains bite marks");
        var creative=h.makeMockPlayer(GameType.CREATIVE);
        creative.setPos(player.position());
        player.setItemInHand(hand,ItemStack.EMPTY);
        creative.setItemInHand(hand,stack);
        h.setBlock(BENCH,Blocks.STONE);
        dish.useOn(new net.minecraft.world.item.context.UseOnContext(creative,hand,hit));
        KitchenEntity placed=h.getBlockEntity(BENCH.above());
        h.assertTrue(creative.getMainHandItem().isEmpty()&&placed.meal().blocks().equals(remaining),"move onto stone without creative duplication");
        level.destroyBlock(support,false);
        h.assertTrue(level.isEmptyBlock(pos),"no floating dish");
        var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(1),
                item->item.getItem().is(dish));
        h.assertTrue(drops.size()==1&&PortableMeal.read(drops.getFirst().getItem().get(DataComponents.CUSTOM_DATA)).blocks().equals(remaining),
                "one intact bowl drops with remaining rice");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void carryDinner(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.getFoodData().setFoodLevel(3);
        var world=h.getLevel();
        var top=new BlockHitResult(k.getBlockPos().getCenter(),Direction.UP,k.getBlockPos(),false);
        var side=new BlockHitResult(k.getBlockPos().getCenter(),Direction.NORTH,k.getBlockPos(),false);
        var hand=InteractionHand.MAIN_HAND;
        player.setShiftKeyDown(true);
        k.getBlockState().useWithoutItem(world,player,side);
        h.assertTrue(k.bare&&player.getMainHandItem().is(CookingMod.DISH.get()),"empty plate lifted");
        h.assertTrue(k.saveCustomOnly(world.registryAccess()).getBoolean("BareTable")&&!k.allowed(player),"bare table persisted and blocked");
        CookingMod.DISH.get().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,top));
        h.assertTrue(!k.bare&&player.getMainHandItem().isEmpty(),"empty plate restored");
        for(String step:List.of("layer loaf 50","layer ham 25","layer cheese 20","layer loaf 50"))k.meal().apply(step);
        var original=k.meal().blocks();
        k.getBlockState().useWithoutItem(world,player,side);
        var packed=player.getMainHandItem();
        h.assertTrue(k.bare&&k.meal().snapshot().activeMg()==0&&packed.is(CookingMod.DISH.get()),"meal moved off table");
        var provider=world.registryAccess();
        player.setItemInHand(hand,ItemStack.parseOptional(provider,(net.minecraft.nbt.CompoundTag)packed.save(provider)));
        CookingMod.DISH.get().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,top));
        h.assertTrue(!k.bare&&k.meal().blocks().equals(original)&&player.getMainHandItem().isEmpty(),"loaded plate round trip");
        k.getBlockState().useWithoutItem(world,player,top);
        var sandwich=player.getMainHandItem();
        h.assertTrue(sandwich.is(CookingMod.HAND_FOOD.get())&&!k.bare&&k.meal().snapshot().activeMg()==0,"food without plate");
        var first=sandwich.finishUsingItem(world,player);
        var bitten=PortableMeal.read(first.get(DataComponents.CUSTOM_DATA));
        h.assertTrue(bitten.snapshot().activeMg()>0&&bitten.snapshot().activeMg()<145000,"one edge bite");
        player.setItemInHand(hand,first);
        CookingMod.HAND_FOOD.get().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,top));
        h.assertTrue(k.meal().blocks().equals(bitten.blocks())&&player.getMainHandItem().isEmpty(),"bitten shape on plate");
        k.getBlockState().useWithoutItem(world,player,top);
        var remaining=player.getMainHandItem();
        for(int i=0;i<40&&!remaining.isEmpty();i++)remaining=remaining.finishUsingItem(world,player);
        h.assertTrue(remaining.isEmpty()&&player.getFoodData().getFoodLevel()>3,"finish sandwich and feed once per bite");
        player.setItemInHand(hand,ItemStack.EMPTY);
        k.meal().apply("ware bowl");k.meal().apply("pour water 150");
        k.getBlockState().useWithoutItem(world,player,top);
        h.assertTrue(player.getMainHandItem().isEmpty()&&k.meal().snapshot().activeMg()==150000,"soup requires a bowl");
        k.getBlockState().useWithoutItem(world,player,side);
        var soup=player.getMainHandItem();
        h.assertTrue(PortableMeal.read(soup.get(DataComponents.CUSTOM_DATA)).ware()==Ware526.BOWL,"carry soup in original bowl");
        CookingMod.DISH.get().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,top));
        player.setItemInHand(hand,new ItemStack(CookingMod.DISH.get()));
        CookingMod.DISH.get().useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,top));
        h.assertTrue(k.meal().snapshot().activeMg()==150000&&player.getMainHandItem().is(CookingMod.DISH.get()),"occupied table cannot be overwritten");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void tableware(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        var hit=new BlockHitResult(k.getBlockPos().getCenter(),Direction.UP,k.getBlockPos(),false);
        k.getBlockState().useWithoutItem(h.getLevel(),player,
            new BlockHitResult(k.getBlockPos().getCenter(),Direction.NORTH,k.getBlockPos(),false));
        h.assertTrue(k.meal().ware()==Ware526.PLATE,"side click keeps identify instead of cycling");
        var wares=Worktops.tableware();
        h.assertTrue(wares.getFirst()==Ware526.PLATE&&wares.containsAll(java.util.List.of(Ware526.TEACUP,Ware526.HIGHBALL,
                Ware526.NOODLE_BOWL,Ware526.PLATTER,Ware526.JUBAKO))&&wares.stream().noneMatch(w->w.pan()||w.metalPot()),
            "serveware includes cups, bowls and platters, not pans or stockpots");
        for(int i=1;i<=wares.size();i++){
            k.getBlockState().useWithoutItem(h.getLevel(),player,hit);
            var expected=wares.get(i%wares.size());
            h.assertTrue(k.meal().ware()==expected,"empty-hand click cycles to "+expected);
        }
        player.setShiftKeyDown(true);
        k.getBlockState().useWithoutItem(h.getLevel(),player,hit);
        player.setShiftKeyDown(false);
        h.assertTrue(k.meal().ware()==Ware526.PLATE,"sneak-right-click remains inspect");
        var creative=h.makeMockPlayer(GameType.CREATIVE);
        creative.setPos(player.position());
        k.getBlockState().useWithoutItem(h.getLevel(),creative,hit);
        h.assertTrue(k.meal().ware()==Ware526.BOWL,"creative players can cycle dishware");
        var provider=h.getLevel().registryAccess();
        var update=k.getUpdateTag(provider);
        h.assertTrue(CurryModel.Meal.load(update.getByteArray("MealView")).ware()==Ware526.BOWL,"dishware syncs in the meal view");
        var saved=k.saveCustomOnly(provider);
        h.setBlock(BENCH,Blocks.AIR);h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity loaded=h.getBlockEntity(BENCH);
        loaded.loadCustomOnly(saved,provider);
        h.assertTrue(loaded.meal().ware()==Ware526.BOWL,"dishware persists");
        for(int i=0;i<wares.size()&&loaded.meal().ware()!=Ware526.SAUCER;i++)
            loaded.getBlockState().useWithoutItem(h.getLevel(),player,hit);
        h.assertTrue(loaded.meal().ware()==Ware526.SAUCER&&loaded.meal().ware().capacityMl==180,"saucer capacity");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        long before=loaded.version();
        loaded.act(player,before,"portion pour 181 16 16");
        h.assertTrue(loaded.version()==before&&loaded.meal().snapshot().activeMg()==0
            &&Ingredients.available(player.getMainHandItem())==1000,"ware capacity rejects 181 ml in a saucer");
        loaded.act(player,loaded.version(),"portion pour 100 16 16");
        h.assertTrue(loaded.meal().snapshot().activeMg()==100000,"saucer accepts food within capacity");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        loaded.getBlockState().useWithoutItem(h.getLevel(),player,hit);
        h.assertTrue(loaded.meal().ware()==Ware526.SAUCER,"non-empty table keeps identify instead of cycling");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void garden(GameTestHelper h){
        var crop=(CropBlock)BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"crop_tomato"));
        h.setBlock(BENCH.below(),Blocks.FARMLAND);h.setBlock(BENCH,crop.getStateForAge(0));
        crop.performBonemeal(h.getLevel(),h.getLevel().random,h.absolutePos(BENCH),h.getBlockState(BENCH));
        h.assertTrue(crop.getAge(h.getBlockState(BENCH))>0,"fertilizer");
        h.setBlock(BENCH,crop.getStateForAge(7));h.useBlock(BENCH,h.makeMockPlayer(GameType.SURVIVAL));
        h.assertBlockProperty(BENCH,CropBlock.AGE,0);
        h.assertItemEntityPresent(Ingredients.item("tomato"),BENCH,2);
        var paddy=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"crop_rice"));
        h.setBlock(BENCH.below(),Blocks.MUD);h.setBlock(BENCH,paddy);
        h.assertTrue(h.getBlockState(BENCH).getFluidState().isSourceOfType(Fluids.WATER),"rice retains water source");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void fauna(GameTestHelper h){
        var pig=h.spawn(Husbandry.PIG.get(),BENCH);
        var boar=h.spawn(Husbandry.BOAR.get(),BENCH.east());
        pig.setInLove(null);boar.setInLove(null);
        h.assertTrue(!pig.canMate(boar)&&pig.getBreedOffspring(h.getLevel(),pig).getType()==pig.getType(),"breed identity");
        var jersey=h.spawn(Husbandry.JERSEY.get(),BENCH);
        var wagyu=h.spawn(Husbandry.CATTLE.get(),BENCH.east());
        wagyu.setInLove(null);jersey.setInLove(null);
        h.assertTrue(!jersey.canMate(wagyu)&&!wagyu.canMate(jersey)&&jersey.getBreedOffspring(h.getLevel(),jersey).getType()==jersey.getType(),"Jersey lineage");
        var spotted=h.spawn(Husbandry.SPOTTED.get(),BENCH.west());
        spotted.setInLove(null);
        h.assertFalse(spotted.canMate(pig),"spotted pig lineage");
        var pheasant=h.spawn(Husbandry.PHEASANT.get(),BENCH.north());
        pheasant.hurt(h.getLevel().damageSources().generic(),100);
        h.assertItemEntityPresent(Ingredients.item("jp11209"),BENCH.north(),2);
        var hen=h.spawn(Husbandry.HEN.get(),BENCH.south());
        hen.eggTime=1;hen.aiStep();
        h.assertItemEntityPresent(Ingredients.item("jp12004"),BENCH.south(),2);
        var quail=h.spawn(Husbandry.QUAIL.get(),BENCH.west());
        quail.eggTime=1;quail.aiStep();
        h.assertItemEntityPresent(Ingredients.item("jp12002"),BENCH.west(),2);
        var guinea=h.spawn(Husbandry.GUINEA_FOWL.get(),BENCH.north());
        h.assertTrue(quail.getBbHeight()<hen.getBbHeight()&&hen.getBbHeight()<guinea.getBbHeight(),"distinct breed sizes");
        guinea.hurt(h.getLevel().damageSources().generic(),100);
        h.assertItemEntityPresent(Ingredients.item("jp11240"),BENCH.north(),2);
        for(var species:Fishery.SPECIES){
            var fish=h.spawn(species.type.get(),BENCH);
            h.assertTrue(fish.getBucketItemStack().is(species.bucket.get()),"bucket "+species.name);
            fish.hurt(h.getLevel().damageSources().generic(),100);
            h.assertItemEntityPresent(Ingredients.item(species.food),BENCH,2);
        }
        h.succeed();
    }
}
