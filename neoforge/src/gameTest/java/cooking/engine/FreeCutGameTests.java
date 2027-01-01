package cooking.engine;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.*;

/** Player-facing free-angle knife cuts on a cutting board. */
@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class FreeCutGameTests {
    @GameTest(template="kitchen",skyAccess=true)
    public static void freeAngleSlice(GameTestHelper h){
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
        h.assertTrue(kitchen.meal().snapshot().parts().size()==1,"carrot placed");
        var knife=new ItemStack(KitchenTools.item("santoku"));
        player.setItemInHand(hand,knife);
        // Facing exactly along an axis snaps the blade: one off-centre straight cut, two pieces.
        player.setYRot(0);
        h.useBlock(board,player,hit);
        var straight=kitchen.meal().snapshot();
        h.assertTrue(straight.parts().size()==2&&straight.activeMg()==90000,"straight free cut splits into exactly two pieces");
        player.getCooldowns().removeCooldown(knife.getItem());
        // A diagonal facing cuts the piece it lands on again, preserving mass.
        player.setYRot(45);
        player.setShiftKeyDown(false);
        h.useBlock(board,player,hit);
        var diagonal=kitchen.meal().snapshot();
        long mass=diagonal.parts().stream().mapToLong(CookingEngine.Part::massMg).sum();
        h.assertTrue(mass==90000&&diagonal.parts().size()==3,"diagonal repeat cut preserves mass: "+diagonal.parts().size()+" pieces");
        int angle=KitchenTools.bladeAngle(player);
        h.assertTrue(angle%45==0&&angle!=0&&angle%90!=0,"diagonal yaw yields a diagonal blade angle: "+angle);
        player.setYRot(2);
        h.assertTrue(KitchenTools.bladeAngle(player)%90==0,"near-axis yaw snaps to the axis");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void continuousSpacing(GameTestHelper h){
        var board=new BlockPos(2,1,2);
        h.setBlock(board,Worktops.block("cutting_board"));
        KitchenEntity kitchen=h.getBlockEntity(board);
        var pos=h.absolutePos(board);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var hand=InteractionHand.MAIN_HAND;
        player.setPos(pos.above().getCenter());
        player.setXRot(-90);
        player.setYRot(0);
        player.setItemInHand(hand,new ItemStack(Items.CARROT));
        h.useBlock(board,player,cellHit(kitchen,pos,16,16));
        double sourceMm=kitchen.meal().snapshot().parts().getFirst().mm();
        var knife=new ItemStack(KitchenTools.item("santoku"));
        player.setItemInHand(hand,knife);
        h.useBlock(board,player,cellHit(kitchen,pos,16,16));
        h.assertTrue(kitchen.meal().snapshot().parts().size()==2,"first continuous stroke");
        var stroke=kitchen.meal().stroke();
        h.assertTrue(stroke!=null&&stroke.compression(stroke.x()+.5f,stroke.z()+.5f,.5f)>0,
            "the first blade stroke has a deformable contact patch");
        player.getCooldowns().removeCooldown(knife.getItem());
        h.useBlock(board,player,cellHit(kitchen,pos,14,16));
        h.assertTrue(kitchen.meal().snapshot().parts().size()==3,"two-cell stroke spacing cuts the remaining piece");
        player.getCooldowns().removeCooldown(knife.getItem());
        h.useBlock(board,player,cellHit(kitchen,pos,11,16));
        var cut=kitchen.meal().snapshot();
        h.assertTrue(cut.parts().size()==4&&cut.activeMg()==90000,"movement-controlled strokes preserve mass");
        double thinnest=cut.parts().stream().filter(p->!p.token().equals("p0")).mapToDouble(CookingEngine.Part::mm).min().orElseThrow();
        h.assertTrue(thinnest<sourceMm,"slice thickness comes from the geometry: "+thinnest+" vs "+sourceMm);
        h.assertTrue(KitchenTools.sliceLabel(1).equals("千切り")&&KitchenTools.sliceLabel(1.5).equals("薄切り")&&KitchenTools.sliceLabel(5).equals("厚切り"),"HUD thickness labels");
        h.assertTrue(Math.abs(KitchenTools.bladeSpacingCells(16+32*16,14+32*16,90)+2)<1e-9,"HUD spacing follows the blade normal");
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void angledJulienne(GameTestHelper h){
        var board=new BlockPos(2,1,2);
        h.setBlock(board,Worktops.block("cutting_board"));
        KitchenEntity kitchen=h.getBlockEntity(board);
        var pos=h.absolutePos(board);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var hand=InteractionHand.MAIN_HAND;
        player.setPos(pos.above().getCenter());
        player.setXRot(-90);
        player.setYRot(45);
        player.setItemInHand(hand,new ItemStack(Items.CARROT));
        var hit=new BlockHitResult(pos.getCenter().add(0,-.375,0),Direction.UP,pos,false);
        h.useBlock(board,player,hit);
        var knife=new ItemStack(KitchenTools.item("santoku"));
        player.setItemInHand(hand,knife);
        KitchenToolGameTests.select(h,player,knife,3);
        h.useBlock(board,player,hit);
        var cut=kitchen.meal();
        h.assertTrue(cut.snapshot().activeMg()==90000&&cut.snapshot().parts().size()>4,"angled julienne preserves mass");
        h.assertTrue(cut.effect().contains("135.0°"),"yaw 45 points northwest in plate coordinates: "+cut.effect());
        h.succeed();
    }

    private static BlockHitResult cellHit(KitchenEntity kitchen,BlockPos pos,int x,int z){
        return new BlockHitResult(new net.minecraft.world.phys.Vec3(
                pos.getX()+kitchen.shiftX()+(x+.5)/32,pos.getY()+.125,pos.getZ()+kitchen.shiftZ()+(z+.5)/32),Direction.UP,pos,false);
    }
}
