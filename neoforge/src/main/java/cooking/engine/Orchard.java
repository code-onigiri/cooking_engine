package cooking.engine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.village.*;
import net.neoforged.neoforge.registries.*;

final class Orchard {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(CookingMod.ID);
    private static final DeferredRegister.Items SAPLINGS=DeferredRegister.createItems(CookingMod.ID);
    private static final Map<String,Orchard> trees=new LinkedHashMap<>();
    final String food;
    final Block log;
    final DeferredBlock<Shoot> shoot;
    final DeferredBlock<Crown> leaves;
    private final WildCrops.Habitat region;

    private Orchard(String name,String food,Block log,WildCrops.Habitat region){
        this.food=food;
        this.log=log;
        this.region=region;
        shoot=BLOCKS.register(name+"_sapling",()->new Shoot(this));
        leaves=BLOCKS.register(name+"_leaves",()->new Crown(this));
        SAPLINGS.registerSimpleBlockItem(shoot);
        trees.put(food,this);
    }
    static void register(IEventBus bus){
        var warm=WildCrops.Habitat.WARM;
        var forest=WildCrops.Habitat.FOREST;
        var field=WildCrops.Habitat.FIELD;
        new Orchard("lemon","jp07155",Blocks.ACACIA_LOG,warm);
        new Orchard("mandarin","jp07027",Blocks.ACACIA_LOG,warm);
        new Orchard("orange","jp07040",Blocks.ACACIA_LOG,warm);
        new Orchard("avocado","jp07006",Blocks.JUNGLE_LOG,warm);
        new Orchard("pomegranate","jp07073",Blocks.ACACIA_LOG,warm);
        new Orchard("apricot","jp07007",Blocks.CHERRY_LOG,field);
        new Orchard("cherry","jp07070",Blocks.CHERRY_LOG,forest);
        new Orchard("plum","jp07019",Blocks.CHERRY_LOG,WildCrops.Habitat.COOL);
        new Orchard("pear","jp07091",Blocks.OAK_LOG,forest);
        new Orchard("peach","jp07184",Blocks.OAK_LOG,field);
        BLOCKS.register(bus);
        SAPLINGS.register(bus);
        NeoForge.EVENT_BUS.addListener((VillagerTradesEvent e)->{
            if(e.getType()==VillagerProfession.FARMER)e.getTrades().get(2).add((merchant,rng)->offer(rng));
        });
        NeoForge.EVENT_BUS.addListener((WandererTradesEvent e)->e.getGenericTrades().add((merchant,rng)->offer(rng)));
    }
    private static MerchantOffer offer(RandomSource rng){
        var seed=trees.values().stream().skip(rng.nextInt(trees.size())).findFirst().orElseThrow();
        return new MerchantOffer(new ItemCost(Items.EMERALD,3),new ItemStack(seed.shoot.get()),5,4,.05F);
    }
    static void items(Consumer<Item> add){SAPLINGS.getEntries().forEach(i->add.accept(i.get()));}
    static String source(String id){
        var tree=trees.get(id);
        return tree==null?null:tree.region.label+"の果樹、農民・行商人の苗木。土に植え、開花後に実の熟した葉を空手で右クリック";
    }
    static boolean wild(LevelAccessor level,BlockPos pos,WildCrops.Habitat habitat,RandomSource random){
        Orchard chosen=null;
        int count=0;
        for(var tree:trees.values())if(tree.region==habitat&&random.nextInt(++count)==0)chosen=tree;
        return chosen!=null&&level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)&&level.isEmptyBlock(pos)
                &&chosen.grow(level,pos,random,true);
    }
    private boolean grow(LevelAccessor level,BlockPos base,RandomSource random,boolean wild){
        if(base.getY()+4>=level.getMaxBuildHeight())return false;
        // Check the entire footprint before replacing the shoot. Never clear a neighbour's blocks.
        for(int y=1;y<=4;y++){
            int r=y<2||y==4?0:1;
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                var p=base.offset(x,y,z);
                if(!level.hasChunkAt(p)||!level.isEmptyBlock(p))return false;
            }
        }
        for(int y=0;y<4;y++)level.setBlock(base.above(y),log.defaultBlockState(),Block.UPDATE_ALL);
        for(int y=2;y<=4;y++){
            int r=y==4?0:1;
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(y==4||x!=0||z!=0){
                var s=leaves.get().defaultBlockState();
                if(wild)s=s.setValue(BlockStateProperties.AGE_3,random.nextInt(4));
                level.setBlock(base.offset(x,y,z),s,Block.UPDATE_ALL);
            }
        }
        return true;
    }

    static final class Shoot extends BushBlock implements BonemealableBlock {
        private final Orchard tree;
        Shoot(Orchard tree){super(Properties.ofFullCopy(Blocks.OAK_SAPLING).randomTicks());this.tree=tree;}
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext c){
            return Blocks.OAK_SAPLING.defaultBlockState().getShape(level,pos,c);
        }
        @Override protected com.mojang.serialization.MapCodec<? extends BushBlock> codec(){return simpleCodec(p->new Shoot(tree));}
        @Override protected void randomTick(BlockState s,ServerLevel level,BlockPos pos,RandomSource rng){
            if(level.getMaxLocalRawBrightness(pos.above())>=9&&rng.nextInt(7)==0)tree.grow(level,pos,rng,false);
        }
        @Override public boolean isValidBonemealTarget(LevelReader level,BlockPos pos,BlockState s){return true;}
        @Override public boolean isBonemealSuccess(Level level,RandomSource rng,BlockPos pos,BlockState s){return true;}
        @Override public void performBonemeal(ServerLevel level,RandomSource rng,BlockPos pos,BlockState s){
            if(level.getBlockState(pos).is(this))tree.grow(level,pos,rng,false);
        }
    }
    static final class Crown extends Block implements BonemealableBlock {
        private final Orchard tree;
        Crown(Orchard tree){super(Properties.ofFullCopy(Blocks.OAK_LEAVES).noOcclusion().randomTicks());this.tree=tree;}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.AGE_3);}
        private boolean attached(LevelReader level,BlockPos pos){
            if(level.getBlockState(pos.below()).is(tree.log))return true;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(level.getBlockState(pos.offset(x,0,z)).is(tree.log))return true;
            return false;
        }
        @Override protected void randomTick(BlockState s,ServerLevel level,BlockPos pos,RandomSource rng){
            if(!attached(level,pos)){level.destroyBlock(pos,true);return;}
            if(level.getMaxLocalRawBrightness(pos)>=8&&rng.nextInt(5)==0&&s.getValue(BlockStateProperties.AGE_3)<3)
                level.setBlockAndUpdate(pos,s.cycle(BlockStateProperties.AGE_3));
        }
        @Override public boolean isValidBonemealTarget(LevelReader level,BlockPos pos,BlockState s){return s.getValue(BlockStateProperties.AGE_3)<3&&attached(level,pos);}
        @Override public boolean isBonemealSuccess(Level level,RandomSource rng,BlockPos pos,BlockState s){return true;}
        @Override public void performBonemeal(ServerLevel level,RandomSource rng,BlockPos pos,BlockState s){
            if(level.getBlockState(pos)==s&&isValidBonemealTarget(level,pos,s))level.setBlockAndUpdate(pos,s.cycle(BlockStateProperties.AGE_3));
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit){
            var age=BlockStateProperties.AGE_3;
            if(s.getValue(age)!=3||!player.mayBuild())return InteractionResult.PASS;
            if(!level.isClientSide&&level.getBlockState(pos)==s&&level.setBlockAndUpdate(pos,s.setValue(age,0))){
                popResource(level,pos,new ItemStack(Ingredients.item(tree.food)));
                if(level.random.nextInt(12)==0)popResource(level,pos,new ItemStack(tree.shoot.get()));
                level.playSound(null,pos,SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES,SoundSource.BLOCKS,1,1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }
}
