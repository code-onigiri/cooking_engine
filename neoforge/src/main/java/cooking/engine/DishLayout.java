package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A dish belongs to the support under its centre. Positions use the food grid's 1/32 units. */
final class DishLayout {
    private DishLayout(){}
    static double x(int key){return (byte)key/32.;}
    static double z(int key){return (byte)(key>>8)/32.;}
    static VoxelShape shape(KitchenEntity root){
        var shape=root.footprint();
        for(var dish:root.others)shape=Shapes.or(shape,dish.footprint());
        return shape;
    }
    static KitchenEntity pick(KitchenEntity root,Vec3 hit){
        if(root.others.isEmpty())return root;
        var local=hit.subtract(Vec3.atLowerCornerOf(root.getBlockPos()));
        for(var dish:root.others)if(dish.footprint().bounds().inflate(1e-5).contains(local))return dish;
        return root;
    }
    private static boolean clear(Level level,BlockPos at,AABB area){
        var state=level.getBlockState(at);
        if(area.intersects(new AABB(at))){
            if(!Block.canSupportCenter(level,at.below(),Direction.UP))return false;
            if(!state.is(CookingMod.PLACED_DISH.get()))return state.isAir();
        }else if(!state.is(CookingMod.PLACED_DISH.get()))return true;
        if(!(level.getBlockEntity(at) instanceof KitchenEntity root))return false;
        var local=area.move(-at.getX(),-at.getY(),-at.getZ());
        if(root.footprint().bounds().intersects(local))return false;
        for(var other:root.others)if(other.footprint().bounds().intersects(local))return false;
        return true;
    }
    static int position(Level level,BlockPos pos,Vec3 hit,Ware526 ware){
        int dx=Math.clamp(Math.round((hit.x-pos.getX())*32)-16,-15,15);
        int dz=Math.clamp(Math.round((hit.z-pos.getZ())*32)-16,-15,15);
        var footprint=Worktops.dishShape(ware).bounds();
        // At an outside edge slide back onto the support, not through another plate.
        if(!Block.canSupportCenter(level,pos.offset(Integer.signum(dx),-1,0),Direction.UP))
            dx=Math.clamp(dx,(int)(-32*footprint.minX),(int)(32-32*footprint.maxX));
        if(!Block.canSupportCenter(level,pos.offset(0,-1,Integer.signum(dz)),Direction.UP))
            dz=Math.clamp(dz,(int)(-32*footprint.minZ),(int)(32-32*footprint.maxZ));
        int key=(dx&255)|((dz&255)<<8);
        var area=footprint.move(pos).move(x(key),0,z(key));
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
            Craft59.check(clear(level,pos.offset(i,0,j),area),"器が重なるか、置く場所が足りません");
        return key;
    }
}
