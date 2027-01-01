package cooking.engine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class MotionGameTests {
    private static final BlockPos BENCH = new BlockPos(2, 1, 2);

    @GameTest(template="kitchen",skyAccess=true)
    public static void dualUtensils(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,CookingMod.TABLE.get());
        h.setBlock(BENCH.east(),CookingMod.TABLE.get());
        KitchenEntity source=h.getBlockEntity(BENCH),dest=h.getBlockEntity(BENCH.east());
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(source.getBlockPos().above().getCenter());
        cook.setXRot(-90);
        cook.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.POTATO));
        h.assertTrue(source.perform(cook,source.version(),"harvest"),"potato from inventory");
        long start=source.meal().snapshot().activeMg();
        int cells=source.meal().qualityBlocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
        var knife=new ItemStack(KitchenTools.item("santoku"));
        var tongs=new ItemStack(KitchenTools.item("tongs"));
        cook.setItemInHand(InteractionHand.MAIN_HAND,knife);
        cook.setItemInHand(InteractionHand.OFF_HAND,tongs);
        cook.setShiftKeyDown(true);
        knife.use(h.getLevel(),cook,InteractionHand.MAIN_HAND);
        h.assertTrue(KitchenTools.mode(tongs)==1&&KitchenTools.mode(knife)==0,"air mode switches only the working tool");
        cook.getCooldowns().removeCooldown(tongs.getItem());
        h.useBlock(BENCH,cook,KitchenToolGameTests.foodHit(source,source.getBlockPos(),"p0"));
        h.assertTrue(Carry.loaded(tongs)&&!Carry.loaded(knife)&&Carry.heldMg(tongs)==30000,"offhand picks one measured portion");
        h.assertTrue(source.meal().snapshot().activeMg()==start-30000,"only the actual parcel leaves");
        var voxels=Carry.heldBlocks(tongs.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
        h.assertTrue(!voxels.isEmpty()&&voxels.stream().allMatch(b->"p0".equals(b.token())),"no dish or unrelated portion on the tongs");
        h.assertTrue(voxels.stream().mapToInt(b->b.w()*b.h()*b.d()).sum()==Math.round(cells*30000./start),
            "a small serving does not show the whole potato");
        cook.getCooldowns().removeCooldown(tongs.getItem());
        h.useBlock(BENCH.east(),cook,new net.minecraft.world.phys.BlockHitResult(dest.getBlockPos().getCenter(),net.minecraft.core.Direction.UP,dest.getBlockPos(),false));
        h.assertTrue(!Carry.loaded(tongs)&&dest.meal().snapshot().activeMg()==30000,"release to the targeted table");
        cook.setShiftKeyDown(false);
        h.useBlock(BENCH,cook,new net.minecraft.world.phys.BlockHitResult(source.getBlockPos().getCenter(),net.minecraft.core.Direction.UP,source.getBlockPos(),false));
        h.assertTrue(source.meal().snapshot().parts().size()==2&&source.meal().snapshot().activeMg()+dest.meal().snapshot().activeMg()==start,"main knife remains selected");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void directedCuts(GameTestHelper h)throws Exception{
        h.setBlock(BENCH,Worktops.block("cutting_board"));
        KitchenEntity board=h.getBlockEntity(BENCH);
        var pos=board.getBlockPos();
        var cook=h.makeMockPlayer(GameType.SURVIVAL);
        cook.setPos(pos.above().getCenter());cook.setXRot(-90);
        var knife=new ItemStack(KitchenTools.item("chef_knife"));
        cook.setItemInHand(InteractionHand.MAIN_HAND,knife);
        for(int mode=4;mode<=6;mode++){
            var meal=CurryModel.Meal.empty();
            meal.apply("layer potato 120");
            board.replace(board.shared().withMeal(meal));
            KitchenToolGameTests.select(h,cook,knife,mode);
            var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter().add(0,-.375,0),net.minecraft.core.Direction.UP,pos,false);
            h.useBlock(BENCH,cook,hit);
            h.assertTrue(board.meal().stroke()!=null&&board.meal().snapshot().parts().size()==2,"blade mode "+mode);
            var loaded=CurryModel.Meal.load(board.meal().save());
            h.assertTrue(loaded.snapshot().activeMg()==120000&&loaded.blocks().equals(board.meal().blocks()),"the two cut pieces persist");
            cook.getCooldowns().removeCooldown(knife.getItem());
        }
        h.succeed();
    }

    @GameTest(template = "kitchen", skyAccess = true)
    public static void cutAngleCodec(GameTestHelper h) {
        int base = 16 + 32 * 20 + 1024 * 5 + (1 << 16);
        for (int deg : new int[]{0, 1, 45, 90, -90, 135, -179, 180, -180, 270, -270, 360, -360, 7}) {
            int cell = KitchenMotion.withAngle(base, deg);
            int expect = ((deg % 360) + 360) % 360;
            if (expect > 180) expect -= 360;
            h.assertTrue(KitchenMotion.angle(cell) == expect, "angle roundtrip " + deg + " got " + KitchenMotion.angle(cell));
            h.assertTrue((cell & 31) == 16 && (cell >> 5 & 31) == 20 && (cell >> 10 & 31) == 5 && (cell & 65536) != 0,
                    "coordinates and height flag survive angle " + deg);
        }
        h.assertTrue(KitchenMotion.withAngle(base, 0) == base, "zero angle is a no-op");
        h.assertTrue(KitchenMotion.withAngle(base, 360) == base, "full turn is a no-op");
        h.assertTrue(KitchenMotion.angle(13 + 32 * 29) == 0, "plain cells decode as straight cuts");
        h.succeed();
    }

    @GameTest(template = "kitchen", skyAccess = true)
    public static void angleKeepsPoint(GameTestHelper h) {
        h.setBlock(BENCH, CookingMod.TABLE.get());
        var pos = h.absolutePos(BENCH);
        var contact = new KitchenMotion.Contact("", List.of(), 0, 0, 0, Long.MIN_VALUE);
        int cell = 16 + 32 * 16 + (1 << 16);
        var plain = new KitchenMotion(0, pos, "cut", "potato", cell, contact).point(h.getLevel());
        var leaned = new KitchenMotion(0, pos, "cut", "potato", KitchenMotion.withAngle(cell, 55), contact).point(h.getLevel());
        h.assertTrue(plain.equals(leaned), "blade lean never moves the contact point");
        for(int mode=4;mode<=6;mode++){
            int encoded=KitchenMotion.withCut(cell|1<<15,-135,mode);
            var swing=new KitchenMotion(0,pos,"cut","potato",encoded,contact);
            h.assertTrue(swing.hand()==InteractionHand.OFF_HAND&&swing.cutTravel()==mode-3&&KitchenMotion.angle(encoded)==-135
                    &&plain.equals(swing.point(h.getLevel())),"hand, travel and angle do not alias contact height");
        }
        h.assertTrue(Math.abs(plain.x - (pos.getX() + 16.5 / 32)) < 1e-6 && Math.abs(plain.z - (pos.getZ() + 16.5 / 32)) < 1e-6,
                "contact point sits at the cell center");
        h.succeed();
    }

    @GameTest(template = "kitchen", skyAccess = true)
    public static void panGestureCodec(GameTestHelper h) {
        int base = 3 + 32 * 27 + 1024 * 11 + (1 << 16);
        for (double intensity : new double[]{0, .01, .5, .999, 1}) {
            int cell = KitchenMotion.withGesture(base, intensity);
            int q = (int)Math.round(intensity * 63);
            h.assertTrue((cell & 0x03ffffff) == base, "gesture preserves contact bits");
            h.assertTrue((cell >>> 26) == q, "unsigned six-bit intensity");
            h.assertTrue(Math.abs(KitchenMotion.gesture(cell) - q / 63.) < 1e-9, "intensity roundtrip");
        }
        h.assertTrue((KitchenMotion.withGesture(base, -1) >>> 26) == 0, "negative intensity clamps");
        h.assertTrue((KitchenMotion.withGesture(base, 2) >>> 26) == 63, "high intensity clamps");
        int angled = KitchenMotion.withAngle(base, -75);
        h.assertTrue(KitchenMotion.angle(KitchenMotion.withGesture(angled, 1)) == -75,
                "pan intensity does not disturb blade lean bits");
        h.assertTrue(KitchenMotion.panGesture(KitchenMotion.PAN_SHAKE)
                && KitchenMotion.panGesture(KitchenMotion.PAN_TILT)
                && KitchenMotion.panGesture(KitchenMotion.PAN_FLICK), "all handheld pan verbs are recognized");
        h.assertTrue(!KitchenMotion.panGesture("flip"), "placed-pan turner flips are not handheld gestures");
        h.succeed();
    }

    @GameTest(template = "kitchen", skyAccess = true)
    public static void gestureKeepsHeatHeight(GameTestHelper h) {
        h.setBlock(BENCH, CookingMod.TABLE.get());
        var pos = h.absolutePos(BENCH);
        var contact = new KitchenMotion.Contact("", List.of(), 0, 0, 0, Long.MIN_VALUE);
        int cell = 16 + 32 * 16 + 1024 * 7;
        var plain = new KitchenMotion(0, pos, "heat", "", cell, contact).point(h.getLevel());
        var intense = new KitchenMotion(0, pos, "heat", "", KitchenMotion.withGesture(cell, 1), contact).point(h.getLevel());
        h.assertTrue(plain.equals(intense), "upper gesture bits never leak into heat height");
        h.assertTrue(Math.abs(plain.y - (pos.getY() + 7.5 / 32)) < 1e-6, "heat contact uses only five height bits");
        h.succeed();
    }

    @GameTest(template = "kitchen", skyAccess = true)
    public static void pourLanding(GameTestHelper h) {
        h.setBlock(BENCH, CookingMod.TABLE.get());
        KitchenEntity k = h.getBlockEntity(BENCH);
        int open = 4 + 32 * 4;
        h.assertTrue(KitchenMotion.landing(k, open) == open, "empty table leaves the pour cell unchanged");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(BENCH).above().getCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POTATO));
        k.act(player, k.version(), "harvest");
        var part = k.meal().blocks().stream().filter(b -> b.token() != null && b.token().equals(k.lastTarget)).findFirst();
        h.assertTrue(part.isPresent(), "harvested potato carries the last target token");
        var b = part.get();
        int inside = b.x() + b.w() / 2 + 32 * (b.z() + b.d() / 2);
        int landed = KitchenMotion.landing(k, inside);
        int y = landed >> 10 & 31;
        h.assertTrue((landed & 31) >= b.x() && (landed & 31) < b.x() + b.w()
                        && (landed >> 5 & 31) >= b.z() && (landed >> 5 & 31) < b.z() + b.d(),
                "pour lands inside the target footprint");
        int x=inside&31,z=inside>>5;
        int top=k.meal().blocks().stream().filter(box->k.lastTarget.equals(box.token())
            &&x>=box.x()&&x<box.x()+box.w()&&z>=box.z()&&z<box.z()+box.d())
            .mapToInt(box->box.y()+(FoodHit.film(box)?0:box.h())).max().orElseThrow();
        h.assertTrue(y==Math.min(31,top),"pour lands on the exposed surface, not an internal layer");
        h.succeed();
    }

}
