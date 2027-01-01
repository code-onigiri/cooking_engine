package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

final class CabinetBlock extends KitchenBlock {
    CabinetBlock(Properties properties){
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }
    static boolean open(BlockState state){return state.hasProperty(OPEN)&&state.getValue(OPEN);}
    // Target the shelf face rather than the former door plane, especially when looking down.
    private static final VoxelShape[] SHELVES=new VoxelShape[4],EXTENDED=new VoxelShape[4];
    static {
        for(var side:Direction.Plane.HORIZONTAL){
            int i=side.get2DDataValue();
            SHELVES[i]=frontBox(side,0,0,3,16,16,16);
            EXTENDED[i]=net.minecraft.world.phys.shapes.Shapes.or(SHELVES[i],frontBox(side,1,2,-5,15,6,3));
        }
    }
    private static VoxelShape frontBox(Direction side,int x,int y,int z,int X,int Y,int Z){
        return switch(side){
            case NORTH -> Block.box(x,y,z,X,Y,Z);
            case SOUTH -> Block.box(x,y,16-Z,X,Y,16-z);
            case WEST -> Block.box(z,y,x,Z,Y,X);
            default -> Block.box(16-Z,y,x,16-z,Y,X);
        };
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        if(!state.is(Worktops.block("oven"))){
            int i=state.getValue(HORIZONTAL_FACING).get2DDataValue();
            if(world.getBlockEntity(pos) instanceof KitchenEntity k&&k.cupboard.drawer())return EXTENDED[i];
            if(open(state))return SHELVES[i];
        }
        return super.getShape(state,world,pos,context);
    }
    // Looking at the front, left to right, in model pixels.
    private static double across(Direction facing,BlockHitResult hit){
        var p=hit.getLocation().subtract(hit.getBlockPos().getCenter());
        var right=facing.getCounterClockWise();
        return 8+16*(right.getStepX()*p.x+right.getStepZ()*p.z);
    }
    // Slot 9 is the drawer handle strip. Cupboard handle works with the door
    // shut (the drawer front is independent); fridge drawers sit behind the door.
    static int control(BlockState state,BlockHitResult hit){
        var facing=state.getValue(HORIZONTAL_FACING);
        double v=16*(hit.getLocation().y-hit.getBlockPos().getY());
        boolean drawerTop=hit.getDirection()==Direction.UP&&Math.abs(v-6)<.01;
        if(hit.getDirection()!=facing&&!drawerTop)return -1;
        double u=across(facing,hit);
        var id=Worktops.id(state);
        if(id.equals("oven")){
            if(v>=12){
                if(u<1.5||u>=14.5)return -1;
                if(u<4.5)return 0;
                if(u<6.5)return 4;
                if(u<9.5)return 1;
                if(u<11.5)return 5;
                return 2;
            }
            return open(state)&&v>=3&&u>=1&&u<=15?3:-1;
        }
        int column=u<5.5?0:u>10.5?2:1;
        if(id.equals("cupboard")){
            // The drawer front is independent of the door: handle strip and the
            // drawer slots answer even with the door shut. interact gates on drawer().
            if(u<1||u>15||v<2||v>15)return -1;
            if(v<4)return 9;
            if(v<6.5)return 6+column;
            if(!open(state))return -1;
            return (v>=10.5?0:3)+column;
        }
        if(!open(state)||u<1||u>15||v<2||v>15)return -1;
        if(v<4&&u>=5&&u<11)return 9;
        return (v>=10.5?0:v>=6.5?3:6)+column;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!level.isClientSide&&level.getBlockEntity(pos) instanceof KitchenEntity kitchen&&kitchen.allowed(player))
            interact(kitchen,player,hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(!level.isClientSide&&level.getBlockEntity(pos) instanceof KitchenEntity kitchen&&kitchen.allowed(player))
            interact(kitchen,player,hit);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    private static void interact(KitchenEntity kitchen,Player player,BlockHitResult hit){
        var state=kitchen.getBlockState();var level=player.level();var pos=kitchen.getBlockPos();
        var id=Worktops.id(state);
        int slot=control(state,hit);
        if(slot==9&&!player.isShiftKeyDown()){
            drawer(kitchen,player,level,pos);
            return;
        }
        if(slot<0||player.isShiftKeyDown()){
            boolean opening=!open(state);
            var front=pos.relative(state.getValue(HORIZONTAL_FACING));
            if(opening&&!level.getBlockState(front).getCollisionShape(level,front).isEmpty()){
                player.displayClientMessage(SupplyGuide.translated("扉の前を空けてください"),true);
                return;
            }
            if(opening&&id.equals("oven"))Appliance.ovenDoorOpened(kitchen);
            if(!opening&&id.equals("fridge")&&kitchen.cupboard.drawer())kitchen.cupboard.toggleDrawer();
            level.setBlock(pos,state.setValue(OPEN,opening),3);
            if(opening)player.displayClientMessage(SupplyGuide.translated(id.equals("oven")
                    ?"庫内：食材を持って右クリックで入れる · 空手で回収"
                    :"各棚を右クリック：手に持って収納 / 空手で取り出す · Shift＋右クリックで閉じる"),true);
            kitchen.sync();
            level.playSound(null,pos,opening?SoundEvents.IRON_TRAPDOOR_OPEN:SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.55f,1f);
            return;
        }
        if(id.equals("fridge")){
            // The shallow vegetable bin is also reachable from above. Slide it out on first use.
            if(slot>=6&&!kitchen.cupboard.drawer()){
                kitchen.cupboard.toggleDrawer();
                kitchen.sync();
            }
            kitchen.hygiene.fridge(kitchen,player,slot);
            return;
        }
        if(id.equals("cupboard")){
            if(slot>=6&&!kitchen.cupboard.drawer()){
                player.displayClientMessage(SupplyGuide.translated("引き出しを開けてください · 取っ手を空手で"),true);
                return;
            }
            var motion=kitchen.cupboard.use(kitchen,player,slot);
            if(motion!=null){
                kitchen.sync();
                KitchenMotion.play(player,pos,motion);
            }
            return;
        }
        if(slot==4){
            Appliance.ovenElement(kitchen,player,(kitchen.thermal.mode()+1)%3);
            return;
        }
        if(slot==5){
            if(open(state))player.displayClientMessage(SupplyGuide.translated("扉を閉めてから加熱してください"),true);
            else Appliance.preheat(kitchen,player);
            return;
        }
        if(slot==1){
            if(open(state))player.displayClientMessage(SupplyGuide.translated("扉を閉めてから加熱してください"),true);
            else Appliance.toggle(kitchen,player);
        }else if(slot==3)tray(kitchen,player);
        else{
            kitchen.ovenC=Math.clamp(kitchen.ovenC+(slot==0?-10:10),40,300);
            kitchen.sync();
            level.playSound(null,pos,SoundEvents.STONE_BUTTON_CLICK_ON,SoundSource.BLOCKS,.5f,1);
            player.displayClientMessage(SupplyGuide.translated("オーブン設定：").append(kitchen.ovenC+"℃"),true);
        }
    }
    private static void drawer(KitchenEntity kitchen,Player player,Level level,BlockPos pos){
        if(!player.getMainHandItem().isEmpty()){
            player.displayClientMessage(SupplyGuide.translated("空手で引き出しを開け閉めしてください"),true);
            return;
        }
        var front=pos.relative(kitchen.getBlockState().getValue(HORIZONTAL_FACING));
        if(!kitchen.cupboard.drawer()&&!level.getBlockState(front).getCollisionShape(level,front).isEmpty()){
            player.displayClientMessage(SupplyGuide.translated("引き出しの前を空けてください"),true);
            return;
        }
        boolean open=kitchen.cupboard.toggleDrawer();
        kitchen.sync();
        level.playSound(null,pos,open?SoundEvents.BARREL_OPEN:SoundEvents.BARREL_CLOSE,SoundSource.BLOCKS,.55f,1f);
    }
    private static void tray(KitchenEntity k,Player player){
        var hand=player.getMainHandItem();var table=k.shared();var current=table.meal();
        try{
            if(hand.isEmpty()){
                if(!k.ovenDish&&current.snapshot().activeMg()==0)return;
                var stack=PortableMeal.pack(current,k.ovenDish);
                var empty=table.withMeal(CurryModel.Meal.empty());
                k.ovenDish=false;
                k.replace(empty);
                player.setItemInHand(InteractionHand.MAIN_HAND,stack);
                KitchenMotion.play(player,k.getBlockPos(),"retrieve");
                return;
            }
            if(PreparedFoods.ingredient(hand)){PreparedFoods.serve(k,player,528);return;}
            boolean dish=hand.is(CookingMod.DISH.get());
            if(dish||hand.is(CookingMod.HAND_FOOD.get())){
                Craft59.check(!k.ovenDish&&Worktops.clearForWare(current),"先に庫内の料理を取り出してください");
                Craft59.check(!Freshness.spoiled(hand,player),"料理が傷んでいます");
                var meal=PortableMeal.read(hand.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
                Craft59.check(dish||meal.snapshot().activeMg()>0,"空の料理は入れられません");
                var next=table.withMeal(meal);
                k.ovenDish=dish;
                k.replace(next);
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                KitchenMotion.play(player,k.getBlockPos(),"store");
            }else if(Ingredients.id(hand)!=null)k.act(player,k.version(),"harvest 16 16");
            else player.displayClientMessage(SupplyGuide.translated("食材か料理を持って庫内を右クリック"),true);
        }catch(Exception e){player.displayClientMessage(Component.literal("オーブン："+e.getMessage()),true);}
    }
}
