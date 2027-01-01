package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class HandMovementGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2),OTHER=new BlockPos(4,1,2);

    private static KitchenEntity table(GameTestHelper h,BlockPos pos){
        h.setBlock(pos,Blocks.AIR);
        h.setBlock(pos,CookingMod.TABLE.get());
        return h.getBlockEntity(pos);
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
    private static ItemStack glove(GameTestHelper h,net.minecraft.world.entity.player.Player player){
        var stack=new ItemStack(HandWork.item());
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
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
    private static String selected(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?"":data.copyTag().getString("cooking_engine:hand_token");
    }
    private static int turns(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?0:data.copyTag().getInt("cooking_engine:hand_turns");
    }
    private static void tick(net.minecraft.world.entity.player.Player player){
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void rotatedMoveAcrossWorktopsCollisionAndReplay(GameTestHelper h)throws Exception{
        var source=table(h,BENCH);
        var dest=table(h,OTHER);
        meal(source,"layer beef 60;size p0 8 5 3");
        meal(dest,"layer potato 40;size p0 8 6 3;move p0 12 10");
        var sourcePos=h.absolutePos(BENCH);
        var destPos=h.absolutePos(OTHER);
        var player=player(h,sourcePos);
        var glove=glove(h,player);

        h.useBlock(BENCH,player,hitAt(source,sourcePos,16,16));
        h.assertTrue(selected(glove).equals("p0"),"move mode selects the ingredient");
        player.setShiftKeyDown(true);
        h.useBlock(BENCH,player,surface(sourcePos,24,16));
        player.setShiftKeyDown(false);
        h.assertTrue(turns(glove)==1,"shift click rotates the held ingredient without changing the meal");

        var edge=HandWork.preview(player,source,surface(sourcePos,1,16).getLocation());
        h.assertTrue(edge!=null&&!edge.valid()&&edge.boxes().stream().anyMatch(b->b.x()<0),
            "blocked preview marks the part of the rotated footprint beyond the edge");
        var hit=surface(destPos,12,13);
        var preview=HandWork.preview(player,dest,hit.getLocation());
        h.assertTrue(preview!=null&&preview.valid()&&!preview.boxes().isEmpty(),"collision-aware placement preview");
        h.assertTrue(preview.boxes().stream().mapToInt(HandWork.Box::y).min().orElseThrow()>=5,"preview rises over the obstacle");
        h.assertTrue(HandWork.preview(player,dest,hit.getLocation())==preview,"stationary preview is cached");
        var occupied=HandWork.preview(player,dest,surface(destPos,10,10).getLocation());
        h.assertTrue(occupied!=null&&!occupied.valid()&&occupied.reason().contains("選択切替"),"p0 on another table is a different ingredient");

        long mass=source.meal().snapshot().activeMg()+dest.meal().snapshot().activeMg();
        h.useBlock(OTHER,player,hit);
        h.assertTrue(source.meal().snapshot().activeMg()==0,"source gives up the whole held ingredient");
        h.assertTrue(dest.meal().snapshot().activeMg()==mass,"cross-worktop move conserves mass");
        h.assertTrue(selected(glove).isEmpty(),"successful placement clears the held ingredient");
        var moved=dest.meal().snapshot().parts().stream().filter(p->p.inputs().contains("beef")).findFirst().orElseThrow();
        int x0=32,x1=0,z0=32,z1=0,y0=32;
        for(var b:dest.meal().blocks())if(moved.token().equals(b.token())){
            x0=Math.min(x0,b.x());x1=Math.max(x1,b.x()+b.w());
            z0=Math.min(z0,b.z());z1=Math.max(z1,b.z()+b.d());y0=Math.min(y0,b.y());
        }
        h.assertTrue(x1-x0==5&&z1-z0==8,"quarter turn is applied during cross-worktop placement");
        h.assertTrue(y0>=5,"placed ingredient rests on the collision surface");
        var replay=CurryModel.Meal.load(dest.meal().save());
        h.assertTrue(replay.blocks().equals(dest.meal().blocks()),"rotated transfer survives meal replay");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void switchCancelAndStaleTargetAreSafe(GameTestHelper h)throws Exception{
        var kitchen=table(h,BENCH);
        meal(kitchen,"layer beef 40;size p0 5 5 2;layer potato 40;size p1 4 4 2;move p1 22 16");
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        var glove=glove(h,player);

        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.useBlock(BENCH,player,hitAt(kitchen,pos,22,16));
        h.assertTrue(selected(glove).equals("p1"),"clicking another ingredient switches the held selection");
        h.useBlock(BENCH,player,hitAt(kitchen,pos,22,16));
        h.assertTrue(selected(glove).isEmpty(),"clicking it again cancels the selection");

        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        h.assertTrue(selected(glove).equals("p0"),"ingredient can be selected again");
        long before=kitchen.meal().snapshot().activeMg();
        h.assertTrue(kitchen.perform(player,kitchen.version(),"turn p0 1"),"external operation makes the selection stale");
        h.useBlock(BENCH,player,hitAt(kitchen,pos,22,16));
        h.assertTrue(selected(glove).isEmpty(),"stale selection is cancelled rather than switched unsafely");
        h.assertTrue(kitchen.meal().snapshot().activeMg()==before,"stale cancellation does not move food");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void walkingPickupSurvivesSaveAndPlacesAfterFailure(GameTestHelper h)throws Exception{
        var source=table(h,BENCH);
        var dest=table(h,OTHER);
        meal(source,"layer beef 60;size p0 8 5 3");
        meal(dest,"layer potato 40;size p0 8 6 3;move p0 12 10");
        var sourcePos=h.absolutePos(BENCH);
        var destPos=h.absolutePos(OTHER);
        var player=player(h,sourcePos);
        var glove=glove(h,player);
        long mass=source.meal().snapshot().activeMg()+dest.meal().snapshot().activeMg();

        h.useBlock(BENCH,player,hitAt(source,sourcePos,16,16));
        h.assertTrue(!HandWork.loaded(glove)&&source.meal().snapshot().activeMg()==60000,"initial selection remains a reservation");
        var reserved=HandWork.carried(player);
        h.assertTrue(reserved!=null&&!reserved.physical()&&!reserved.hideSource()&&!reserved.boxes().isEmpty(),
            "render API exposes a reservation without hiding the unmoved source");
        player.setPos(player.getX()+3.8,player.getY(),player.getZ());
        tick(player);
        h.assertTrue(HandWork.loaded(glove),"leaving the source converts the reservation to a real held portion");
        h.assertTrue(source.meal().snapshot().activeMg()==0,"pickup debits the source exactly once");
        var carried=HandWork.carried(player);
        h.assertTrue(carried!=null&&carried.physical()&&carried.hideSource()&&!HandWork.carriedHud(player).isEmpty(),
            "render and HUD APIs expose the moved portion");
        var heldData=glove.get(DataComponents.CUSTOM_DATA);
        h.assertTrue(!HandWork.heldBlocks(heldData).isEmpty(),"renderer receives immutable held voxel geometry");

        var saved=ItemStack.parseOptional(h.getLevel().registryAccess(),(net.minecraft.nbt.CompoundTag)glove.save(h.getLevel().registryAccess()));
        player.setItemInHand(InteractionHand.MAIN_HAND,saved);
        glove=saved;
        h.assertTrue(HandWork.loaded(glove)&&!HandWork.heldBlocks(glove.get(DataComponents.CUSTOM_DATA)).isEmpty(),
            "held portion survives item serialization for drop or logout");

        player.setPos(destPos.above().getCenter());
        player.setShiftKeyDown(true);
        h.useBlock(OTHER,player,surface(destPos,12,13));
        player.setShiftKeyDown(false);
        h.assertTrue(turns(glove)==1&&HandWork.loaded(glove),"shift click rotates the real held portion");
        h.assertTrue(HandWork.heldTurns(glove.get(DataComponents.CUSTOM_DATA))==1,"renderer receives held rotation");

        h.useBlock(OTHER,player,hitAt(dest,destPos,12,10));
        h.assertTrue(HandWork.loaded(glove),"clicking another ingredient cannot switch away from a real portion");
        h.assertTrue(dest.meal().snapshot().activeMg()==40000,"blocked selection switch does not duplicate or move food");

        h.useBlock(OTHER,player,surface(destPos,1,16));
        h.assertTrue(HandWork.loaded(glove)&&dest.meal().snapshot().activeMg()==40000,"failed placement keeps the self-contained portion");
        var precise=new BlockHitResult(new Vec3(destPos.getX()+12.8/32.,destPos.getY()+1,destPos.getZ()+13.8/32.),Direction.UP,destPos,false);
        h.useBlock(OTHER,player,precise);
        h.assertTrue(!HandWork.loaded(glove)&&selected(glove).isEmpty(),"successful placement spends the held portion");
        h.assertTrue(source.meal().snapshot().activeMg()==0,"source is not refilled after placement");
        h.assertTrue(dest.meal().snapshot().activeMg()==mass,"walking placement conserves total mass");
        var moved=dest.meal().snapshot().parts().stream().filter(p->p.inputs().contains("beef")).findFirst().orElseThrow();
        int w=0,d=0;
        for(var b:dest.meal().blocks())if(moved.token().equals(b.token())){
            w=Math.max(w,b.x()+b.w());d=Math.max(d,b.z()+b.d());
        }
        int x0=32,z0=32;
        for(var b:dest.meal().blocks())if(moved.token().equals(b.token())){
            x0=Math.min(x0,b.x());z0=Math.min(z0,b.z());
        }
        h.assertTrue(w-x0==5&&d-z0==8,"held rotation is applied at placement");
        h.assertTrue(Math.abs((x0+w)/2.-12.8)<=.31&&Math.abs((z0+d)/2.-13.8)<=.21,
            "collision-safe voxel centre is the closest representable centre under the cursor");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void shiftCancelRestoresExactSourceMeal(GameTestHelper h)throws Exception{
        var kitchen=table(h,BENCH);
        meal(kitchen,"layer beef 60;size p0 8 5 3;layer potato 30;size p1 4 4 2;move p1 22 16");
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        var glove=glove(h,player);
        byte[] original=kitchen.meal().save();
        long total=kitchen.meal().snapshot().activeMg();

        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        player.setPos(player.getX()+3.8,player.getY(),player.getZ());
        tick(player);
        h.assertTrue(HandWork.loaded(glove)&&kitchen.meal().snapshot().activeMg()==total-60000,"pickup removes only the selected solid");
        player.setPos(pos.above().getCenter());
        player.setShiftKeyDown(true);
        h.useBlock(BENCH,player,surface(pos,8,16));
        player.setShiftKeyDown(false);
        h.assertTrue(!HandWork.loaded(glove)&&selected(glove).isEmpty(),"shift cancel spends the held portion back at its source");
        h.assertTrue(java.util.Arrays.equals(kitchen.meal().save(),original),"untouched source rollback is exact, including replay state");
        h.assertTrue(kitchen.meal().snapshot().activeMg()==total,"cancel restores all mass without duplication");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void cancelAfterSourceChangeMergesWithoutOverwrite(GameTestHelper h)throws Exception{
        var kitchen=table(h,BENCH);
        meal(kitchen,"layer beef 60;size p0 8 5 3;layer potato 30;size p1 4 4 2;move p1 22 16");
        var pos=h.absolutePos(BENCH);
        var player=player(h,pos);
        var glove=glove(h,player);
        h.useBlock(BENCH,player,hitAt(kitchen,pos,16,16));
        player.setPos(player.getX()+3.8,player.getY(),player.getZ());
        tick(player);
        h.assertTrue(HandWork.loaded(glove),"selected solid is held before the concurrent source edit");
        player.setPos(pos.above().getCenter());
        h.assertTrue(kitchen.perform(player,kitchen.version(),"turn p1 1"),"another operation can still change the remaining source meal");

        player.setShiftKeyDown(true);
        h.useBlock(BENCH,player,surface(pos,8,16));
        player.setShiftKeyDown(false);
        h.assertTrue(!HandWork.loaded(glove),"changed source accepts the cancelled portion back");
        h.assertTrue(kitchen.meal().snapshot().activeMg()==90000,"fallback restore does not overwrite or duplicate either ingredient");
        h.assertTrue(kitchen.meal().snapshot().parts().size()==2,"both the held solid and concurrent edit remain");
        var replay=CurryModel.Meal.load(kitchen.meal().save());
        h.assertTrue(replay.blocks().equals(kitchen.meal().blocks()),"fallback restore survives meal replay");
        h.succeed();
    }
}
