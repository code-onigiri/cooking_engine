package cooking.engine;

import cooking.engine.SupplyGuide.Batch;
import cooking.engine.SupplyGuide.Station;
import java.util.*;
import java.util.function.Consumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.registries.*;

/** One batch. Inputs remain intact until collection, including across chunk unloads. */
final class ProcessingBlock extends BaseEntityBlock {
    private static final MapCodec<ProcessingBlock> CODEC=simpleCodec(ProcessingBlock::new);
    private static final Map<Station,DeferredBlock<ProcessingBlock>> blocks=new EnumMap<>(Station.class);
    private static DeferredHolder<BlockEntityType<?>,BlockEntityType<Bin>> type;
    private static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape MILL=Shapes.or(box(1,0,1,15,12,15),box(3,12,3,13,16,13));
    private static final VoxelShape VAT=box(1,0,1,15,16,15);
    private ProcessingBlock(Properties properties){super(properties);}
    static void register(DeferredRegister.Blocks registry,DeferredRegister<BlockEntityType<?>> entities){
        for(var station:Station.values()){
            var block=registry.registerBlock(station.key(),ProcessingBlock::new,Properties.of().strength(2).noOcclusion()
                    .sound(station==Station.FERMENTER||station==Station.PRESS?SoundType.WOOD:SoundType.STONE));
            blocks.put(station,block);
            CookingMod.ITEMS.registerSimpleBlockItem(block);
        }
        type=entities.register("processing",()->BlockEntityType.Builder.of(Bin::new,blocks.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    }
    static void items(Consumer<ItemLike> add){blocks.values().forEach(b->add.accept(b.get()));}
    static Block block(Station station){return blocks.get(station).get();}
    @Override protected MapCodec<ProcessingBlock> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());}
    @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override protected BlockState mirror(BlockState s,Mirror m){return s.rotate(m.getRotation(s.getValue(FACING)));}
    @Override protected RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        return state.is(block(Station.SMOKE_OVEN))?Shapes.block():state.is(block(Station.MILL))?MILL:VAT;
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Bin(p,s);}
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND||!player.mayBuild())return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(!level.isClientSide&&level.getBlockEntity(pos) instanceof Bin bin){
            String message=bin.use(player,stack);
            level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
            player.displayClientMessage(Component.literal(message),true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected void onRemove(BlockState state,Level world,BlockPos pos,BlockState next,boolean moving){
        if(!state.is(next.getBlock())&&!world.isClientSide&&world.getBlockEntity(pos) instanceof Bin bin)
            bin.release(stack->popResource(world,pos,stack));
        super.onRemove(state,world,pos,next,moving);
    }

    static final class Bin extends BlockEntity {
        private final NonNullList<ItemStack> slots=NonNullList.withSize(9,ItemStack.EMPTY);
        private String output="";
        private long finish;
        private int inputCount;
        private boolean selectable;
        private boolean preserving(){return output.equals("dry")||output.equals("smoke");}
        private String product(){return switch(output){case "dry" -> "乾燥";case "smoke" -> "燻製";default -> SupplyGuide.name(output);};}
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider){
            var tag=new CompoundTag();
            tag.putString("Product",output);
            tag.putLong("Ready",finish);
            var ids=contents();
            tag.putInt("InputCount",ids.size());
            if(!output.isEmpty()&&!preserving()&&finish==0)
                tag.putBoolean("Selectable",SupplyGuide.batches.values().stream().anyMatch(b->!output.equals(b.output())&&b.inputs().size()==ids.size()&&accepts(b,ids)));
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
        String status(){
            String label=getBlockState().getBlock().getName().getString();
            if(output.isEmpty())return inputCount==0?label:label+" ・ 材料 "+inputCount+"個";
            long left=finish-level.getGameTime();
            return label+" ・ "+product()+(finish==0?"":left>0?" ・ あと"+Math.ceilDiv(left,20L)+"秒":" ・ 完成");
        }
        String hint(){
            if(finish!=0)return finish>level.getGameTime()?"加工中":"空手で右：回収";
            if(inputCount==0&&getBlockState().is(block(Station.SMOKE_OVEN)))return "料理手帖で右クリック：通常 / 乾燥 / 燻製 ・ 生鮮食材を投入";
            if(output.isEmpty())return "右クリック：材料を1個投入 ・ 空手でShift＋右クリック：1個戻す";
            return "空手で右クリック：開始"+(selectable?" ・ 料理手帖で右クリック：製品を選ぶ":"")
                +" ・ 空手でShift＋右クリック：1個戻す";
        }
        Bin(BlockPos pos,BlockState state){super(type.get(),pos,state);}
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider){
            super.saveAdditional(tag,provider);
            ContainerHelper.saveAllItems(tag,slots,provider);
            tag.putString("Product",output);
            tag.putLong("Ready",finish);
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider){
            super.loadAdditional(tag,provider);
            slots.clear();
            ContainerHelper.loadAllItems(tag,slots,provider);
            output=tag.getString("Product");
            finish=tag.getLong("Ready");
            inputCount=tag.getInt("InputCount");
            selectable=tag.getBoolean("Selectable");
        }
        private String ingredient(ItemStack stack){
            return stack.is(Brine.brine())?"brine":Ingredients.whole(stack);
        }
        private List<String> contents(){
            var list=new ArrayList<String>();
            for(var stack:slots)if(!stack.isEmpty())list.add(ingredient(stack));
            return list;
        }
        private boolean accepts(Batch b,List<String> ids){
            if(b.station()==null||!getBlockState().is(block(b.station()))||ids.size()>b.inputs().size())return false;
            var remaining=new ArrayList<>(b.inputs());
            for(String id:ids)if(!remaining.remove(id))return false;
            return true;
        }
        private void release(Consumer<ItemStack> give){
            if(preserving()&&finish>0&&finish<=level.getGameTime())Freshness.preserve(slots.getFirst(),output);
            var batch=SupplyGuide.batches.get(output);
            var ids=contents();
            boolean ready=finish!=0&&level.getGameTime()>=finish&&batch!=null&&ids.size()==batch.inputs().size()&&accepts(batch,ids);
            if(ready){
                give.accept(new ItemStack(Ingredients.item(output),batch.count()));
                if(batch.bonus()!=null)give.accept(new ItemStack(Ingredients.item(batch.bonus())));
                if(output.equals("salt"))give.accept(new ItemStack(Brine.NIGARI.get()));
            }
            for(var stack:slots)if(!stack.isEmpty()){
                if(!ready)give.accept(stack);
                else if(stack.hasCraftingRemainingItem())give.accept(stack.getCraftingRemainingItem());
                else if(stack.is(Ingredients.item("jp13003"))||stack.is(Ingredients.item("jp13052")))give.accept(new ItemStack(Items.GLASS_BOTTLE));
            }
            slots.clear();output="";finish=0;setChanged();
        }
        String use(Player player,ItemStack held){
            boolean empty=held.isEmpty();
            var ids=contents();
            boolean book=held.is(CookingMod.BOOK.get());
            if(book&&ids.isEmpty()&&getBlockState().is(block(Station.SMOKE_OVEN))){
                output=switch(output){case "dry" -> "smoke";case "smoke" -> "";default -> "dry";};
                setChanged();return output.isEmpty()?"通常加工":product()+" ・ 生鮮食材を1個入れてください";
            }
            if(!preserving()&&!ids.isEmpty()&&SupplyGuide.batches.values().stream().noneMatch(b->accepts(b,ids))){
                release(player.getInventory()::placeItemBackInInventory);
                return "材料を返しました";
            }
            if(finish!=0){
                long ticks=finish-level.getGameTime();
                if(ticks>0)return product()+" 加工中：あと"+Math.ceilDiv(ticks,20L)+"秒";
                if(!empty)return "完成 ・ 空手で右クリックして回収";
                release(player.getInventory()::placeItemBackInInventory);
                return "回収しました";
            }
            if(empty&&player.isShiftKeyDown()&&!ids.isEmpty()){
                player.getInventory().placeItemBackInInventory(slots.set(ids.size()-1,ItemStack.EMPTY));
                output="";setChanged();return "最後の材料を戻しました";
            }
            if(!empty&&!book){
                Freshness.update(held,player,1);
                if(Freshness.spoiled(held))return "傷んだ食材は加工できません";
            }
            if(preserving()){
                if(ids.isEmpty()){
                    if(!Freshness.perishable(held)||Ingredients.whole(held)==null)return "未使用の生鮮食材を1個入れてください";
                    slots.set(0,player.isCreative()?held.copyWithCount(1):held.split(1));setChanged();
                    return product()+" ・ 空手で開始";
                }
                if(!empty)return "空手で開始 ・ 空手Shift＋右で取り出す";
                Freshness.update(slots.getFirst(),player,1);
                if(Freshness.spoiled(slots.getFirst()))return "傷んだ食材はShift＋右で取り出してください";
                int seconds=output.equals("dry")?40:60;
                finish=level.getGameTime()+seconds*20L;setChanged();
                return product()+" ・ "+seconds+"秒後に回収";
            }
            if(!empty&&!book){
                String id=ingredient(held);
                if(id==null)return "使えるのは未使用の材料です。端数は調理台へ";
                ids.add(id);
                if(SupplyGuide.batches.values().stream().noneMatch(b->accepts(b,ids)))return "この材料は入りません ・ 空手でShift＋右：1個戻す";
                slots.set(ids.size()-1,player.isCreative()?held.copyWithCount(1):held.split(1));
                output="";setChanged();
            }
            if(ids.isEmpty())return "材料を1個ずつ右クリックで投入 ・ 空手で開始 ・ 手帖で仕上がり変更";
            var matches=SupplyGuide.batches.values().stream().filter(b->b.inputs().size()==ids.size()&&accepts(b,ids)).toList();
            if(matches.isEmpty()){
                var remaining=new ArrayList<>(SupplyGuide.batches.values().stream().filter(b->accepts(b,ids)).min(Comparator.comparingInt(b->b.inputs().size())).orElseThrow().inputs());
                ids.forEach(remaining::remove);
                return "投入済み："+ids.size()+"個 ・ 追加例："+SupplyGuide.quantities(remaining);
            }
            int index=matches.indexOf(SupplyGuide.batches.get(output));
            var choice=matches.get(book?(index+1)%matches.size():Math.max(0,index));
            output=choice.output();
            setChanged();
            if(!empty)return choice.result()+" ・ 空手で開始"+(matches.size()>1?" ・ 手帖で切替":"");
            for(var stack:slots){
                Freshness.update(stack,player,1);
                if(Freshness.spoiled(stack)){
                    release(player.getInventory()::placeItemBackInInventory);
                    return "傷んだ食材があるため材料を返しました";
                }
            }
            finish=level.getGameTime()+20L*choice.station().seconds;
            level.playSound(null,worldPosition,SoundEvents.BARREL_CLOSE,SoundSource.BLOCKS,.6F,1);
            return choice.result()+" ・ "+choice.station().seconds+"秒後に空手で回収";
        }
    }
}
