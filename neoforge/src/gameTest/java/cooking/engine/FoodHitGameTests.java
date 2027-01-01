package cooking.engine;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class FoodHitGameTests {
    private static final BlockPos BENCH=new BlockPos(2,1,2);
    private static KitchenEntity table(GameTestHelper h){
        h.setBlock(BENCH,CookingMod.TABLE.get());
        return h.getBlockEntity(BENCH);
    }
    private static void meal(KitchenEntity k,String commands)throws Exception{
        for(var line:commands.split(";"))k.meal().apply(line);
    }
    private static CurryModel.Block box(KitchenEntity k,String token){
        return k.meal().blocks().stream().filter(b->token.equals(b.token())&&b.w()>0).findFirst().orElseThrow();
    }
    // Dish-grid origin in world space, matching FoodHit.
    private static Vec3 origin(KitchenEntity k){
        var pos=k.getBlockPos();
        return new Vec3(pos.getX()+k.shiftX(),pos.getY()+1+Worktops.offset(k.getBlockState()),pos.getZ()+k.shiftZ());
    }
    private static Vec3 texel(KitchenEntity k,double x,double y,double z){
        return origin(k).add(x/32.,y/32.,z/32.);
    }
    private static Player eye(GameTestHelper h,Vec3 eye,Vec3 target){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(eye.x,eye.y-player.getEyeHeight(),eye.z);
        player.lookAt(EntityAnchorArgument.Anchor.EYES,target);
        return player;
    }
    private static FoodHit aim(Player player){
        return FoodHit.aim(player,(BlockHitResult)player.pick(player.blockInteractionRange(),1,false));
    }
    private static Vec3 packet(FoodHit hit){
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            buffer.writeBlockHitResult(hit.hit());
            return buffer.readBlockHitResult().getLocation();
        }finally{buffer.release();}
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void boardKerfMatchesVisibleEdge(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BENCH);
        meal(board,"layer onion 30;knife p0 cut 2 chef 100");
        var b=board.meal().blocks().stream().filter(it->it.token()!=null&&board.meal().cutSides().containsKey(it.token()))
                .min(java.util.Comparator.comparingInt(CurryModel.Block::x)).orElseThrow();
        var gap=texel(board,b.x()+.06,b.y()+.5,b.z()+.5);
        h.assertTrue(aim(eye(h,gap.add(0,1.5,0),gap))==null,"the visible gap at a knife edge is not meat");
        var flesh=gap.add(.44/32,0,0);
        var hit=aim(eye(h,flesh.add(0,1.5,0),flesh));
        h.assertTrue(hit!=null&&hit.x()==b.x(),"the remaining part of that cell is still selectable");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void topHitRoundTripsThroughPacketPrecision(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer loaf 60;size p0 10 10 3");
        var b=box(kitchen,"p0");
        var target=texel(kitchen,b.x()+b.w()/2.,b.y()+b.h(),b.z()+b.d()/2.);
        var player=eye(h,target.add(0,1.4,0),target);
        var food=aim(player);
        h.assertTrue(food!=null&&food.token().equals("p0"),"top face picks the loaf");
        h.assertTrue(food.x()>=b.x()&&food.x()<b.x()+b.w()&&food.z()>=b.z()&&food.z()<b.z()+b.d(),"cell inside the loaf footprint");
        h.assertTrue(food.y()>=b.y()&&food.y()<b.y()+b.h(),"cell height inside the loaf");
        // The server must resolve the same texel after the actual vanilla packet codec.
        var server=FoodHit.at(kitchen,packet(food));
        h.assertTrue(server!=null&&server.cell()==food.cell()&&server.token().equals(food.token()),
            "float-quantized packet position resolves the same cell and token on the server");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void sideHitSelectsPieceAtHeight(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer loaf 60;size p0 10 10 3;layer ham 20;size p1 10 10 1");
        var loaf=box(kitchen,"p0");var ham=box(kitchen,"p1");
        for(var piece:new CurryModel.Block[]{loaf,ham}){
            var target=texel(kitchen,piece.x()+piece.w()/2.,piece.y()+piece.h()/2.,piece.z()+piece.d()/2.);
            var player=eye(h,target.add(0,0,-1.6),target);
            var food=aim(player);
            h.assertTrue(food!=null&&food.token().equals(piece.token()),
                "horizontal ray at the "+piece.token()+" height picks "+piece.token()+" through the side face");
            h.assertTrue(food.y()>=piece.y()&&food.y()<piece.y()+piece.h(),"side hit height inside its piece");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void edgeSeamsNeverMissVisibleFood(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer loaf 60;size p0 10 10 3");
        var b=box(kitchen,"p0");
        for(double x:new double[]{b.x(),b.x()+1,b.x()+b.w()}){
            // Exact texel planes: the west edge, an interior seam, and the east edge outside the piece.
            var target=texel(kitchen,x,b.y()+b.h(),b.z()+b.d()/2.);
            var player=eye(h,target.add(0,1.3,0),target);
            var food=aim(player);
            h.assertTrue(food!=null&&food.token().equals("p0"),"aiming exactly on texel plane x="+x+" still picks the loaf");
            h.assertTrue(food.x()>=b.x()&&food.x()<b.x()+b.w(),"seam hit clamps into the piece that was hit");
            var server=FoodHit.at(kitchen,packet(food));
            h.assertTrue(server!=null&&server.cell()==food.cell(),"seam hit round-trips at float precision");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void liquidSurfacePicksThroughOpenTop(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("large_pot"));
        KitchenEntity pot=h.getBlockEntity(BENCH);
        meal(pot,"pour water 200");
        var liquid=pot.meal().blocks().stream().filter(b->b.token()!=null&&b.h()<=2).findFirst().orElseThrow();
        var target=texel(pot,liquid.x()+liquid.w()/2.,liquid.y()+liquid.h(),liquid.z()+liquid.d()/2.);
        var player=eye(h,target.add(0,1.2,0),target);
        var food=aim(player);
        h.assertTrue(food!=null&&food.token().equals(liquid.token()),"open top reaches the thin liquid surface");
        h.assertTrue(food.y()>=liquid.y()&&food.y()<liquid.y()+liquid.h(),"thin liquid picks its own texel, not the pot below");
        var server=FoodHit.at(pot,packet(food));
        h.assertTrue(server!=null&&server.cell()==food.cell()&&server.token().equals(food.token()),"liquid pick round-trips");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void vesselWallDoesNotLeakContents(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("large_pot"));
        KitchenEntity pot=h.getBlockEntity(BENCH);
        meal(pot,"pour water 200");
        // Level with the hidden contents, aimed straight at the pot wall: nothing inside is visible.
        var liquid=pot.meal().blocks().stream().filter(b->b.token()!=null).findFirst().orElseThrow();
        var target=texel(pot,liquid.x()+liquid.w()/2.,liquid.y()+liquid.h()/2.,liquid.z()+liquid.d()/2.);
        var player=eye(h,target.add(-1.5,0,0),target);
        h.assertTrue(aim(player)==null,"contents below the rim cannot be picked through the pot wall");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void solidWallOccludesButGapReveals(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer loaf 60;size p0 10 10 3");
        var b=box(kitchen,"p0");
        var target=texel(kitchen,b.x()+b.w()/2.,b.y()+b.h()/2.,b.z()+b.d()/2.);
        var wall=new BlockPos(2,1,1);
        h.setBlock(wall,Blocks.STONE);
        h.setBlock(wall.above(),Blocks.STONE);
        var player=eye(h,target.add(0,1.05,-1.7),target);
        h.assertTrue(aim(player)==null,"a solid wall between cook and food occludes the meal");
        h.setBlock(wall.above(),Blocks.AIR);
        h.assertTrue(aim(player)!=null,"aiming over the half wall through the gap picks the visible food");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void thinGapBetweenPiecesMisses(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer beef 60;size p0 4 4 2;move p0 4 16;layer beef 60;size p1 4 4 2;move p1 24 16");
        var left=box(kitchen,"p0");var right=box(kitchen,"p1");
        int gapX=(left.x()+left.w()+right.x())/2;
        int gapZ=Math.max(left.z(),right.z())+(Math.min(left.z()+left.d(),right.z()+right.d())-Math.max(left.z(),right.z()))/2;
        var target=texel(kitchen,gapX+0.5,left.y()+left.h(),gapZ+0.5);
        var player=eye(h,target.add(0,1.3,0),target);
        h.assertTrue(aim(player)==null,"the ray through the thin gap between pieces picks nothing");
        for(var piece:new CurryModel.Block[]{left,right}){
            var on=texel(kitchen,piece.x()+piece.w()/2.,piece.y()+piece.h(),piece.z()+piece.d()/2.);
            var close=eye(h,on.add(0,1.3,0),on);
            h.assertTrue(aim(close)!=null&&aim(close).token().equals(piece.token()),"each piece itself still picks");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void offCentreDishesSharingABlockPickTheirOwnFood(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.PLACED_DISH.get());
        KitchenEntity root=h.getBlockEntity(BENCH);
        var first=CurryModel.Meal.empty();
        first.apply("ware glass");
        first.apply("pour water 150");
        root.replace(root.shared().withMeal(first));
        root.centre=0xf8;
        var second=CurryModel.Meal.empty();
        second.apply("ware glass");
        second.apply("pour water 150");
        root.addDish(8,second);
        var side=root.others.getFirst();
        for(var dish:new KitchenEntity[]{root,side}){
            var b=dish.meal().blocks().stream().filter(bl->bl.token()!=null).findFirst().orElseThrow();
            var target=texel(dish,b.x()+b.w()/2.,b.y()+b.h(),b.z()+b.d()/2.);
            var player=eye(h,target.add(0,1.2,0),target);
            var food=aim(player);
            h.assertTrue(food!=null&&food.dish()==dish,"the ray over one glass never resolves to its neighbour");
            var server=FoodHit.at(root,packet(food));
            h.assertTrue(server!=null&&server.dish()==dish,"the server agrees on which dish was clicked");
        }
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void tallFoodAboveTheBlockIsScanned(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        var build=new StringBuilder();
        for(int i=0;i<7;i++)build.append("layer loaf 60;size p").append(i).append(" 10 10 3;");
        meal(kitchen,build.toString());
        int top=kitchen.meal().blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        var pos=kitchen.getBlockPos();
        h.assertTrue(pos.getY()+1+top/32.>pos.getY()+1.5,"the stack towers well above the table block");
        var peak=kitchen.meal().blocks().stream().filter(b->b.token()!=null&&b.y()+b.h()==top).findFirst().orElseThrow();
        var target=texel(kitchen,peak.x()+peak.w()/2.,top-0.5,peak.z()+peak.d()/2.);
        var player=eye(h,target.add(0,0,-1.7),target);
        var food=aim(player);
        h.assertTrue(food!=null,"a level ray at the towering tip still scans the owning block below");
        h.assertTrue(food.y()==top-1,"the top texel itself is picked");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void reachIsRespected(GameTestHelper h)throws Exception{
        var kitchen=table(h);
        meal(kitchen,"layer loaf 60;size p0 10 10 3");
        var b=box(kitchen,"p0");
        var target=texel(kitchen,b.x()+b.w()/2.,b.y()+b.h(),b.z()+b.d()/2.);
        var near=eye(h,target.add(0,1.2,0),target);
        h.assertTrue(aim(near)!=null,"food within reach is picked");
        double reach=near.blockInteractionRange();
        var far=eye(h,target.add(0,reach+2.5,0),target);
        h.assertTrue(aim(far)==null,"food beyond interaction reach is never picked");
        h.succeed();
    }
}
