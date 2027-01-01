package cooking.engine;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class KitchenToolGameTests {
    @GameTest(template="kitchen")
    public static void stirFromPanRim(GameTestHelper h)throws Exception{
        var pan=new BlockPos(2,1,2);
        h.setBlock(pan,Worktops.block("frying_pan"));
        KitchenEntity k=h.getBlockEntity(pan);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(pan);
        player.setPos(pos.north().getCenter());
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(pos.getCenter().add(0,-.35,-.5),Direction.NORTH,pos,false);
        player.setItemInHand(hand,new ItemStack(Items.EGG));
        player.setShiftKeyDown(true);
        var use=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player,hand,pos,hit);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(use);
        h.assertTrue(use.getUseBlock()==net.neoforged.neoforge.common.util.TriState.TRUE,"do not throw eggs past the pan rim");
        h.useBlock(pan,player,hit);
        player.setShiftKeyDown(false);
        h.assertTrue(player.getMainHandItem().isEmpty()&&k.meal().snapshot().activeMg()==55000,"crack into pan");
        player.setItemInHand(hand,Ingredients.sample("tomato"));
        h.useBlock(pan,player,hit);
        k.meal().apply("pan all sear 75 155");
        var tool=new ItemStack(KitchenTools.item("wooden_spatula"));
        player.setItemInHand(hand,tool);
        tool.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,hit));
        h.assertTrue(k.meal().dish().name().equals("トマトと卵の中華炒め"),"the whole pan was heated and stirred: "+k.meal().dish());
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void coatTargetAndScrape(GameTestHelper h)throws Exception{
        var table=new BlockPos(2,1,2);
        h.setBlock(table,CookingMod.TABLE.get());
        KitchenEntity k=h.getBlockEntity(table);
        var pos=h.absolutePos(table);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(pos.above().getCenter());
        cook.setXRot(-90);
        var spatula=new ItemStack(KitchenTools.item("wooden_spatula"));
        cook.setItemInHand(InteractionHand.MAIN_HAND,spatula);
        for(String command:new String[]{"layer fish 60 10 13","size p0 6 5 3","layer potato 30 22 13","size p1 4 4 3","layer flour 20 16 23"})k.meal().apply(command);
        select(h,cook,spatula,2);
        useTool(h,cook,table,foodHit(k,pos,"p0"),k,"coat selected fish rather than neighbouring potato");
        var coated=k.meal().snapshot();
        h.assertTrue(coated.activeMg()==110000&&coated.parts().getFirst().craft().coatMg()>0&&coated.parts().get(1).massMg()==30000,"only selected food picks up coating");
        var sauce=CurryModel.Meal.empty();
        sauce.apply("pour ketchup 145");sauce.apply("reduce p0 240 165");
        k.replace(k.shared().withMeal(sauce));
        select(h,cook,spatula,3);
        useTool(h,cook,table,foodHit(k,pos,"p0"),k,"scrape browned surface");
        h.assertTrue(k.meal().blocks().stream().anyMatch(b->b.name().equals("scraped")),"fond released with wooden spatula");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void tipReachesLastMorsel(GameTestHelper h)throws Exception{
        var at=new BlockPos(2,1,2);
        h.setBlock(at,CookingMod.TABLE.get());
        KitchenEntity table=h.getBlockEntity(at);
        var pos=h.absolutePos(at);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.above().getCenter());
        var meal=CurryModel.Meal.empty();
        meal.apply("layer tofu 5");
        meal.apply("size p0 1 1 1");
        meal.apply("move p0 16 16");
        table.replace(table.shared().withMeal(meal));
        var spoon=new ItemStack(KitchenTools.item("spoon"));
        player.setItemInHand(InteractionHand.MAIN_HAND,spoon);
        for(int distance:new int[]{3,2}){
            var point=pos.getCenter().add(.5/32,.5,(.5-distance)/32);
            var hit=new BlockHitResult(point,Direction.UP,pos,false);
            spoon.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(table.meal().snapshot().activeMg()==(distance==3?5000:0),"spoon radius from empty cell: "+distance);
        }
        h.assertTrue(table.shared().intake(player.getStringUUID()).massMg()==5000,"last bite credited once");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void selectedTask(GameTestHelper h){
        var board=new BlockPos(2,1,2);
        h.setBlock(board,Worktops.block("cutting_board"));
        KitchenEntity kitchen=h.getBlockEntity(board);
        var pos=h.absolutePos(board);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var hand=InteractionHand.MAIN_HAND;
        player.setPos(pos.above().getCenter());
        player.setXRot(-90);
        var hit=new BlockHitResult(pos.getCenter().add(0,-.375,0),Direction.UP,pos,false);
        player.setItemInHand(hand,new ItemStack(Items.CARROT));
        h.useBlock(board,player,hit);
        var knife=new ItemStack(KitchenTools.item("santoku"));
        player.setItemInHand(hand,knife);
        knife.use(h.getLevel(),player,hand);
        var registry=h.getLevel().registryAccess();
        var saved=ItemStack.parseOptional(registry,(net.minecraft.nbt.CompoundTag)knife.save(registry));
        h.assertTrue(KitchenTools.mode(saved)==1&&KitchenTools.mode(new ItemStack(knife.getItem()))==0,"individual knife remembers task");
        player.setItemInHand(hand,saved);
        player.getCooldowns().removeCooldown(saved.getItem());
        h.useBlock(board,player,hit);
        var cut=kitchen.meal().snapshot();
        h.assertTrue(cut.parts().size()==4&&cut.activeMg()==90000&&KitchenTools.mode(saved)==1,"right click chops instead of slicing");
        player.setShiftKeyDown(true);
        saved.use(h.getLevel(),player,hand);
        h.assertTrue(KitchenTools.mode(saved)==0,"cycle backwards");
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void handmadeNoodles(GameTestHelper h)throws Exception{
        var bowlPos=new BlockPos(2,1,2);
        h.setBlock(bowlPos,CookingMod.PLACED_DISH.get());
        KitchenEntity kitchen=h.getBlockEntity(bowlPos);
        var empty=CurryModel.Meal.empty();
        empty.apply("ware bowl");
        kitchen.replace(kitchen.shared().withMeal(empty));
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(bowlPos);
        player.setPos(pos.above().getCenter());player.setXRot(-90);
        var hit=new BlockHitResult(pos.getCenter().add(0,-.40625,0),Direction.UP,pos,false);
        var hand=InteractionHand.MAIN_HAND;
        for(var stack:java.util.List.of(Ingredients.sample("flour"),Ingredients.sample("wheat"),new ItemStack(Items.WATER_BUCKET),
                Ingredients.sample("salt"),Ingredients.sample("kansui"))){
            h.assertTrue(!stack.isEmpty(),"dough ingredient is registered");
            player.setItemInHand(hand,stack);
            h.useBlock(bowlPos,player,hit);
        }
        h.assertTrue(kitchen.meal().snapshot().parts().size()==5,"dry dough ingredients fit in the placed bowl");
        var pin=new ItemStack(KitchenTools.item("rolling_pin"));
        player.setItemInHand(hand,pin);
        select(h,player,pin,4);
        useTool(h,player,bowlPos,hit,kitchen,"mix dry flour water salt and kansui");
        var mixed=kitchen.meal().snapshot();
        h.assertTrue(mixed.parts().size()==1&&mixed.parts().getFirst().craft().blend()!=null,"mixing leaves one blended dough");
        String dough=mixed.parts().getFirst().token();

        player.setItemInHand(hand,new ItemStack(Items.WATER_BUCKET));
        h.useBlock(bowlPos,player,hit);
        player.setItemInHand(hand,pin);
        select(h,player,pin,1);
        useTool(h,player,bowlPos,foodHit(kitchen,pos,dough),kitchen,"re-knead dry dough with extra water");
        h.assertTrue(kitchen.meal().snapshot().parts().size()==1,"extra water joins the dough instead of remaining separate");
        player.setItemInHand(hand,new ItemStack(Items.EGG));
        h.useBlock(bowlPos,player,hit);
        player.setItemInHand(hand,pin);
        useTool(h,player,bowlPos,foodHit(kitchen,pos,dough),kitchen,"re-knead dough with egg");
        h.assertTrue(kitchen.meal().snapshot().parts().size()==1,"egg joins the dough");
        player.setItemInHand(hand,Ingredients.sample("flour"));
        h.useBlock(bowlPos,player,hit);
        player.setItemInHand(hand,pin);
        useTool(h,player,bowlPos,foodHit(kitchen,pos,dough),kitchen,"re-knead wet dough with extra flour");
        mixed=kitchen.meal().snapshot();
        h.assertTrue(mixed.parts().size()==1,"extra flour joins the dough instead of remaining separate");

        player.setItemInHand(hand,new ItemStack(Items.WHITE_WOOL));
        useTool(h,player,bowlPos,hit,kitchen,"cloth-covered room-temperature rest");
        KitchenTimerGameTests.age(kitchen,4000);
        player.setItemInHand(hand,pin);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.WHITE_CARPET));
        select(h,player,pin,2);
        player.setShiftKeyDown(true);
        useTool(h,player,bowlPos,hit,kitchen,"cloth-covered cold rest");
        KitchenTimerGameTests.age(kitchen,4000);
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        select(h,player,pin,3);
        useTool(h,player,bowlPos,hit,kitchen,"warm proof");
        KitchenTimerGameTests.age(kitchen,4000);
        player.setShiftKeyDown(true);
        useTool(h,player,bowlPos,hit,kitchen,"cooler proof");
        KitchenTimerGameTests.age(kitchen,4000);
        player.setShiftKeyDown(false);

        long rested=kitchen.meal().snapshot().activeMg();
        player.setItemInHand(hand,ItemStack.EMPTY);
        PortableMeal.lift(kitchen,player,true);
        h.setBlock(bowlPos,Worktops.block("cutting_board"));
        kitchen=h.getBlockEntity(bowlPos);
        h.useBlock(bowlPos,player,hit);
        h.assertTrue(kitchen.meal().snapshot().activeMg()==rested,"pour fermented dough onto board");
        player.setItemInHand(hand,pin);
        select(h,player,pin,0);
        useTool(h,player,bowlPos,hit,kitchen,"roll dough before folding");
        select(h,player,pin,5);
        useTool(h,player,bowlPos,hit,kitchen,"fold dough");
        select(h,player,pin,0);
        useTool(h,player,bowlPos,hit,kitchen,"roll folded dough");

        long beforeCut=kitchen.meal().snapshot().activeMg();
        var knife=new ItemStack(KitchenTools.item("santoku"));
        player.setItemInHand(hand,knife);
        select(h,player,knife,2);
        useTool(h,player,bowlPos,hit,kitchen,"cut noodles three millimetres wide");
        var meal=kitchen.meal().snapshot();
        h.assertTrue(meal.parts().size()>4&&meal.activeMg()==beforeCut,"width cuts retain hydrated dough mass");
        h.assertTrue(meal.parts().stream().allMatch(p->Math.abs(p.mm()-3)<.01),"knife mode selects exact 3 mm width");
        h.succeed();
    }
    static void select(GameTestHelper h,net.minecraft.world.entity.player.Player player,ItemStack stack,int target){
        int size=((KitchenTools)stack.getItem()).tasks.size();
        int forward=Math.floorMod(target-KitchenTools.mode(stack),size);
        boolean backward=forward>size/2;
        int count=backward?size-forward:forward;
        player.setShiftKeyDown(backward);
        for(int i=0;i<count;i++){
            stack.use(h.getLevel(),player,InteractionHand.MAIN_HAND);
            player.getCooldowns().removeCooldown(stack.getItem());
        }
        player.setShiftKeyDown(false);
        h.assertTrue(KitchenTools.mode(stack)==target,"select tool mode "+target);
    }
    private static void useTool(GameTestHelper h,net.minecraft.world.entity.player.Player player,BlockPos pos,BlockHitResult hit,KitchenEntity kitchen,String step){
        long before=kitchen.version();
        int timers=kitchen.timerJobs.size();
        h.useBlock(pos,player,hit);
        h.assertTrue(kitchen.version()!=before||kitchen.timerJobs.size()>timers,step);
    }
    static BlockHitResult foodHit(KitchenEntity kitchen,BlockPos pos,String token){
        var b=kitchen.meal().blocks().stream().filter(block->token.equals(block.token())).findFirst().orElseThrow();
        var point=new net.minecraft.world.phys.Vec3(
                pos.getX()+kitchen.shiftX()+(b.x()+b.w()/2.)/32,
                pos.getY()+1+Worktops.offset(kitchen.getBlockState())+(b.y()+.5)/32,
                pos.getZ()+kitchen.shiftZ()+(b.z()+b.d()/2.)/32);
        return new BlockHitResult(point,Direction.UP,pos,false);
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void cutAndEat(GameTestHelper h){
        var board=new BlockPos(2,1,2);
        h.setBlock(board,Worktops.block("cutting_board"));
        KitchenEntity kitchen=h.getBlockEntity(board);
        var pos=h.absolutePos(board);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.above().getCenter());
        player.setYRot(0);
        var center=new BlockHitResult(pos.getCenter().add(0,-.375,0),Direction.UP,pos,false);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        h.useBlock(board,player,center);
        h.assertTrue(player.getMainHandItem().isEmpty()&&kitchen.meal().snapshot().activeMg()==150000,"place beef from hand");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("santoku")));
        h.useBlock(board,player,center);
        var cut=kitchen.meal().snapshot();
        h.assertTrue(cut.parts().size()==2&&cut.activeMg()==150000,"cut beef without losing mass");
        h.useBlock(board,player,center);
        var repeated=kitchen.meal().snapshot();
        h.assertTrue(repeated.parts().size()==3&&repeated.activeMg()==150000,"repeat at the blade gap without losing mass");
        var bite=kitchen.meal().blocks().stream().filter(b->b.token()!=null).findFirst().orElseThrow();
        var left=new BlockHitResult(center.getLocation().add((bite.x()+.5-16)/32,0,(bite.z()+.5-16)/32),Direction.UP,pos,false);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(KitchenTools.item("fork")));
        h.useBlock(board,player,left);
        long eaten=150000-kitchen.meal().snapshot().activeMg();
        h.assertTrue(eaten>0&&eaten<150000&&kitchen.shared().intake(player.getStringUUID()).massMg()==eaten,"credit only the forkful removed");
        h.succeed();
    }
}
