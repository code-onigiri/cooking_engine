package cooking.engine;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

class KitchenBlock extends BaseEntityBlock {
    private static final MapCodec<KitchenBlock> CODEC=simpleCodec(KitchenBlock::new);
    KitchenBlock(Properties properties){
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        return defaultBlockState().setValue(HORIZONTAL_FACING,context.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack){
        // Creative placement normally keeps the stack. A picked-up meal should move, not copy.
        if(placer instanceof Player player&&player.isCreative()&&(
                stack.has(DataComponents.BLOCK_ENTITY_DATA)
                ||state.is(CookingMod.PLACED_DISH.get())&&stack.has(DataComponents.CUSTOM_DATA))){
            for(var hand:InteractionHand.values())if(player.getItemInHand(hand)==stack)
                player.setItemInHand(hand,ItemStack.EMPTY);
        }
    }
    @Override protected BlockState rotate(BlockState state,Rotation rotation){
        return state.setValue(HORIZONTAL_FACING,rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state,Mirror mirror){
        return rotate(state,mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected MapCodec<KitchenBlock> codec(){return CODEC;}
    @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){
        return !state.is(CookingMod.PLACED_DISH.get())||Block.canSupportCenter(level,pos.below(),Direction.UP);
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other){
        if(side==Direction.DOWN&&!state.canSurvive(level,pos))return Blocks.AIR.defaultBlockState();
        return super.updateShape(state,side,neighbor,level,pos,other);
    }
    @Override protected RenderShape getRenderShape(BlockState state){
        return state.is(CookingMod.PLACED_DISH.get())?RenderShape.INVISIBLE:RenderShape.MODEL;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        if(state.is(CookingMod.PLACED_DISH.get())){
            return world.getBlockEntity(pos) instanceof KitchenEntity k?DishLayout.shape(k):Worktops.dishShape(Ware526.SAUCER);
        }
        return Worktops.shape(state);
    }
    @Override public void animateTick(BlockState state,Level world,BlockPos pos,RandomSource random){
        if(!(world.getBlockEntity(pos) instanceof KitchenEntity kitchen))return;
        if(kitchen.smoker.running()){
            var flue=pos.getCenter().relative(state.getValue(HORIZONTAL_FACING).getOpposite(),.42);
            world.addParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                flue.x,pos.getY()+.95,flue.z,0,.03+.015*kitchen.smoker.vent(),0);
        }else if(kitchen.heating){
            String effect=Appliance.ambient(kitchen);
            if(!effect.isEmpty())KitchenMotion.ambient(world,kitchen,effect);
        }
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new KitchenEntity(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world,BlockState state,BlockEntityType<T> type){
        return world.isClientSide?null:createTickerHelper(type,CookingMod.ENTITY.get(),(level,pos,s,entity)->entity.advance());
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level world,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!(world.getBlockEntity(pos) instanceof KitchenEntity kitchen))return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(state.is(Worktops.block("stove"))&&(stack.is(net.minecraft.world.item.Items.FLINT_AND_STEEL)
                ||stack.is(net.minecraft.world.item.Items.FIRE_CHARGE))){
            Worktops.special(player,kitchen);
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        if(hand!=InteractionHand.MAIN_HAND)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        var target=kitchen.others.isEmpty()?null:FoodHit.at(kitchen,hit.getLocation());
        kitchen=target==null?DishLayout.pick(kitchen,hit.getLocation()):target.dish();
        if(state.is(Worktops.block("smokehouse"))&&!stack.isEmpty()&&kitchen.smoker.use(kitchen,player,hit))
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        if(Worktops.hasFood(state)&&PreparedFoods.ingredient(stack)){
            if(kitchen.allowed(player))PreparedFoods.serve(kitchen,player,kitchen.cell(hit));
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        if(stack.is(CookingMod.BOOK.get())||stack.getItem() instanceof PortableMeal)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(stack.getItem() instanceof BlockItem item&&item.getBlock() instanceof KitchenBlock){
            if(state.is(Worktops.block("sink"))&&(stack.is(CookingMod.DISH.get())||Worktops.portable(Worktops.id(item.getBlock().defaultBlockState())))){
                kitchen.hygiene.use(kitchen,player);
                return ItemInteractionResult.sidedSuccess(world.isClientSide);
            }
            if(stack.is(CookingMod.DISH.get())&&!player.isShiftKeyDown()&&Worktops.unloadable(Worktops.id(state))){
                Carry.exchange(kitchen,player,kitchen.cell(hit));
                return ItemInteractionResult.sidedSuccess(world.isClientSide);
            }
            if(Worktops.hasFood(state)&&!player.isShiftKeyDown()&&(
                    stack.is(Worktops.block("cutting_board").asItem())&&stack.has(DataComponents.BLOCK_ENTITY_DATA)
                    ||stack.is(CookingMod.DISH.get())&&stack.has(DataComponents.CUSTOM_DATA)&&!state.is(CookingMod.TABLE.get()))){
                Carry.emptyInto(kitchen,player,kitchen.cell(hit));
                return ItemInteractionResult.sidedSuccess(world.isClientSide);
            }
            if(!Worktops.hidePlate(state)&&Worktops.pan(Worktops.id(item.getBlock().defaultBlockState()))
                    &&!player.isShiftKeyDown()&&stack.has(DataComponents.BLOCK_ENTITY_DATA)){
                if(kitchen.allowed(player))Carry.servePan(kitchen,player,kitchen.cell(hit));
                return ItemInteractionResult.sidedSuccess(world.isClientSide);
            }
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if(Worktops.special(player,kitchen))return ItemInteractionResult.CONSUME;
        if(stack.is(net.minecraft.world.item.Items.PAPER)&&state.is(Worktops.block("cutting_board"))){
            if(!world.isClientSide&&kitchen.allowed(player))Carry.wrapNoodles(kitchen,player);
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        if(KitchenTools.cloth(stack)&&hit.getDirection()==Direction.UP&&Worktops.hasFood(state)){
            if(!world.isClientSide)KitchenTools.restWithCloth(kitchen,player,hit.getLocation());
            return ItemInteractionResult.sidedSuccess(world.isClientSide);
        }
        if(!KitchenTools.id(stack).isEmpty())return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        String id=Ingredients.id(stack);
        if(id==null)return stack.isEmpty()?ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION:
            ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!world.isClientSide&&kitchen.allowed(player)){
            int cell=kitchen.cell(hit);
            var meal=kitchen.meal();
            if(id.equals("water")&&meal.dirtyWare().contains(meal.ware())){
                kitchen.act(player,kitchen.version(),"washware "+meal.ware().name().toLowerCase(java.util.Locale.ROOT));
            }else{
                int dose=switch(CookingEngine.role(id)){
                    case "oil","soy","vinegar","honey","syrup" -> 5;
                    case "water","milk","stock409","soyMilk" -> 50;
                    default -> 0;
                };
                if(Worktops.burner(Worktops.id(state))&&!meal.ware().contains(cell%32,cell/32))cell=16+32*16;
                String operation=dose==0?"harvest":"portion pour "+Math.min(dose,Ingredients.available(stack));
                kitchen.act(player,kitchen.version(),operation+" "+cell%32+" "+cell/32);
            }
        }
        return ItemInteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit){
        if(world.getBlockEntity(pos) instanceof KitchenEntity kitchen){
            kitchen=DishLayout.pick(kitchen,hit.getLocation());
            if(Worktops.special(player,kitchen))return InteractionResult.CONSUME;
            if(!player.getMainHandItem().isEmpty())return InteractionResult.PASS;
            String id=Worktops.id(state);
            if((id.equals("mixer")||id.equals("pasta_machine"))&&kitchen.machine.use(kitchen,player,hit))
                return InteractionResult.sidedSuccess(world.isClientSide);
            if(id.equals("smokehouse")&&kitchen.smoker.use(kitchen,player,hit))
                return InteractionResult.sidedSuccess(world.isClientSide);
            if(state.is(CookingMod.PLACED_DISH.get())){
                if(!kitchen.allowed(player))return InteractionResult.sidedSuccess(world.isClientSide);
                boolean foodOnly=player.isShiftKeyDown()&&hit.getDirection()==Direction.UP&&kitchen.meal().snapshot().activeMg()>0;
                PortableMeal.lift(kitchen,player,!foodOnly);
            }else if(player.isShiftKeyDown()){
                if(kitchen.allowed(player)){
                    if(Worktops.burner(id)){
                        Appliance.power(kitchen,player);
                        return InteractionResult.CONSUME;
                    }
                    boolean side=hit.getDirection().getAxis().isHorizontal();
                    if(state.is(CookingMod.TABLE.get())&&(side||hit.getDirection()==Direction.UP&&kitchen.meal().snapshot().activeMg()>0))
                        PortableMeal.lift(kitchen,player,side);
                    else kitchen.act(player,kitchen.version(),"inspect");
                }
            }else if(Worktops.portable(id)){
                if(kitchen.allowed(player)){
                    var pan=new ItemStack(this);
                    kitchen.pack(pan,world.registryAccess());
                    if(world.removeBlock(pos,false)){
                        player.setItemInHand(InteractionHand.MAIN_HAND,pan);
                        player.getCooldowns().addCooldown(asItem(),8);
                    }
                }
            }else if(Worktops.independent(id)){
                Appliance.toggle(kitchen,player);
                return InteractionResult.CONSUME;
            }else if(id.equals("kitchen_table")&&hit.getDirection()==Direction.UP&&Worktops.clearForWare(kitchen.meal()))kitchen.cycleWare(player);
            else if(kitchen.allowed(player))kitchen.act(player,kitchen.version(),"identify");
        }
        return InteractionResult.sidedSuccess(world.isClientSide);
    }
    @Override protected List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
        if(state.is(CookingMod.PLACED_DISH.get())&&loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof KitchenEntity kitchen){
            try{
                var items=new java.util.ArrayList<ItemStack>();
                items.add(PortableMeal.pack(kitchen.meal(),true));
                for(var other:kitchen.others)items.add(PortableMeal.pack(other.meal(),true));
                return items;
            }
            catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
        }
        var drops=super.getDrops(state,loot);
        if(loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof KitchenEntity kitchen)
            for(var stack:drops)if(stack.is(asItem()))kitchen.pack(stack,loot.getLevel().registryAccess());
        return drops;
    }
}
