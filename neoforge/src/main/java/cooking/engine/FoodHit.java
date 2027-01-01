package cooking.engine;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;

/** World-space picking for food, which can be above or outside its owning block. */
record FoodHit(KitchenEntity dish,Vec3 point,int cell,String token){
    static void extend(int[] box, CurryModel.Block b) {
        box[0]=Math.min(box[0],b.x());
        box[1]=Math.min(box[1],b.z());
        box[2]=Math.max(box[2],b.x()+b.w());
        box[3]=Math.max(box[3],b.z()+b.d());
        box[4]=Math.min(box[4],b.y());
        box[5]=Math.max(box[5],b.y()+b.h());
    }
    // Leave a narrow kerf between cut pieces in both rendering and ray picking.
    static float edge(int p, int low, int high) {
        return p == low ? p + .18f : p == high ? p - .18f : p;
    }
    static boolean film(CurryModel.Block b){
        return switch(b.name()){
            case "stain","film_layer" -> true;
            case "juices","condensate" -> b.h()==1;
            default -> false;
        };
    }
    int x(){return cell&31;}
    int z(){return cell>>5&31;}
    int y(){return cell>>10;}
    BlockHitResult hit(){return new BlockHitResult(point,Direction.UP,dish.getBlockPos(),false);}

    static FoodHit aim(Player player,BlockHitResult vanilla){
        var level=player.level();
        var eye=player.getEyePosition();
        var end=vanilla.getLocation();
        // A vessel's selection box includes empty air above its contents.
        KitchenEntity vessel=null;
        if(vanilla.getType()==HitResult.Type.BLOCK&&level.getBlockEntity(vanilla.getBlockPos()) instanceof KitchenEntity k)vessel=k;
        double reach=player.blockInteractionRange();
        Vec3 ray=end.subtract(eye);
        FoodHit nearest=null;
        // Food can lean half a block off its support and tower one block above it, even
        // when the ray only grazes the tip exactly on a block boundary.
        for(var pos:BlockPos.betweenClosed((int)Math.floor(Math.min(eye.x,end.x)-.5),(int)Math.floor(Math.min(eye.y,end.y))-2,
                (int)Math.floor(Math.min(eye.z,end.z)-.5),(int)Math.floor(Math.max(eye.x,end.x)+.5),
                (int)Math.floor(Math.max(eye.y,end.y)),(int)Math.floor(Math.max(eye.z,end.z)+.5))){
            if(!(level.getBlockState(pos).getBlock() instanceof KitchenBlock)||!(level.getBlockEntity(pos) instanceof KitchenEntity root))continue;
            Vec3 stop=end;
            double rim=Double.NEGATIVE_INFINITY;
            if(root==vessel&&ray.lengthSqr()>0){
                stop=eye.add(ray.normalize().scale(reach));
                // Walls are solid occluders: entering the vessel through a side or the bottom
                // only reaches food at or above the rim, never the hidden contents below it.
                if(vanilla.getDirection()!=Direction.UP){
                    double top=pos.getY()+root.getBlockState().getShape(level,pos).max(Direction.Axis.Y);
                    if(end.y<top-1e-9)rim=top;
                }
            }
            nearest=closer(root,eye,stop,nearest,rim);
            for(var other:root.others)nearest=closer(other,eye,stop,nearest,rim);
        }
        if(nearest==null&&vessel!=null&&vanilla.getDirection()==Direction.UP&&!Worktops.hidePlate(vessel.getBlockState())&&spoon(player)){
            var drop=lastFilm(DishLayout.pick(vessel,end),end);
            if(drop!=null&&eye.distanceToSqr(drop.point)<=reach*reach)return drop;
        }
        return nearest;
    }
    static boolean spoon(Player player){
        var hand=player.getItemInHand(KitchenTools.workingHand(player));
        return hand.is(KitchenTools.item("spoon"))||hand.is(KitchenTools.item("ramen_spoon"));
    }

