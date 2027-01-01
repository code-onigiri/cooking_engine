package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class HandWorkGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2);

    private static KitchenEntity table(GameTestHelper h){
        h.setBlock(BENCH,Blocks.AIR);
        h.setBlock(BENCH,CookingMod.TABLE.get());
        return h.getBlockEntity(BENCH);
    }
    private static net.minecraft.world.entity.player.Player player(GameTestHelper h,BlockPos absolute){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(absolute.above().getCenter());
        player.setXRot(-90);
        player.setShiftKeyDown(false);
        return player;
    }
    private static void meal(KitchenEntity kitchen,String script)throws Exception{
        var meal=CurryModel.Meal.empty();
        for(String step:script.split(";"))meal.apply(step);
        kitchen.replace(kitchen.shared().withMeal(meal));
    }
    private static ItemStack glove(GameTestHelper h,net.minecraft.world.entity.player.Player player,int mode){
        var stack=new ItemStack(HandWork.item());
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        for(int i=0;i<mode;i++){
            stack.use(h.getLevel(),player,InteractionHand.MAIN_HAND);
            player.getCooldowns().removeCooldown(stack.getItem());
        }
        return stack;
    }
    private static BlockHitResult hitAt(KitchenEntity kitchen,BlockPos pos,int x,int z){
        var block=kitchen.meal().blocks().stream()
            .filter(b->b.token()!=null&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d())
            .max(java.util.Comparator.comparingInt(b->b.y()+b.h())).orElseThrow();
        var point=new Vec3(pos.getX()+kitchen.shiftX()+(x+.5)/32.,
            pos.getY()+1+Worktops.offset(kitchen.getBlockState())+(block.y()+.5)/32.,
            pos.getZ()+kitchen.shiftZ()+(z+.5)/32.);
        return new BlockHitResult(point,Direction.UP,pos,false);
    }
    private static BlockHitResult surface(BlockPos pos,int x,int z){
        return new BlockHitResult(new Vec3(pos.getX()+(x+.5)/32.,pos.getY()+1,pos.getZ()+(z+.5)/32.),Direction.UP,pos,false);
    }
    private static int[] span(KitchenEntity kitchen){
        int x0=32,x1=0,z0=32,z1=0;
        for(var b:kitchen.meal().blocks())if(b.token()!=null){
            x0=Math.min(x0,b.x());x1=Math.max(x1,b.x()+b.w());
            z0=Math.min(z0,b.z());z1=Math.max(z1,b.z()+b.d());
        }
        return new int[]{x0,x1,z0,z1};
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void moveTurnAlignAndGloveSave(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer beef 60;size p0 8 5 3");
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        var glove=glove(h,player,0);
        long revision=kitchen.version();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.version()==revision,"first move click only selects");
        h.useBlock(BENCH,player,surface(pos,10,12));
        h.assertTrue(kitchen.version()!=revision,"second aimed click repositions");
        var s=span(kitchen);
        h.assertTrue(Math.abs((s[0]+s[1])/2.-10)<=.6&&Math.abs((s[2]+s[3])/2.-12)<=.6,"aimed centre");
        h.assertTrue(HandWork.hint(player,kitchen).contains("食材を選ぶ"),"move selection clears after use");

        glove=glove(h,player,1);
        int w=s[1]-s[0],d=s[3]-s[2];
        h.useBlock(BENCH,player,hitAt(kitchen,pos,(s[0]+s[1])/2,(s[2]+s[3])/2));
        s=span(kitchen);
        h.assertTrue(s[1]-s[0]==d&&s[3]-s[2]==w,"aimed turn rotates a quarter turn");

        glove=glove(h,player,2);
        var registry=h.getLevel().registryAccess();
        var saved=ItemStack.parseOptional(registry,(CompoundTag)glove.save(registry));
        h.assertTrue(saved.getItem()==HandWork.item(),"kitchen glove item round-trips");
        player.setItemInHand(InteractionHand.MAIN_HAND,saved);
        h.assertTrue(HandWork.hint(player,kitchen).contains("整列"),"glove mode survives item save");
        revision=kitchen.version();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,(s[0]+s[1])/2,(s[2]+s[3])/2));
        h.assertTrue(kitchen.version()!=revision,"align applies through the glove");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void emptyHandCornerAndPickupSeparation(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer beef 60;size p0 8 5 3");
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("rolling_pin")));
        long revision=kitchen.version();
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,hitAt(kitchen,pos,16,16)));
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,surface(pos,10,12)));
        h.assertTrue(kitchen.version()!=revision,"empty main hand plus offhand tool repositions food");
        var corner=new BlockHitResult(new Vec3(pos.getX()+.03,pos.getY()+1,pos.getZ()+.03),Direction.UP,pos,false);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,corner));
        h.assertTrue(HandWork.hint(player,kitchen).contains("回転"),"table corner cycles empty-hand mode");

        h.setBlock(BENCH,Worktops.block("cutting_board"));
        var board=h.absolutePos(BENCH);
        var hit=new BlockHitResult(board.getCenter().add(0,-.375,0),Direction.UP,board,false);
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,board,hit));
        h.useBlock(BENCH,player,hit);
        h.assertTrue(player.getMainHandItem().is(Worktops.block("cutting_board").asItem()),"portable empty-hand pickup is unchanged");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void palmPullAndFold(GameTestHelper h)throws Exception{
        var k=table(h);
        var pos=h.absolutePos(BENCH);
        var cook=player(h,pos);
        String sheet="layer flour 100;pour water 50;knead p0,p1 60;dough p0 work 100;size p0 10 8 3;move p0 16 16";
        for(String gesture:java.util.List.of("press","pull","foldedge")){
            meal(k,sheet);
            var glove=glove(h,cook,0);
            String label=switch(gesture){case "press"->"生地を押す";case "pull"->"生地を引く";default->"端から折る";};
            for(int n=0;n<20&&!HandWork.hint(cook,k).contains(label);n++){
                glove.use(h.getLevel(),cook,InteractionHand.MAIN_HAND);
                cook.getCooldowns().removeCooldown(glove.getItem());
            }
            int x=gesture.equals("foldedge")?11:17;
            h.useBlock(BENCH,cook,hitAt(k,pos,x,16));
            var expected=CurryModel.Meal.empty();
            for(String step:sheet.split(";"))expected.apply(step);
            expected.apply("dough p0 "+gesture+" "+x+" 16");
            h.assertTrue(k.meal().blocks().equals(expected.blocks())&&k.meal().snapshot().activeMg()==150000,
                "glove applies "+gesture+" at the actual contact point without losing dough");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void doughRoundStretchTear(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(KitchenTools.item("rolling_pin")));
        String dough="layer flour 60;pour water 35;knead p0,p1 60";

        meal(kitchen,dough);
        glove(h,player,3);
        long revision=kitchen.version();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.version()!=revision,"round shapes kneaded dough");

        meal(kitchen,dough);
        glove(h,player,4);
        int height=kitchen.meal().blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        int rolled=kitchen.meal().blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        h.assertTrue(rolled<height,"offhand rolling pin stretches dough into a sheet");

        meal(kitchen,dough);
        glove(h,player,5);
        int parts=kitchen.meal().snapshot().parts().size();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.meal().snapshot().parts().size()>parts,"tear splits dough");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void filledForms(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        String gyozaBase="layer flour 40;size p0 10 10 1;layer mince 25";

        meal(kitchen,gyozaBase);
        glove(h,player,6);
        long revision=kitchen.version();
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        long filling=kitchen.meal().blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
        h.assertTrue(kitchen.version()!=revision&&filling>0,"wrap closes around filling");

        meal(kitchen,gyozaBase);
        glove(h,player,7);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.shared().effect().contains("ひだ"),"fill then second click pleats gyoza");

        meal(kitchen,gyozaBase);
        glove(h,player,11);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.shared().effect().contains("ひね"),"bun mode twists nikuman closed");

        meal(kitchen,gyozaBase);
        glove(h,player,10);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.shared().effect().contains("縁"),"sealed mode makes flat ravioli");

        meal(kitchen,"layer flour 80;size p0 15 10 2;layer butter 30;fold p0 p1");
        glove(h,player,8);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(kitchen.shared().effect().contains("三日月"),"crescent mode reaches croissant form");

        meal(kitchen,"layer egg 90;size p0 19 14 2;layer cheese 20 20 16;size p1 6 9 1;pan p0,p1 sear 75 145");
        glove(h,player,9);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,20,16));
        h.assertTrue(kitchen.shared().effect().contains("半月"),"halfmoon mode reaches omelette form");
        h.succeed();
    }
}
