package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class ApplianceGameTests {
    private static final BlockPos BASE=new BlockPos(2,1,2);
    @GameTest(template="kitchen",skyAccess=true)
    public static void largePotIgnition(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("stove"));
        h.setBlock(BASE.above(),Worktops.block("large_pot"));
        KitchenEntity stove=h.getBlockEntity(BASE),pot=h.getBlockEntity(BASE.above());
        var meal=pot.meal();
        for(int i=0;i<39;i++)meal.apply("pour water 50");
        meal.apply("pour water 0.061");
        meal.apply("layer jp06214 90");
        meal.apply("layer potato 140");
        var old=SharedTable.load(pot.shared().save());
        pot.replace(old);
        h.assertTrue(old.snapshot().activeMg()==2180061&&old.snapshot().parts().size()==42,"saved bucket servings");
        h.assertTrue(Appliance.toggle(stove,player),"ignite existing large pot");
        for(int step=0;step<3;step++){
            for(int i=0;i<20;i++)pot.advance();
            var hot=pot.meal().snapshot();
            h.assertTrue(pot.heating&&hot.grossMg()==2180061&&hot.parts().size()==3&&hot.parts().stream()
                    .anyMatch(p->p.waterMg()>1500000&&p.surfaceC()>20),"single hot bath with both vegetables: "+step);
        }
        pot.meal().apply("pour water 50");
        for(int i=0;i<20;i++)pot.advance();
        h.assertTrue(pot.meal().snapshot().parts().size()==3&&pot.heating,"top up the same bath");
        var saved=SharedTable.load(pot.shared().save());
        h.assertTrue(saved.snapshot().equals(pot.meal().snapshot()),"heated pot replay");
        h.assertTrue(Appliance.toggle(stove,player)&&!pot.heating&&Appliance.toggle(stove,player),"relight");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void pourLanding(GameTestHelper h)throws Exception{
        h.setBlock(BASE,Worktops.block("large_frying_pan"));
        KitchenEntity pan=h.getBlockEntity(BASE);
        pan.meal().apply("layer potato 100");
        pan.meal().apply("pour oil 5 12 14");
        pan.lastTarget=pan.meal().snapshot().parts().getLast().token();
        int cell=KitchenMotion.landing(pan,12+32*14);
        int x=cell&31,z=cell>>5&31,y=cell>>10;
        h.assertTrue(pan.meal().blocks().stream().anyMatch(b->pan.lastTarget.equals(b.token())&&x>=b.x()&&x<b.x()+b.w()
                &&z>=b.z()&&z<b.z()+b.d()&&y==b.y()+(FoodHit.film(b)?0:b.h())),"pour meets the actual oil surface");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void manyPieces(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        for(String id:new String[]{"large_pot","large_frying_pan"}){
            h.setBlock(BASE.above(),Worktops.block(id));
            KitchenEntity vessel=h.getBlockEntity(BASE.above());
            var meal=vessel.meal();
            meal.apply("layer cheese 125");
            meal.apply("knife p0 chop 25");
            if(id.equals("large_pot"))meal.apply("pour water 500");
            h.assertTrue(Appliance.toggle(stove,player),"ignite "+id);
            for(int i=0;i<20;i++)vessel.advance();
            var hot=vessel.meal().snapshot();
            h.assertTrue(vessel.heating&&hot.parts().stream().filter(p->p.inputs().contains("cheese")&&p.surfaceC()>20).count()==25,"heat every piece in "+id);
        }
        h.succeed();
    }
    @GameTest(template="kitchen",skyAccess=true)
    public static void tipContainers(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        var hand=InteractionHand.MAIN_HAND;
        var level=h.getLevel();
        var at=h.absolutePos(BASE);
        cook.setPos(at.east().getCenter());
        var hit=new BlockHitResult(at.getCenter(),Direction.UP,at,false);
        var bowl=CurryModel.Meal.empty();
        bowl.apply("ware bowl");
        bowl.apply("layer onion 25");
        bowl.apply("pour water 400");
        cook.setItemInHand(hand,PortableMeal.pack(bowl,true));
        var full=cook.getMainHandItem().copy();
        h.setBlock(BASE,Worktops.block("small_frying_pan"));
        h.useBlock(BASE,cook,hit);
        KitchenEntity small=h.getBlockEntity(BASE);
        h.assertTrue(ItemStack.matches(full,cook.getMainHandItem())&&small.meal().snapshot().activeMg()==0,"no partial spill");
        h.setBlock(BASE,Worktops.block("stockpot"));
        KitchenEntity pot=h.getBlockEntity(BASE);
        pot.meal().apply("pour water 50");
        h.useBlock(BASE,cook,hit);
        var empty=PortableMeal.read(cook.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        h.assertTrue(empty.ware()==Ware526.BOWL&&empty.snapshot().activeMg()==0&&pot.meal().snapshot().activeMg()==475000,"whole soup into occupied pot");
        h.setBlock(BASE.west(),Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BASE.west());
        board.meal().apply("layer onion 30");
        board.meal().apply("knife p0 cut 2 chef 100");
        board.meal().apply("layer potato 45");
        var pieces=board.meal().snapshot().parts().size();
        cook.setItemInHand(hand,ItemStack.EMPTY);
        var b=at.west();
        h.useBlock(BASE.west(),cook,new BlockHitResult(b.getCenter(),Direction.UP,b,false));
        h.assertTrue(level.isEmptyBlock(b)&&cook.getMainHandItem().is(Worktops.block("cutting_board").asItem()),"lift board");
        cook.getCooldowns().removeCooldown(cook.getMainHandItem().getItem());
        h.setBlock(BASE,Worktops.block("frying_pan"));
        h.useBlock(BASE,cook,hit);
        h.useBlock(BASE,cook,hit);
        KitchenEntity pan=h.getBlockEntity(BASE);
        var saved=SharedTable.load(pan.shared().save()).snapshot();
        h.assertTrue(saved.activeMg()==75000&&saved.parts().size()==pieces&&pieces>2,"all cuts transferred once");
        h.setBlock(BASE.west().below(),Blocks.STONE);
        cook.getMainHandItem().useOn(new UseOnContext(cook,hand,new BlockHitResult(b.below().getCenter(),Direction.UP,b.below(),false)));
        KitchenEntity back=h.getBlockEntity(BASE.west());
        h.assertTrue(back.meal().snapshot().activeMg()==0&&cook.getMainHandItem().isEmpty(),"replace empty board");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void portablePans(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        var level=h.getLevel();
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        var burner=new BlockHitResult(stove.getBlockPos().getCenter().add(0,.5,0),Direction.UP,stove.getBlockPos(),false);
        for(String id:new String[]{"small_frying_pan","frying_pan","large_frying_pan","wok"}){
            var block=Worktops.block(id);
            h.setBlock(BASE.above(),block);
            KitchenEntity pan=h.getBlockEntity(BASE.above());
            var hit=new BlockHitResult(pan.getBlockPos().getCenter(),Direction.NORTH,pan.getBlockPos(),false);
            cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EGG));
            pan.getBlockState().useItemOn(cook.getMainHandItem(),level,cook,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(cook.getMainHandItem().isEmpty()&&pan.meal().snapshot().activeMg()==55000,"side inserts one egg");
            h.assertFalse(Appliance.toggle(pan,cook),"only the stove controls heat");
            stove.getBlockState().useWithoutItem(level,cook,burner);
            h.assertTrue(pan.heating,"ignition below "+id);
            for(int i=0;i<20;i++)pan.advance();
            var before=pan.meal().snapshot();
            h.assertTrue(before.parts().getFirst().surfaceC()>20,"egg heated");
            pan.getBlockState().useWithoutItem(level,cook,hit);
            var hand=cook.getMainHandItem();
            h.assertTrue(hand.is(block.asItem())&&level.isEmptyBlock(hit.getBlockPos()),"pan is in one place");
            hand.useOn(new UseOnContext(cook,InteractionHand.MAIN_HAND,burner));
            KitchenEntity placed=h.getBlockEntity(BASE.above());
            h.assertTrue(!placed.heating&&placed.cookTicks==0&&cook.getMainHandItem().isEmpty()
                &&placed.meal().snapshot().equals(before),"placing preserves food without relighting "+id);
            placed.getBlockState().useWithoutItem(level,cook,hit);
            h.setBlock(BASE.west(),CookingMod.TABLE.get());
            KitchenEntity plate=h.getBlockEntity(BASE.west());
            var dish=new BlockHitResult(plate.getBlockPos().getCenter(),Direction.UP,plate.getBlockPos(),false);
            for(int i=0;i<2;i++)plate.getBlockState().useItemOn(cook.getMainHandItem(),level,cook,InteractionHand.MAIN_HAND,dish);
            h.assertTrue(plate.meal().snapshot().activeMg()==before.activeMg(),"serve only once");
            h.setBlock(BASE.west(),Blocks.AIR);
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void serveSteak(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("frying_pan"));
        h.setBlock(BASE.west(),CookingMod.TABLE.get());
        KitchenEntity pan=h.getBlockEntity(BASE),plate=h.getBlockEntity(BASE.west());
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        pan.act(cook,pan.version(),"harvest");
        pan.act(cook,pan.version(),"pan p0 sear 70 230");
        pan.act(cook,pan.version(),"pan p0 sear 15 180");
        var cooked=pan.meal().snapshot();
        h.assertTrue(cooked.parts().size()>=3,"multiple heat steps leave separate pools");
        var steak=cooked.parts().getFirst();
        h.assertTrue(cooked.activeMg()>steak.massMg(),"pan also contains drippings");
        pan.getBlockState().useWithoutItem(h.getLevel(),cook,new BlockHitResult(pan.getBlockPos().getCenter(),Direction.UP,pan.getBlockPos(),false));
        Carry.servePan(plate,cook,33);
        h.assertTrue(plate.meal().snapshot().activeMg()==0,"the steak does not fit in the corner");
        Carry.servePan(plate,cook,16+16*32);
        h.assertTrue(plate.meal().snapshot().parts().getFirst().equals(steak),"serve the steak before drippings");
        Carry.servePan(plate,cook,16+16*32);
        h.assertTrue(plate.meal().snapshot().activeMg()==cooked.activeMg(),"all food transferred exactly once");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void sizes(GameTestHelper h)throws Exception{
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        for(String id:new String[]{"small_pot","large_pot","small_frying_pan","large_frying_pan"}){
            h.setBlock(BASE.above(),Worktops.block(id));
            KitchenEntity vessel=h.getBlockEntity(BASE.above());
            var table=vessel.shared();
            h.assertFalse(vessel.perform(cook,vessel.version(),"ware plate"),"fixed vessel size");
            boolean small=id.startsWith("small");
            int grams=id.endsWith("pot")?1000:450;
            try{
                table.put("cook",table.revision(),"pour","water",grams,16,16);
                h.assertFalse(small,"small vessel accepted too much");
            }catch(IllegalArgumentException e){
                h.assertTrue(small&&table.snapshot().activeMg()==0,"large vessel rejected a valid amount or small one lost mass");
                table.put("cook",table.revision(),"pour","water",100,16,16);
            }
            h.assertTrue(Appliance.toggle(stove,cook),"heat "+id);
            for(int i=0;i<20;i++)vessel.advance();
            h.assertTrue(vessel.shared().snapshot().parts().getFirst().surfaceC()>20,"heated "+id);
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void reduceOnBurner(GameTestHelper h)throws Exception{
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        double low=0;
        for(int power:new int[]{1,3}){
            h.setBlock(BASE.above(),Blocks.AIR);
            h.setBlock(BASE.above(),Worktops.block("frying_pan"));
            KitchenEntity pan=h.getBlockEntity(BASE.above());
            pan.meal().apply("pour ketchup 145");
            pan.heatPower=power;
            h.assertTrue(Appliance.toggle(stove,cook),"light sauce pan");
            for(int i=0;i<8;i++){
                for(int tick=0;tick<20;tick++)pan.advance();
                pan.shared();
            }
            var frame=pan.meal().snapshot();
            h.assertTrue(frame.grossMg()==145000&&frame.clockSeconds()==80&&pan.heating,"repeated sauce heating has no lost steps");
            if(power==1)low=frame.parts().getFirst().tempC();
            else h.assertTrue(frame.parts().getFirst().tempC()>low,"power changes heat reaching sauce");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void stovePower(GameTestHelper h){
        h.setBlock(BASE,Worktops.block("stove"));
        h.setBlock(BASE.above(),Worktops.block("frying_pan"));
        KitchenEntity stove=h.getBlockEntity(BASE),pan=h.getBlockEntity(BASE.above());
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(h.absolutePos(BASE).east().getCenter());
        cook.setShiftKeyDown(true);
        h.useBlock(BASE,cook);
        cook.setShiftKeyDown(false);
        h.assertTrue(pan.heatPower==1&&!pan.heating,"shift control selects low power without ignition");
        h.assertTrue(Appliance.power(stove,cook)&&pan.heatPower==2,"power cycles");
        var saved=pan.saveCustomOnly(h.getLevel().registryAccess());
        h.setBlock(BASE.above(),Blocks.AIR);
        h.setBlock(BASE.above(),Worktops.block("frying_pan"));
        KitchenEntity restored=h.getBlockEntity(BASE.above());
        restored.loadCustomOnly(saved,h.getLevel().registryAccess());
        h.assertTrue(restored.heatPower==2,"power survives vessel reload");
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        restored.act(cook,restored.version(),"harvest");
        h.assertTrue(Appliance.toggle(stove,cook),"light burner");
        for(int i=0;i<20;i++)restored.advance();
        var hot=restored.meal().snapshot();
        h.assertTrue(Appliance.toggle(stove,cook)&&restored.residualTicks==2,"start residual heat");
        for(int pass=0;pass<2;pass++){
            for(int i=0;i<20;i++)restored.advance();
            restored.shared();
        }
        var rested=restored.meal().snapshot();
        h.assertTrue(restored.residualTicks==0&&rested.clockSeconds()==hot.clockSeconds()+20&&rested.grossMg()==hot.grossMg(),"rest without burner or mass gain");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void stoveHeat(GameTestHelper h){
        h.setBlock(BASE.above(),Worktops.block("frying_pan"));
        KitchenEntity pan=h.getBlockEntity(BASE.above());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BASE).east().getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BEEF));
        pan.act(player,pan.version(),"harvest");
        h.assertTrue(!Appliance.toggle(pan,player),"portable pan needs a stove");
        h.setBlock(BASE,Worktops.block("stove"));
        KitchenEntity stove=h.getBlockEntity(BASE);
        long version=pan.version(),station=pan.stationVersion();
        h.assertTrue(Appliance.toggle(stove,player)&&pan.heating&&!stove.heating,"stove controls pan");
        for(int i=0;i<20;i++)pan.advance();
        var cooked=pan.meal().snapshot();
        h.assertTrue(pan.version()!=version&&pan.stationVersion()==station&&cooked.grossMg()==150000
            &&cooked.parts().getFirst().surfaceC()>20&&Appliance.ambient(pan).equals("fry"),"heat the actual steak, not the station");
        h.setBlock(BASE,Blocks.AIR);
        for(int i=0;i<20;i++)pan.advance();
        h.assertTrue(!pan.heating&&Appliance.ambient(pan).isEmpty()&&pan.meal().snapshot().equals(cooked),"removing stove cuts heat");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void ovenDoor(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(BASE);
        player.setPos(pos.north(2).getCenter());
        var hand=InteractionHand.MAIN_HAND;
        h.setBlock(BASE,Worktops.block("oven"));
        KitchenEntity oven=h.getBlockEntity(BASE);
        var front=new BlockHitResult(pos.getCenter().add(0,0,-.5),Direction.NORTH,pos,false);
        var frame=new BlockHitResult(pos.getCenter().add(0,-.44,-.5),Direction.NORTH,pos,false);
        var start=new BlockHitResult(pos.getCenter().add(0,.32,-.5),Direction.NORTH,pos,false);
        var minus=new BlockHitResult(start.getLocation().add(.31,0,0),Direction.NORTH,pos,false);
        var plus=new BlockHitResult(start.getLocation().add(-.31,0,0),Direction.NORTH,pos,false);
        player.setItemInHand(hand,new ItemStack(Items.POTATO));
        h.setBlock(BASE.north(),Blocks.STONE);
        h.useBlock(BASE,player,front);
        h.assertTrue(!CabinetBlock.open(oven.getBlockState()),"cannot open through wall");
        h.setBlock(BASE.north(),Blocks.AIR);
        h.useBlock(BASE,player,front);
        h.assertTrue(CabinetBlock.open(oven.getBlockState())&&player.getMainHandItem().is(Items.POTATO),"open before loading");
        h.useBlock(BASE,player,front);
        h.assertTrue(player.getMainHandItem().isEmpty()&&oven.meal().snapshot().activeMg()>0,"load tray");
        h.useBlock(BASE,player,start);
        h.assertTrue(!oven.heating,"no heat with open door");
        h.useBlock(BASE,player,frame);
        for(int i=0;i<16;i++)h.useBlock(BASE,player,minus);
        h.assertTrue(oven.ovenC==40,"minimum set point");
        var saved=oven.saveCustomOnly(h.getLevel().registryAccess());
        h.useBlock(BASE,player,start);
        for(int i=0;i<20;i++)oven.advance();
        double low=oven.meal().snapshot().parts().getFirst().surfaceC();
        h.useBlock(BASE,player,front);
        h.assertTrue(!oven.heating&&CabinetBlock.open(oven.getBlockState()),"opening interrupts bake");
        h.useBlock(BASE,player,front);
        h.assertTrue(player.getMainHandItem().is(CookingMod.HAND_FOOD.get()),"return baked food without minting a plate");
        h.setBlock(BASE,Blocks.AIR);
        h.setBlock(BASE,Worktops.block("oven"));
        KitchenEntity hot=h.getBlockEntity(BASE);
        hot.loadCustomOnly(saved,h.getLevel().registryAccess());
        h.assertTrue(hot.ovenC==40&&hot.meal().snapshot().activeMg()>0,"restore tray and temperature");
        player.setItemInHand(hand,ItemStack.EMPTY);
        for(int i=0;i<28;i++)h.useBlock(BASE,player,plus);
        h.assertTrue(hot.ovenC==300,"maximum set point");
        h.useBlock(BASE,player,start);
        for(int i=0;i<20;i++)hot.advance();
        h.assertTrue(hot.meal().snapshot().parts().getFirst().surfaceC()>low,"setting changes actual baking");
        h.useBlock(BASE,player,front);
        h.useBlock(BASE,player,front);
        var baked=PortableMeal.read(player.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        var plated=PortableMeal.pack(baked,true);
        player.setItemInHand(hand,plated);
        h.useBlock(BASE,player,front);
        h.assertTrue(hot.ovenDish&&player.getMainHandItem().isEmpty(),"insert plate");
        h.useBlock(BASE,player,front);
        h.assertTrue(!hot.ovenDish&&ItemStack.matches(player.getMainHandItem(),plated),"return original plate once");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void independentHeat(GameTestHelper h)throws Exception{
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BASE).east().getCenter());
        for(String id:new String[]{"oven","griddle","rice_cooker"}){
            h.setBlock(BASE,Worktops.block(id));
            KitchenEntity vessel=h.getBlockEntity(BASE);
            h.assertTrue(!Appliance.toggle(vessel,player),"no empty heating");
            var table=vessel.shared();
            table.put("cook",table.revision(),"layer","potato",80,16,16);
            if(id.equals("rice_cooker"))table.put("cook",table.revision(),"pour","water",200,16,16);
            h.assertTrue(Appliance.toggle(vessel,player),id+" has independent heat");
            for(int i=0;i<20;i++)vessel.advance();
            var frame=vessel.shared().snapshot();
            h.assertTrue(frame.parts().stream().allMatch(p->p.tempC()>20)&&frame.clockSeconds()>0,id+" heats all contents");
            h.assertTrue(Appliance.toggle(vessel,player)&&!vessel.heating,"manual shutoff");
            h.assertTrue(SharedTable.load(table.save()).snapshot().equals(frame),id+" replays cooked state");
        }
        h.succeed();
    }
}