    // Once only a trace remains, guide the spoon to a real film cell on this dish.
    // Do not widen the scoop, eat across gaps, or redirect a hit on solid food.
    private static FoodHit lastFilm(KitchenEntity dish,Vec3 point){
        var meal=dish.meal();
        if(dish.bare||meal==null||meal.holding()||meal.snapshot().activeMg()==0||meal.snapshot().activeMg()>1000)return null;
        int cell=dish.cell(point),x=cell&31,z=cell>>5;
        int best=Integer.MAX_VALUE,px=0,pz=0;
        CurryModel.Block drop=null;
        for(var b:meal.blocks()){
            if(b.token()==null)continue;
            if(!film(b))return null;
            int a=Math.clamp(x,b.x(),b.x()+b.w()-1),c=Math.clamp(z,b.z(),b.z()+b.d()-1);
            int distance=(a-x)*(a-x)+(c-z)*(c-z);
            if(distance<best){drop=b;px=a;pz=c;best=distance;}
        }
        if(drop==null)return null;
        var pos=dish.getBlockPos();
        var hit=new Vec3(pos.getX()+dish.shiftX()+(px+.5)/32,pos.getY()+1+Worktops.offset(dish.getBlockState())+(drop.y()+.045)/32,
                pos.getZ()+dish.shiftZ()+(pz+.5)/32);
        return new FoodHit(dish,hit,px+32*pz+1024*drop.y(),drop.token());
    }
    // Immutable client view; the block entity invalidates this on publication.
    record Picks(java.util.List<CurryModel.Block> pickable,java.util.List<AABB> boxes,AABB bounds){}
    private static FoodHit closer(KitchenEntity dish,Vec3 eye,Vec3 end,FoodHit previous,double rim){
        var meal=dish.meal();
        if(meal==null||dish.bare||dish.getBlockState().getBlock() instanceof CabinetBlock||!Worktops.hasFood(dish.getBlockState()))return previous;
        var pos=dish.getBlockPos();
        double ox=pos.getX()+dish.shiftX(),oy=pos.getY()+1+Worktops.offset(dish.getBlockState()),oz=pos.getZ()+dish.shiftZ();
        if(dish.pickBoxes==null){
            var pickable=new ArrayList<CurryModel.Block>();
            var boxes=new ArrayList<AABB>();
            double x=32,y=32,z=32,r=0,t=0,d=0;
            var blocks=meal.blocks();
            var cuts=meal.cutSides();
            var pieces=new java.util.HashMap<String,int[]>();
            if(!cuts.isEmpty()&&dish.getBlockState().is(Worktops.block("cutting_board")))
                for(var b:blocks)if(b.token()!=null&&cuts.containsKey(b.token()))
                    extend(pieces.computeIfAbsent(b.token(),k->new int[]{32,32,0,0,32,0}),b);
            for(var b:blocks)if(b.token()!=null&&b.w()>0&&b.h()>0&&b.d()>0){
                double height=film(b)?.09:b.h();
                x=Math.min(x,b.x());y=Math.min(y,b.y());z=Math.min(z,b.z());
                r=Math.max(r,b.x()+b.w());t=Math.max(t,b.y()+height);d=Math.max(d,b.z()+b.d());
                pickable.add(b);
                var piece=pieces.get(b.token());
                double left=b.x(),right=b.x()+b.w(),front=b.z(),back=b.z()+b.d();
                if(piece!=null){
                    left=edge(b.x(),piece[0],piece[2]);right=edge(b.x()+b.w(),piece[0],piece[2]);
                    front=edge(b.z(),piece[1],piece[3]);back=edge(b.z()+b.d(),piece[1],piece[3]);
                }
                boxes.add(new AABB(ox+left/32,oy+b.y()/32.,oz+front/32,ox+right/32,oy+(b.y()+height)/32.,oz+back/32));
            }
            dish.pickBoxes=new Picks(pickable,boxes,boxes.isEmpty()?null:new AABB(ox+x/32,oy+y/32,oz+z/32,ox+r/32,oy+t/32,oz+d/32));
        }
        var picks=dish.pickBoxes;
        if(picks.boxes.isEmpty()||!picks.bounds.contains(eye)&&picks.bounds.clip(eye,end).isEmpty())return previous;
        // Nearest box wins, so a thin gap between pieces misses and overlaps resolve visually.
        int best=-1;
        double bestDist=Double.MAX_VALUE;
        Vec3 entry=null;
        for(int i=0;i<picks.boxes.size();i++){
            var box=picks.boxes.get(i);
            Vec3 hit;
            if(box.contains(eye))hit=eye;
            else{
                var crossed=box.clip(eye,end);
                if(crossed.isEmpty())continue;
                hit=crossed.get();
            }
            double dist=hit.distanceToSqr(eye);
            if(dist<bestDist){bestDist=dist;best=i;entry=hit;}
        }
        if(best<0||entry.y<rim||previous!=null&&previous.point.distanceToSqr(eye)<=bestDist)return previous;
        var b=picks.pickable.get(best);
        var box=picks.boxes.get(best);
        // The packet encodes block-relative floats. Casting world coordinates loses entire
        // cells far from spawn. Inset from seams before the packet round trip, even on films.
        double px=entry.x,py=entry.y,pz=entry.z;
        double ix=Math.min(1/256.,(box.maxX-box.minX)/2),iy=Math.min(1/256.,(box.maxY-box.minY)/2),iz=Math.min(1/256.,(box.maxZ-box.minZ)/2);
        px=pos.getX()+(double)(float)(Math.clamp(px,box.minX+ix,box.maxX-ix)-pos.getX());
        py=pos.getY()+(double)(float)(Math.clamp(py,box.minY+iy,box.maxY-iy)-pos.getY());
        pz=pos.getZ()+(double)(float)(Math.clamp(pz,box.minZ+iz,box.maxZ-iz)-pos.getZ());
        int cx=Math.clamp((int)Math.floor((px-ox)*32),b.x(),b.x()+b.w()-1);
        int cy=Math.clamp((int)Math.floor((py-oy)*32),b.y(),b.y()+b.h()-1);
        int cz=Math.clamp((int)Math.floor((pz-oz)*32),b.z(),b.z()+b.d()-1);
        return new FoodHit(dish,new Vec3(px,py,pz),cx+32*cz+1024*cy,b.token());
    }
    static FoodHit at(KitchenEntity root,Vec3 point){
        var hit=sample(root,point);
        if(hit!=null)return hit;
        for(var dish:root.others){hit=sample(dish,point);if(hit!=null)return hit;}
        return null;
    }
    private static FoodHit sample(KitchenEntity dish,Vec3 point){
        if(dish.meal()==null)return null;
        var pos=dish.getBlockPos();
        double lx=(point.x-pos.getX()-dish.shiftX())*32;
        double ly=(point.y-pos.getY()-1-Worktops.offset(dish.getBlockState()))*32;
        double lz=(point.z-pos.getZ()-dish.shiftZ())*32;
        int x=(int)Math.floor(lx),z=(int)Math.floor(lz),y=(int)Math.floor(ly);
        if(x<0||x>=32||z<0||z>=32||y<0||y>=32)return null;
        // Among overlapping pieces prefer the nearest surface above the click: that is what
        // was visible there, liquid over submerged pieces and film over what it coats.
        CurryModel.Block best=null;
        double bestRise=Double.MAX_VALUE;
        for(var b:dish.meal().blocks()){
            if(b.token()==null||x<b.x()||x>=b.x()+b.w()||z<b.z()||z>=b.z()+b.d()||y<b.y()||y>=b.y()+b.h())continue;
            double rise=b.y()+(film(b)?.09:b.h())-ly;
            if(rise<0)continue;
            if(best==null||rise<bestRise){best=b;bestRise=rise;}
        }
        return best==null?null:new FoodHit(dish,point,x+32*z+1024*y,best.token());
    }
}
