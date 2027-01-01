package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class IngredientMeasureGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2);

    private static void put(GameTestHelper h,KitchenEntity kitchen,net.minecraft.world.entity.player.Player player,String line){
        long version=kitchen.version();
        kitchen.act(player,version,line);
        h.assertTrue(kitchen.version()!=version,line);
    }

    private static double foodMass(net.minecraft.world.entity.player.Player player,String id){
        double mass=0;
        var inventory=player.getInventory();
        for(int i=0;i<inventory.getContainerSize();i++){
            var stack=inventory.getItem(i);
            if(id.equals(Ingredients.id(stack)))mass+=Ingredients.available(stack)*stack.getCount();
        }
        return mass;
    }

    private static java.util.List<String> properties(java.util.List<CookingEngine.Part> parts){
        return parts.stream().map(p->p.massMg()+","+p.tempC()+","+p.surfaceC()+","+p.centerC()+","+p.mm()+","
                +p.product()+","+p.inputs()+","+p.craft()+","+p.breakdown()+","+p.brothMg()+","+p.flavorMg()+","
                +p.crisp()+","+p.cut()+","+p.contactJ()+","+p.brown()+","+p.waterMg()+","+p.coreSet()+","+p.frySeconds())
            .sorted().toList();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void crackAndSeparate(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(BENCH);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BENCH).above().getCenter());
        put(h,k,cook,"ware bowl");
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EGG,2));
        cook.setShiftKeyDown(true);
        h.useBlock(BENCH,cook);
        var cracked=k.meal().snapshot();
        h.assertTrue(cracked.activeMg()==55000&&cook.getMainHandItem().getCount()==1,"crack spends exactly one egg");
        h.assertTrue(cracked.parts().stream().anyMatch(p->p.product().equals("shell")&&p.massMg()==5500),"shell stays recoverable");
        var whisk=new ItemStack(KitchenTools.item("whisk"));
        cook.setItemInHand(InteractionHand.MAIN_HAND,whisk);
        cook.setXRot(-90);
        KitchenToolGameTests.select(h,cook,whisk,3);
        h.useBlock(BENCH,cook,KitchenToolGameTests.foodHit(k,k.getBlockPos(),"p0"));
        var separated=k.meal().snapshot();
        h.assertTrue(separated.activeMg()==55000&&separated.parts().size()==3,"separate without throwing away shell or albumen");
        for(String id:new String[]{"white","yolk"})h.assertTrue(separated.parts().stream().anyMatch(p->Material58.role(p,id)),id);
        h.assertTrue(CurryModel.Meal.load(k.meal().save()).snapshot().equals(separated),"split survives save");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void handPouredFlour(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(BENCH);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BENCH).above().getCenter());
        cook.setItemInHand(InteractionHand.MAIN_HAND,Ingredients.sample("flour"));
        long flour=Math.round(Ingredients.available(cook.getMainHandItem())*1000);
        h.useBlock(BENCH,cook);
        h.assertTrue(table.meal().blocks().stream().anyMatch(b->b.loose()&&b.name().equals("powder_heap")),
            "loose flour is deposited through the ordinary hand interaction");
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(BENCH,cook);
        var mix=table.meal().snapshot();
        h.assertTrue(mix.activeMg()==flour+50000&&mix.parts().getFirst().massMg()>flour,
            "water wets the heap without creating extra mass");
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void pourAndScrape(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).east().getCenter());
        h.setBlock(BENCH,Worktops.block("stockpot"));
        KitchenEntity pot=h.getBlockEntity(BENCH);
        var bowl=CurryModel.Meal.empty();
        bowl.apply("ware bowl");
        bowl.apply("layer onion 20");
        bowl.apply("pour oil 40");
        player.setItemInHand(InteractionHand.MAIN_HAND,PortableMeal.pack(bowl,true));
        h.useBlock(BENCH,player);
        var hand=player.getMainHandItem();
        var stuck=PortableMeal.read(hand.get(DataComponents.CUSTOM_DATA)).snapshot();
        long delivered=pot.meal().snapshot().activeMg();
        h.assertTrue(stuck.activeMg()>0&&stuck.activeMg()<40000&&stuck.activeMg()+delivered==60000,
            "only a film remains after pouring mixed ingredients");
        h.assertTrue(stuck.parts().size()==1&&stuck.parts().getFirst().inputs().contains("oil"),"solid left the bowl");
        var before=hand.copy();
        h.useBlock(BENCH,player);
        h.assertTrue(ItemStack.matches(before,player.getMainHandItem())&&pot.meal().snapshot().activeMg()==delivered,
            "repeated pour cannot erode the film");
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("rubber_spatula")));
        h.useBlock(BENCH,player);
        var empty=PortableMeal.read(player.getMainHandItem().get(DataComponents.CUSTOM_DATA));
        h.assertTrue(empty.snapshot().activeMg()==0&&pot.meal().snapshot().activeMg()==60000,"scrape every gram into the same pot");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void spoonMeasuresExactGrams(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity kitchen=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("spoon")));
        kitchen.act(player,kitchen.version(),"ware bowl");

        int taps=0;
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("flour")));
        player.setShiftKeyDown(true);
        for(int i=0;i<7;i++){put(h,kitchen,player,"harvest 12 16");taps++;}
        h.assertTrue(kitchen.meal().snapshot().activeMg()==70000,"7 sneak clicks measure 70 g flour");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==30,"70 g leaves a 30 g flour portion");
        h.assertTrue(foodMass(player,"flour")==30,"flour mass is not duplicated");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("wheat")));
        for(int i=0;i<3;i++){put(h,kitchen,player,"harvest 9 20");taps++;}
        h.assertTrue(kitchen.meal().snapshot().activeMg()==100000,"3 more sneak clicks measure 30 g strong flour");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==70,"30 g leaves a 70 g strong flour portion");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        for(int i=0;i<4;i++){put(h,kitchen,player,"harvest 20 16");taps++;}
        player.setShiftKeyDown(false);
        for(int i=0;i<5;i++){put(h,kitchen,player,"harvest 20 16");taps++;}
        h.assertTrue(kitchen.meal().snapshot().activeMg()==145000,"4×10 g + 5×1 g measures 45 g water");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==955,"bucket water remainder stays available");
        h.assertTrue(player.getInventory().countItem(Items.BUCKET)==1,"one empty bucket returned");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("salt")));
        for(int i=0;i<5;i++){put(h,kitchen,player,"harvest 25 20");taps++;}
        h.assertTrue(kitchen.meal().snapshot().activeMg()==150000,"five clicks measure 5 g salt");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==5,"salt remainder");
        h.assertTrue(taps==24,"complete udon measurement takes 24 spoon taps");
        var tokens=kitchen.meal().snapshot().parts().stream().map(CookingEngine.Part::token).collect(java.util.stream.Collectors.joining(","));
        h.assertTrue(kitchen.perform(player,kitchen.version(),"knead "+tokens+" 1"),"all measured portions can be mixed");
        var dough=kitchen.meal().snapshot().parts().getFirst();
        h.assertTrue(dough.massMg()==150000&&dough.craft().blend().noodle(3).equals("うどん"),"measured udon keeps all flour, water and salt");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("kansui")));
        put(h,kitchen,player,"harvest 16 22");
        h.assertTrue(kitchen.meal().snapshot().activeMg()==151000,"one click measures 1 g kansui");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==4,"kansui remainder");

        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EGG));
        player.setShiftKeyDown(true);
        for(int i=0;i<5;i++)put(h,kitchen,player,"harvest 16 11");
        h.assertTrue(kitchen.meal().snapshot().activeMg()==201000,"5×10 g measures 50 g egg");
        h.assertTrue(Ingredients.available(player.getMainHandItem())==5,"egg remainder");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void wrapRawNoodles(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        for(String line:"layer wheat 100;pour water 35;layer salt 1;layer kansui 1;knead p0,p1,p2,p3 60;rollingpin p0 1;noodle p0 width 2".split(";"))board.meal().apply(line);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.PAPER,2));
        h.useBlock(BENCH,player);h.useBlock(BENCH,player);
        h.assertTrue(board.meal().snapshot().activeMg()==0&&player.getInventory().countItem(Items.PAPER)==1,"pack once only");
        h.assertTrue(player.getInventory().countItem(Ingredients.item("jp01047"))==1&&foodMass(player,"jp01047")==137,"one usable station input plus 37g remainder");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void partialPortionStacksConserveMass(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        KitchenEntity kitchen=h.getBlockEntity(BENCH);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("spoon")));
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Ingredients.item("flour")));
        player.setShiftKeyDown(true);
        put(h,kitchen,player,"harvest 16 16");
        var stacked=player.getMainHandItem().copy();
        stacked.setCount(2);
        player.setItemInHand(InteractionHand.MAIN_HAND,stacked);
        double before=foodMass(player,"flour");
        put(h,kitchen,player,"harvest 16 16");
        h.assertTrue(foodMass(player,"flour")==before-10,"measuring across a partial stack loses no mass");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cutBoardToPanAndWash(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("cutting_board"));
        h.setBlock(BENCH.east(),Worktops.block("frying_pan"));
        h.setBlock(BENCH.south(),Worktops.block("sink"));
        KitchenEntity board=h.getBlockEntity(BENCH),pan=h.getBlockEntity(BENCH.east()),sink=h.getBlockEntity(BENCH.south());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        var meal=CurryModel.Meal.empty();
        meal.apply("layer jp06214 90.0 16 16");
        meal.apply("section p0 stroke 16 13 90");
        board.replace(board.shared().withMeal(meal));
        var carried=new ItemStack(Worktops.block("cutting_board").asItem());
        board.pack(carried,h.getLevel().registryAccess());
        player.setItemInHand(InteractionHand.MAIN_HAND,carried);
        Carry.emptyInto(pan,player,528);
        var result=pan.meal().snapshot();
        h.assertTrue(result.activeMg()==90000&&result.parts().size()==2,"both cut pieces enter a narrower pan");
        h.assertTrue(properties(result.parts()).equals(properties(meal.snapshot().parts())),"pan preserves cut and mass");
        pan.meal().apply("pan all sear 10 187");
        for(int i=0;i<4;i++)pan.meal().apply("pan all sear 10 190");
        h.assertTrue(pan.meal().snapshot().parts().stream().anyMatch(p->p.massMg()<10),"sub-resolution condensate");
        var spatula=new ItemStack(KitchenTools.item("wooden_spatula"));
        player.setItemInHand(InteractionHand.MAIN_HAND,spatula);
        var edge=new net.minecraft.world.phys.BlockHitResult(pan.getBlockPos().getCenter().add(.41,-.19,.41),
            net.minecraft.core.Direction.UP,pan.getBlockPos(),false);
        spatula.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,edge));
        h.assertTrue(pan.shared().effect().startsWith("混ぜた"),"pan-wide stir works between pieces");
        var heldPan=new ItemStack(Worktops.block("frying_pan").asItem());
        pan.pack(heldPan,h.getLevel().registryAccess());
        player.setItemInHand(InteractionHand.MAIN_HAND,heldPan);
        h.setBlock(BENCH.west(),CookingMod.TABLE.get());
        KitchenEntity plate=h.getBlockEntity(BENCH.west());
        for(int i=0;i<3;i++)Carry.servePan(plate,player,528);
        long served=pan.meal().snapshot().activeMg();
        h.assertTrue(CurryModel.Meal.load(plate.meal().save()).snapshot().activeMg()==served,"two pieces plus every last droplet survive reload");
        var drops=plate.meal().blocks().stream().filter(b->b.name().equals("condensate")).toList();
        h.assertTrue(drops.size()>=2&&drops.stream().allMatch(b->b.y()==3&&b.h()==1),"condensation settles on the plate, not in a tower");
        for(var p:plate.meal().snapshot().parts())if(!p.inputs().isEmpty())
            plate.meal().apply("eat "+p.token()+" "+p.massMg()/1000.);
        var platePos=plate.getBlockPos();
        var emptySpot=new net.minecraft.world.phys.BlockHitResult(platePos.getCenter().add(.28,.5,.28),
            net.minecraft.core.Direction.UP,platePos,false);
        player.setPos(platePos.above().getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("spoon")));
        var guided=FoodHit.aim(player,emptySpot);
        h.assertTrue(guided!=null&&guided.dish()==plate&&FoodHit.at(plate,guided.point()).token().equals(guided.token()),
            "a spoon over the empty plate surface targets an actual remaining drop");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("fork")));
        h.assertTrue(FoodHit.aim(player,emptySpot)==null,"fork must not seek droplets");
        h.assertTrue(SharedTable.load(heldPan.get(DataComponents.BLOCK_ENTITY_DATA).copyTag().getByteArray("CookingTable"))
            .snapshot().activeMg()==0,"pan can be washed");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(BENCH.south(),player);
        player.setItemInHand(InteractionHand.MAIN_HAND,carried);
        h.useBlock(BENCH.south(),player);
        var clean=SharedTable.load(carried.get(DataComponents.BLOCK_ENTITY_DATA).copyTag().getByteArray("CookingTable")).meal();
        h.assertTrue(sink.hygiene.water()==900&&clean.dirtyWare().isEmpty()&&clean.snapshot().activeMg()==0,"wash emptied board once");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void bowlAndBoardTransfersPreserveFood(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("cutting_board"));
        h.setBlock(BENCH.east(),Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BENCH),across=h.getBlockEntity(BENCH.east());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());

        var bowl=CurryModel.Meal.empty();
        bowl.apply("ware bowl");
        bowl.apply("layer flour 70");
        bowl.apply("layer wheat 30");
        bowl.apply("pour water 45");
        bowl.apply("layer salt 5");
        bowl.apply("knead p0,p1,p2,p3 60");
        bowl.apply("section p0 x 16 2");
        var original=bowl.snapshot().parts();
        long originalMg=bowl.snapshot().activeMg();
        player.setItemInHand(InteractionHand.MAIN_HAND,PortableMeal.pack(bowl,true));
        Carry.emptyInto(board,player,16+32*16);
        h.assertTrue(board.meal().snapshot().activeMg()==originalMg,"bowl empties its exact mass onto the board");
        h.assertTrue(properties(board.meal().snapshot().parts()).equals(properties(original)),"bowl transfer preserves dough blend and part properties");
        h.assertTrue(PortableMeal.read(player.getMainHandItem().get(DataComponents.CUSTOM_DATA)).snapshot().activeMg()==0,"bowl is empty");

        var carried=new ItemStack(Worktops.block("cutting_board").asItem());
        board.pack(carried,h.getLevel().registryAccess());
        player.setItemInHand(InteractionHand.MAIN_HAND,carried);
        Carry.emptyInto(across,player,16+32*16);
        h.assertTrue(across.meal().snapshot().activeMg()==originalMg,"board transfer keeps exact mass");
        h.assertTrue(properties(across.meal().snapshot().parts()).equals(properties(original)),"board transfer preserves dough blend and part properties");
        var empty=carried.get(DataComponents.BLOCK_ENTITY_DATA).copyTag();
        h.assertTrue(SharedTable.load(empty.getByteArray("CookingTable")).snapshot().activeMg()==0,"source board is empty");
        h.succeed();
    }
}
