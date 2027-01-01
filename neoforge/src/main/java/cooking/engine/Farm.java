package cooking.engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Farm {
    private static final DeferredRegister.Blocks CROPS = DeferredRegister.createBlocks("cooking_engine");
    private static final DeferredRegister.Items SEEDS = DeferredRegister.createItems("cooking_engine");
    private static final List<DeferredItem<ItemNameBlockItem>> FIELD = new ArrayList<>();
    private static final List<DeferredItem<ItemNameBlockItem>> PADDY = new ArrayList<>();

    private static final Map<String,String> sources=new HashMap<>();
    static String source(String id){return sources.get(id);}

    static void register(IEventBus bus) {
        paddy("rice", "jp01080");
        paddy("sticky_rice", "jp01151");
        paddy("lotus", "jp06317");
        paddy("wasabi", "jp06322");
        paddy("watercress", "jp06077");
        field("onion", "onion");
        field("tomato", "tomato");
        field("lettuce", "jp06312");
        field("napa_cabbage", "jp06233");
        field("leek", "leek");
        field("soybean", "jp04023");
        field("chili", "jp06171");
        field("cucumber", "jp06065");
        field("cabbage", "jp06061");
        field("chive", "chive");
        field("garlic", "jp06223");
        field("ginger", "jp06103");
        field("daikon", "jp06132");
        field("eggplant", "jp06191");
        field("green_pepper", "jp06245");
        field("red_pepper", "jp06247");
        field("yellow_pepper", "jp06249");
        field("zucchini", "jp06116");
        field("corn", "jp06175");
        field("sweet_potato", "jp02045");
        field("spinach", "jp06267");
        field("sesame", "jp05017");
        field("adzuki", "jp04001");
        field("chickpea", "jp04065");
        field("kidney_bean", "jp04007");
        field("basil", "jp06238");
        field("parsley", "jp06239");
        field("cilantro", "jp06385");
        field("bok_choy", "jp06160");
        field("komatsuna", "jp06086");
        field("burdock", "jp06084");
        field("shiso", "jp06095");
        field("mung_bean", "jp04071");
        field("peanut", "jp05034");
        field("asparagus", "jp06007");
        field("snap_pea", "jp06022");
        field("hard_wheat", "jp01014");
        field("green_pea", "jp04012");
        field("cowpea", "jp04017");
        field("fava_bean", "jp04019");
        field("runner_bean", "jp04068");
        field("lima_bean", "jp04070");
        field("lentil", "jp04073");
        field("poppy", "jp05015");
        field("artichoke", "jp06001");
        field("green_bean", "jp06010");
        field("endive", "jp06018");
        field("okra", "jp06032");
        field("turnip", "jp06038");
        field("cauliflower", "jp06054");
        field("kale", "jp06080");
        field("shishito", "jp06093");
        field("celery", "jp06119");
        field("red_onion", "jp06156");
        field("winter_melon", "jp06173");
        field("radicchio", "jp06187");
        field("american_eggplant", "jp06193");
        field("bitter_melon", "jp06205");
        field("pak_choi", "jp06237");
        field("leaf_lettuce", "jp06314");
        field("romaine", "jp06316");
        field("arugula", "jp06319");
        field("horikawa_burdock", "jp06405");
        field("manganji_pepper", "jp06406");
        field("muskmelon", "jp07134");
        field("melon", "jp07135");
        field("taro", "jp02010");
        field("yam", "jp02023");
        field("myoga", "jp06280");
        field("lily_bulb", "jp06296");
        field("mustard", "jp06052");
        field("mizuna", "jp06072");
        field("chicory", "jp06159");
        field("mitsuba", "jp06276");
        field("soft_wheat", "jp01013");
        field("buckwheat", "jp01126");
        field("pearl_barley", "barley_grain");
        field("oats", "oat_grain");
        field("rye", "rye_grain");
        field("dent_corn", "jp01131");
        field("quinoa", "jp01167");
        field("amaranth", "jp01001");
        field("ashitaba", "jp06005");
        field("udo", "jp06012");
        field("saltwort", "jp06030");
        field("kohlrabi", "jp06081");
        field("garland_chrysanthemum", "jp06099");
        paddy("water_dropwort", "jp06117");
        field("malabar_spinach", "jp06165");
        field("cherry_tomato", "jp06183");
        field("garlic_chive", "jp06209");
        field("broccoli", "jp06263");
        field("mugwort", "jp06301");
        field("rhubarb", "jp06310");
        field("red_leaf_lettuce", "jp06315");
        field("strawberry", "jp07012");
        field("gooseberry", "jp07060");
        field("blueberry", "jp07124");
        field("raspberry", "jp07146");
        field("yellow_watermelon", "jp07171");
        field("sage", "sage_leaf");
        field("thyme", "thyme_sprig");
        field("black_pepper", "peppercorn");
        field("sansho", "sansho_berry");
        field("cumin", "cumin_seed");
        field("turmeric", "turmeric_root");
        CROPS.register(bus);
        SEEDS.register(bus);
        NeoForge.EVENT_BUS.addListener(Farm::wildSeeds);
        WildCrops.register(bus);
        NeoForge.EVENT_BUS.addListener(Farm::farmers);
        NeoForge.EVENT_BUS.addListener(Farm::wanderers);
    }

    private static void field(String name, String food) {
        var crop = CROPS.register("crop_" + name, () -> new Vegetable(food));
        var seed=SEEDS.register("seed_" + name, () -> new ItemNameBlockItem(crop.get(), new Item.Properties()));
        FIELD.add(seed);
        String hint=WildCrops.add(name,seed,false)+"の野生株・草・農民から種を入手。耕地で栽培し";
        sources.put(food,hint+"完熟時に右クリック");
        String extra=switch(name){
            case "onion" -> "jp06153";case "tomato" -> "jp06182";case "leek" -> "jp06226";
            case "chive" -> "jp06207";case "turnip" -> "jp06034";case "soybean" -> "jp06015";
            case "fava_bean" -> "jp06124";default -> null;
        };
        if(extra!=null)sources.put(extra,hint+(name.equals("soybean")||name.equals("fava_bean")?"完熟の一段階前（成長6）で壊す":"完熟時に壊す"));
    }

    private static void paddy(String name, String food) {
        var crop = CROPS.register("crop_" + name, () -> new Paddy(food));
        var seed=SEEDS.register("seed_" + name, () -> new ItemNameBlockItem(crop.get(), new Item.Properties()));
        PADDY.add(seed);
        sources.put(food,WildCrops.add(name,seed,true)+"の浅瀬・海草・農民から種を入手。土・泥・粘土の上の深さ1の水源に植え、完熟時に右クリック");
    }

    static void items(Consumer<Item> add) {
        SEEDS.getEntries().forEach(seed -> add.accept(seed.get()));
    }

    private static VillagerTrades.ItemListing seeds(List<DeferredItem<ItemNameBlockItem>> pool){
        return (merchant,random)->new MerchantOffer(new ItemCost(Items.EMERALD),
                new ItemStack(pool.get(random.nextInt(pool.size())).get(),4),8,2,.05f);
    }
    private static void farmers(VillagerTradesEvent event){
        if(event.getType()!=VillagerProfession.FARMER)return;
        event.getTrades().get(1).add(seeds(PADDY));
        event.getTrades().get(1).add(seeds(WildCrops.starters));
        for(int level=2;level<=5;level++)event.getTrades().get(level).add(seeds(FIELD));
    }
    private static void wanderers(WandererTradesEvent event){
        event.getGenericTrades().add(seeds(FIELD));
        event.getGenericTrades().add(seeds(PADDY));
    }

    private static void wildSeeds(BlockDropsEvent event) {
        BlockState state = event.getState();
        boolean water = state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS);
        if (!water && !state.is(Blocks.SHORT_GRASS) && !state.is(Blocks.TALL_GRASS)
                && !state.is(Blocks.FERN) && !state.is(Blocks.LARGE_FERN)) return;
        if (!(event.getBreaker() instanceof Player player) || player.isCreative()) return;
        var level = event.getLevel();
        if (level.random.nextInt(water ? 5 : 4) != 0) return;
        var habitat=WildCrops.habitat(level.getBiome(event.getPos()));
        var seeds = water ? PADDY : level.random.nextInt(3)==0 ? WildCrops.starters :
                habitat==null||habitat==WildCrops.Habitat.WET?FIELD:habitat.seeds;
        var seed = seeds.get(level.random.nextInt(seeds.size())).get();
        BlockPos pos = event.getPos();
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(seed));
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    private static class Vegetable extends CropBlock {
        private final String food;

        Vegetable(String food) {
            super(Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(SoundType.CROP).pushReaction(PushReaction.DESTROY));
            this.food = food;
        }

        @Override
        protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){
            return isMaxAge(state)&&level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
                    ||super.canSurvive(state,level,pos);
        }

        @Override
        protected ItemLike getBaseSeedId() {
            return asItem();
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!isMaxAge(state) || !player.mayBuild()) return InteractionResult.PASS;
            // Field plants regrow; grassland patches yield one seed to take home.
            boolean wild=level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK);
            if (!level.isClientSide && level.setBlockAndUpdate(pos, wild?Blocks.AIR.defaultBlockState():getStateForAge(0))) {
                popResource(level, pos, new ItemStack(Ingredients.item(food)));
                popResource(level, pos, new ItemStack(asItem()));
                level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1, 1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    private static final class Paddy extends Vegetable implements LiquidBlockContainer {
        Paddy(String food) {
            super(food);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var pos = context.getClickedPos();
            return context.getLevel().getFluidState(pos).isSourceOfType(Fluids.WATER)
                    ? super.getStateForPlacement(context) : null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            var bed = level.getBlockState(pos.below());
            return (bed.is(Blocks.DIRT) || bed.is(Blocks.MUD) || bed.is(Blocks.CLAY))
                    && level.getFluidState(pos.above()).isEmpty() && hasSufficientLight(level, pos);
        }

        // Like seagrass, a paddy plant already contains a full source.
        @Override
        public boolean canPlaceLiquid(Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
            return false;
        }

        @Override
        public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
            return false;
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return Fluids.WATER.getSource(false);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                         BlockPos pos, BlockPos neighborPos) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, side, neighbor, level, pos, neighborPos);
        }
    }
}
